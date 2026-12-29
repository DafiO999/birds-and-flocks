"""Generate the sources for one Minecraft and loader combination."""

import json
import shutil
from pathlib import Path
import sys


def copy(source, destination):
    shutil.copytree(source, destination, dirs_exist_ok=True)


def rewrite(path, replacements):
    source = path.read_text()
    for original, replacement in replacements:
        source = source.replace(original, replacement)
    path.write_text(source)


def adapt_121(repo, java, game, loader):
    patch = int(game.split('.')[-1])
    package = java / 'dev/birdsandflocks'
    bird = package / 'bird/SmallBird.java'
    rewrite(bird, [('PathType.FIRE_IN_NEIGHBOR', 'PathType.DANGER_FIRE'), ('PathType.FIRE,', 'PathType.DAMAGE_FIRE,')])
    if patch < 11:
        for path in package.rglob('*.java'):
            rewrite(path, [('Identifier', 'ResourceLocation')])
        rewrite(package / 'BirdsAndFlocks.java', [
            ('net.minecraft.world.level.gamerules.GameRules', 'net.minecraft.world.level.GameRules'),
            ('getGameRules().get(GameRules.SPAWN_MOBS)', 'getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)'),
        ])
    if patch < 6:
        old_core = repo / 'src/main/java/dev/birdsandflocks/bird'
        shutil.copy2(old_core / 'BirdActivity.java', package / 'bird/BirdActivity.java')
        original_bird = (old_core / 'SmallBird.java').read_text().splitlines()
        persistence = [line for line in original_bird if 'SaveData(CompoundTag' in line]
        current = bird.read_text().splitlines()
        current = [line for line in current if 'import net.minecraft.world.level.storage.Value' not in line]
        for method in persistence:
            name = method.split('SaveData(', 1)[0].split()[-1] + 'SaveData('
            current = [method if name in line and ' void ' in line else line for line in current]
        bird.write_text('\n'.join(current) + '\n')
        rewrite(bird, [('import net.minecraft.core.BlockPos;','import net.minecraft.core.BlockPos;\nimport net.minecraft.nbt.CompoundTag;')])
        if patch == 5:
            rewrite(bird, [
                ('tag.getInt("birdsandflocksFlockCompanions")', 'tag.getIntOr("birdsandflocksFlockCompanions",0)'),
                ('tag.getLong("birdsandflocksLastMet")', 'tag.getLongOr("birdsandflocksLastMet",0)'),
            ])
            rewrite(package / 'bird/BirdActivity.java', [
                ('tag.getString("BirdActivityPhase")', 'tag.getStringOr("BirdActivityPhase","")'),
                ('tag.getBoolean("BirdLowFlight")', 'tag.getBooleanOr("BirdLowFlight",false)'),
                ('tag.getInt("BirdActivityTicks")', 'tag.getIntOr("BirdActivityTicks",1)'),
                ('tag.contains("BirdLandingCenter")?BlockPos.of(tag.getLong("BirdLandingCenter")):null',
                 'tag.getLong("BirdLandingCenter").map(BlockPos::of).orElse(null)'),
            ])
    if patch < 5:
        rewrite(package / 'bird/BirdFlock.java', [('mate.snapTo(', 'mate.moveTo(')])
        rewrite(package / 'bird/BirdArrivals.java', [
            ('bird.snapTo(', 'bird.moveTo('),
            ('spawn.value().type()', 'spawn.type'),
            ('spawn.weight()', 'spawn.getWeight().asInt()'),
        ])
    if patch < 9:
        colored = ',kind.eggBase,kind.eggSpots' if patch < 4 else ''
        if loader == 'fabric':
            rewrite(package / 'bird/Birds.java', [(
                'new SpawnEggItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM,id(kind.id+"_spawn_egg"))).spawnEgg(type))',
                f'new SpawnEggItem(type{colored},new Item.Properties().setId(ResourceKey.create(Registries.ITEM,id(kind.id+"_spawn_egg"))))',
            )])
        elif patch < 3:
            rewrite(package / 'bird/Birds.java', [
                ('import net.minecraft.world.item.SpawnEggItem;', 'import net.neoforged.neoforge.common.DeferredSpawnEggItem;'),
                ('DeferredItem<SpawnEggItem>', 'DeferredItem<DeferredSpawnEggItem>'),
                ('ITEMS.registerItem(kind.id+"_spawn_egg",props -> new SpawnEggItem(props.spawnEgg(type.get())))',
                 'ITEMS.register(kind.id+"_spawn_egg",() -> new DeferredSpawnEggItem(type,kind.eggBase,kind.eggSpots,new Item.Properties()))'),
            ])
        else:
            rewrite(package / 'bird/Birds.java', [
                ('new SpawnEggItem(props.spawnEgg(type.get()))', f'new SpawnEggItem(type.get(){colored},props)')
            ])
    if loader == 'fabric':
        rewrite(package / 'client/BirdClient.java', [('ModelLayerRegistry', 'EntityModelLayerRegistry')])
        rewrite(package / 'BirdsAndFlocks.java', [
            ('net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab', 'net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup'),
            ('FabricCreativeModeTab.builder()', 'FabricItemGroup.builder()'),
            ('ServerTickEvents.END_LEVEL_TICK', 'ServerTickEvents.END_WORLD_TICK'),
        ])


