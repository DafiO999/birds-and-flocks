package dev.birdsandflocks.bird;

import net.minecraft.core.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Loaded, dry surfaces with solid support and enough room for this bird; open water for waterbirds. */
final class BirdLandingSites {
    static boolean safe(SmallBird bird,BlockPos pos) {
        var level=bird.level();var below=pos.below();
        boolean water=floating(bird,pos);
        if(!level.hasChunkAt(pos) || pos.getY()<=level.getMinBuildHeight() || pos.getY()+1>=level.getMaxBuildHeight()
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
    static BlockPos find(SmallBird bird) {
        BlockPos best=null;double score=Double.MAX_VALUE;
        for(int i=0;i<33;i++) {
            int x=bird.getBlockX()+(i==0?0:bird.getRandom().nextInt(33)-16);
            int z=bird.getBlockZ()+(i==0?0:bird.getRandom().nextInt(33)-16);
            var pos=surface(bird,x,z);if(pos==null)continue;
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
        BlockPos best=null;double score=Double.MAX_VALUE;
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++) {
            var pos=surface(bird,x+dx,z+dz);
            if(pos==null || Math.abs(pos.getY()-center.getY())>3 || pos.distSqr(center)>100)continue;
            double candidate=dx*dx+dz*dz;
            if(candidate<score){score=candidate;best=pos;}
        }
        return best;
    }
    /** A nearby spot for a flightless flock, chosen at random or as far as possible from a threat. */
    static BlockPos wander(SmallBird bird,Entity threat) {
        BlockPos best=null;double score=-Double.MAX_VALUE;
        for(int i=0;i<16;i++) {
            double angle=bird.getRandom().nextDouble()*Math.PI*2,radius=6+bird.getRandom().nextDouble()*8;
            var pos=surface(bird,bird.getBlockX()+(int)Math.round(Math.cos(angle)*radius),bird.getBlockZ()+(int)Math.round(Math.sin(angle)*radius));
            if(pos==null || Math.abs(pos.getY()-bird.getBlockY())>4)continue;
            double candidate=threat==null?bird.getRandom().nextDouble():pos.distToCenterSqr(threat.position());
            if(candidate>score){score=candidate;best=pos;}
        }
        return best;
    }
    private BirdLandingSites() {}
}
