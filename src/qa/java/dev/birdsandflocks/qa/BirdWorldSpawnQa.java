package dev.birdsandflocks.qa;

import com.mojang.logging.LogUtils;
import dev.birdsandflocks.BirdsAndFlocks;
import dev.birdsandflocks.bird.*;
import java.util.*;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.*;

/** Unmodified natural world: visits each habitat, times the arriving flocks, and samples how often a standing player would see one. */
@EventBusSubscriber(modid=BirdsAndFlocks.ID,value=Dist.CLIENT)
final class BirdWorldSpawnQa {
    private static final List<ResourceKey<Biome>> SITES=List.of(Biomes.PLAINS,Biomes.FOREST,Biomes.TAIGA,Biomes.JUNGLE,Biomes.SWAMP,
        Biomes.DESERT,Biomes.SNOWY_PLAINS,Biomes.RIVER,Biomes.BEACH,Biomes.STONY_SHORE,Biomes.OCEAN,Biomes.JAGGED_PEAKS);
    private static final int SETTLE=0,STAY=Integer.getInteger("birdsandflocks.birdsWorldStay",1600);
    private static boolean started;
    private static volatile boolean parked;
    private static volatile String failure;
    private static int site=-1,bestSite=-1,bestCount;
    private static long arrival;
    private static final List<BlockPos> POSITIONS=new ArrayList<>();
    private static final Set<UUID> initial=new HashSet<>(),seen=new HashSet<>();
    private static final List<String> summary=new ArrayList<>();
    private static final int HEADINGS=8;
    private static int samples,views,clearViews,facing,most,scattered,population;
    private static long firstFlock,fourFlocks,birdNanos,birdTicks,plannerNanos,plannerWorst,started0;

    static void tick(Minecraft mc) {
        var server=mc.getSingleplayerServer();if(server==null)return;
        if(failure!=null)throw new IllegalStateException("BIRD WORLD SPAWN QA FAIL: "+failure);
        if(parked) {
            mc.options.hideGui=true;
            mc.level.getEntitiesOfClass(SmallBird.class,mc.player.getBoundingBox().inflate(64)).stream()
                .min(Comparator.comparingDouble(b -> b.distanceToSqr(mc.player)))
                .ifPresent(b -> mc.player.lookAt(EntityAnchorArgument.Anchor.EYES,b.position().add(0,.3,0)));
            return;
        }
        if(!started) {started=true;server.execute(() -> guard(() -> locate(server.overworld())));return;}
    }

