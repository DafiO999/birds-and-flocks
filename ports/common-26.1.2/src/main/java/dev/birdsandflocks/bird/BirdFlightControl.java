package dev.birdsandflocks.bird;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.phys.Vec3;

/** Bounded steering and damped acceleration instead of snapping onto each flight path node. */
final class BirdFlightControl extends FlyingMoveControl {
    private final SmallBird bird;
    BirdFlightControl(SmallBird bird){super(bird,12,true);this.bird=bird;}
    @Override public void tick() {
        if(bird.isInLiquid() || bird.isPassenger() || bird.isLeashed()){super.tick();return;}
        boolean moving=operation==Operation.MOVE_TO;operation=Operation.WAIT;
        if(!moving && bird.onGround()){bird.setNoGravity(false);bird.setSpeed(0);return;}
        bird.setNoGravity(true);
        var offset=moving?new Vec3(wantedX-bird.getX(),wantedY-bird.getY(),wantedZ-bird.getZ()):Vec3.ZERO;
        if(moving && (offset.y>.85 || bird.onGround() || bird.horizontalCollision))bird.requireWingbeats();
        float glide=bird.flightGlide(1),yaw=bird.getYRot(),turn=0;
        if(moving && offset.horizontalDistanceSqr()>.0025) {
            float wanted=(float)(Mth.atan2(offset.z,offset.x)*Mth.RAD_TO_DEG)-90;
            turn=Mth.wrapDegrees(wanted-yaw);
            yaw=rotlerp(yaw,wanted,Mth.lerp(glide,7,4));bird.setYRot(yaw);
        }
        double cruise=switch(bird.kind()){
            case AZURE_SWIFT -> .25;case GROVE_FINCH,VERDANT_PARAKEET,CLOUD_DOVE -> .22;case DUSK_OWL -> .20;case SABLE_RAVEN -> .24;
            case MARSH_HERON,DUNE_HOOPOE -> .21;case FROST_PUFFIN -> .26;
            case RIVER_MALLARD -> .25;case SHORE_GULL -> .23;case GLACIER_PENGUIN -> .20;};
        double speed=cruise*(moving?speedModifier:.8);
        // Slow for a tight waypoint so a gentle turn can still clear obstacles and reach it.
        if(moving) {
            speed*=Mth.clamp(offset.horizontalDistance()*.75,.22,1);
            speed*=Mth.clamp(1-Math.abs(turn)/160,.25,1);
        }
        double rise=moving?Mth.clamp(offset.y*.18,-.18,.26):-.015;
        if(glide>.7)rise=Math.min(rise,.025);
        if(bird.horizontalCollision){speed*=.4;rise=Math.max(rise,.12);}
        double radians=yaw*Mth.DEG_TO_RAD;
        var desired=new Vec3(-Math.sin(radians)*speed,rise,Math.cos(radians)*speed);
        bird.setXxa(0);bird.setYya(0);bird.setSpeed(0);
        bird.setDeltaMovement(bird.getDeltaMovement().lerp(desired,.3));
        float pitch=(float)(-Mth.atan2(rise,Math.max(.05,speed))*Mth.RAD_TO_DEG);
        bird.setXRot(Mth.approachDegrees(bird.getXRot(),Mth.clamp(pitch,-35,25),3));
    }
}
