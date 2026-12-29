package dev.birdsandflocks.bird;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps a few whole flocks around every player on the surface, one on each side. This is the only source of wild birds;
 * the habitat lists still decide which species belongs where.
 */
public final class BirdNaturalSpawns {
    /** Blocks across: a bird this close to a player is part of the player's surroundings, one farther out is left behind. */
    static final int AROUND = 128;
    private static final int FLOCKS = 4;
    private static final int MAX_WILD = 24;
    /** Often enough to catch most birds left behind by a fast traveller before their chunk is saved and unloaded. */
    private static final int DEPARTURE_TICKS = 5;
    private static final int CHECK_TICKS = 20;
    private static final int ARRIVAL_CHECKS = 3;
    private static final int NEAREST = 48;
    private static final int FARTHEST = 96;
    private static final int FLOCK_SPACING = 48;
    private static final int SAME_KIND_SPACING = 64;
    private static final int DEEP = 24;

    public static void tick(ServerLevel level, boolean spawningEnabled) {
        long time = level.getGameTime();
        if (!level.tickRateManager().runsNormally() || time % DEPARTURE_TICKS != 0 || level.players().isEmpty()) {
            return;
        }
        List<SmallBird> wild = new ArrayList<>(level.getEntities(EntityTypeTest.forClass(SmallBird.class),
            bird -> bird.isAlive() && bird.isWild()));
        // Out here birds hang still in the air and cannot count down their own departure.
        dismiss(wild, leader -> !level.isPositionEntityTicking(leader.blockPosition())
            && (!nearAnyone(level, leader) || !inView(level, leader.getX(), leader.getZ())));
        // A bird that lost its flock for good would keep whole flocks away from its surroundings.
        dismiss(wild, leader -> leader.flock().stray() && !inView(level, leader.getX(), leader.getZ()));
        if (time % CHECK_TICKS != 0 || !spawningEnabled || level.dimensionType().hasCeiling()) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if ((time / CHECK_TICKS + player.getId()) % ARRIVAL_CHECKS == 0 && !player.isSpectator() && player.isAlive()
                && player.getY() > surface(level, player.getBlockX(), player.getBlockZ()) - DEEP) {
                bringFlock(level, player, wild);
            }
        }
    }

    private static void bringFlock(ServerLevel level, ServerPlayer player, List<SmallBird> wild) {
        var sizes = new IdentityHashMap<SmallBird, Integer>();
        var kinds = EnumSet.noneOf(BirdKind.class);
        for (SmallBird bird : wild) {
            if (acrossSqr(bird.getX() - player.getX(), bird.getZ() - player.getZ()) <= AROUND * AROUND) {
                sizes.merge(bird.flockLeader(), 1, Integer::sum);
                kinds.add(bird.kind());
            }
        }
        // Stragglers count toward the bird limit above, but never stand in for a flock.
        var free = new ArrayList<>(List.of(0, 1, 2, 3));
        int flocks = 0;
        SmallBird spare = null;
        for (var flock : sizes.entrySet()) {
            if (flock.getValue() >= BirdFlock.MIN_FLOCK) {
                flocks++;
                SmallBird leader = flock.getKey();
                if (!free.remove((Integer) side(leader.getX() - player.getX(), leader.getZ() - player.getZ()))
                    && leader.kind().flies() && !leader.isGroundActivity() && leader.activity().arrival() == null) {
                    spare = leader;
                }
            }
        }
        RandomSource random = level.getRandom();
        int room = MAX_WILD - countAround(player, wild);
        if (flocks >= FLOCKS || room < BirdFlock.MIN_SPAWN) {
            if (spare != null && !free.isEmpty()) {
                moveOver(level, player, wild, spare, free.get(random.nextInt(free.size())));
            }
            return;
        }
        for (int attempt = 0; attempt < 12; attempt++) {
            // A side without any habitat, such as a mushroom island's shore, gives way to the others after a while.
            int side = attempt < 8 && !free.isEmpty() ? free.get(random.nextInt(free.size())) : random.nextInt(4);
            BlockPos home = ring(level, player, (side + random.nextDouble()) * Math.PI / 2, random);
            if (home == null || attempt < 8 && !roomToCircle(level, home) || nearest(home, wild, null) < FLOCK_SPACING || crowded(level, home, wild, room)) {
                continue;
            }
            BlockPos entrance = inView(level, home.getX(), home.getZ()) ? entrance(level, player, wild, random) : home;
            if (entrance == null) {
                continue;
            }
            boolean settled = entrance == home;
            Birds.Entry species = BirdArrivals.species(level, home, kind -> (settled || kind.flies()) && !kinds.contains(kind));
            if (species == null) {
                species = BirdArrivals.species(level, home, kind -> (settled || kind.flies())
                    && nearest(home, wild, kind) >= SAME_KIND_SPACING);
            }
            if (species == null) {
                continue;
            }
            makeRoom(level, wild, room);
            List<SmallBird> flock = settled && (!species.kind().flies() || random.nextBoolean())
                ? BirdArrivals.onGround(level, species, home, room) : List.of();
            if (flock.isEmpty() && species.kind().flies()) {
                flock = BirdArrivals.inAir(level, species, entrance, home, room);
            }
            if (!flock.isEmpty()) {
                wild.addAll(flock);
                return;
            }
        }
    }

    /** Two flocks have drifted to the same side: one of them crosses over to an empty one that suits it. */
    private static void moveOver(ServerLevel level, ServerPlayer player, List<SmallBird> wild, SmallBird leader, int side) {
        BlockPos home = ring(level, player, (side + level.getRandom().nextDouble()) * Math.PI / 2, level.getRandom());
        if (home != null && roomToCircle(level, home) && BirdArrivals.species(level, home, kind -> kind == leader.kind()) != null) {
            Vec3 place = Vec3.atBottomCenterOf(home);
            for (SmallBird bird : wild) {
                if (bird.flockLeader() == leader) {
                    bird.activity().arriveAt(place);
                }
            }
        }
    }

    /** Whether a flock can circle here without crossing into chunks where it would freeze. */
    private static boolean roomToCircle(ServerLevel level, BlockPos home) {
        return level.isPositionEntityTicking(home.offset(24, 0, 24)) && level.isPositionEntityTicking(home.offset(-24, 0, 24))
            && level.isPositionEntityTicking(home.offset(24, 0, -24)) && level.isPositionEntityTicking(home.offset(-24, 0, -24));
    }

    /** A point around the player where birds are awake, or null. */
    private static BlockPos ring(ServerLevel level, ServerPlayer player, double angle, RandomSource random) {
        double distance = NEAREST + random.nextDouble() * (FARTHEST - NEAREST);
        BlockPos column = BlockPos.containing(player.getX() + Math.cos(angle) * distance, player.getY(),
            player.getZ() + Math.sin(angle) * distance);
        if (!level.hasChunkAt(column) || !level.isPositionEntityTicking(column) || !level.getWorldBorder().isWithinBounds(column)) {
            return null;
        }
        return column.atY(surface(level, column.getX(), column.getZ()));
    }

    /** Where a flock bound for a place in plain sight can fly in from without appearing before anyone's eyes. */
    private static BlockPos entrance(ServerLevel level, ServerPlayer player, List<SmallBird> wild, RandomSource random) {
        BlockPos distant = null;
        for (int attempt = 0; attempt < 12; attempt++) {
            BlockPos place = ring(level, player, random.nextDouble() * Math.PI * 2, random);
            if (place == null || nearest(place, wild, null) < FLOCK_SPACING / 2) {
                continue;
            }
            if (!inView(level, place.getX(), place.getZ())) {
                return place;
            }
            // Players in a group can cover every direction between them; far away, a small bird is a speck.
            if (level.players().stream().allMatch(other -> other.isSpectator()
                || acrossSqr(place.getX() - other.getX(), place.getZ() - other.getZ()) >= 80 * 80)) {
                distant = place;
            }
        }
        return level.players().size() > 1 ? distant : null;
    }

    /** Birds left behind go early when a traveller would otherwise trail more of them than the limit. */
    private static void makeRoom(ServerLevel level, List<SmallBird> wild, int room) {
        long players = level.players().stream().filter(player -> !player.isSpectator()).count();
        if (wild.stream().filter(SmallBird::hasMetPlayer).count() > MAX_WILD * players - Math.min(room, BirdFlock.MAX_SPAWN)) {
            dismiss(wild, leader -> !nearAnyone(level, leader));
        }
    }

    /** Whole flocks leave, judged by their leader. Decides before removing any, or the rest would follow someone else. */
    private static void dismiss(List<SmallBird> wild, Predicate<SmallBird> leaving) {
        List<SmallBird> gone = wild.stream().filter(bird -> bird.hasMetPlayer() && leaving.test(bird.flockLeader())).toList();
        gone.forEach(SmallBird::discard);
        wild.removeAll(gone);
    }

    private static boolean crowded(ServerLevel level, BlockPos place, List<SmallBird> wild, int room) {
        for (ServerPlayer other : level.players()) {
            if (!other.isSpectator() && acrossSqr(place.getX() - other.getX(), place.getZ() - other.getZ()) <= AROUND * AROUND
                && countAround(other, wild) > MAX_WILD - Math.min(room, BirdFlock.MAX_SPAWN)) {
                return true;
            }
        }
        return false;
    }

    private static int countAround(ServerPlayer player, List<SmallBird> wild) {
        int count = 0;
        for (SmallBird bird : wild) {
            if (acrossSqr(bird.getX() - player.getX(), bird.getZ() - player.getZ()) <= AROUND * AROUND) {
                count++;
            }
        }
        return count;
    }

    private static boolean nearAnyone(ServerLevel level, SmallBird bird) {
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && acrossSqr(bird.getX() - player.getX(), bird.getZ() - player.getZ()) <= AROUND * AROUND) {
                return true;
            }
        }
        return false;
    }

    /** Whether the column lies within 60 degrees of where a player is facing, which covers a wide field of view. */
    private static boolean inView(ServerLevel level, double x, double z) {
        for (ServerPlayer player : level.players()) {
            double dx = x - player.getX();
            double dz = z - player.getZ();
            double distance = Math.sqrt(acrossSqr(dx, dz));
            if (!player.isSpectator() && distance < 192) {
                Vec3 facing = Vec3.directionFromRotation(0, player.getYRot());
                if (facing.x * dx + facing.z * dz > distance * .5) {
                    return true;
                }
            }
        }
        return false;
    }

    private static double nearest(BlockPos place, List<SmallBird> wild, BirdKind kind) {
        double nearest = Double.MAX_VALUE;
        for (SmallBird bird : wild) {
            if (kind == null || bird.kind() == kind) {
                nearest = Math.min(nearest, acrossSqr(bird.getX() - place.getX(), bird.getZ() - place.getZ()));
            }
        }
        return Math.sqrt(nearest);
    }

    /** The quarter of the horizon a direction points to, matching the angles used by {@link #ring}. */
    private static int side(double dx, double dz) {
        return (int) Math.floor(Math.atan2(dz, dx) / (Math.PI / 2)) & 3;
    }

    private static int surface(ServerLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
    }

    private static double acrossSqr(double dx, double dz) {
        return dx * dx + dz * dz;
    }

    private BirdNaturalSpawns() {}
}