    private static void locate(ServerLevel level) {
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false,level.getServer());
        var only=System.getProperty("birdsandflocks.birdsWorldSites","");
        for(var key:SITES) {
            var found=!only.isEmpty() && !List.of(only.split(",")).contains(key.location().getPath())?null:level.findClosestBiome3d(h -> h.is(key),BlockPos.ZERO.atY(64),4000,32,64);
            POSITIONS.add(found==null?null:found.getFirst());
            LogUtils.getLogger().info("BIRD WORLD SPAWN QA: {} {}",key.location(),found==null?"not found within 4000 blocks":"at "+found.getFirst().toShortString());
        }
        level.getServer().tickRateManager().requestGameToSprint(200000);next(level);
    }

    private static void next(ServerLevel level) {
        do site++;while(site<SITES.size() && POSITIONS.get(site)==null);
        if(site>=SITES.size()){finish(level);return;}
        teleport(level,POSITIONS.get(site));initial.clear();seen.clear();
        samples=views=clearViews=facing=most=scattered=population=0;firstFlock=fourFlocks=-1;birdNanos=birdTicks=plannerNanos=plannerWorst=0;
        level.setDayTime(6000);level.setWeatherParameters(12000,0,false,false);
        settled=false;
    }

    private static void step(ServerLevel level) {
        if(site<0 || site>=SITES.size() || parked)return;
        var player=level.players().getFirst();
        if(!settled) {
            for(int x=-64;x<=64;x+=64)for(int z=-64;z<=64;z+=64)if(!level.isPositionEntityTicking(player.blockPosition().offset(x,0,z)))return;
            settled=true;arrival=level.getGameTime();
        }
        long age=level.getGameTime()-arrival;
        var birds=level.getEntitiesOfClass(SmallBird.class,player.getBoundingBox().inflate(128,200,128));
        for(var bird:birds) {if(age<=SETTLE)initial.add(bird.getUUID());seen.add(bird.getUUID());}
        if(age<STAY)return;
        var later=seen.stream().filter(id -> !initial.contains(id)).count();
        var biome=level.getBiome(player.blockPosition()).unwrapKey().map(k -> k.location().getPath()).orElse("?");
        var species=birds.stream().collect(Collectors.groupingBy(b -> b.kind().name(),TreeMap::new,Collectors.counting()));
        String line=String.format("%s (stood in %s, %s): %d after chunk generation, %d new from live spawning, %d present at end %s",
            SITES.get(site).location().getPath(),biome,player.blockPosition().toShortString(),initial.size(),later,birds.size(),species);
        line+=String.format("; first flock after %d ticks, four after %d; most birds %d, average %.1f, samples with a lone bird %d of %d;"
            +" a bird in view for %d%% of headings (%d%% unobstructed), %d%% facing the arrival heading; birds %.3f ms per tick (%.1f us each), planner %.1f us per check, worst %.1f",
            firstFlock,fourFlocks,most,population/(double)samples,scattered,samples,100*views/(samples*HEADINGS),100*clearViews/(samples*HEADINGS),100*facing/samples,
            birdNanos/1e6/STAY,birdTicks==0?0:birdNanos/1e3/birdTicks,plannerNanos/1e3/(STAY/5.),plannerWorst/1e3);
        summary.add(line);LogUtils.getLogger().info("BIRD WORLD SPAWN QA SITE: {}",line);
        if(seen.size()>bestCount){bestCount=seen.size();bestSite=site;}
        next(level);
    }

    @SubscribeEvent public static void serverTick(ServerTickEvent.Post event) {
        if(!Boolean.getBoolean("birdsandflocks.birdsWorldQa") || site<0 || parked || event.getServer().getPlayerList().getPlayers().isEmpty())return;
        guard(() -> {
            var level=event.getServer().overworld();step(level);
            if(settled && !parked && (level.getGameTime()-arrival)%20==0)sample(level,level.players().getFirst(),level.getGameTime()-arrival);
        });
    }
    private static final Map<UUID,Integer> lonely=new HashMap<>();
    private static boolean settled;
    private static long largest,flyers,resting;
    /** Default 70-degree view on a 16:9 screen, held level: 51 degrees to each side, 35 up and down. */
    private static void sample(ServerLevel level,ServerPlayer player,long age) {
        var wild=new ArrayList<SmallBird>();
        for(var entity:level.getAllEntities())if(entity instanceof SmallBird b && b.isWild() && Math.hypot(b.getX()-player.getX(),b.getZ()-player.getZ())<=128)wild.add(b);
        var flocks=wild.stream().collect(Collectors.groupingBy(SmallBird::flockLeader,Collectors.counting()));
        if(!flocks.isEmpty())largest=Math.max(largest,Collections.max(flocks.values()));
        long whole=flocks.values().stream().filter(n -> n>=3).count();
        if(whole>0 && firstFlock<0)firstFlock=age;
        if(whole>=4 && fourFlocks<0)fourFlocks=age;
        for(var b:wild)if(b.kind().flies()){flyers++;if(b.isGroundActivity())resting++;}
        samples++;most=Math.max(most,wild.size());population+=wild.size();if(flocks.containsValue(1L))scattered++;
        for(var bird:wild)if(flocks.get(bird.flockLeader())==1 && lonely.merge(bird.getUUID(),1,Integer::sum)%15==1)
            LogUtils.getLogger().info("BIRD WORLD SPAWN QA LONE: {} {} at {} for {} ticks, ground activity {}, on ground {}, in water {}, flock of its kind {}",bird.kind(),bird.getUUID(),bird.blockPosition().toShortString(),
                bird.tickCount,bird.isGroundActivity(),bird.onGround(),bird.isInWater(),wild.stream().filter(b -> b.kind()==bird.kind()).map(b -> Math.round(b.distanceTo(bird))+"m/"+flocks.get(b.flockLeader())).toList());
        boolean[] any=new boolean[HEADINGS],clear=new boolean[HEADINGS];boolean front=false;var eye=player.getEyePosition();
        for(var bird:wild) {
            var to=bird.position().add(0,.3,0).subtract(eye);double across=to.horizontalDistance();
            if(across>128 || Math.abs(Math.toDegrees(Math.atan2(to.y,across)))>35)continue;
            double bearing=Math.toDegrees(Math.atan2(to.z,to.x));
            boolean open=level.clip(new ClipContext(eye,bird.position().add(0,.3,0),ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,player)).getType()==HitResult.Type.MISS;
            for(int i=0;i<HEADINGS;i++)if(Math.abs(Mth.wrapDegrees(bearing-i*360./HEADINGS))<=51){any[i]=true;clear[i]|=open;}
            if(Math.abs(Mth.wrapDegrees(bearing-90-player.getYRot()))<=51)front=true;
        }
        for(int i=0;i<HEADINGS;i++){if(any[i])views++;if(clear[i])clearViews++;}
        if(front)facing++;
    }
    private static boolean measuring(Entity entity){return site>=0 && !parked && entity instanceof SmallBird && !entity.level().isClientSide;}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void before(EntityTickEvent.Pre event){if(measuring(event.getEntity()))started0=System.nanoTime();}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void after(EntityTickEvent.Post event){if(measuring(event.getEntity())){birdNanos+=System.nanoTime()-started0;birdTicks++;}}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void planning(LevelTickEvent.Post event){if(event.getLevel() instanceof ServerLevel)started0=System.nanoTime();}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void planned(LevelTickEvent.Post event) {
        if(!(event.getLevel() instanceof ServerLevel level) || level.dimension()!=net.minecraft.world.level.Level.OVERWORLD || level.getGameTime()%5!=0)return;
        long spent=System.nanoTime()-started0;plannerNanos+=spent;plannerWorst=Math.max(plannerWorst,spent);
    }

    private static void finish(ServerLevel level) {
        int withBirds=(int)summary.stream().filter(l -> !l.contains(": 0 after chunk generation, 0 new")).count();
        LogUtils.getLogger().info("BIRD WORLD SPAWN QA RESULT: birds appeared at {} of {} visited habitats; largest flock "+largest+", flying species on or near the ground "+100*resting/Math.max(1,flyers)+"% of the time",withBirds,summary.size());
        level.getServer().tickRateManager().stopSprinting();level.setDayTime(3000);
        if(bestSite>=0) {
            teleport(level,POSITIONS.get(bestSite));
            var player=level.players().getFirst();
            level.getEntitiesOfClass(SmallBird.class,player.getBoundingBox().inflate(128,200,128)).stream()
                .min(Comparator.comparingDouble(b -> b.distanceToSqr(player)))
                .ifPresent(b -> {player.teleportTo(level,b.getX()+5,b.getY()+1.5,b.getZ()+5,0,0);});
        }
        parked=true;LogUtils.getLogger().info("BIRD WORLD SPAWN QA PARKED");
    }

    private static void teleport(ServerLevel level,BlockPos target) {
        var chunk=level.getChunk(target.getX()>>4,target.getZ()>>4);
        int y=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,target.getX()&15,target.getZ()&15)+2;
        var player=level.players().getFirst();
        player.getAbilities().flying=true;player.onUpdateAbilities();
        player.teleportTo(level,target.getX()+.5,y,target.getZ()+.5,0,0);
    }

    private static void guard(Runnable action){try{action.run();}catch(Throwable error){failure=error.toString();error.printStackTrace();}}
    private BirdWorldSpawnQa() {}
}
