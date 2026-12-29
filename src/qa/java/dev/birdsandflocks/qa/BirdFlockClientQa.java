package dev.birdsandflocks.qa;

import dev.birdsandflocks.client.*;

import com.mojang.logging.LogUtils;
import dev.birdsandflocks.BirdsAndFlocks;
import dev.birdsandflocks.bird.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Native group spawning and social AI, including reunion and leader loss, with no posed birds. */
@EventBusSubscriber(modid=BirdsAndFlocks.ID,value=Dist.CLIENT)
final class BirdFlockClientQa {
    /** Flight-cycle probe: flightless penguins are covered by the spawn, asset and port lifecycle probes. */
    private static final List<Birds.Entry> FLYING=Birds.ALL.stream().filter(e -> e.kind().flies()).toList();
    private static boolean started,checked;
    private static volatile boolean ready,done;
    private static volatile boolean viewingFlight;
    private static volatile String failure;
    private static final List<List<SmallBird>> FLOCKS=new ArrayList<>();
    private static SmallBird stray;
    private static UUID lostLeader;
    private static int ticks,stage,stageTicks,clientWait;
    private static final AABB AREA=new AABB(-96,100,-96,96,320,96);

    static void tick(Minecraft mc) {
        if(!started && BirdBiomeSpawnQa.awake(mc)) {
            started=true;mc.getSingleplayerServer().execute(() -> {
                try {
                    var server=mc.getSingleplayerServer();var player=server.getPlayerList().getPlayers().getFirst();var level=player.serverLevel();
                    level.setDayTime(6000);level.setWeatherParameters(6000,0,false,false);
                    level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
                    level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);
                    player.setGameMode(GameType.CREATIVE);player.getAbilities().flying=true;player.onUpdateAbilities();player.teleportTo(.5,161,.5);
                    level.getEntitiesOfClass(SmallBird.class,AREA).forEach(Entity::discard);
                    for(int x=-40;x<=40;x++)for(int z=-40;z<=56;z++)level.setBlock(new BlockPos(x,159,z),Blocks.GRASS_BLOCK.defaultBlockState(),2);
                    checkNaturalSpawns(level);
                    for(int i=0;i<FLYING.size();i++) {
                        var floor=new BlockPos((i%3-1)*10,159,(i/3)*16-24);var egg=new ItemStack(FLYING.get(i).egg().get());
                        player.setItemInHand(InteractionHand.MAIN_HAND,egg);
                        require(egg.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(floor).add(0,.5,0),Direction.UP,floor,false))).consumesAction(),"Real flock egg must be accepted");
                    }
                    player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                    server.tickRateManager().setTickRate(Boolean.getBoolean("birdsandflocks.birdsMotionQa")?20:80);ready=true;
                }catch(Throwable error){failure=error.toString();done=true;}
            });
        }
        require(failure==null,failure);
        if(!checked && Boolean.getBoolean("birdsandflocks.birdsMotionQa") && ready && mc.screen==null)BirdFlightVisualQa.sample(mc,viewingFlight);
        if(!done || mc.screen!=null)return;
        var alive=FLOCKS.stream().flatMap(Collection::stream).filter(Entity::isAlive).filter(b -> !b.isRemoved()).toList();
        var ids=alive.stream().map(Entity::getUUID).toList();
        int received=0;for(var entity:mc.level.entitiesForRendering())if(entity instanceof SmallBird && ids.contains(entity.getUUID()))received++;
        if(received!=alive.size()){require(++clientWait<100,"Client must track each surviving flock member");return;}
        if(!checked) {
            if(Boolean.getBoolean("birdsandflocks.birdsMotionQa"))BirdFlightVisualQa.finishClient();
            LogUtils.getLogger().info("BIRD FLOCK QA PASS: all {} species, native packs, real eggs, same-species sky cohesion, reunion, leader replacement, persistence and client tracking",FLYING.size());checked=true;
        }
        if(ClientQa.captureEnabled("variants")){BirdVariantsGalleryQa.tick(mc);return;}
        mc.stop();
    }

    private static void checkNaturalSpawns(ServerLevel level) {
        var registry=level.registryAccess().registryOrThrow(Registries.BIOME);
        var habitats=List.of(Biomes.FOREST,Biomes.PLAINS,Biomes.TAIGA,Biomes.JUNGLE,Biomes.PLAINS,Biomes.TAIGA,Biomes.SWAMP,Biomes.DESERT,Biomes.SNOWY_PLAINS,Biomes.RIVER,Biomes.BEACH);
        for(int i=0;i<FLYING.size();i++) {
            var entry=FLYING.get(i);var habitat=registry.getHolderOrThrow(habitats.get(i)).value();
            var spawn=habitat.getMobSettings().getMobs(MobCategory.CREATURE).unwrap().stream().filter(s -> s.type==entry.type().get()).findFirst().orElseThrow();
            require(spawn.minCount==4 && spawn.maxCount==6,"Habitat must request an instant 4–6-bird pack");
            var settings=new MobSpawnSettings.Builder().creatureGenerationProbability(.01f).addSpawn(MobCategory.CREATURE,spawn).build();
            var biome=new Biome.BiomeBuilder().temperature(.7f).downfall(.5f).specialEffects(habitat.getSpecialEffects())
                .generationSettings(habitat.getGenerationSettings()).mobSpawnSettings(settings).build();
            long seed=0;while(RandomSource.create(seed).nextFloat()>=.01f)seed++;
            NaturalSpawner.spawnMobsForChunkGeneration(level,Holder.direct(biome),new ChunkPos(i%3-1,i/3-1),RandomSource.create(seed));
            require(level.getEntitiesOfClass(SmallBird.class,AREA).isEmpty(),"The game's own spawner must leave birds alone");
            BirdArrivals.onGround(level,entry,new BlockPos((i%3-1)*16+8,160,(i/3-1)*16+8),6);
            var pack=level.getEntitiesOfClass(SmallBird.class,AREA);
            require(pack.size()>=4 && pack.size()<=6,"An arrival must make one flock: "+entry.kind()+" count="+pack.size());
            require(pack.stream().allMatch(b -> b.kind()==entry.kind() && b.getSpawnType()==MobSpawnType.EVENT),"Native pack must contain its selected species only");
            require(pack.stream().map(b -> b.flockLeader().getUUID()).distinct().count()==1,"Native spawn data must immediately share a leader");
            LogUtils.getLogger().info("BIRD FLOCK QA natural PASS: {} pack of {}",entry.kind(),pack.size());pack.forEach(Entity::discard);
        }
        require(registry.getHolderOrThrow(Biomes.MUSHROOM_FIELDS).value().getMobSettings().getMobs(MobCategory.CREATURE).unwrap().stream()
            .noneMatch(s -> Birds.ALL.stream().anyMatch(e -> e.type().get()==s.type)),"Bird habitats must not spill into mushroom fields");
        require(!SpawnPlacements.checkSpawnRules(Birds.FINCH.type().get(),level,MobSpawnType.EVENT,new BlockPos(0,161,0),level.random),"Natural birds must require suitable ground");
    }

    @SubscribeEvent public static void monitor(ServerTickEvent.Post event) {
        if(!Boolean.getBoolean("birdsandflocks.birdsFlockQa") || !ready || done)return;
        try {
            ticks++;stageTicks++;
            var level=Minecraft.getInstance().getSingleplayerServer().overworld();
            require(ticks<3600,"Flocks must climb and reunite without getting stranded");
            if(stage==0 && ticks>=30 && (ticks>=400 || flocksReady(level))) {
                for(var entry:FLYING) {
                    var group=level.getEntitiesOfClass(SmallBird.class,AREA,b -> b.kind()==entry.kind());
                    require(group.size()>=4 && group.size()<=6,"One egg must create 4–6 birds, with no recursive multiplication: "+entry.kind()+" count="+group.size());
                    var bird=group.getFirst();var tag=new CompoundTag();require(bird.save(tag),"Bird must save");
                    var restored=EntityType.loadEntityRecursive(tag,level,e -> e);
                    require(restored instanceof SmallBird other && other.kind()==entry.kind(),"Every species must survive save/load");restored.discard();
                    FLOCKS.add(new ArrayList<>(group));
                }
                require(sharedLeaders(),"Flock eggs must immediately have same-species leaders");stage=1;stageTicks=0;
                LogUtils.getLogger().info("BIRD FLOCK QA eggs PASS: counts {}",FLOCKS.stream().map(List::size).toList());
            }
            if(ticks%100==0)for(int i=0;i<FLOCKS.size();i++)for(var b:FLOCKS.get(i))
                if(!b.isRemoved() && b.flockLeader()==b)BirdSkyClientQa.holdFlight(b,i%2==0);
            if(ticks%400==0)LogUtils.getLogger().info("BIRD FLOCK QA tick {}, stage {}, spread {}, heights {}",ticks,stage,spread(),
                FLOCKS.stream().map(g -> Math.round(g.getFirst().getY()-160)).toList());
            if(Boolean.getBoolean("birdsandflocks.birdsMotionQa"))BirdFlightVisualQa.observeServer(FLOCKS.stream().flatMap(Collection::stream).toList());
            if(stage==1 && stageTicks>=800 && highAndTogether()) {
                stage=2;stageTicks=0;viewingFlight=true;
            } else if(stage==2) {
                require(highAndTogether(),"Established sky flocks must stay together and high");
                if(stageTicks>=300) {
                    var group=FLOCKS.getFirst();var leader=group.getFirst().flockLeader();stray=group.stream().filter(b -> b!=leader).findFirst().orElseThrow();
                    stray.getNavigation().stop();stray.teleportTo(leader.getX()+(leader.getX()>0?-30:30),leader.getY()+6,leader.getZ());
                    stage=3;stageTicks=0;
                }
            } else if(stage==3 && stageTicks>=80 && stray.distanceToSqr(stray.flockLeader())<12*12) {
                LogUtils.getLogger().info("BIRD FLOCK QA reunion PASS: displaced member rejoined in {} ticks",stageTicks);
                var leader=FLOCKS.getFirst().getFirst().flockLeader();lostLeader=leader.getUUID();leader.discard();
                stage=4;stageTicks=0;
            } else if(stage==4 && stageTicks>=400 && highAndTogether()) {
                require(FLOCKS.getFirst().stream().filter(b -> !b.isRemoved()).allMatch(b -> !b.flockLeader().getUUID().equals(lostLeader)),"Flock must replace its missing leader");
                require(sharedLeaders(),"All surviving groups must share their own species' leader");
                require(level.getEntitiesOfClass(SmallBird.class,AREA).size()==FLOCKS.stream().mapToInt(List::size).sum()-1,"Flock creation must stay bounded after leader loss");
                LogUtils.getLogger().info("BIRD FLOCK QA server PASS: {} ticks, final spread {}",ticks,spread());
                if(Boolean.getBoolean("birdsandflocks.birdsMotionQa"))BirdFlightVisualQa.finishServer();
                level.getServer().tickRateManager().setTickRate(20);done=true;
            }
        }catch(Throwable error){failure=error.toString();done=true;}
    }
    /** Eggs add their companions on the first bird tick, which waits for the chunk to start ticking on a busy machine. */
    private static boolean flocksReady(ServerLevel level) {
        return FLYING.stream().allMatch(e -> level.getEntitiesOfClass(SmallBird.class,AREA,b -> b.kind()==e.kind()).size()>=4);
    }
    private static boolean sharedLeaders() {
        for(var group:FLOCKS) {
            var alive=group.stream().filter(b -> !b.isRemoved()).toList();
            if(alive.stream().map(b -> b.flockLeader().getUUID()).distinct().count()!=1)return false;
            if(alive.stream().anyMatch(b -> b.flockLeader().kind()!=b.kind()))return false;
        }
        return true;
    }
    private static boolean highAndTogether() {
        for(var group:FLOCKS)for(var bird:group)if(!bird.isRemoved()) {
            if(!bird.isAlive() || bird.getHealth()!=6 || bird.onGround() || bird.getY()-160<bird.cruiseFloor()-8 || bird.distanceToSqr(bird.flockLeader())>16*16)return false;
        }
        return sharedLeaders();
    }
    private static List<Long> spread(){return FLOCKS.stream().map(g -> Math.round(g.stream().filter(b -> !b.isRemoved()).mapToDouble(b -> b.distanceTo(b.flockLeader())).max().orElse(0))).toList();}
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException("BIRD FLOCK QA FAIL: "+message);}
    private BirdFlockClientQa() {}
}
