package dev.birdsandflocks.mixin;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(SpawnPlacements.class)
public interface SpawnPlacementsAccessor {
    @Invoker("register")
    static <T extends Mob> void birdsandflocks$register(EntityType<T> type,SpawnPlacementType placement,Heightmap.Types heightmap,SpawnPlacements.SpawnPredicate<T> predicate){throw new AssertionError();}
}
