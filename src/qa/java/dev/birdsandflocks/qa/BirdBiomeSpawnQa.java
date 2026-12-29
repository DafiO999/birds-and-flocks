package dev.birdsandflocks.qa;

import com.mojang.logging.LogUtils;
import dev.birdsandflocks.bird.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** Focused native generation/placement checks for each species' configured habitat and surfaces. */
final class BirdBiomeSpawnQa {
    static final ResourceKey<Biome> ARID_FLATS=ResourceKey.create(Registries.BIOME,ResourceLocation.fromNamespaceAndPath("birds_spawn_qa","arid_flats"));
    private static boolean started,finished;
    private static long liveTestStart=-1;
    private static volatile boolean done;
    private static volatile String failure;
    private static final AABB AREA=new AABB(-48,100,-48,48,250,48);
    /** Arrivals only settle where birds are awake, so wait for the platform's far corners to start ticking. */
    static boolean awake(Minecraft mc) {
        var server=mc.getSingleplayerServer();if(server==null || server.getPlayerList().getPlayers().isEmpty())return false;
        for(int x:new int[]{-16,31})for(int z:new int[]{-16,47})if(!server.overworld().isPositionEntityTicking(new BlockPos(x,160,z)))return false;
        return true;
    }
    static void tick(Minecraft mc) {
        if(!started && awake(mc)) {
            started=true;mc.getSingleplayerServer().execute(() -> {
                try {
                    var level=mc.getSingleplayerServer().overworld();level.setDayTime(6000);level.setWeatherParameters(6000,0,false,false);
                    level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,level.getServer());
                    level.getEntitiesOfClass(SmallBird.class,new AABB(-80,-64,-80,80,320,80)).forEach(Entity::discard);
                    var registry=level.registryAccess().registryOrThrow(Registries.BIOME);
                    var habitats=List.of(Biomes.FOREST,Biomes.PLAINS,Biomes.TAIGA,Biomes.JUNGLE,Biomes.MEADOW,Biomes.TAIGA,Biomes.SWAMP,Biomes.DESERT,Biomes.SNOWY_PLAINS,Biomes.RIVER,Biomes.SNOWY_BEACH,Biomes.STONY_SHORE);
                    var surfaces=List.of(Blocks.OAK_LEAVES,Blocks.GRASS_BLOCK,Blocks.PODZOL,Blocks.JUNGLE_LEAVES,Blocks.MOSS_BLOCK,Blocks.SNOW_BLOCK,Blocks.MUD,Blocks.SAND,Blocks.PACKED_ICE,Blocks.GRAVEL,Blocks.ICE,Blocks.STONE);
                    for(int i=0;i<Birds.ALL.size();i++) {
                        var entry=Birds.ALL.get(i);var chunk=new ChunkPos(i%3-1,i/3-1);var surface=surfaces.get(i);
                        for(int x=chunk.getMinBlockX();x<=chunk.getMaxBlockX();x++)for(int z=chunk.getMinBlockZ();z<=chunk.getMaxBlockZ();z++)
                            level.setBlock(new BlockPos(x,159,z),surface.defaultBlockState(),2);
                        require(SpawnPlacements.getHeightmapType(entry.type().get())==Heightmap.Types.MOTION_BLOCKING,"Bird spawning must use canopy height");
                        var habitat=registry.getHolderOrThrow(habitats.get(i)).value();
                        var spawn=habitat.getMobSettings().getMobs(MobCategory.CREATURE).unwrap().stream().filter(s -> s.type==entry.type().get()).findFirst().orElseThrow();
                        require(spawn.minCount==4 && spawn.maxCount==6,"Every habitat entry must request a 4–6-bird flock");
                        var settings=new MobSpawnSettings.Builder().creatureGenerationProbability(.01f).addSpawn(MobCategory.CREATURE,spawn).build();
                        var testBiome=new Biome.BiomeBuilder().temperature(.7f).downfall(.5f).specialEffects(habitat.getSpecialEffects())
                            .generationSettings(habitat.getGenerationSettings()).mobSpawnSettings(settings).build();
                        long seed=0;while(RandomSource.create(seed).nextFloat()>=.01f)seed++;
                        NaturalSpawner.spawnMobsForChunkGeneration(level,Holder.direct(testBiome),chunk,RandomSource.create(seed));
                        require(level.getEntitiesOfClass(SmallBird.class,AREA).isEmpty(),"The game's own spawner must leave birds alone");
                        BirdArrivals.onGround(level,entry,new BlockPos(chunk.getMiddleBlockX(),160,chunk.getMiddleBlockZ()),6);
                        var pack=level.getEntitiesOfClass(SmallBird.class,AREA);
                        require(pack.size()>=4 && pack.size()<=6,"An arrival must make a flock on "+surface+": count="+pack.size());
                        require(pack.stream().allMatch(b -> b.kind()==entry.kind() && b.getY()==160),"Flock must use the selected species and top surface");
                        require(pack.stream().map(b -> b.flockLeader().getUUID()).distinct().count()==1,"A new flock must share one leader immediately");
                        LogUtils.getLogger().info("BIRD BIOME SPAWN QA PASS: {} pack of {} on {} in {}",entry.kind(),pack.size(),surface,habitats.get(i).location());
                        pack.forEach(Entity::discard);
                    }
                    for(var excluded:List.of(Biomes.MUSHROOM_FIELDS,Biomes.NETHER_WASTES,Biomes.THE_END))
                        require(registry.getHolderOrThrow(excluded).value().getMobSettings().getMobs(MobCategory.CREATURE).unwrap().stream()
                            .noneMatch(s -> Birds.ALL.stream().anyMatch(b -> b.type().get()==s.type)),"No bird packs in excluded biome "+excluded.location());
                    for(var added:Map.of(Biomes.OCEAN,Birds.GULL,Biomes.DEEP_COLD_OCEAN,Birds.GULL,Biomes.JAGGED_PEAKS,Birds.RAVEN,Biomes.STONY_PEAKS,Birds.RAVEN).entrySet())
                        require(registry.getHolderOrThrow(added.getKey()).value().getMobSettings().getMobs(MobCategory.CREATURE).unwrap().stream()
                            .anyMatch(s -> s.type==added.getValue().type().get()),"Missing birds in "+added.getKey().location());
                    checkInvalidPositions(level);
                    var aridFlats=registry.getHolderOrThrow(ARID_FLATS).value();
                    var spawns=aridFlats.getMobSettings().getMobs(MobCategory.CREATURE).unwrap();
                    require(spawns.size()==1 && spawns.getFirst().type==Birds.HOOPOE.type().get(),"Shared desert tag must add hoopoes to the modded biome");
                    level.setBlock(new BlockPos(0,159,0),Blocks.WHITE_CONCRETE_POWDER.defaultBlockState(),2);
                    level.setBlock(new BlockPos(0,160,0),Blocks.AIR.defaultBlockState(),2);
                    require(SpawnPlacements.checkSpawnRules(Birds.HOOPOE.type().get(),level,MobSpawnType.EVENT,new BlockPos(0,160,0),level.random),
                        "Shared sand tag must allow the modded surface");
                    startLiveTest(level);
                }catch(Throwable error){failure=error.toString();done=true;}
            });
        }
        if(started && !done && mc.getSingleplayerServer()!=null) {
            mc.getSingleplayerServer().execute(() -> {
                if(done || liveTestStart<0)return;
                try {checkLiveTest(mc.getSingleplayerServer().overworld());}
                catch(Throwable error){failure=error.toString();done=true;}
            });
        }
        if(!done || finished)return;finished=true;
        require(failure==null,failure);
        LogUtils.getLogger().info("BIRD BIOME SPAWN QA PASS: all twelve habitats, whole 4–6 flocks, no vanilla bird spawns, shared leaders, canopy/forest-floor placement, exclusions and unsafe-space rejection");mc.stop();
    }

    private static void startLiveTest(ServerLevel level) {
        var player=level.players().getFirst();
        // Under the platform the player would count as deep underground, where no flocks arrive.
        player.teleportTo(-40.5,level.getHeight(Heightmap.Types.MOTION_BLOCKING,-41,-41),-40.5);
        for(int i=0;i<32;i++) {
            var cow=EntityType.COW.create(level);
            cow.moveTo(player.getX()+i%8,player.getY(),player.getZ()+i/8,0,0);
            level.addFreshEntity(cow);
        }
        liveTestStart=level.getGameTime();
        level.tickRateManager().setTickRate(80);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true,level.getServer());
    }

    private static void checkLiveTest(ServerLevel level) {
        var pack=level.getEntitiesOfClass(SmallBird.class,level.players().getFirst().getBoundingBox().inflate(112,160,112));
        if(pack.isEmpty()) {
            require(level.getGameTime()-liveTestStart<3200,"No live flock appeared in the modded biome with the creature cap full");
            return;
        }
        var spawnState=level.getChunkSource().getLastSpawnState();
        int cap=MobCategory.CREATURE.getMaxInstancesPerChunk()*spawnState.getSpawnableChunkCount()/(17*17);
        require(spawnState.getMobCategoryCounts().getInt(MobCategory.CREATURE)>=cap,"Other animals must fill the creature cap");
        require(pack.size()>=4 && pack.size()<=24 && pack.stream().allMatch(bird -> bird.kind()==BirdKind.DUNE_HOOPOE),"Live spawn must use the modded habitat and flock size");
        LogUtils.getLogger().info("BIRD BIOME SPAWN QA PASS: shared desert and sand tags; {} live hoopoes with the creature cap full",pack.size());
        done=true;
    }
    private static void checkInvalidPositions(ServerLevel level) {
        var pos=new BlockPos(0,160,0);var type=Birds.FINCH.type().get();
        level.setBlock(pos,Blocks.AIR.defaultBlockState(),2);level.setBlock(pos.above(2),Blocks.AIR.defaultBlockState(),2);
        for(var block:List.of(Blocks.COBBLESTONE,Blocks.WATER,Blocks.LAVA,Blocks.AIR)) {
            level.setBlock(pos.below(),block.defaultBlockState(),2);
            require(!SpawnPlacements.checkSpawnRules(type,level,MobSpawnType.EVENT,pos,level.random),"Unsafe support must not spawn birds: "+block);
        }
        level.setBlock(pos.below(),Blocks.GRASS_BLOCK.defaultBlockState(),2);
        level.setBlock(pos.above(2),Blocks.STONE.defaultBlockState(),2);
        require(!SpawnPlacements.checkSpawnRules(type,level,MobSpawnType.EVENT,pos,level.random),"Covered places must not create sky flocks");
        level.setBlock(pos.above(2),Blocks.AIR.defaultBlockState(),2);level.setBlock(pos,Blocks.WATER.defaultBlockState(),2);
        require(!SpawnPlacements.checkSpawnRules(type,level,MobSpawnType.EVENT,pos,level.random),"Bird spawn space must not be underwater");
    }
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException("BIRD BIOME SPAWN QA FAIL: "+message);}
    private BirdBiomeSpawnQa() {}
}
