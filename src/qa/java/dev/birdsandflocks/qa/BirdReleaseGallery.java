package dev.birdsandflocks.qa;

import com.mojang.logging.LogUtils;
import dev.birdsandflocks.bird.*;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;

/** Three requested release screenshots in a disposable normal world; no production hooks. */
final class BirdReleaseGallery {
    private static boolean started;
    private static volatile boolean ready;
    private static volatile String failure;
    private static volatile Set<UUID> ids=Set.of();
    private static final List<SmallBird> specimens=new ArrayList<>();
    private static BlockPos base;
    private static int stage,frames,waiting;
    private static ArmorStand camera;
    private static final String[] NAMES={"release-01-six-species.png","release-02-flock-flight.png","release-03-ground-life.png"};
    static void tick(Minecraft mc) {
        if(!started && mc.getSingleplayerServer()!=null) {
            started=true;
            mc.getSingleplayerServer().execute(() -> {
                try {
                    while(stage<3 && !requested(stage))stage++;
                    if(stage==3)throw new IllegalStateException("Select qaCapture=release, or species,flight,ground");
                    prepare(mc);populate(mc,stage);
                }
                catch(Throwable error){failure=error.toString();}
            });
        }
        if(failure!=null)throw new IllegalStateException("Release gallery failed: "+failure);
        if(!ready || mc.screen!=null)return;
        var birds=new ArrayList<SmallBird>();
        for(var entity:mc.level.entitiesForRendering())if(entity instanceof SmallBird bird && ids.contains(bird.getUUID()))birds.add(bird);
        if(birds.size()!=ids.size() || birds.isEmpty()) {
            if(++waiting>600)throw new IllegalStateException("Release gallery specimens never tracked");
            return;
        }
        mc.options.hideGui=true;
        mc.player.setInvisible(true);
        if(camera==null)camera=new ArmorStand(mc.level,0,0,0);
        var center=birds.stream().map(Entity::position).reduce(Vec3.ZERO,Vec3::add).scale(1.0/birds.size()).add(0,.25,0);
        if(stage==0) {
            mc.options.fov().set(42);
            view(mc,new Vec3(base.getX()+.5,base.getY()+1.55,base.getZ()-7),new Vec3(base.getX()+.5,base.getY()+.3,base.getZ()+.5));
        } else {
            // Fit the birds to the actual camera axes instead of leaving a large empty sphere around them.
            double angle=Math.toRadians(stage==1?38:12),sin=Math.sin(angle),cos=Math.cos(angle);
            double distance=stage==1?5:3.8,tangent=Math.tan(Math.toRadians(19));
            for(var bird:birds) {
                var delta=bird.position().add(0,bird.getBbHeight()/2,0).subtract(center);
                double depth=-sin*delta.y+cos*delta.z;
                distance=Math.max(distance,(Math.abs(delta.x)+.65)/(tangent*16/9*.8)-depth);
                distance=Math.max(distance,(Math.abs(cos*delta.y+sin*delta.z)+.65)/(tangent*.8)-depth);
            }
            mc.options.fov().set(38);
            view(mc,center.add(0,distance*sin,-distance*cos),center);
        }
        frames++;
        int delay=stage==0?160:stage==1?100:65;
        if(frames<delay || (stage==2 && frames<180 && birds.stream().noneMatch(b -> b.groundPeck(1)>.2)))return;
        if(stage==1 && birds.stream().anyMatch(b -> b.onGround() || b.getY()<base.getY()+32))
            throw new IllegalStateException("Flight gallery must show an airborne flock");
        if(stage==2 && birds.stream().anyMatch(b -> !b.onGround()))
            throw new IllegalStateException("Ground gallery must show resting birds");
        try {
            var file=mc.gameDirectory.toPath().resolve("screenshots").resolve(NAMES[stage]);Files.createDirectories(file.getParent());
            try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){image.writeToFile(file);}
            LogUtils.getLogger().info("RELEASE GALLERY captured {}: {} birds, stage {}",file,birds.size(),stage);
        }catch(Exception error){throw new IllegalStateException("Release screenshot failed",error);}
        ready=false;frames=waiting=0;stage++;
        while(stage<3 && !requested(stage))stage++;
        if(stage==3){LogUtils.getLogger().info("RELEASE GALLERY PASS: requested gallery views captured");mc.stop();return;}
        int next=stage;
        mc.getSingleplayerServer().execute(() -> {try {populate(mc,next);}catch(Throwable error){failure=error.toString();}});
    }
    private static void prepare(Minecraft mc) {
        var server=mc.getSingleplayerServer();var level=server.overworld();var player=server.getPlayerList().getPlayers().getFirst();
        player.setGameMode(GameType.CREATIVE);player.getAbilities().flying=true;player.onUpdateAbilities();player.setInvisible(true);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false,server);
        level.setDayTime(1000);level.setWeatherParameters(60000,0,false,false);
        var found=level.findClosestBiome3d(b -> b.is(Biomes.PLAINS),player.blockPosition(),1024,32,32);
        var origin=found==null?player.blockPosition():found.getFirst();
        BlockPos best=null;double bestScore=Double.MAX_VALUE;
        for(int x=-18;x<=18;x+=6)for(int z=-18;z<=18;z+=6) {
            int px=origin.getX()+x,pz=origin.getZ()+z;
            int y=surface(level,px,pz);
            var pos=new BlockPos(px,y,pz);
            if(!level.getFluidState(pos.below()).isEmpty() || !level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK))continue;
            int spread=0;
            for(int dx:new int[]{-7,7})for(int dz:new int[]{-4,4})spread+=Math.abs(surface(level,px+dx,pz+dz)-y);
            double score=spread*20+x*x+z*z;
            if(score<bestScore){best=pos;bestScore=score;}
        }
        if(best==null)throw new IllegalStateException("No dry grass clearing found");
        base=best;
        for(int x=-9;x<=9;x++)for(int z=-5;z<=5;z++) {
            var ground=base.offset(x,-1,z);
            for(int y=-3;y<=-2;y++)level.setBlock(base.offset(x,y,z),Blocks.DIRT.defaultBlockState(),2);
            level.setBlock(ground,Blocks.GRASS_BLOCK.defaultBlockState(),2);
            for(int y=0;y<=3;y++)level.setBlock(base.offset(x,y,z),Blocks.AIR.defaultBlockState(),2);
        }
        for(int x:new int[]{-7,-5,5,7})for(int z:new int[]{-3,3})
            level.setBlock(base.offset(x,0,z),(x<0?Blocks.DANDELION:Blocks.POPPY).defaultBlockState(),2);
        LogUtils.getLogger().info("RELEASE GALLERY normal-world grass clearing at {}",base);
    }
    private static void populate(Minecraft mc,int next) {
        var server=mc.getSingleplayerServer();var level=server.overworld();var player=server.getPlayerList().getPlayers().getFirst();
        specimens.forEach(Entity::discard);specimens.clear();
        level.getEntitiesOfClass(SmallBird.class,new AABB(base).inflate(128,256,128)).forEach(Entity::discard);
        player.teleportTo(base.getX()+.5,base.getY()+(next==1?70:2),base.getZ()-7.5);
        SpawnGroupData group=null;
        int count=next==0?6:next==1?6:5;
        for(int i=0;i<count;i++) {
            var entry=next==0?Birds.ALL.get(i):next==1?Birds.SWIFT:Birds.FINCH;
            var bird=entry.type().get().create(level);
            double x=base.getX()+.5+(i-(count-1)/2.0)*(next==0?1.2:next==1?.8:.65);
            double z=base.getZ()+.5+(next==0?0:(i%2)*.8);
            bird.moveTo(x,base.getY()+(next==1?68:0),z,165+i%2*30,0);
            bird.yBodyRot=bird.yHeadRot=bird.getYRot();
            if(next==0){bird.setNoAi(true);bird.setOnGround(true);}
            else {
                group=bird.finalizeSpawn(level,level.getCurrentDifficultyAt(bird.blockPosition()),MobSpawnType.MOB_SUMMONED,group);
                if(next==2) {
                    var tag=bird.saveWithoutId(new CompoundTag());tag.putString("BirdActivityPhase","GROUNDED");tag.putInt("BirdActivityTicks",900);
                    tag.putLong("BirdLandingCenter",base.asLong());bird.readAdditionalSaveData(tag);
                }
            }
            level.addFreshEntity(bird);specimens.add(bird);
        }
        ids=Set.copyOf(specimens.stream().map(Entity::getUUID).toList());ready=true;
    }
    private static void view(Minecraft mc,Vec3 eye,Vec3 target) {
        camera.setPos(eye.x,eye.y-camera.getEyeHeight(),eye.z);camera.lookAt(EntityAnchorArgument.Anchor.EYES,target);
        camera.xo=camera.getX();camera.yo=camera.getY();camera.zo=camera.getZ();
        camera.yRotO=camera.getYRot();camera.xRotO=camera.getXRot();mc.setCameraEntity(camera);
    }
    private static int surface(ServerLevel level,int x,int z) {
        // This disposable photo world may generate its clearing; production bird AI never forces chunks.
        level.getChunk(x>>4,z>>4);
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
    }
    private static boolean requested(int index) {
        return ClientQa.captureEnabled("release") || ClientQa.captureEnabled(new String[]{"species","flight","ground"}[index]);
    }
    private BirdReleaseGallery() {}
}
