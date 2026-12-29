package dev.birdsandflocks.bird;

import dev.birdsandflocks.BirdsAndFlocks;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.registries.*;

/** Social birds, natural habitat spawns and flock eggs. */
public final class Birds {
    public static final TagKey<Block> SPAWNABLE_ON=TagKey.create(Registries.BLOCK,Identifier.fromNamespaceAndPath(BirdsAndFlocks.ID,"bird_spawnable_on"));
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,BirdsAndFlocks.ID);
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(BirdsAndFlocks.ID);
    public record Entry(BirdKind kind,DeferredHolder<EntityType<?>,EntityType<SmallBird>> type,DeferredItem<SpawnEggItem> egg) {}
    public static final Entry FINCH=species(BirdKind.GROVE_FINCH);
    public static final Entry SWIFT=species(BirdKind.AZURE_SWIFT);
    public static final Entry OWL=species(BirdKind.DUSK_OWL);
    public static final Entry PARAKEET=species(BirdKind.VERDANT_PARAKEET);
    public static final Entry DOVE=species(BirdKind.CLOUD_DOVE);
    public static final Entry RAVEN=species(BirdKind.SABLE_RAVEN);
    public static final Entry HERON=species(BirdKind.MARSH_HERON);
    public static final Entry HOOPOE=species(BirdKind.DUNE_HOOPOE);
    public static final Entry PUFFIN=species(BirdKind.FROST_PUFFIN);
    public static final Entry MALLARD=species(BirdKind.RIVER_MALLARD);
    public static final Entry PENGUIN=species(BirdKind.GLACIER_PENGUIN);
    public static final Entry GULL=species(BirdKind.SHORE_GULL);
    public static final List<Entry> ALL=List.of(FINCH,SWIFT,OWL,PARAKEET,DOVE,RAVEN,HERON,HOOPOE,PUFFIN,MALLARD,PENGUIN,GULL);

    private static Entry species(BirdKind kind) {
        var type=TYPES.register(kind.id,() -> EntityType.Builder.<SmallBird>of((entityType,level) -> new SmallBird(entityType,level,kind),MobCategory.CREATURE)
            .sized(kind.width,kind.height).clientTrackingRange(12).updateInterval(3).build(ResourceKey.create(Registries.ENTITY_TYPE,Identifier.fromNamespaceAndPath(BirdsAndFlocks.ID,kind.id))));
        var egg=ITEMS.registerItem(kind.id+"_spawn_egg",props -> new SpawnEggItem(props.spawnEgg(type.get())));
        return new Entry(kind,type,egg);
    }
    public static void register(IEventBus bus) {TYPES.register(bus);ITEMS.register(bus);bus.addListener(Birds::attributes);bus.addListener(Birds::placements);}
    private static void attributes(EntityAttributeCreationEvent event) {
        for(var entry:ALL)event.put(entry.type.get(),SmallBird.attributes().build());
    }
    private static void placements(RegisterSpawnPlacementsEvent event) {
        // Native on-ground placement rejects leaves before our predicate runs; validate the bird's support and space here instead.
        for(var entry:ALL)event.register(entry.type.get(),SpawnPlacementTypes.NO_RESTRICTIONS,Heightmap.Types.MOTION_BLOCKING,
            Birds::canSpawn,RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
    /** The game's own spawner scatters single birds on uneven ground; {@link BirdNaturalSpawns} brings whole flocks instead. */
    private static boolean canSpawn(EntityType<SmallBird> type,ServerLevelAccessor level,EntitySpawnReason reason,BlockPos pos,RandomSource random) {
        return reason!=EntitySpawnReason.NATURAL && reason!=EntitySpawnReason.CHUNK_GENERATION && pos.getY()>level.getMinY() && pos.getY()+1<(level.getMaxY()+1)
            && level.getWorldBorder().isWithinBounds(pos)
            && level.getBlockState(pos.below()).is(SPAWNABLE_ON)
            && level.getHeight(Heightmap.Types.MOTION_BLOCKING,pos.getX(),pos.getZ())<=pos.getY()
            && level.getFluidState(pos).isEmpty() && level.getFluidState(pos.above()).isEmpty()
            && (EntitySpawnReason.ignoresLightRequirements(reason) || level.getRawBrightness(pos,0)>8)
            && level.noCollision(type.getSpawnAABB(pos.getX()+.5,pos.getY(),pos.getZ()+.5));
    }
    private Birds() {}
}
