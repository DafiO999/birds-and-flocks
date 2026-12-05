package dev.birdsandflocks.bird;

import java.util.EnumSet;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Follow a shared course in a loose formation, with individual spacing and catch-up speed. */
final class FlockFollowGoal extends Goal {
    private final SmallBird bird;
    private SmallBird leader;
    private int repath,failures,retry;
    FlockFollowGoal(SmallBird bird){this.bird=bird;setFlags(EnumSet.of(Flag.MOVE));}
    private boolean allowed(){return bird.kind().flies() && !bird.isGroundActivity() && BirdFlock.social(bird) && !bird.unsafeLiquid() && !bird.level().dimensionType().hasCeiling();}
    @Override public boolean canUse() {
        if(retry>0){retry--;return false;}
        leader=bird.flockLeader();return allowed() && leader!=bird;
    }
    @Override public boolean canContinueToUse(){return allowed() && leader==bird.flockLeader() && failures<4;}
    @Override public boolean requiresUpdateEveryTick(){return true;}
    @Override public void start(){repath=0;failures=0;bird.getNavigation().stop();}
    @Override public void stop(){bird.getNavigation().stop();if(failures>=4)retry=20;}
    @Override public void tick() {
        if(--repath>0)return;repath=10;
        var level=bird.level();var pos=bird.blockPosition();
        if(!SkyFlightGoal.canPlan(bird)){failures++;return;}
        var motion=leader.getDeltaMovement();
        var forward=motion.horizontalDistanceSqr()>.0025?new Vec3(motion.x,0,motion.z).normalize():Vec3.directionFromRotation(0,leader.getYRot());
        var side=new Vec3(-forward.z,0,forward.x);
        int slot=bird.getUUID().hashCode();
        double lateral=((slot&1)==0?1:-1)*(2+(slot>>>1&3)),trail=2+(slot>>>3&3);
        var target=leader.position().subtract(forward.scale(trail)).add(side.scale(lateral))
            .add(leader.getDeltaMovement().scale(8)).add(bird.flock().separation());
        int surface=level.getHeight(Heightmap.Types.MOTION_BLOCKING,pos.getX(),pos.getZ());
        double y=Mth.clamp(Math.max(surface+bird.kind().minFlightHeight,target.y+(slot>>>5&3)-1),level.getMinBuildHeight()+2,level.getMaxBuildHeight()-4);
        target=new Vec3(target.x,y,target.z);
        if(bird.position().distanceToSqr(target)<2.25){bird.getNavigation().stop();failures=0;return;}
        var path=SkyFlightGoal.planPath(bird,target);
        if(path==null){failures++;return;}
        failures=0;bird.getNavigation().moveTo(path,bird.distanceToSqr(leader)>100?1.2:1.05);
    }
}
