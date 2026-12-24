package dev.birdsandflocks.bird;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.entity.player.Player;

/** The leader schedules a shared air/landing/ground cycle; members retain a copy for leader loss and saves. */
final class BirdActivity {
    private enum Phase {AIRBORNE,LANDING,GROUNDED}
    private final SmallBird bird;
    private Phase phase=Phase.AIRBORNE;
    private BlockPos center;
    private int remaining,calm,wet;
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
        if(!bird.kind().flies()){relocate(null);return;}
        initialized=true;phase=Phase.AIRBORNE;center=null;
        remaining=2400+bird.getRandom().nextInt(2401);
        bird.setPecking(false);bird.useGroundMovement(false);
    }
    /** Flightless flocks keep the same rest cycle, but shuffle on foot to a new spot instead of flying. */
    private void relocate(Entity threat) {
        initialized=true;phase=Phase.GROUNDED;calm=60;
        var spot=BirdLandingSites.wander(bird,threat);
        center=spot!=null?spot:bird.blockPosition();
        remaining=400+bird.getRandom().nextInt(501);
        bird.setPecking(false);
    }
    private void alarm(Entity threat) {
        if(bird.kind().flies())takeOff();
        else if(calm<=0)relocate(threat);
    }
    private Entity disturbance() {
        if(bird.hurtTime>0)return bird.getLastHurtByMob()!=null?bird.getLastHurtByMob():bird;
        // Same result as a 3-block box query: any player within 3 blocks overlaps that box.
        for(Player p:bird.level().players())
            if(!p.isCreative() && !p.isSpectator() && !p.isShiftKeyDown() && p.distanceToSqr(bird)<9)return p;
        return null;
    }
    void tick() {
        if(!BirdFlock.social(bird)){bird.setPecking(false);return;}
        var leader=bird.flockLeader();var owner=leader.activity();owner.initialize();
        // A bird that clips a pond while landing hops out by itself; only one that stays wet moves the flock.
        wet=bird.unsafeLiquid()?wet+1:0;
        if(bird.isInLava() || wet>40)owner.alarm(bird);
        else if(owner.wantsGround()){var threat=disturbance();if(threat!=null)owner.alarm(threat);}
        if(leader!=bird) {
            initialized=true;phase=owner.phase;remaining=owner.remaining;center=owner.center;
        } else {
            if(calm>0)calm--;
            if(wantsGround() && (center==null || (remaining%20==0 && !BirdLandingSites.safe(bird,center))))takeOff();
            if(--remaining<=0) {
                if(phase==Phase.AIRBORNE) {
                    center=BirdLandingSites.find(bird);
                    if(center!=null){phase=Phase.LANDING;remaining=1200;}
                    else remaining=200;
                } else takeOff();
            }
            if(phase==Phase.LANDING && bird.settled() && center!=null && bird.blockPosition().distSqr(center)<144) {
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
