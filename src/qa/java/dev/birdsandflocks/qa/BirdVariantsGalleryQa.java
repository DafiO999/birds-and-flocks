package dev.birdsandflocks.qa;

import com.mojang.logging.LogUtils;
import dev.birdsandflocks.bird.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** One final posed art check after the live six-species flight and flock checks. */
final class BirdVariantsGalleryQa {
    private static boolean started;
    private static volatile boolean ready;
    private static volatile String failure;
    private static final List<UUID> SPECIMENS=new ArrayList<>();
    private static int frame,waiting;
    static void tick(Minecraft mc) {
        if(!started && mc.getSingleplayerServer()!=null) {
            started=true;mc.getSingleplayerServer().execute(() -> {
                try {
                    var level=mc.getSingleplayerServer().overworld();
                    for(int x=-5;x<=5;x++)for(int z=-3;z<=3;z++)level.setBlock(new BlockPos(x,159,z),Blocks.MOSS_BLOCK.defaultBlockState(),2);
                    var types=List.of(Birds.PARAKEET,Birds.DOVE,Birds.RAVEN);
                    for(int i=0;i<types.size();i++) {
                        int x=2-i*2;var bird=types.get(i).type().get().create(level);
                        level.setBlock(new BlockPos(x,159,0),Blocks.SMOOTH_STONE.defaultBlockState(),2);
                        bird.setNoAi(true);bird.setPos(x+.5,160,.5);bird.setOnGround(true);
                        float angle=i==0?155:i==1?205:200;bird.setYRot(angle);bird.yBodyRot=angle;bird.yHeadRot=angle;
                        level.addFreshEntity(bird);SPECIMENS.add(bird.getUUID());
                    }
                }catch(Throwable error){failure=error.toString();}
                ready=true;
            });
        }
        if(!ready || mc.screen!=null)return;
        if(failure!=null)throw new IllegalStateException(failure);
        int count=0;for(var entity:mc.level.entitiesForRendering())if(SPECIMENS.contains(entity.getUUID()))count++;
        if(count!=3){if(++waiting>150)throw new IllegalStateException("Three new model specimens never arrived");return;}
        if(++frame==1) {
            mc.options.hideGui=true;mc.options.fov().set(50);
            var camera=new ArmorStand(mc.level,.5,161,-3.9);camera.setPos(.5,160.95-camera.getEyeHeight(),-3.9);
            camera.lookAt(EntityAnchorArgument.Anchor.EYES,new Vec3(.5,160.38,.5));
            camera.xo=camera.getX();camera.yo=camera.getY();camera.zo=camera.getZ();camera.yRotO=camera.getYRot();camera.xRotO=camera.getXRot();
            mc.setCameraEntity(camera);
        }
        if(frame==90 && ClientQa.captureEnabled("variants"))Screenshot.grab(mc.gameDirectory,"variants.png",mc.getMainRenderTarget(),message -> {});
        if(frame==105){LogUtils.getLogger().info("BIRD VARIANTS QA PASS: Verdant Parakeet, Cloud Dove and Sable Raven model gallery");mc.stop();}
    }
    private BirdVariantsGalleryQa() {}
}
