import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.*
import org.gradle.api.provider.*
import org.gradle.api.tasks.*
import org.objectweb.asm.*
import org.objectweb.asm.commons.ClassRemapper
import org.objectweb.asm.commons.Remapper

import java.util.jar.Attributes
import java.util.jar.Manifest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Packages one loader and Minecraft family, selecting only the matching code at runtime. */
abstract class FamilyJar extends DefaultTask {
    @InputFiles @PathSensitive(PathSensitivity.NAME_ONLY)
    abstract ConfigurableFileCollection getVariants()

    @InputDirectory @PathSensitive(PathSensitivity.RELATIVE)
    abstract DirectoryProperty getBootstrap()

    @Input abstract Property<String> getLoader()
    @Input abstract Property<String> getFamily()
    @Input abstract MapProperty<String, String> getArchiveNames()
    @Input abstract MapProperty<String, String> getNeoForgeRanges()
    @OutputFile abstract RegularFileProperty getArchive()

    private static final String MOD = 'dev/birdsandflocks/'
    private static final String MIXINS = MOD + 'mixin/'
    private static final String FABRIC_META = 'fabric.mod.json'
    private static final String NEO_META = 'META-INF/neoforge.mods.toml'
    private static final String MIXIN_CONFIG = 'birdsandflocks.mixins.json'
    private static final String ENTRY = 'dev.birdsandflocks.bundle.FabricBundle'

