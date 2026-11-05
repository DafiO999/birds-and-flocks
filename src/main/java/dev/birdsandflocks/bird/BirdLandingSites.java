package dev.birdsandflocks.bird;

import net.minecraft.core.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Loaded, dry surfaces with solid support and enough room for this bird. */
final class BirdLandingSites {
    static boolean safe(SmallBird bird,BlockPos pos) {
        var level=bird.level();var below=pos.below();
        if(!level.hasChunkAt(pos) || pos.getY()<=level.getMinBuildHeight() || pos.getY()+1>=level.getMaxBuildHeight()
            || !level.getWorldBorder().isWithinBounds(pos) || !level.getFluidState(pos).isEmpty()
            || !level.getFluidState(below).isEmpty())return false;
        var support=level.getBlockState(below);
        if(!support.isFaceSturdy(level,below,Direction.UP) && !support.is(BlockTags.LEAVES))return false;
        if(support.is(Blocks.MAGMA_BLOCK) || support.is(Blocks.CACTUS) || support.is(Blocks.CAMPFIRE)
            || support.is(Blocks.SOUL_CAMPFIRE) || support.is(Blocks.POWDER_SNOW))return false;
        var state=level.getBlockState(pos);
        if(state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE) || state.is(BlockTags.FIRE))return false;
        var box=bird.getBoundingBox().move(Vec3.atBottomCenterOf(pos).subtract(bird.position()));
        return !level.getBlockCollisions(bird,box).iterator().hasNext();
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
    private BirdLandingSites() {}
}
