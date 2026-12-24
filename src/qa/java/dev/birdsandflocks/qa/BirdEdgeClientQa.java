package dev.birdsandflocks.qa;

import com.mojang.logging.LogUtils;
import dev.birdsandflocks.BirdsAndFlocks;
import dev.birdsandflocks.bird.*;
import java.lang.management.ManagementFactory;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Unusual places (unloaded centers, dispensers, boats, roofed pens), the server cost of each bird, then repeated landings. */
@EventBusSubscriber(modid=BirdsAndFlocks.ID,value=Dist.CLIENT)
final class BirdEdgeClientQa {
    private static final int FLOOR=159;
    private static final BlockPos FAR=new BlockPos(4000,FLOOR+1,4000);
    private static final AABB AREA=new AABB(-120,-64,-120,120,320,120);
    private static final com.sun.management.ThreadMXBean THREADS=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
    private static final List<String> FAILURES=new ArrayList<>();
    private static final Map<UUID,Vec3> LAST=new HashMap<>();
    private static boolean started,finished,farLoaded;
    private static volatile boolean ready,done;
    private static volatile String failure;
    private static List<SmallBird> pen=List.of(),aviary=List.of();
    private static SmallBird boated;
    private static final Map<UUID,Integer> LANDING=new HashMap<>();
    private static int stage,ticks,penPecks,aviaryRest,round,landings;
    private static final Set<BirdKind> STARTED=EnumSet.noneOf(BirdKind.class);
    private static final List<String> ABORTED=new ArrayList<>();
    private static double penWalk,idleCpu,idleBytes;
    private static long cpu,bytes,birdTicks,roofCpu,roofBytes,roofTicks;

