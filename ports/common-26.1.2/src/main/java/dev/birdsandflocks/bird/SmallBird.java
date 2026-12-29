package dev.birdsandflocks.bird;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.network.syncher.*;
import net.minecraft.util.Mth;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.navigation.*;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;

public final class SmallBird extends PathfinderMob implements FlyingAnimal {
    private static final EntityDataAccessor<Boolean> GLIDING=SynchedEntityData.defineId(SmallBird.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> PECKING=SynchedEntityData.defineId(SmallBird.class,EntityDataSerializers.BOOLEAN);
    /** Wild birds move on once no player has been this close, in blocks across, for this many ticks. */
    private static final int MEET_RADIUS=BirdNaturalSpawns.AROUND,STAY_TICKS=600;
    private final BirdKind kind;
    private final BirdFlock flock=new BirdFlock(this);
    private final BirdActivity activity=new BirdActivity(this);
    private final FlyingPathNavigation airNavigation;
    private final GroundPathNavigation groundNavigation;
    private boolean groundMovement;
    private int peckTicks;
    private float peck,peckO;
    private int companions;
    /** Game time a player was last near, or 0 for a bird nobody has met yet. */
    private long lastMet;
    private int flightPhaseTicks;
    private float glide,glideO,bank,bankO,flightPitch,flightPitchO;
    public SmallBird(EntityType<? extends SmallBird> type,Level level,BirdKind kind) {
        super(type,level);this.kind=kind;
        airNavigation=(FlyingPathNavigation)navigation;
        groundNavigation=new GroundPathNavigation(this,level);groundNavigation.setCanFloat(true);
        moveControl=new BirdFlightControl(this);
        setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR,-1);setPathfindingMalus(PathType.FIRE,-1);
        setPathfindingMalus(PathType.WATER,kind.swims()?0:-1);
        if(!kind.flies())useGroundMovement(true);
    }
    public BirdKind kind(){return kind;}
    BirdFlock flock(){return flock;}
    /** The height band above the ground or treetops for the flock's current flight. */
    public int cruiseFloor(){return activity.low()?BirdKind.LOW_FLIGHT_MIN:kind.minFlightHeight;}
    public int cruiseCeiling(){return activity.low()?BirdKind.LOW_FLIGHT_MAX:kind.maxFlightHeight;}
    /** Nobody's bird: free to leave, and part of the wild flocks around players. */
    public boolean isWild(){return !isPersistenceRequired() && !claimed();}
    private boolean claimed(){return isLeashed() || isPassenger() || isNoAi() || hasCustomName();}
    boolean hasMetPlayer(){return lastMet>0;}
    BirdActivity activity(){return activity;}
    /** The server's shared flock schedule; animation uses onGround and synchronized pecking. */
    public boolean isGroundActivity(){return activity.wantsGround();}
    /** Lava always counts; water only for birds that cannot swim. */
    boolean unsafeLiquid(){return kind.swims()?isInLava():isInLiquid();}
    /** Standing on a surface, or floating for waterbirds. */
    boolean settled(){return onGround() || kind.swims() && isInWater();}
    public float groundPeck(float partial){return Mth.lerp(partial,peckO,peck);}
    void setPecking(boolean active){entityData.set(PECKING,active);peckTicks=active?12:0;}
    void useGroundMovement(boolean ground) {
        if(!kind.flies())ground=true;
        if(groundMovement==ground)return;
        navigation.stop();groundMovement=ground;navigation=ground?groundNavigation:airNavigation;navigation.stop();
        moveControl=ground?new MoveControl(this):new BirdFlightControl(this);
        if(ground){setNoGravity(false);setXRot(0);setDeltaMovement(getDeltaMovement().multiply(.45,1,.45));}
    }
    public SmallBird flockLeader(){return flock.leader();}
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){super.defineSynchedData(builder);builder.define(GLIDING,false);builder.define(PECKING,false);}
    public float flightGlide(float partial){return Mth.lerp(partial,glideO,glide);}
    public float flightBank(float partial){return Mth.lerp(partial,bankO,bank);}
    public float flightPitch(float partial){return Mth.lerp(partial,flightPitchO,flightPitch);}
    void requireWingbeats(){entityData.set(GLIDING,false);flightPhaseTicks=Math.max(flightPhaseTicks,20);}
    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,6).add(Attributes.MOVEMENT_SPEED,.18)
            .add(Attributes.FLYING_SPEED,.45).add(Attributes.FOLLOW_RANGE,16);
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new GroundFlockGoal(this));
        goalSelector.addGoal(2,new FlockFollowGoal(this));
        goalSelector.addGoal(3,new SkyFlightGoal(this));
        goalSelector.addGoal(4,new WaterAvoidingRandomFlyingGoal(this,1) {
            @Override public boolean canUse(){return kind.flies() && super.canUse();}
        });
        goalSelector.addGoal(5,new LookAtPlayerGoal(this,Player.class,5));
        goalSelector.addGoal(6,new RandomLookAroundGoal(this));
    }
    @Override protected PathNavigation createNavigation(Level level) {
        var navigation=new FlyingPathNavigation(this,level);
        navigation.setCanOpenDoors(false);navigation.setCanFloat(true);
        return navigation;
    }
    @Override public void aiStep() {
        super.aiStep();
        if(kind.flies() && !onGround() && !isNoGravity() && getDeltaMovement().y<0)setDeltaMovement(getDeltaMovement().multiply(1,.6,1));
    }
    @Override public void tick() {
        glideO=glide;bankO=bank;flightPitchO=flightPitch;peckO=peck;float previousYaw=getYRot();
        if(!level().isClientSide() && isAlive()) {
            if(companions>0){int count=companions;companions=0;BirdFlock.companions(this,count);}
            flock.tick();
            activity.tick();
            if(peckTicks>0 && --peckTicks==0)setPecking(false);
        }
        super.tick();
        if(!level().isClientSide()) {
            if(!isFlying() || isInLiquid() || isNoAi()){entityData.set(GLIDING,false);flightPhaseTicks=0;}
            else if(--flightPhaseTicks<=0) {
                boolean next=!entityData.get(GLIDING);entityData.set(GLIDING,next);
                flightPhaseTicks=next?switch(kind){
                    case GROVE_FINCH -> 25+random.nextInt(25);case AZURE_SWIFT -> 90+random.nextInt(70);case DUSK_OWL -> 60+random.nextInt(60);
                    case VERDANT_PARAKEET -> 35+random.nextInt(35);case CLOUD_DOVE -> 70+random.nextInt(60);case SABLE_RAVEN -> 100+random.nextInt(70);
                    case MARSH_HERON -> 80+random.nextInt(60);case DUNE_HOOPOE -> 18+random.nextInt(16);case FROST_PUFFIN -> 12+random.nextInt(10);
                    case RIVER_MALLARD -> 14+random.nextInt(14);case SHORE_GULL -> 110+random.nextInt(80);case GLACIER_PENGUIN -> 0;}
                    :switch(kind){
                    case GROVE_FINCH -> 20+random.nextInt(18);case AZURE_SWIFT -> 14+random.nextInt(14);case DUSK_OWL -> 22+random.nextInt(20);
                    case VERDANT_PARAKEET -> 22+random.nextInt(16);case CLOUD_DOVE -> 20+random.nextInt(20);case SABLE_RAVEN -> 22+random.nextInt(20);
                    case MARSH_HERON -> 26+random.nextInt(20);case DUNE_HOOPOE -> 16+random.nextInt(12);case FROST_PUFFIN -> 40+random.nextInt(30);
                    case RIVER_MALLARD -> 40+random.nextInt(30);case SHORE_GULL -> 18+random.nextInt(16);case GLACIER_PENGUIN -> 0;};
            }
        }
        boolean airborne=isFlying() && !isInLiquid();
        peck=Mth.lerp(.3f,peck,!airborne && entityData.get(PECKING)?1:0);
        glide=Mth.lerp(.22f,glide,airborne && entityData.get(GLIDING)?1:0);
        float turn=Mth.wrapDegrees(getYRot()-previousYaw);
        float wantedBank=airborne?Mth.clamp(-turn*5*Mth.DEG_TO_RAD,-.62f,.62f):0;
        bank=Mth.lerp(.2f,bank,wantedBank);
        var velocity=getDeltaMovement();
        float wantedPitch=airborne?(float)-Mth.atan2(velocity.y,Math.max(.05,velocity.horizontalDistance())):0;
        flightPitch=Mth.lerp(.18f,flightPitch,Mth.clamp(wantedPitch,-.65f,.45f));
    }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level,DifficultyInstance difficulty,EntitySpawnReason reason,SpawnGroupData data) {
        super.finalizeSpawn(level,difficulty,reason,data);
        var group=data instanceof BirdFlock.SpawnData existing?existing:new BirdFlock.SpawnData();group.add(this);
        if(reason==EntitySpawnReason.SPAWN_ITEM_USE || reason==EntitySpawnReason.DISPENSER)companions=BirdFlock.MIN_SPAWN-1+random.nextInt(BirdFlock.MAX_SPAWN-BirdFlock.MIN_SPAWN+1);
        // Birds that came with the terrain wait to be found; the ones players make with eggs or commands are theirs to keep.
        if(reason==EntitySpawnReason.EVENT || reason==EntitySpawnReason.NATURAL || reason==EntitySpawnReason.SPAWNER || reason==EntitySpawnReason.TRIAL_SPAWNER)lastMet=level().getGameTime();
        else if(reason!=EntitySpawnReason.CHUNK_GENERATION)setPersistenceRequired();
        return group;
    }
    @Override public int getMaxSpawnClusterSize(){return BirdFlock.MAX_SPAWN;}
    @Override public void addAdditionalSaveData(ValueOutput tag){super.addAdditionalSaveData(tag);if(companions>0)tag.putInt("birdsandflocksFlockCompanions",companions);if(lastMet>0)tag.putLong("birdsandflocksLastMet",lastMet);activity.save(tag);}
    @Override public void readAdditionalSaveData(ValueInput tag){super.readAdditionalSaveData(tag);companions=Math.clamp(tag.getIntOr("birdsandflocksFlockCompanions",0),0,BirdFlock.MAX_SPAWN-1);lastMet=tag.getLongOr("birdsandflocksLastMet",0);activity.load(tag);}
    @Override protected void checkFallDamage(double distance,boolean grounded,BlockState state,BlockPos pos) {}
    @Override public boolean isFlying(){return kind.flies() && !onGround() && !isPassenger() && !(kind.swims() && isInWater());}
    @Override public boolean shouldRenderAtSqrDistance(double distance) {
        double range=192*getViewScale();return distance<range*range;
    }
    @Override public boolean removeWhenFarAway(double distance){return false;}
    /** Birds keep their own numbers, so they must not use up the room the game leaves for cows and sheep. */
    @Override public boolean requiresCustomPersistence(){return true;}
    /**
     * Without this, every flock a player leaves behind stays in the world for good. Comparing saved game time also clears
     * birds whose chunk was unloaded meanwhile, which is the usual case on servers with a short view distance.
     */
    @Override public void checkDespawn() {
        super.checkDespawn();
        if(isRemoved() || (tickCount+getId())%20!=0 && tickCount>0)return;
        if(claimed())setPersistenceRequired();
        if(isPersistenceRequired())return;
        long now=level().getGameTime();
        if(lastMet>0 && now-lastMet>STAY_TICKS){discard();return;}
        // The whole flock goes by its leader, or one circling at the edge would lose its members one by one.
        var leader=flockLeader();
        for(Player p:level().players()) {
            double dx=p.getX()-leader.getX(),dz=p.getZ()-leader.getZ();
            if(!p.isSpectator() && dx*dx+dz*dz<MEET_RADIUS*MEET_RADIUS){lastMet=now;return;}
        }
    }
    @Override protected SoundEvent getHurtSound(DamageSource source){return SoundEvents.PARROT_HURT;}
    @Override protected SoundEvent getDeathSound(){return SoundEvents.PARROT_DEATH;}
    @Override protected float getSoundVolume(){return .35f;}
}
