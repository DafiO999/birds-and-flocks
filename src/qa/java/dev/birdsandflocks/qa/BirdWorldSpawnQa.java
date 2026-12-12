package dev.birdsandflocks.qa;

import com.mojang.logging.LogUtils;
import dev.birdsandflocks.bird.*;
import java.util.*;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Unmodified natural world: visits each habitat and counts birds from chunk generation and live spawning. */
final class BirdWorldSpawnQa {
    private static final List<ResourceKey<Biome>> SITES=List.of(Biomes.PLAINS,Biomes.FOREST,Biomes.TAIGA,Biomes.JUNGLE,Biomes.SWAMP,
        Biomes.DESERT,Biomes.SNOWY_PLAINS,Biomes.RIVER,Biomes.BEACH,Biomes.STONY_SHORE);
    private static final int SETTLE=120,STAY=2800;
    private static boolean started;
    private static volatile boolean parked;
    private static volatile String failure;
    private static int site=-1,bestSite=-1,bestCount;
    private static long arrival;
    private static final List<BlockPos> POSITIONS=new ArrayList<>();
    private static final Set<UUID> initial=new HashSet<>(),seen=new HashSet<>();
    private static final List<String> summary=new ArrayList<>();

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
        server.execute(() -> guard(() -> step(server.overworld())));
    }

    private static void locate(ServerLevel level) {
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false,level.getServer());
        for(var key:SITES) {
            var found=level.findClosestBiome3d(h -> h.is(key),BlockPos.ZERO.atY(64),4000,32,64);
            POSITIONS.add(found==null?null:found.getFirst());
            LogUtils.getLogger().info("BIRD WORLD SPAWN QA: {} {}",key.location(),found==null?"not found within 4000 blocks":"at "+found.getFirst().toShortString());
        }
        level.tickRateManager().setTickRate(80);next(level);
    }

    private static void next(ServerLevel level) {
        do site++;while(site<SITES.size() && POSITIONS.get(site)==null);
        if(site>=SITES.size()){finish(level);return;}
        teleport(level,POSITIONS.get(site));initial.clear();seen.clear();
        level.setDayTime(6000);level.setWeatherParameters(12000,0,false,false);
        arrival=level.getGameTime();
    }

    private static void step(ServerLevel level) {
        if(site<0 || site>=SITES.size() || parked)return;
        long age=level.getGameTime()-arrival;var player=level.players().getFirst();
        var birds=level.getEntitiesOfClass(SmallBird.class,player.getBoundingBox().inflate(128,200,128));
        for(var bird:birds) {if(age<=SETTLE)initial.add(bird.getUUID());seen.add(bird.getUUID());}
        if(age<STAY)return;
        var later=seen.stream().filter(id -> !initial.contains(id)).count();
        var biome=level.getBiome(player.blockPosition()).unwrapKey().map(k -> k.location().getPath()).orElse("?");
        var species=birds.stream().collect(Collectors.groupingBy(b -> b.kind().name(),TreeMap::new,Collectors.counting()));
        String line=String.format("%s (stood in %s, %s): %d after chunk generation, %d new from live spawning, %d present at end %s",
            SITES.get(site).location().getPath(),biome,player.blockPosition().toShortString(),initial.size(),later,birds.size(),species);
        summary.add(line);LogUtils.getLogger().info("BIRD WORLD SPAWN QA SITE: {}",line);
        if(seen.size()>bestCount){bestCount=seen.size();bestSite=site;}
        next(level);
    }

    private static void finish(ServerLevel level) {
        int withBirds=(int)summary.stream().filter(l -> !l.contains(": 0 after chunk generation, 0 new")).count();
        LogUtils.getLogger().info("BIRD WORLD SPAWN QA RESULT: birds appeared at {} of {} visited habitats",withBirds,summary.size());
        level.tickRateManager().setTickRate(20);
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
        int y=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING,target.getX()&15,target.getZ()&15)+2;
        var player=level.players().getFirst();
        player.getAbilities().flying=true;player.onUpdateAbilities();
        player.teleportTo(level,target.getX()+.5,y,target.getZ()+.5,0,0);
    }

    private static void guard(Runnable action){try{action.run();}catch(Throwable error){failure=error.toString();}}
    private BirdWorldSpawnQa() {}
}
