package dev.birdsandflocks.bird;
import dev.birdsandflocks.BirdsAndFlocks;
import dev.birdsandflocks.mixin.SpawnPlacementsAccessor;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
public final class Birds {
    public static final TagKey<Block> SPAWNABLE_ON=TagKey.create(Registries.BLOCK,id("bird_spawnable_on"));
    public record Entry(BirdKind kind,Supplier<EntityType<SmallBird>> type,Supplier<SpawnEggItem> egg){}
    public static final Entry FINCH=species(BirdKind.GROVE_FINCH),SWIFT=species(BirdKind.AZURE_SWIFT),OWL=species(BirdKind.DUSK_OWL),
        PARAKEET=species(BirdKind.VERDANT_PARAKEET),DOVE=species(BirdKind.CLOUD_DOVE),RAVEN=species(BirdKind.SABLE_RAVEN),
        HERON=species(BirdKind.MARSH_HERON),HOOPOE=species(BirdKind.DUNE_HOOPOE),PUFFIN=species(BirdKind.FROST_PUFFIN),
        MALLARD=species(BirdKind.RIVER_MALLARD),PENGUIN=species(BirdKind.GLACIER_PENGUIN),GULL=species(BirdKind.SHORE_GULL);
    public static final List<Entry> ALL=List.of(FINCH,SWIFT,OWL,PARAKEET,DOVE,RAVEN,HERON,HOOPOE,PUFFIN,MALLARD,PENGUIN,GULL);
    private static Identifier id(String path){return Identifier.fromNamespaceAndPath(BirdsAndFlocks.ID,path);}
    private static Entry species(BirdKind kind){
        var type=Registry.register(BuiltInRegistries.ENTITY_TYPE,id(kind.id),EntityType.Builder.<SmallBird>of((t,l) -> new SmallBird(t,l,kind),MobCategory.CREATURE)
            .sized(kind.width,kind.height).clientTrackingRange(12).updateInterval(3).build(ResourceKey.create(Registries.ENTITY_TYPE,id(kind.id))));
        var egg=Registry.register(BuiltInRegistries.ITEM,id(kind.id+"_spawn_egg"),new SpawnEggItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM,id(kind.id+"_spawn_egg"))).spawnEgg(type)));
        return new Entry(kind,() -> type,() -> egg);
    }
    public static void register(){
        for(var e:ALL){
            var type=e.type().get();FabricDefaultAttributeRegistry.register(type,SmallBird.attributes());
            SpawnPlacementsAccessor.birdsandflocks$register(type,SpawnPlacementTypes.NO_RESTRICTIONS,Heightmap.Types.MOTION_BLOCKING,Birds::canSpawn);
            int weight=switch(e.kind()){case GROVE_FINCH,RIVER_MALLARD -> 12;case AZURE_SWIFT,VERDANT_PARAKEET,CLOUD_DOVE,SHORE_GULL -> 10;default -> 8;};
            boolean witchcraft=FabricLoader.getInstance().isModLoaded("witchcraft");
            String prefix=witchcraft && (e.kind()==BirdKind.GROVE_FINCH || e.kind()==BirdKind.AZURE_SWIFT || e.kind()==BirdKind.DUSK_OWL)?"witchcraft/":"";
            BiomeModifications.addSpawn(BiomeSelectors.tag(TagKey.create(Registries.BIOME,id(prefix+"spawns_"+e.kind().id))),MobCategory.CREATURE,type,weight,4,6);
        }
    }
    /** The game's own spawner scatters single birds on uneven ground; {@link BirdNaturalSpawns} brings whole flocks instead. */
    private static boolean canSpawn(EntityType<SmallBird> type,ServerLevelAccessor level,EntitySpawnReason reason,BlockPos pos,RandomSource random){
        return reason!=EntitySpawnReason.NATURAL && reason!=EntitySpawnReason.CHUNK_GENERATION && pos.getY()>level.getMinY() && pos.getY()+1<(level.getMaxY()+1) && level.getWorldBorder().isWithinBounds(pos)
            && level.getBlockState(pos.below()).is(SPAWNABLE_ON) && level.getHeight(Heightmap.Types.MOTION_BLOCKING,pos.getX(),pos.getZ())<=pos.getY()
            && level.getFluidState(pos).isEmpty() && level.getFluidState(pos.above()).isEmpty()
            && (EntitySpawnReason.ignoresLightRequirements(reason) || level.getRawBrightness(pos,0)>8)
            && level.noCollision(type.getSpawnAABB(pos.getX()+.5,pos.getY(),pos.getZ()+.5));
    }
    private Birds(){}
}
