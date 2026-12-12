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

/**
 * Packages one Minecraft family for both Fabric and NeoForge. Each loader's build of each
 * version is relocated into its own package; the bootstrap selects the matching one at runtime.
 */
abstract class FamilyJar extends DefaultTask {
    @InputFiles @PathSensitive(PathSensitivity.NAME_ONLY)
    abstract ConfigurableFileCollection getVariants()

    @InputFiles @PathSensitive(PathSensitivity.RELATIVE)
    abstract ConfigurableFileCollection getBootstraps()

    @Input abstract Property<String> getFamily()
    @Input abstract ListProperty<String> getGames()
    /** Variant archive file names, keyed by {@code loader/game}. */
    @Input abstract MapProperty<String, String> getArchiveNames()
    @Input abstract MapProperty<String, String> getNeoForgeRanges()
    @OutputFile abstract RegularFileProperty getArchive()

    private static final String MOD = 'dev/birdsandflocks/'
    private static final String MIXINS = MOD + 'mixin/'
    private static final String FABRIC_META = 'fabric.mod.json'
    private static final String NEO_META = 'META-INF/neoforge.mods.toml'
    private static final String MIXIN_CONFIG = 'birdsandflocks.mixins.json'
    private static final String ENTRY = 'dev.birdsandflocks.bundle.FabricBundle'
    private static final List<String> LOADERS = ['fabric', 'neoforge']

    @TaskAction void pack() {
        def games = this.games.get()
        def names = archiveNames.get()
        def byName = variants.files.collectEntries { [(it.name): it] }
        def variant = { String loader, String game ->
            File file = byName[names["${loader}/${game}".toString()]]
            if (file == null) throw new GradleException("Missing ${loader} variant for ${game}")
            return file
        }
        Map<String, byte[]> entries = new LinkedHashMap<>()
        LOADERS.each { loader ->
            games.each { game ->
                new ZipFile(variant(loader, game)).withCloseable { jar ->
                    FamilyJar.packClasses(jar, entries, game, loader)
                    FamilyJar.packResources(jar, entries, game)
                }
            }
        }

        def first = games.first()
        new ZipFile(variant('fabric', first)).withCloseable { jar ->
            Map metadata = FamilyJar.json(jar, FABRIC_META)
            metadata.entrypoints = [main: [ENTRY], client: [ENTRY]]
            metadata.depends.minecraft = games
            entries[FABRIC_META] = FamilyJar.encode(metadata)
            Map mixins = FamilyJar.json(jar, MIXIN_CONFIG)
            mixins.remove('mixins')
            mixins.plugin = ENTRY + '$Mixins'
            entries[MIXIN_CONFIG] = FamilyJar.encode(mixins)
            // Only Fabric reads these attributes; NeoForge ignores them.
            entries['META-INF/MANIFEST.MF'] = FamilyJar.manifest(jar)
        }
        new ZipFile(variant('neoforge', first)).withCloseable { jar ->
            def metadata = new String(FamilyJar.read(jar, NEO_META), 'UTF-8')
            def minecraftRange = games.collect { "[${it}]" }.join(',')
            def neoRange = games.collect { neoForgeRanges.get()[it] }.join(',')
            metadata = metadata.replace("versionRange=\"[${first}]\"", "versionRange=\"${minecraftRange}\"")
            metadata = metadata.replaceFirst(/(?m)(modId="neoforge"\s+type="required"\s+versionRange=")[^"]+/, "\$1${neoRange}")
            if (family.get() == '26.x') metadata = metadata.replace('logoFile=', 'iconFile=')
            entries[NEO_META] = metadata.getBytes('UTF-8')
        }

        // Sorted, so the jar is the same whether the bootstraps were compiled here or copied from another build.
        bootstraps.files.each { File dir ->
            List<File> files = []
            dir.eachFileRecurse { if (it.file) files << it }
            files.collect { dir.toPath().relativize(it.toPath()).join('/') }.sort().each { String name ->
                File file = new File(dir, name)
                if (entries.containsKey(name) && !Arrays.equals(entries[name], file.bytes)) {
                    throw new GradleException("Conflicting bootstrap class ${name}")
                }
                entries[name] = file.bytes
            }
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

    private static void packClasses(ZipFile jar, Map<String, byte[]> entries, String game, String loader) {
        boolean fabric = loader == 'fabric'
        String branch = loader + '/mc' + game.replace('.', '_') + '/'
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
            String name = remapper.map(reader.className) + '.class'
            if (entries.containsKey(name)) throw new GradleException("Duplicate class ${name} from ${loader} ${game}")
            entries[name] = writer.toByteArray()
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
                // 26.4 reads a count provider; 26.1–26.3 read minCount/maxCount. Each ignores the other's keys.
                if (game.startsWith('26.')) modifier.spawners = modifier.spawners.collect { Map spawner ->
                    [type: spawner.type, weight: spawner.weight, minCount: spawner.minCount, maxCount: spawner.maxCount,
                        count: [type: 'minecraft:uniform', min_inclusive: spawner.minCount, max_inclusive: spawner.maxCount]]
                }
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

    private static byte[] manifest(ZipFile jar) {
        Manifest result = new Manifest()
        result.mainAttributes.put(Attributes.Name.MANIFEST_VERSION, '1.0')
        Manifest original = new Manifest(new ByteArrayInputStream(read(jar, 'META-INF/MANIFEST.MF')))
        ['Fabric-Mapping-Namespace', 'Fabric-Loom-Mixin-Remap-Type', 'Fabric-Jar-Type'].each { name ->
            String value = original.mainAttributes.getValue(name)
            if (value != null) result.mainAttributes.putValue(name, value)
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
