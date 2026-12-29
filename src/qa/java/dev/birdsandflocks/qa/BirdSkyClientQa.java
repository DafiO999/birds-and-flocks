package dev.birdsandflocks.qa;

import dev.birdsandflocks.client.*;

import com.mojang.logging.LogUtils;
import dev.birdsandflocks.BirdsAndFlocks;
import dev.birdsandflocks.bird.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Real AI/physics: takeoff, escape a small roof, gain altitude and sustain a moving sky circuit. */
@EventBusSubscriber(modid=BirdsAndFlocks.ID,value=Dist.CLIENT)
final class BirdSkyClientQa {
    /** Flight-cycle probe: flightless penguins are covered by the spawn, asset and port lifecycle probes. */
    private static final List<Birds.Entry> FLYING=Birds.ALL.stream().filter(e -> e.kind().flies()).toList();
    private static boolean started;
    private static volatile boolean ready,done;
    private static volatile String failure;
    private static final List<SmallBird> BIRDS=new ArrayList<>();
    private static final Vec3[] previous=new Vec3[FLYING.size()];
    private static final double[] distance=new double[FLYING.size()],minimum=new double[FLYING.size()];
    static {Arrays.fill(minimum,999);}
    private static int ticks,cruising,clientWait;

    static void tick(Minecraft mc) {
        if(!started && mc.getSingleplayerServer()!=null) {
            started=true;
            mc.getSingleplayerServer().execute(() -> {
                try {
                    var server=mc.getSingleplayerServer();var player=server.getPlayerList().getPlayers().getFirst();var level=player.serverLevel();
                    level.setDayTime(6000);level.setWeatherParameters(6000,0,false,false);
                    level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
                    player.setGameMode(GameType.CREATIVE);player.getAbilities().flying=true;player.onUpdateAbilities();player.teleportTo(.5,161,.5);
                    // A high platform keeps terrain predictable without altering the birds' movement.
                    for(int x=-32;x<=32;x++)for(int z=-32;z<=32;z++)level.setBlock(new BlockPos(x,159,z),Blocks.MOSS_BLOCK.defaultBlockState(),2);
                    int owl=FLYING.indexOf(Birds.OWL),roofX=(owl%3-1)*10,roofZ=(owl/3)*16-24;
                    for(int x=roofX-1;x<=roofX+1;x++)for(int z=roofZ-1;z<=roofZ+1;z++)level.setBlock(new BlockPos(x,164,z),Blocks.STONE.defaultBlockState(),2);
                    for(int i=0;i<FLYING.size();i++) {
                        var entry=FLYING.get(i);var bird=entry.type().get().create(level);
                        bird.setPos((i%3-1)*10+.5,160,(i/3)*16-24+.5);bird.getRandom().setSeed(901+i);
                        bird.setPersistenceRequired();level.addFreshEntity(bird);BIRDS.add(bird);
                    }
                    server.tickRateManager().setTickRate(80);ready=true;
                } catch(Throwable error){failure=error.toString();done=true;}
            });
        }
        require(failure==null,failure);
        if(!done || mc.screen!=null)return;
        var clients=new ArrayList<SmallBird>();
        for(var entity:mc.level.entitiesForRendering())if(entity instanceof SmallBird bird && BIRDS.stream().anyMatch(other -> other.getUUID().equals(bird.getUUID())))clients.add(bird);
        if(clients.size()!=FLYING.size()){require(++clientWait<100,"Client must track all high-flying birds");return;}
        for(var bird:clients) {
            // Only the server's copy knows which height band the flight uses.
            int floor=BIRDS.stream().filter(other -> other.getUUID().equals(bird.getUUID())).findFirst().orElseThrow().cruiseFloor();
            require(bird.getY()-160>=floor-8,"Client must receive the actual high-altitude flight: "+bird.kind()+" at "+bird.getY());
            require(bird.shouldRenderAtSqrDistance(128*128),"Small birds must stay drawable from the ground");
        }
        LogUtils.getLogger().info("BIRD SKY QA PASS: actual takeoff, roof escape, species sky bands, sustained circuits, healthy flight and distant client visibility");
        mc.stop();
    }

    @SubscribeEvent public static void monitor(ServerTickEvent.Post event) {
        if(!Boolean.getBoolean("birdsandflocks.birdsSkyQa") || !ready || done)return;
        try {
            ticks++;boolean high=true;
            if(ticks%100==0)for(int i=0;i<BIRDS.size();i++)holdFlight(BIRDS.get(i),i%2==0);
            for(var bird:BIRDS)high &= bird.getY()-160>=bird.cruiseFloor()-2;
            if(ticks%400==0)LogUtils.getLogger().info("BIRD SKY QA tick {}: heights {}, cruise {}",ticks,BIRDS.stream().map(b -> Math.round(b.getY()-160)).toList(),cruising);
            require(ticks<3200,"All species must climb and sustain sky flight; heights="+BIRDS.stream().map(Entity::getY).toList());
            if(high && cruising==0) {
                cruising=1;for(int i=0;i<FLYING.size();i++)previous[i]=BIRDS.get(i).position();
            } else if(cruising>0) {
                cruising++;
                for(int i=0;i<FLYING.size();i++) {
                    var bird=BIRDS.get(i);var pos=bird.blockPosition();
                    double clearance=bird.getY()-bird.level().getHeight(Heightmap.Types.MOTION_BLOCKING,pos.getX(),pos.getZ());
                    minimum[i]=Math.min(minimum[i],clearance);
                    distance[i]+=bird.position().subtract(previous[i]).horizontalDistance();previous[i]=bird.position();
                    require(bird.isAlive() && bird.getHealth()==6 && !bird.onGround(),"Soaring must stay airborne and healthy");
                    require(bird.getY()<bird.level().getMaxBuildHeight()-1,"Bird must respect the build ceiling");
                }
                if(cruising>=600) {
                    for(int i=0;i<FLYING.size();i++) {
                        require(minimum[i]>=BIRDS.get(i).cruiseFloor()-8,"Cruising must not sink back toward the ground");
                        require(distance[i]>20,"Birds must fly circuits rather than hover motionless");
                    }
                    LogUtils.getLogger().info("BIRD SKY QA server PASS: ticks={}, minimum clearances={}, horizontal travel={}",ticks,Arrays.toString(minimum),Arrays.toString(distance));
                    BIRDS.getFirst().level().getServer().tickRateManager().setTickRate(20);done=true;
                }
            }
        } catch(Throwable error){failure=error.toString();done=true;}
    }

    /** Species land at different times, so keep each one up long enough to be judged together with the others, on a low or a high flight. */
    static void holdFlight(SmallBird leader,boolean low) {
        if(leader.isGroundActivity())return;
        var tag=leader.saveWithoutId(new net.minecraft.nbt.CompoundTag());tag.putInt("BirdActivityTicks",4800);tag.putBoolean("BirdLowFlight",low);leader.readAdditionalSaveData(tag);
    }
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException("BIRD SKY QA FAIL: "+message);}
    private BirdSkyClientQa() {}
}