def adapt_264(java, loader):
    # 26.4 removed Mth.clamp in favor of Java's Math.clamp and dropped the fall distance argument.
    for path in java.rglob('*.java'):
        source = path.read_text()
        if 'Mth.clamp(' in source:
            path.write_text(source.replace('Mth.clamp(', 'Math.clamp('))
    package = java / 'dev/birdsandflocks'
    rewrite(package / 'bird/SmallBird.java', [
        ('checkFallDamage(double distance,boolean grounded,', 'checkFallDamage(boolean grounded,'),
    ])
    if loader == 'fabric':
        rewrite(package / 'bird/Birds.java', [('.spawnEgg(type)', '.spawns(type)')])
        # Fabric API dropped EntityRendererRegistry; register in the game's client registry under the entity ID.
        rewrite(package / 'client/BirdClient.java', [
            ('import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;\n', ''),
            ('EntityRendererRegistry.register(e.type().get(),context -> new SmallBirdRenderer(context,e.kind()));',
             'net.minecraft.core.Registry.register(net.minecraft.client.core.registries.BuiltInClientRegistries.ENTITY_RENDERER,'
             'net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.type().get()),'
             '(net.minecraft.client.renderer.entity.EntityRendererProvider<dev.birdsandflocks.bird.SmallBird>)'
             'context -> new SmallBirdRenderer(context,e.kind()));'),
        ])
    else:
        rewrite(package / 'bird/Birds.java', [('props.spawnEgg(type.get())', 'props.spawns(type.get())')])
        # Entity renderers are a client registry in 26.4. A RegisterEvent listener keeps the method a plain
        # mod bus listener, so development runs find it through @EventBusSubscriber and the bundle through register.
        rewrite(package / 'client/BirdClient.java', [
            ('''    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        for(var entry:Birds.ALL)event.registerEntityRenderer(entry.type().get(),context -> new SmallBirdRenderer(context,entry.kind()));
    }''', '''    @SubscribeEvent public static void renderers(net.neoforged.neoforge.registries.RegisterEvent event) {
        event.register(net.minecraft.client.core.registries.ClientRegistries.ENTITY_RENDERER,helper -> {
            for(var entry:Birds.ALL)helper.register(entry.type().getId(),
                (net.minecraft.client.renderer.entity.EntityRendererProvider<dev.birdsandflocks.bird.SmallBird>)
                context -> new SmallBirdRenderer(context,entry.kind()));
        });
    }'''),
        ])


def generate(repo, game, loader, output):
    modern = game.startswith('26.')
    legacy = game == '1.21.1'
    java = output / 'java'
    assets = output / 'resources'
    if output.exists():
        shutil.rmtree(output)
    core = repo / ('src/main/java' if legacy else 'ports/common-26.1.2/src/main/java')
    copy(core, java)
    copy(repo / 'src/shared/java', java)
    if not (legacy and loader == 'neoforge'):
        loader_port = repo / 'ports' / f'{loader}-{"1.21.1" if legacy else "26.1.2"}'
        copy(loader_port / 'src/main/java', java)
    if game in ('26.2', '26.3', '26.4'):
        bird = java / 'dev/birdsandflocks/bird/SmallBird.java'
        source = bird.read_text()
        source = source.replace('import net.minecraft.world.entity.animal.FlyingAnimal;\n', '')
        source = source.replace(' implements FlyingAnimal', '')
        source = source.replace('@Override public boolean isFlying()', 'public boolean isFlying()')
        bird.write_text(source)
    if game in ('26.3', '26.4'):
        # The generator looks the biome up itself since 26.3.
        rewrite(java / 'dev/birdsandflocks/bird/BirdArrivals.java', [('getMobsAt(level.getBiome(pos),', 'getMobsAt(level,')])
    if game == '26.4':
        adapt_264(java, loader)
    if not legacy and not modern:
        adapt_121(repo, java, game, loader)
    patch = 0 if modern else int(game.split('.')[-1])
    copy(repo / 'src/main/resources', assets)
    if modern or patch >= 4:
        copy(repo / 'ports/common-26.1.2/src/main/resources', assets)
    if loader == 'fabric':
        config = repo / 'ports' / f'fabric-{"26.1.2" if modern else "1.21.1"}' / 'src/main/resources'
        copy(config, assets)
        metadata_path = assets / 'fabric.mod.json'
        metadata = json.loads(metadata_path.read_text())
        metadata['depends']['minecraft'] = game
        metadata_path.write_text(json.dumps(metadata, indent=2))
        shutil.rmtree(assets / 'data/birdsandflocks/neoforge')
    else:
        rewrite(java / 'dev/birdsandflocks/client/BirdClient.java', [
            ('    private BirdClient() {}', '''    public static void register(net.neoforged.bus.api.IEventBus bus) {
        bus.addListener(BirdClient::layers);
        bus.addListener(BirdClient::renderers);
    }
    private BirdClient() {}'''),
        ])
        copy(repo / 'src/main/templates', assets)
        if modern or patch >= 5:
            for path in (assets / 'data/birdsandflocks/neoforge/biome_modifier').glob('*.json'):
                content = json.loads(path.read_text())
                content['spawners'] = [content['spawners']]
                if game == '26.4':
                    # 26.4 reads one count provider instead of minCount/maxCount. Keeping both lets
                    # the shared 26.x family JAR carry one file that every 26.x release accepts.
                    for entry in content['spawners']:
                        entry['count'] = {'type': 'minecraft:uniform', 'min_inclusive': entry['minCount'],
                                          'max_inclusive': entry['maxCount']}
                path.write_text(json.dumps(content, indent=2))


if __name__ == '__main__':
    generate(Path(sys.argv[1]), sys.argv[2], sys.argv[3], Path(sys.argv[4]))
