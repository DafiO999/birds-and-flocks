package dev.birdsandflocks.bird;

import dev.birdsandflocks.BirdsAndFlocks;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.registries.*;

/** Social birds, natural habitat spawns, flock eggs and renewable shed feathers. */
public final class Birds {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,BirdsAndFlocks.ID);
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(BirdsAndFlocks.ID);
    public record Entry(BirdKind kind,DeferredHolder<EntityType<?>,EntityType<SmallBird>> type,DeferredItem<DeferredSpawnEggItem> egg,DeferredItem<Item> feather) {}
    public static final Entry FINCH=species(BirdKind.GROVE_FINCH);
    public static final Entry SWIFT=species(BirdKind.AZURE_SWIFT);
    public static final Entry OWL=species(BirdKind.DUSK_OWL);
    public static final List<Entry> ALL=List.of(FINCH,SWIFT,OWL);

    private static Entry species(BirdKind kind) {
        var type=TYPES.register(kind.id,() -> EntityType.Builder.<SmallBird>of((entityType,level) -> new SmallBird(entityType,level,kind),MobCategory.CREATURE)
            .sized(kind.width,kind.height).clientTrackingRange(12).updateInterval(3).build(BirdsAndFlocks.ID+":"+kind.id));
        var egg=ITEMS.register(kind.id+"_spawn_egg",() -> new DeferredSpawnEggItem(type,kind.eggBase,kind.eggSpots,new Item.Properties()));
        var feather=ITEMS.registerSimpleItem(kind.id+"_feather");
        return new Entry(kind,type,egg,feather);
    }
    public static Item feather(BirdKind kind) {return ALL.stream().filter(entry -> entry.kind==kind).findFirst().orElseThrow().feather.get();}
    public static void register(IEventBus bus) {TYPES.register(bus);ITEMS.register(bus);bus.addListener(Birds::attributes);bus.addListener(Birds::placements);}
    private static void attributes(EntityAttributeCreationEvent event) {
        for(var entry:ALL)event.put(entry.type.get(),SmallBird.attributes().build());
    }
    private static void placements(RegisterSpawnPlacementsEvent event) {
        for(var entry:ALL)event.register(entry.type.get(),SpawnPlacementTypes.ON_GROUND,Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            (type,level,reason,pos,random) -> level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON)
                && (MobSpawnType.ignoresLightRequirements(reason) || level.getRawBrightness(pos,0)>8),RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
    private Birds() {}
}
