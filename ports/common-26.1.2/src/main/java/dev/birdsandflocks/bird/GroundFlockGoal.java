package dev.birdsandflocks.bird;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** Descend onto spaced landing spots, then walk, pause and peck around the flock's shared center. */
final class GroundFlockGoal extends Goal {
    private final SmallBird bird;
    private BlockPos landing,lastCenter;
    private int repath,walk,peck,blocked,check,retry;
    GroundFlockGoal(SmallBird bird){this.bird=bird;setFlags(EnumSet.of(Flag.MOVE));}
    @Override public boolean canUse(){return BirdFlock.social(bird) && !bird.unsafeLiquid() && bird.isGroundActivity();}
    @Override public boolean canContinueToUse(){return canUse();}
    @Override public boolean requiresUpdateEveryTick(){return true;}
    @Override public void start(){landing=null;lastCenter=null;repath=walk=peck=blocked=check=retry=0;}
    @Override public void stop(){bird.getNavigation().stop();bird.setPecking(false);bird.useGroundMovement(false);}
    @Override public void tick() {
        var center=bird.activity().center();if(center==null)return;
        if(retry>0){retry--;return;}
        boolean recheck=--check<=0;if(recheck)check=20;
        if(landing==null || !center.equals(lastCenter) || (recheck && !BirdLandingSites.safe(bird,landing))) {
            int slot=bird.getUUID().hashCode();double angle=(slot&15)*Math.PI/8,radius=2+(slot>>>4&1);
            landing=BirdLandingSites.near(bird,center,center.getX()+(int)Math.round(Math.cos(angle)*radius),center.getZ()+(int)Math.round(Math.sin(angle)*radius));
            // A new shared center (a fresh landing or a flightless relocation) sends birds there at once.
            if(!center.equals(lastCenter))walk=0;
            lastCenter=center;
            if(landing==null){retry=20;bird.flockLeader().activity().takeOff();return;}
        }
        var target=Vec3.atBottomCenterOf(landing);var offset=target.subtract(bird.position());
        boolean feetDown=!bird.kind().flies() || (bird.settled() && bird.blockPosition().distSqr(center)<144)
            || (Math.abs(offset.y)<1.3 && offset.horizontalDistanceSqr()<1);
        bird.useGroundMovement(feetDown);
        if(!feetDown) {
            if(--repath>0)return;repath=20;
            var path=SkyFlightGoal.pathToward(bird,target);
            if(path!=null){blocked=0;bird.getNavigation().moveTo(path,.9);}
            else if(offset.lengthSqr()>4 && ++blocked>=30)bird.flockLeader().activity().takeOff();
            return;
        }
        // Flightless birds keep their path through step-up hops.
        if(!bird.settled()){if(bird.kind().flies())bird.getNavigation().stop();return;}
        if(--walk<=0) {
            walk=50+bird.getRandom().nextInt(71);
            if(SkyFlightGoal.canPlan(bird)) {
                var spot=BirdLandingSites.near(bird,center,center.getX()+bird.getRandom().nextInt(11)-5,center.getZ()+bird.getRandom().nextInt(11)-5);
                if(spot!=null) {
                    var path=bird.getNavigation().createPath(spot,0);
                    // Flightless birds hurry when the flock has moved on or fled.
                    if(path!=null && path.canReach())bird.getNavigation().moveTo(path,bird.blockPosition().distSqr(center)>36?1.2:.75);
                }
            }
        }
        if(--peck<=0 && bird.getNavigation().isDone()) {
            bird.setPecking(true);peck=40+bird.getRandom().nextInt(61);
        }
    }
}
