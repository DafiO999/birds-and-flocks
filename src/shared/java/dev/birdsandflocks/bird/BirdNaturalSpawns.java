package dev.birdsandflocks.bird;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.levelgen.Heightmap;

/** Gives empty habitats a surface spawn attempt even when other animals fill the creature cap. */
public final class BirdNaturalSpawns {
    private static final int SPAWN_INTERVAL = 400;
    private static final int FLOCK_RADIUS = 112;

    public static void tick(ServerLevel level, boolean spawningEnabled) {
        if (!spawningEnabled || !level.tickRateManager().runsNormally() || level.getGameTime() % SPAWN_INTERVAL != 0) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator()) {
                trySpawnFlock(level, player);
            }
        }
    }

    private static void trySpawnFlock(ServerLevel level, ServerPlayer player) {
        var random = level.getRandom();
        double angle = random.nextDouble() * Math.TAU;
        int radius = 32 + random.nextInt(33);
        BlockPos column = BlockPos.containing(player.getX() + Math.cos(angle) * radius, player.getY(),
            player.getZ() + Math.sin(angle) * radius);
        var chunk = level.getChunkSource().getChunkNow(column.getX() >> 4, column.getZ() >> 4);
        if (chunk == null || !level.isPositionEntityTicking(column) || !level.getWorldBorder().isWithinBounds(column)) {
            return;
        }
        // Look at every height: flocks cruise far above a player in a deep mine, and missing them adds another one each time.
        if (!level.getEntitiesOfClass(SmallBird.class, player.getBoundingBox().inflate(FLOCK_RADIUS, 4096, FLOCK_RADIUS),
            SmallBird::isAlive).isEmpty()) {
            return;
        }

        int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX() & 15, column.getZ() & 15) + 1;
        BlockPos surface = column.atY(y);
        // Use the live biome/structure spawn lists and the ordinary placement and mob-spawn hooks.
        NaturalSpawner.spawnCategoryForPosition(MobCategory.CREATURE, level, chunk, surface,
            (type, pos, origin) -> level.isPositionEntityTicking(pos)
                && Birds.ALL.stream().anyMatch(bird -> bird.type().get() == type),
            (bird, origin) -> {});
    }

    private BirdNaturalSpawns() {}
}