    static void tick(Minecraft mc) {
        if(!started && mc.getSingleplayerServer()!=null) {
            started=true;mc.getSingleplayerServer().execute(() -> {
                try {
                    var server=mc.getSingleplayerServer();var player=server.getPlayerList().getPlayers().getFirst();var level=player.serverLevel();
                    player.setGameMode(GameType.CREATIVE);player.getAbilities().flying=true;player.onUpdateAbilities();player.teleportTo(.5,FLOOR+8,.5);
                    level.setDayTime(6000);level.setWeatherParameters(6000,0,false,false);
                    level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
                    clear(level);
                    for(int x=-40;x<=40;x++)for(int z=-40;z<=40;z++)level.setBlock(new BlockPos(x,FLOOR,z),Blocks.GRASS_BLOCK.defaultBlockState(),2);
                    // One unattached bird of each swimming species remembers a resting place whose chunk is not loaded.
                    for(var entry:List.of(Birds.PENGUIN,Birds.GULL)) {
                        var bird=place(level,entry,entry==Birds.GULL?6:-6,0);var tag=new CompoundTag();bird.addAdditionalSaveData(tag);
                        tag.putString("BirdActivityPhase","GROUNDED");tag.putInt("BirdActivityTicks",100);tag.putLong("BirdLandingCenter",FAR.asLong());
                        bird.readAdditionalSaveData(tag);
                    }
                    server.tickRateManager().setTickRate(80);ready=true;
                }catch(Throwable error){failure=error.toString();done=true;}
            });
        }
        if(!done || finished)return;finished=true;
        if(failure!=null)throw new IllegalStateException("BIRD EDGE QA FAIL: "+failure);
        LogUtils.getLogger().info("BIRD EDGE QA PASS: unloaded centers, dispensed eggs, passengers and roofed pens");mc.stop();
    }
    private static void clear(ServerLevel level){level.getEntitiesOfClass(SmallBird.class,AREA).forEach(Entity::discard);}
    private static SmallBird place(ServerLevel level,Birds.Entry entry,double x,double z) {
        var bird=entry.type().get().create(level);bird.moveTo(x+.5,FLOOR+1,z+.5,0,0);level.addFreshEntity(bird);return bird;
    }
    private static void room(ServerLevel level,int x0,int z0) {
        for(int x=x0;x<x0+13;x++)for(int z=z0;z<z0+13;z++)for(int y=1;y<=5;y++)
            level.setBlock(new BlockPos(x,FLOOR+y,z),(y==5 || x==x0 || z==z0 || x==x0+12 || z==z0+12?Blocks.GLASS:Blocks.AIR).defaultBlockState(),2);
    }
    private static List<SmallBird> flock(ServerLevel level,Birds.Entry entry,int x,int z,int count) {
        var birds=new ArrayList<SmallBird>();for(int i=0;i<count;i++)birds.add(place(level,entry,x+i%5*2,z+i/5*2));return birds;
    }
    private static void check(boolean ok,String name) {
        LogUtils.getLogger().info("BIRD EDGE QA {}: {}",ok?"ok":"BROKEN",name);if(!ok)FAILURES.add(name);
    }
    private static void measure() {
        long now=THREADS.getCurrentThreadCpuTime(),used=THREADS.getCurrentThreadAllocatedBytes();cpu=now-cpu;bytes=used-bytes;
    }
    private static void begin(){cpu=THREADS.getCurrentThreadCpuTime();bytes=THREADS.getCurrentThreadAllocatedBytes();birdTicks=0;}
    private static void report(String name,int span) {
        LogUtils.getLogger().info("BIRD EDGE QA cost {}: {} birds, {} us and {} bytes per bird tick",name,birdTicks/span,
            String.format(Locale.ROOT,"%.2f",(cpu/(double)span-idleCpu)*span/birdTicks/1000),Math.round((bytes/(double)span-idleBytes)*span/birdTicks));
    }
    private static void rest(ServerLevel level,int remaining) {
        for(var bird:level.getEntitiesOfClass(SmallBird.class,AREA))remaining(bird,remaining);
    }
    private static void remaining(SmallBird bird,int remaining) {
        var tag=new CompoundTag();bird.addAdditionalSaveData(tag);tag.putInt("BirdActivityTicks",remaining);bird.readAdditionalSaveData(tag);
    }
    private static void next(){stage++;ticks=0;}
    @SubscribeEvent public static void monitor(ServerTickEvent.Post event) {
        if(!Boolean.getBoolean("birdsandflocks.birdsEdgeQa") || !ready || done)return;
        try {
            var level=event.getServer().overworld();ticks++;
            var birds=stage>=2?level.getEntitiesOfClass(SmallBird.class,AREA):List.<SmallBird>of();birdTicks+=birds.size();
            switch(stage) {
                case 0 -> {
                    farLoaded|=level.getChunkSource().hasChunk(FAR.getX()>>4,FAR.getZ()>>4);
                    if(ticks<60)return;
                    check(!farLoaded,"a remembered resting place never loads its chunk");clear(level);
                    Birds.FINCH.type().get().spawn(level,new ItemStack(Birds.FINCH.egg().get()),null,new BlockPos(-20,FLOOR+1,0),MobSpawnType.DISPENSER,false,false);
                    boated=place(level,Birds.DOVE,20,-20);var boat=new Boat(level,20.5,FLOOR+1,-19.5);level.addFreshEntity(boat);boated.startRiding(boat,true);
                    room(level,-36,18);pen=flock(level,Birds.PENGUIN,-34,20,20);room(level,18,18);aviary=flock(level,Birds.PARAKEET,20,20,20);next();
                }
                case 1 -> {
                    if(ticks==200) {
                        int dispensed=level.getEntitiesOfClass(SmallBird.class,AREA,b -> b.kind()==BirdKind.GROVE_FINCH).size();
                        check(dispensed>=4 && dispensed<=6,"a dispensed egg makes a flock (birds: "+dispensed+")");
                        check(boated.isPassenger() && !boated.isFlying(),"a bird in a boat folds its wings");
                    }
                    for(var bird:pen) {
                        var previous=LAST.put(bird.getUUID(),bird.position());if(previous!=null)penWalk+=bird.position().subtract(previous).horizontalDistance();
                        if(bird.groundPeck(1)>.3)penPecks++;
                    }
                    for(var bird:aviary)if(bird.onGround())aviaryRest++;
                    if(ticks==200)begin();
                    if(ticks>200)birdTicks+=pen.size()+aviary.size();
                    if(ticks<600)return;
                    measure();roofCpu=cpu;roofBytes=bytes;roofTicks=birdTicks;
                    check(penWalk>5 && penPecks>0,String.format(Locale.ROOT,"penguins walk and peck under a roof (walked %.1f, peck samples %d)",penWalk,penPecks));
                    LogUtils.getLogger().info("BIRD EDGE QA info: parakeets under a roof spent {}% of the time on the ground",aviaryRest*100/(ticks*aviary.size()));
                    clear(level);level.getEntitiesOfClass(Boat.class,AREA).forEach(Entity::discard);next();
                }
                case 2 -> {
                    if(ticks==40)begin();
                    if(ticks<240)return;
                    measure();idleCpu=cpu/200.0;idleBytes=bytes/200.0;
                    cpu=roofCpu;bytes=roofBytes;birdTicks=roofTicks;report("under a roof",400);
                    for(int i=0;i<24;i++)flock(level,Birds.ALL.get(i%12),(i%6)*12-32,(i/6)*10-30,5);
                    next();
                }
                case 3 -> {
                    if(ticks==20)rest(level,4000);
                    if(ticks==40)begin();
                    if(ticks<440)return;
                    measure();report("grounded",400);rest(level,1);next();
                }
                case 4 -> {
                    if(ticks==600)begin();
                    if(ticks<1000)return;
                    measure();report("flying",400);
                    // Five ponds between the landing spots, with a solid bed so they hold their water.
                    for(int[] pond:new int[][]{{0,0},{-18,-18},{-18,18},{18,-18},{18,18}})for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++) {
                        level.setBlock(new BlockPos(pond[0]+x,FLOOR-1,pond[1]+z),Blocks.STONE.defaultBlockState(),2);
                        level.setBlock(new BlockPos(pond[0]+x,FLOOR,pond[1]+z),Blocks.WATER.defaultBlockState(),2);
                    }
                    level.getServer().tickRateManager().setTickRate(200);next();
                }
                case 5 -> {
                    // Some spots lie past the platform's edge, a hundred blocks lower, so the area reaches down to that ground.
                    // Each leader over the platform starts one landing; the flock must reach the ground instead of calling it off.
                    if(ticks<=300)for(var bird:birds)if(bird.kind().flies() && bird.flockLeader()==bird && !bird.isGroundActivity()
                        && Math.abs(bird.getX())<30 && Math.abs(bird.getZ())<30 && STARTED.add(bird.kind())){remaining(bird,1);LANDING.put(bird.getUUID(),ticks);}
                    for(var bird:birds)if(LANDING.containsKey(bird.getUUID()) && ticks>LANDING.get(bird.getUUID())+2) {
                        if(bird.isGroundActivity() && (bird.onGround() || bird.isInWater())){LANDING.remove(bird.getUUID());landings++;}
                        else if(!bird.isGroundActivity()) {
                            LANDING.remove(bird.getUUID());if(bird.flockLeader()==bird)ABORTED.add(bird.kind()+" at "+bird.blockPosition()+" after "+ticks+" ticks");
                        }
                    }
                    if(ticks<1000)return;
                    for(var id:LANDING.keySet())ABORTED.add("unfinished: "+level.getEntity(id));LANDING.clear();STARTED.clear();
                    rest(level,1);next();
                }
                case 6 -> {
                    if(ticks<500)return;
                    if(++round<3){stage=5;ticks=0;return;}
                    check(ABORTED.isEmpty() && landings>=20,"flocks finish the landings they start (landed "+landings+", called off "+ABORTED+")");
                    clear(level);level.getServer().tickRateManager().setTickRate(20);
                    if(!FAILURES.isEmpty())failure=String.join("; ",FAILURES);
                    done=true;
                }
                default -> throw new IllegalStateException("stage "+stage);
            }
        }catch(Throwable error){failure=error.toString();done=true;}
    }
    private BirdEdgeClientQa() {}
}
