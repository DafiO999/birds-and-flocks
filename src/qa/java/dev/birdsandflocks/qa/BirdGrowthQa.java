package dev.birdsandflocks.qa;

import com.mojang.logging.LogUtils;
import dev.birdsandflocks.BirdsAndFlocks;
import dev.birdsandflocks.bird.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Wild birds must not pile up over a deep mine or on revisited ground, while egg, named, leashed and undiscovered birds stay. */
@EventBusSubscriber(modid=BirdsAndFlocks.ID,value=Dist.CLIENT)
final class BirdGrowthQa {
    private static final boolean ON=Boolean.getBoolean("birdsandflocks.birdsGrowthQa");
    private static final int MINE=18000,STAY=1200,STOPS=10,LAPS=3,RADIUS=300;
    private static final Random random=new Random(42);
    private static final Set<UUID> seen=new HashSet<>();
    private static final Map<String,Integer> count=new TreeMap<>();
    private static final Map<String,UUID> controls=new LinkedHashMap<>();
    private static int stage=-1,stop,lap,ticks;
    private static boolean waiting;
    private static BlockPos home;
    private static volatile String failure;

    static void tick(Minecraft mc) {
        if(failure!=null)throw new IllegalStateException("BIRD GROWTH QA FAIL: "+failure);
        mc.options.renderDistance().set(10);mc.options.simulationDistance().set(6);
        if(stage<0 && mc.getSingleplayerServer()!=null)mc.getSingleplayerServer().execute(() -> {
            if(stage>=0)return;
            var level=mc.getSingleplayerServer().overworld();mc.getSingleplayerServer().setDifficulty(net.minecraft.world.Difficulty.PEACEFUL,true);
            home=level.getSharedSpawnPos();stage=0;go(level,home);
        });
        if(stage==3)mc.stop();
    }
    private static void add(String key){count.merge(key,1,Integer::sum);}
    private static String kind(Entity entity) {
        if(entity instanceof SmallBird)return "bird";
        return entity instanceof Mob && entity.getType().getCategory()==MobCategory.CREATURE?"animal":null;
    }
    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if(!ON || !(event.getLevel() instanceof ServerLevel))return;
        var kind=kind(event.getEntity());if(kind==null || !seen.add(event.getEntity().getUUID()))return;
        String origin=StackWalker.getInstance().walk(frames -> {
            String result="generated";
            for(var frame:(Iterable<StackWalker.StackFrame>)frames::iterator) {
                if(frame.getClassName().endsWith("BirdNaturalSpawns"))return "extra";
                if(frame.getClassName().endsWith("NaturalSpawner") && frame.getMethodName().startsWith("spawnCategory"))result="normal";
            }
            return result;
        });
        add(kind+" "+origin);
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if(!ON || !(event.getLevel() instanceof ServerLevel))return;
        var kind=kind(event.getEntity());var reason=event.getEntity().getRemovalReason();
        if(kind!=null && reason!=null && reason.shouldDestroy())add(kind+" gone");
    }
    /** Penguins stay about where they are put, so only the visits decide which of them have company. */
    private static SmallBird control(ServerLevel level,String name,MobSpawnType reason,int x,int z) {
        var bird=Birds.PENGUIN.type().get().create(level);var at=home.offset(x,0,z);
        bird.moveTo(at.getX()+.5,level.getHeight(Heightmap.Types.MOTION_BLOCKING,at.getX(),at.getZ()),at.getZ()+.5,0,0);
        bird.finalizeSpawn(level,level.getCurrentDifficultyAt(at),reason,null);level.addFreshEntity(bird);controls.put(name,bird.getUUID());return bird;
    }
    private static void controls(ServerLevel level) {
        control(level,"wild",MobSpawnType.NATURAL,0,8);
        control(level,"egg",MobSpawnType.SPAWN_EGG,0,-60);
        control(level,"named",MobSpawnType.NATURAL,60,0).setCustomName(Component.literal("Pingu"));
        var leashed=control(level,"leashed",MobSpawnType.NATURAL,-60,0);
        var fence=leashed.blockPosition().east(2);level.setBlock(fence,Blocks.OAK_FENCE.defaultBlockState(),3);
        leashed.setLeashedTo(LeashFenceKnotEntity.getOrCreateKnot(level,fence),true);
        control(level,"undiscovered",MobSpawnType.CHUNK_GENERATION,0,150);
    }
    private static int alive(){return count.entrySet().stream().filter(e -> e.getKey().startsWith("bird ")).mapToInt(e -> e.getKey().endsWith("gone")?-e.getValue():e.getValue()).sum();}
    /** Wild birds within 112 blocks across at any height. */
    private static int near(ServerLevel level) {
        var player=level.players().getFirst();int near=0;
        for(var entity:level.getAllEntities())
            if(entity instanceof SmallBird bird && bird.isWild() && Math.max(Math.abs(entity.getX()-player.getX()),Math.abs(entity.getZ()-player.getZ()))<=112)near++;
        return near;
    }
    private static void verify(ServerLevel level) {
        for(var entry:controls.entrySet())
            require((level.getEntity(entry.getValue())!=null)!=entry.getKey().equals("wild"),"control bird in the wrong state: "+entry.getKey());
        require(near(level)<=24,"birds pile up on revisited ground: "+near(level));
    }
    private static void go(ServerLevel level,BlockPos target){go(level,target,false);}
    private static void go(ServerLevel level,BlockPos target,boolean mine) {
        level.getServer().tickRateManager().stopSprinting();
        var chunk=level.getChunk(target.getX()>>4,target.getZ()>>4);var player=level.players().getFirst();
        int y=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING,target.getX()&15,target.getZ()&15)+2;
        if(mine) {
            y=level.getMinBuildHeight()+6;
            for(int i=0;i<3;i++)level.setBlock(new BlockPos(target.getX(),y+i,target.getZ()),Blocks.AIR.defaultBlockState(),2);
        }
        player.getAbilities().flying=true;player.onUpdateAbilities();player.teleportTo(level,target.getX()+.5,y,target.getZ()+.5,0,0);
        waiting=true;ticks=0;
    }
    private static boolean loaded(ServerLevel level,BlockPos at) {
        for(int x=-64;x<=64;x+=16)for(int z=-64;z<=64;z+=16)if(!level.isPositionEntityTicking(at.offset(x,0,z)))return false;
        return true;
    }
    private static BlockPos stop() {
        return home.offset(random.nextInt(2*RADIUS+1)-RADIUS-440,0,random.nextInt(2*RADIUS+1)-RADIUS);
    }
    private static void report(ServerLevel level,String when) {
        var player=level.players().getFirst();int birds=0,near=0,animals=0;double far=0;
        for(var entity:level.getAllEntities()) {
            var kind=kind(entity);if(kind==null)continue;
            if(kind.equals("animal")){animals++;continue;}
            birds++;double dx=entity.getX()-player.getX(),dz=entity.getZ()-player.getZ();
            far=Math.max(far,Math.hypot(dx,dz));if(Math.max(Math.abs(dx),Math.abs(dz))<=112)near++;
        }
        LogUtils.getLogger().info("BIRD GROWTH QA {}: {} birds in the world, totals {}; loaded now: {} birds ({} within 112), {} animals, farthest bird {}",when,alive(),count,birds,near,animals,Math.round(far));
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if(!ON || stage<0 || stage==3)return;
        try {
            var level=event.getServer().overworld();var player=level.players().getFirst();var manager=event.getServer().tickRateManager();
            if(waiting) {
                if(!loaded(level,player.blockPosition())){require(++ticks<6000,"chunks did not load");return;}
                waiting=false;ticks=0;if(stage==0)controls(level);
                if(stage==1 || stage==4)manager.requestGameToSprint((stage==4?MINE:STAY)+100);
            }
            ticks++;
            if(stage==0){if(ticks>=60){stage=4;go(level,home.offset(400,0,0),true);}return;}
            if(stage==4) {
                if(ticks%3000==0)report(level,"mining, tick "+ticks);
                if(ticks<MINE)return;
                require(near(level)==0,"birds arrive over a deep mine: "+near(level));stage=1;go(level,stop());return;
            }
            if(stage==2) {
                if(ticks<60)return;
                report(level,"home again");verify(level);stage=3;
                LogUtils.getLogger().info("BIRD GROWTH QA PASS: no pile-up over a mine; left flocks move on; egg, named, leashed and undiscovered birds stay");return;
            }
            if(ticks>=STAY) {
                if(++stop==STOPS){stop=0;lap++;report(level,"visiting, visit "+lap*STOPS);}
                if(lap==LAPS){stage=2;go(level,home);return;}
                go(level,stop());
            }
        } catch(Throwable error){failure=error.toString();stage=3;}
    }
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException(message);}
    private BirdGrowthQa() {}
}
