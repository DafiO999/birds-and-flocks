package dev.birdsandflocks.bird;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.entity.player.Player;

/** The leader schedules a shared air/landing/ground cycle; members retain a copy for leader loss and saves. */
final class BirdActivity {
    private enum Phase {AIRBORNE,LANDING,GROUNDED}
    private final SmallBird bird;
    private Phase phase=Phase.AIRBORNE;
    private BlockPos center;
    private int remaining;
    private boolean initialized;
    BirdActivity(SmallBird bird){this.bird=bird;}
    boolean wantsGround(){return phase!=Phase.AIRBORNE;}
    BlockPos center(){return center;}
    private void initialize() {
        if(initialized)return;initialized=true;
        var feet=bird.blockPosition();
        if(BirdLandingSites.safe(bird,feet) && bird.getY()-feet.getY()<.7) {
            phase=Phase.GROUNDED;center=feet;remaining=160+bird.getRandom().nextInt(140);
        } else takeOff();
    }
    void takeOff() {
        initialized=true;phase=Phase.AIRBORNE;center=null;
        remaining=2400+bird.getRandom().nextInt(2401);
        bird.setPecking(false);bird.useGroundMovement(false);
    }
    private boolean disturbed() {
        if(bird.hurtTime>0)return true;
        // Same result as a 3-block box query: any player within 3 blocks overlaps that box.
        for(Player p:bird.level().players())
            if(!p.isCreative() && !p.isSpectator() && !p.isShiftKeyDown() && p.distanceToSqr(bird)<9)return true;
        return false;
    }
    void tick() {
        if(!BirdFlock.social(bird)){bird.setPecking(false);return;}
        var leader=bird.flockLeader();var owner=leader.activity();owner.initialize();
        if(bird.isInLiquid() || (owner.wantsGround() && disturbed()))owner.takeOff();
        if(leader!=bird) {
            initialized=true;phase=owner.phase;remaining=owner.remaining;center=owner.center;
        } else {
            if(wantsGround() && (center==null || (remaining%20==0 && !BirdLandingSites.safe(bird,center))))takeOff();
            if(--remaining<=0) {
                if(phase==Phase.AIRBORNE) {
                    center=BirdLandingSites.find(bird);
                    if(center!=null){phase=Phase.LANDING;remaining=1200;}
                    else remaining=200;
                } else takeOff();
            }
            if(phase==Phase.LANDING && bird.onGround() && center!=null && bird.blockPosition().distSqr(center)<144) {
                phase=Phase.GROUNDED;remaining=400+bird.getRandom().nextInt(501);
            }
        }
        if(!wantsGround())bird.useGroundMovement(false);
    }
    void save(ValueOutput tag) {
        if(!initialized)return;
        tag.putString("BirdActivityPhase",phase.name());tag.putInt("BirdActivityTicks",remaining);
        if(center!=null)tag.putLong("BirdLandingCenter",center.asLong());
    }
    void load(ValueInput tag) {
        if(tag.getString("BirdActivityPhase").isEmpty()){initialized=false;return;}
        try {phase=Phase.valueOf(tag.getStringOr("BirdActivityPhase",""));}
        catch(IllegalArgumentException error){initialized=false;return;}
        initialized=true;remaining=Math.clamp(tag.getIntOr("BirdActivityTicks",1),1,4800);
        center=tag.getLong("BirdLandingCenter").map(BlockPos::of).orElse(null);
    }
}
