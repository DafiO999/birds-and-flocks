package dev.birdsandflocks.bird;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Loaded, dry surfaces with solid support and enough room for this bird; open water for waterbirds. */
final class BirdLandingSites {
    /** The 5x5 columns around a wanted spot, closest first, so the first safe one is the best one. */
    private static final List<BlockPos> NEAREST=BlockPos.betweenClosedStream(-2,0,-2,2,0,2).map(BlockPos::immutable)
        .sorted(Comparator.<BlockPos>comparingInt(pos -> pos.getX()*pos.getX()+pos.getZ()*pos.getZ()).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ)).toList();
    static boolean safe(SmallBird bird,BlockPos pos) {
        var level=bird.level();var below=pos.below();
        // A remembered spot can lie in an unloaded chunk, and reading its fluid would load it.
        if(!level.hasChunkAt(pos))return false;
        boolean water=floating(bird,pos);
        if(pos.getY()<=level.getMinBuildHeight() || pos.getY()+1>=level.getMaxBuildHeight()
            || !level.getWorldBorder().isWithinBounds(pos) || !level.getFluidState(pos).isEmpty()
            || (!water && !level.getFluidState(below).isEmpty()))return false;
        var support=level.getBlockState(below);
        if(!water && !support.isFaceSturdy(level,below,Direction.UP) && !support.is(BlockTags.LEAVES))return false;
        if(support.is(Blocks.MAGMA_BLOCK) || support.is(Blocks.CACTUS) || support.is(Blocks.CAMPFIRE)
            || support.is(Blocks.SOUL_CAMPFIRE) || support.is(Blocks.POWDER_SNOW))return false;
        var state=level.getBlockState(pos);
        if(state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE) || state.is(BlockTags.FIRE))return false;
        var box=bird.getBoundingBox().move(Vec3.atBottomCenterOf(pos).subtract(bird.position()));
        return !level.getBlockCollisions(bird,box).iterator().hasNext();
    }
    /** A waterbird may rest on the open surface of still or flowing water. */
    static boolean floating(SmallBird bird,BlockPos pos) {
        return bird.kind().swims() && bird.level().getFluidState(pos.below()).is(FluidTags.WATER) && bird.level().getFluidState(pos).isEmpty();
    }
    private static BlockPos surface(SmallBird bird,int x,int z) {
        var level=bird.level();
        if(!level.hasChunkAt(new BlockPos(x,bird.getBlockY(),z)))return null;
        var pos=new BlockPos(x,level.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z),z);
        return safe(bird,pos)?pos:null;
    }
    /** Like {@link #surface}, but a bird that is under a roof itself looks for the floor within reach of {@code y}. */
    private static BlockPos floor(SmallBird bird,int x,int z,int y,int above,int under) {
        var level=bird.level();
        if(!level.hasChunkAt(new BlockPos(x,y,z)))return null;
        if(level.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z)<=y+above
            || level.getHeight(Heightmap.Types.MOTION_BLOCKING,bird.getBlockX(),bird.getBlockZ())<=bird.getBlockY()+1)return surface(bird,x,z);
        for(int offset=0;offset<=Math.max(above,under);offset++) {
            if(offset<=under){var pos=new BlockPos(x,y-offset,z);if(safe(bird,pos))return pos;}
            if(offset>0 && offset<=above){var pos=new BlockPos(x,y+offset,z);if(safe(bird,pos))return pos;}
        }
        return null;
    }
    static BlockPos find(SmallBird bird) {
        BlockPos best=null;double score=Double.MAX_VALUE;
        for(int i=0;i<33;i++) {
            int x=bird.getBlockX()+(i==0?0:bird.getRandom().nextInt(33)-16);
            int z=bird.getBlockZ()+(i==0?0:bird.getRandom().nextInt(33)-16);
            var pos=floor(bird,x,z,bird.getBlockY(),0,16);if(pos==null)continue;
            // Prefer a clearing to a canopy, but permit tree perches in dense forests.
            double candidate=(x-bird.getX())*(x-bird.getX())+(z-bird.getZ())*(z-bird.getZ());
            if(bird.level().getBlockState(pos.below()).is(BlockTags.LEAVES))candidate+=96;
            // Mallards come down on ponds and rivers whenever open water is in reach.
            if(bird.kind()==BirdKind.RIVER_MALLARD && floating(bird,pos))candidate-=400;
            if(candidate<score){score=candidate;best=pos;}
        }
        return best;
    }
    static BlockPos near(SmallBird bird,BlockPos center,int x,int z) {
        for(var offset:NEAREST) {
            var pos=floor(bird,x+offset.getX(),z+offset.getZ(),center.getY(),3,3);
            if(pos!=null && Math.abs(pos.getY()-center.getY())<=3 && pos.distSqr(center)<=100)return pos;
        }
        // On a ledge or treetop too small to spread out, share the center instead of calling off the flock's landing.
        return safe(bird,center)?center:null;
    }
    /** A nearby spot a flightless flock can walk to, chosen at random or as far as possible from a threat. */
    static BlockPos wander(SmallBird bird,Entity threat) {
        if(!SkyFlightGoal.canPlan(bird))return null;
        var spots=new TreeMap<Double,BlockPos>(Comparator.reverseOrder());
        for(int i=0;i<16;i++) {
            double angle=bird.getRandom().nextDouble()*Math.PI*2,radius=6+bird.getRandom().nextDouble()*8;
            var pos=floor(bird,bird.getBlockX()+(int)Math.round(Math.cos(angle)*radius),bird.getBlockZ()+(int)Math.round(Math.sin(angle)*radius),bird.getBlockY(),4,4);
            if(pos==null || Math.abs(pos.getY()-bird.getBlockY())>4)continue;
            spots.put(threat==null?bird.getRandom().nextDouble():pos.distToCenterSqr(threat.position()),pos);
        }
        // Spots behind a fence or wall are common in pens, so test the best few before the flock commits to one.
        int tries=4;
        for(var pos:spots.values()) {
            if(tries--==0)break;
            var path=bird.getNavigation().createPath(pos,0);
            if(path!=null && path.canReach())return pos;
        }
        return null;
    }
    private BirdLandingSites() {}
}