    @TaskAction void pack() {
        def games = archiveNames.get()
        def byName = variants.files.collectEntries { [(it.name): it] }
        boolean fabric = loader.get() == 'fabric'
        Map<String, byte[]> entries = new LinkedHashMap<>()
        games.each { game, name ->
            File file = byName[name]
            if (file == null) throw new GradleException("Missing variant ${name}")
            new ZipFile(file).withCloseable { jar ->
                FamilyJar.packClasses(jar, entries, game, fabric)
                FamilyJar.packResources(jar, entries, game)
            }
        }

        def first = games.keySet().first()
        new ZipFile(byName[games[first]]).withCloseable { jar ->
            if (fabric) {
                Map metadata = FamilyJar.json(jar, FABRIC_META)
                metadata.entrypoints = [main: [ENTRY], client: [ENTRY]]
                metadata.depends.minecraft = games.keySet().toList()
                entries[FABRIC_META] = FamilyJar.encode(metadata)
                Map mixins = FamilyJar.json(jar, MIXIN_CONFIG)
                mixins.remove('mixins')
                mixins.plugin = ENTRY + '$Mixins'
                entries[MIXIN_CONFIG] = FamilyJar.encode(mixins)
            } else {
                def metadata = new String(FamilyJar.read(jar, NEO_META), 'UTF-8')
                def minecraftRange = games.keySet().collect { "[${it}]" }.join(',')
                def neoRange = games.keySet().collect { neoForgeRanges.get()[it] }.join(',')
                metadata = metadata.replace("versionRange=\"[${first}]\"", "versionRange=\"${minecraftRange}\"")
                metadata = metadata.replaceFirst(/(?m)(modId="neoforge"\s+type="required"\s+versionRange=")[^"]+/, "\$1${neoRange}")
                if (family.get() == '26.x') metadata = metadata.replace('logoFile=', 'iconFile=')
                entries[NEO_META] = metadata.getBytes('UTF-8')
            }
            entries['META-INF/MANIFEST.MF'] = FamilyJar.manifest(jar, fabric)
        }

        File bootstrapDir = bootstrap.get().asFile
        bootstrapDir.eachFileRecurse { file ->
            if (file.file) entries[bootstrapDir.toPath().relativize(file.toPath()).join('/')] = file.bytes
        }
        File output = archive.get().asFile
        output.parentFile.mkdirs()
        new ZipOutputStream(output.newOutputStream()).withCloseable { zip ->
            entries.each { name, bytes ->
                ZipEntry entry = new ZipEntry(name)
                entry.time = 0
                zip.putNextEntry(entry)
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }

    private static void packClasses(ZipFile jar, Map<String, byte[]> entries, String game, boolean fabric) {
        String branch = 'mc' + game.replace('.', '_') + '/'
        boolean preserveLegacyNames = !fabric && game == '1.21.1'
        Remapper remapper = new Remapper(Opcodes.ASM9) {
            @Override String map(String name) {
                if (name.startsWith(MIXINS)) return MIXINS + branch + name.substring(MIXINS.length())
                if (!preserveLegacyNames && name.startsWith(MOD)) return MOD + 'variant/' + branch + name.substring(MOD.length())
                return name
            }
        }
        jar.entries().each { entry ->
            if (!entry.name.startsWith(MOD) || !entry.name.endsWith('.class')) return
            def reader = new ClassReader(read(jar, entry.name))
            def writer = new ClassWriter(0)
            if (fabric) {
                reader.accept(new ClassRemapper(writer, remapper), 0)
            } else {
                reader.accept(new ClassRemapper(Opcodes.ASM9, writer, remapper) {
                    @Override AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
                        // FML scans every class. Only the bundle is a mod entry point.
                        if (descriptor in ['Lnet/neoforged/fml/common/Mod;', 'Lnet/neoforged/fml/common/EventBusSubscriber;']) return null
                        return super.visitAnnotation(descriptor, visible)
                    }
                }, 0)
            }
            entries[remapper.map(reader.className) + '.class'] = writer.toByteArray()
        }
    }

    private static void packResources(ZipFile jar, Map<String, byte[]> entries, String game) {
        jar.entries().each { entry ->
            String name = entry.name
            if (entry.directory || !(name.startsWith('assets/') || name.startsWith('data/') || name in ['LICENSE', 'birdsandflocks.png'])) return
            byte[] bytes = read(jar, name)
            if (name.contains('/neoforge/biome_modifier/')) {
                Map modifier = new JsonSlurper().parse(bytes) as Map
                if (modifier.spawners instanceof Map) modifier.spawners = [modifier.spawners]
                bytes = encode(modifier)
            }
            // The 1.21.1–1.21.3 model uses vanilla's tintable template. From 1.21.4
            // the item definitions point at a second model with a dedicated texture.
            if (name.startsWith('assets/birdsandflocks/models/item/') && name.endsWith('_spawn_egg.json') &&
                (game.startsWith('26.') || game.tokenize('.').last().toInteger() >= 4)) {
                name = name.replace('/models/item/', '/models/item/modern/')
            } else if (name.startsWith('assets/birdsandflocks/items/') && name.endsWith('_spawn_egg.json')) {
                bytes = new String(bytes, 'UTF-8').replace('birdsandflocks:item/', 'birdsandflocks:item/modern/').getBytes('UTF-8')
            }
            if (entries.containsKey(name) && !Arrays.equals(entries[name], bytes)) {
                throw new GradleException("Conflicting versions of resource ${name}")
            }
            entries[name] = bytes
        }
    }

    private static byte[] manifest(ZipFile jar, boolean fabric) {
        Manifest result = new Manifest()
        result.mainAttributes.put(Attributes.Name.MANIFEST_VERSION, '1.0')
        if (fabric) {
            Manifest original = new Manifest(new ByteArrayInputStream(read(jar, 'META-INF/MANIFEST.MF')))
            ['Fabric-Mapping-Namespace', 'Fabric-Loom-Mixin-Remap-Type', 'Fabric-Jar-Type'].each { name ->
                String value = original.mainAttributes.getValue(name)
                if (value != null) result.mainAttributes.putValue(name, value)
            }
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream()
        result.write(bytes)
        return bytes.toByteArray()
    }

    private static byte[] read(ZipFile jar, String name) {
        def entry = jar.getEntry(name)
        if (entry == null) throw new GradleException("Missing ${name} in ${jar.name}")
        return jar.getInputStream(entry).withCloseable { it.bytes }
    }

    private static Map json(ZipFile jar, String name) {
        return new JsonSlurper().parse(read(jar, name)) as Map
    }

    private static byte[] encode(Map value) {
        return (JsonOutput.prettyPrint(JsonOutput.toJson(value)) + '\n').getBytes('UTF-8')
    }
}
