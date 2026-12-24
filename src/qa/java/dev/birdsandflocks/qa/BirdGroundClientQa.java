package dev.birdsandflocks.qa;

import com.mojang.logging.LogUtils;
import dev.birdsandflocks.BirdsAndFlocks;
import dev.birdsandflocks.bird.*;
import dev.birdsandflocks.client.SmallBirdRenderer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.navigation.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Real egg flocks and physics: initial ground time, sky flight, landing, walking, pecking and return. */
@EventBusSubscriber(modid=BirdsAndFlocks.ID,value=Dist.CLIENT)
final class BirdGroundClientQa {
    /** Flight-cycle probe: flightless penguins are covered by the spawn, asset and port lifecycle probes. */
    private static final List<Birds.Entry> FLYING=Birds.ALL.stream().filter(e -> e.kind().flies()).toList();
    private static final class Case {
        final List<SmallBird> birds;
        final Map<UUID,Vec3> positions=new HashMap<>();
        int phase,ticks,groundSamples,pecks;
        double walked;
        UUID removed;
        Case(List<SmallBird> birds){this.birds=new ArrayList<>(birds);}
        List<SmallBird> alive(){return birds.stream().filter(b -> !b.isRemoved()).toList();}
    }
    private static boolean started,finished;
    private static volatile boolean ready,done;
    private static volatile String failure;
    private static volatile Set<UUID> ids=Set.of();
    private static final List<Case> CASES=new ArrayList<>();
    private static final int[] clientGround=new int[Birds.ALL.size()],clientPecks=new int[Birds.ALL.size()];
    private static int ticks,clientWait;
    private static final AABB AREA=new AABB(-80,100,-80,80,320,80);
    static void tick(Minecraft mc) {
        if(!started && mc.getSingleplayerServer()!=null) {
            started=true;mc.getSingleplayerServer().execute(() -> {
                try {
                    var server=mc.getSingleplayerServer();var player=server.getPlayerList().getPlayers().getFirst();var level=player.serverLevel();
                    player.setGameMode(GameType.CREATIVE);player.getAbilities().flying=true;player.onUpdateAbilities();player.teleportTo(.5,161,.5);
                    level.setDayTime(6000);level.setWeatherParameters(6000,0,false,false);
                    level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
                    level.getEntitiesOfClass(SmallBird.class,new AABB(-100,-64,-100,100,320,100)).forEach(Entity::discard);
                    for(int x=-40;x<=40;x++)for(int z=-40;z<=40;z++)level.setBlock(new BlockPos(x,159,z),Blocks.GRASS_BLOCK.defaultBlockState(),2);
                    for(int i=0;i<FLYING.size();i++) {
                        var floor=new BlockPos((i%3-1)*10,159,i/3*16-24);
                        level.setBlock(floor,Blocks.GRASS_BLOCK.defaultBlockState(),2);
                        var egg=new ItemStack(FLYING.get(i).egg().get());player.setItemInHand(InteractionHand.MAIN_HAND,egg);
                        require(egg.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(floor).add(0,.5,0),Direction.UP,floor,false))).consumesAction(),"Flock egg must work");
                    }
                    player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);server.tickRateManager().setTickRate(80);ready=true;
                }catch(Throwable error){failure=error.toString();done=true;}
            });
        }
        require(failure==null,failure);
        if(!ready || mc.screen!=null || finished)return;
        var received=new HashSet<UUID>();
        for(var entity:mc.level.entitiesForRendering())if(entity instanceof SmallBird bird && ids.contains(bird.getUUID())) {
            received.add(bird.getUUID());int i=bird.kind().ordinal();
            if(bird.onGround()) {
                clientGround[i]++;
                if(bird.groundPeck(.5f)>.1) {
                    clientPecks[i]++;var model=((SmallBirdRenderer)mc.getEntityRenderDispatcher().getRenderer(bird)).getModel();
                    model.setupAnim(bird,0,0,bird.tickCount+.5f,0,0);var root=model.root().getChild("bird");
                    require(root.getChild("head").xRot>.05,"Ground peck must visibly lower the head");
                    require(Math.abs(root.getChild("left_wing").zRot+.08)<.01,"Ground wings must fold");
                }
            }
        }
        if(!done)return;
        var alive=CASES.stream().flatMap(c -> c.alive().stream()).map(Entity::getUUID).toList();
        if(!received.containsAll(alive)){require(++clientWait<100,"Returning flocks must stay tracked");return;}
        for(var entry:FLYING)for(int i:new int[]{entry.kind().ordinal()})require(clientGround[i]>0 && clientPecks[i]>0,"Every species must render grounded and pecking");
        finished=true;LogUtils.getLogger().info("BIRD GROUND QA client PASS: grounded samples {}, visible pecks {}, returning flocks tracked",Arrays.toString(clientGround),Arrays.toString(clientPecks));mc.stop();
    }
    /** Eggs add their companions on the first bird tick, which waits for the chunk to start ticking on a busy machine. */
    private static boolean flocksReady(ServerLevel level) {
        return FLYING.stream().allMatch(e -> level.getEntitiesOfClass(SmallBird.class,AREA,b -> b.kind()==e.kind()).size()>=4);
    }
    private static void expire(SmallBird bird) {
        var tag=bird.saveWithoutId(new CompoundTag());tag.putInt("BirdActivityTicks",1);bird.readAdditionalSaveData(tag);
    }
    @SubscribeEvent public static void monitor(ServerTickEvent.Post event) {
        if(!Boolean.getBoolean("birdsandflocks.birdsGroundQa") || !ready || done)return;
        try {
            ticks++;require(ticks<6000,"Ground/air cycles must complete without stranding a bird");
            var level=Minecraft.getInstance().getSingleplayerServer().overworld();
            if(CASES.isEmpty() && ticks>=30 && (ticks>=400 || flocksReady(level))) {
                for(var entry:FLYING) {
                    var birds=level.getEntitiesOfClass(SmallBird.class,AREA,b -> b.kind()==entry.kind());
                    require(birds.size()>=4 && birds.size()<=6,"Every species must start in a real egg flock: "+entry.kind()+" count="+birds.size());CASES.add(new Case(birds));
                }
                LogUtils.getLogger().info("BIRD GROUND QA eggs ready after {} ticks",ticks);
                ids=Set.copyOf(CASES.stream().flatMap(c -> c.birds.stream()).map(Entity::getUUID).toList());
            }
            for(int i=0;i<CASES.size();i++) {
                var c=CASES.get(i);var birds=c.alive();c.ticks++;
                for(var b:birds)require(b.isAlive() && b.getHealth()==6,"Landing/ground behavior must stay healthy");
                if(c.phase==0) {
                    if(birds.stream().allMatch(b -> b.onGround() && b.isGroundActivity()))c.groundSamples++;
                    if(birds.stream().allMatch(b -> !b.isGroundActivity() && b.getY()>160+b.kind().minFlightHeight-6)) {
                        require(c.groundSamples>=20,"New flocks must spend real time on the ground: "+birds.getFirst().kind()+" samples="+c.groundSamples);
                        c.phase=10;c.ticks=0;
                    }
                } else if(c.phase==6) {
                    // Past the platform's edge the only ground is a hundred blocks lower, out of reach of one landing.
                    var leader=birds.getFirst().flockLeader();
                    if(Math.abs(leader.getX())<36 && Math.abs(leader.getZ())<36){expire(leader);c.phase=1;c.ticks=0;}
                } else if(c.phase==1 && birds.stream().allMatch(b -> (b.onGround() || b.kind().swims() && b.isInWater()) && b.getNavigation() instanceof GroundPathNavigation)) {
                    c.phase=2;c.ticks=0;
                    for(var b:birds)c.positions.put(b.getUUID(),b.position());
                    LogUtils.getLogger().info("BIRD GROUND QA landed: {} after {} total ticks",birds.getFirst().kind(),ticks);
                } else if(c.phase==2) {
                    for(var b:birds) {
                        require(b.isGroundActivity(),"Ground rest must last long enough for the whole flock");
                        require(!b.isNoGravity(),"Ground movement must use gravity");
                        require(b.kind().swims() || level.getFluidState(b.blockPosition().below()).isEmpty(),"Non-swimming flocks must land away from water");
                        var previous=c.positions.put(b.getUUID(),b.position());if(previous!=null)c.walked+=b.position().subtract(previous).horizontalDistance();
                        if(b.groundPeck(1)>.3)c.pecks++;
                    }
                    if(i==3 && c.ticks==80) {
                        var leader=birds.getFirst().flockLeader();c.removed=leader.getUUID();leader.discard();
                    }
                    if(c.ticks==130) {
                        var leader=c.alive().getFirst().flockLeader();var saved=leader.saveWithoutId(new CompoundTag());
                        var restored=leader.getType().create(level);restored.load(saved);
                        require(restored instanceof SmallBird other && other.isGroundActivity(),"Ground phase must survive save/load");restored.discard();
                    }
                    if(c.ticks>=200) {
                        require(c.walked>2 && c.pecks>0,"Each ground flock must walk and peck");
                        var leader=c.alive().getFirst().flockLeader();
                        if(c.removed!=null)require(!leader.getUUID().equals(c.removed),"Ground flocks must replace a lost leader");
                        if(i==0) {
                            var member=c.alive().stream().filter(b -> b!=leader).findFirst().orElseThrow();
                            member.hurt(level.damageSources().generic(),1);member.setHealth(member.getMaxHealth());
                        } else expire(leader);
                        c.phase=3;c.ticks=0;
                    }
                } else if(c.phase==3 && birds.stream().allMatch(b -> !b.isGroundActivity() && b.getY()>168)) {
                    require(c.ticks<240,"Ground expiry or disturbance must launch the whole flock promptly");c.phase=4;c.ticks=0;
                } else if(c.phase==4 && birds.stream().allMatch(b -> b.getY()>160+b.kind().minFlightHeight-6 && b.distanceToSqr(b.flockLeader())<16*16)) {
                    c.phase=5;LogUtils.getLogger().info("BIRD GROUND QA cycle PASS: {}, walked={}, peck samples={}, leader loss={}",birds.getFirst().kind(),c.walked,c.pecks,c.removed!=null);
                }
            }
            if(!CASES.isEmpty() && CASES.stream().allMatch(c -> c.phase==10)) {
                // Add the hazard after initial resting, before any flock chooses a landing site.
                var dove=CASES.get(BirdKind.CLOUD_DOVE.ordinal()).alive().getFirst().flockLeader();
                for(int x=dove.getBlockX()-3;x<=dove.getBlockX()+3;x++)for(int z=dove.getBlockZ()-3;z<=dove.getBlockZ()+3;z++)
                    level.setBlock(new BlockPos(x,159,z),Blocks.WATER.defaultBlockState(),2);
                for(var c:CASES)c.phase=6;
                LogUtils.getLogger().info("BIRD GROUND QA: initial resting and sky ascent passed; beginning shared landing with a pond below the white flock");
            }
            if(ticks%400==0)LogUtils.getLogger().info("BIRD GROUND QA tick {} phases {}",ticks,CASES.stream().map(c -> c.phase).toList());
            if(ticks%400==0)for(var c:CASES)if(c.phase==1)LogUtils.getLogger().info("BIRD GROUND QA still landing: {} leader at {}",c.birds.getFirst().kind(),c.alive().getFirst().flockLeader().blockPosition());
            if(!CASES.isEmpty() && CASES.stream().allMatch(c -> c.phase==5)) {
                LogUtils.getLogger().info("BIRD GROUND QA server PASS: all flying ground/air cycles, initial resting, safe landing, walking, pecking, expiry, damage alarm, leader loss, persistence and regrouping in {} ticks",ticks);
                level.getServer().tickRateManager().setTickRate(20);done=true;
            }
        }catch(Throwable error){failure=error.toString();done=true;}
    }
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException("BIRD GROUND QA FAIL: "+message);}
    private BirdGroundClientQa() {}
}
