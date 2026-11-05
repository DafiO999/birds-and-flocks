package dev.birdsandflocks.bird;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.util.Mth;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.navigation.*;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;

public final class SmallBird extends PathfinderMob implements FlyingAnimal {
    // One roll per second: roughly one naturally shed feather per 30 loaded minutes.
    private static final int FEATHER_CHANCE=1800;
    private static final EntityDataAccessor<Boolean> GLIDING=SynchedEntityData.defineId(SmallBird.class,EntityDataSerializers.BOOLEAN);
    private final BirdKind kind;
    private final BirdFlock flock=new BirdFlock(this);
    private int companions;
    private int flightPhaseTicks;
    private float glide,glideO,bank,bankO,flightPitch,flightPitchO;
    public SmallBird(EntityType<? extends SmallBird> type,Level level,BirdKind kind) {
        super(type,level);this.kind=kind;
        moveControl=new BirdFlightControl(this);
        setPathfindingMalus(PathType.DANGER_FIRE,-1);setPathfindingMalus(PathType.DAMAGE_FIRE,-1);
        setPathfindingMalus(PathType.WATER,-1);
    }
    public BirdKind kind(){return kind;}
    BirdFlock flock(){return flock;}
    public SmallBird flockLeader(){return flock.leader();}
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){super.defineSynchedData(builder);builder.define(GLIDING,false);}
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
        goalSelector.addGoal(1,new FlockFollowGoal(this));
        goalSelector.addGoal(2,new SkyFlightGoal(this));
        goalSelector.addGoal(3,new WaterAvoidingRandomFlyingGoal(this,1));
        goalSelector.addGoal(4,new LookAtPlayerGoal(this,Player.class,5));
        goalSelector.addGoal(5,new RandomLookAroundGoal(this));
    }
    @Override protected PathNavigation createNavigation(Level level) {
        var navigation=new FlyingPathNavigation(this,level);
        navigation.setCanOpenDoors(false);navigation.setCanFloat(true);navigation.setCanPassDoors(true);
        return navigation;
    }
    @Override public void aiStep() {
        if(!level().isClientSide && isAlive() && tickCount%20==0
            && level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT) && random.nextInt(FEATHER_CHANCE)==0) {
            spawnAtLocation(Birds.feather(kind));
        }
        super.aiStep();
        if(!onGround() && getDeltaMovement().y<0)setDeltaMovement(getDeltaMovement().multiply(1,.6,1));
    }
    @Override public void tick() {
        glideO=glide;bankO=bank;flightPitchO=flightPitch;float previousYaw=getYRot();
        if(!level().isClientSide && isAlive()) {
            if(companions>0){int count=companions;companions=0;BirdFlock.companions(this,count);}
            flock.tick();
        }
        super.tick();
        if(!level().isClientSide) {
            if(!isFlying() || isInLiquid() || isNoAi()){entityData.set(GLIDING,false);flightPhaseTicks=0;}
            else if(--flightPhaseTicks<=0) {
                boolean next=!entityData.get(GLIDING);entityData.set(GLIDING,next);
                flightPhaseTicks=next?switch(kind){case GROVE_FINCH -> 25+random.nextInt(25);case AZURE_SWIFT -> 90+random.nextInt(70);case DUSK_OWL -> 60+random.nextInt(60);}
                    :switch(kind){case GROVE_FINCH -> 20+random.nextInt(18);case AZURE_SWIFT -> 14+random.nextInt(14);case DUSK_OWL -> 22+random.nextInt(20);};
            }
        }
        boolean airborne=isFlying() && !isInLiquid();
        glide=Mth.lerp(.22f,glide,airborne && entityData.get(GLIDING)?1:0);
        float turn=Mth.wrapDegrees(getYRot()-previousYaw);
        float wantedBank=airborne?Mth.clamp(-turn*5*Mth.DEG_TO_RAD,-.62f,.62f):0;
        bank=Mth.lerp(.2f,bank,wantedBank);
        var velocity=getDeltaMovement();
        float wantedPitch=airborne?(float)-Mth.atan2(velocity.y,Math.max(.05,velocity.horizontalDistance())):0;
        flightPitch=Mth.lerp(.18f,flightPitch,Mth.clamp(wantedPitch,-.65f,.45f));
    }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level,DifficultyInstance difficulty,MobSpawnType reason,SpawnGroupData data) {
        super.finalizeSpawn(level,difficulty,reason,data);
        var group=data instanceof BirdFlock.SpawnData existing?existing:new BirdFlock.SpawnData();group.add(this);
        if(reason==MobSpawnType.SPAWN_EGG)companions=BirdFlock.MIN_SPAWN-1+random.nextInt(BirdFlock.MAX_SPAWN-BirdFlock.MIN_SPAWN+1);
        return group;
    }
    @Override public int getMaxSpawnClusterSize(){return BirdFlock.MAX_SPAWN;}
    @Override public void addAdditionalSaveData(CompoundTag tag){super.addAdditionalSaveData(tag);if(companions>0)tag.putInt("birdsandflocksFlockCompanions",companions);}
    @Override public void readAdditionalSaveData(CompoundTag tag){super.readAdditionalSaveData(tag);companions=Math.clamp(tag.getInt("birdsandflocksFlockCompanions"),0,BirdFlock.MAX_SPAWN-1);}
    @Override protected void checkFallDamage(double distance,boolean grounded,BlockState state,BlockPos pos) {}
    @Override public boolean isFlying(){return !onGround();}
    @Override public boolean shouldRenderAtSqrDistance(double distance) {
        double range=192*getViewScale();return distance<range*range;
    }
    @Override public boolean removeWhenFarAway(double distance){return false;}
    @Override protected SoundEvent getHurtSound(DamageSource source){return SoundEvents.PARROT_HURT;}
    @Override protected SoundEvent getDeathSound(){return SoundEvents.PARROT_DEATH;}
    @Override protected float getSoundVolume(){return .35f;}
}
