package dev.birdsandflocks.qa;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.logging.LogUtils;
import dev.birdsandflocks.bird.*;
import java.nio.file.Files;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Exports a shared native 3D scene: a perched finch, grass block and nearby flying swift. */
final class BirdIconCapture {
    private static boolean captured;
    static void tick(Minecraft mc) {
        if(captured || mc.screen!=null || mc.level==null)return;
        captured=true;
        var target=new TextureTarget(1024,1024,true,Minecraft.ON_OSX);
        target.setClearColor(238/255f,230/255f,212/255f,1);
        target.clear(Minecraft.ON_OSX);
        RenderSystem.backupProjectionMatrix();
        var view=RenderSystem.getModelViewStack();view.pushMatrix();
        try {
            target.bindWrite(true);
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0,1024,1024,0,1000,21000),VertexSorting.ORTHOGRAPHIC_Z);
            view.translation(0,0,-11000);RenderSystem.applyModelViewMatrix();
            RenderSystem.setShaderColor(1,1,1,1);
            var graphics=new GuiGraphics(mc,mc.renderBuffers().bufferSource());
            background(graphics);
            // The GUI backdrop must not cut through the depth of the enlarged 3D models.
            RenderSystem.clear(256,Minecraft.ON_OSX);
            var finch=Birds.FINCH.type().get().create(mc.level);
            var swift=Birds.SWIFT.type().get().create(mc.level);
            pose(finch,16,300);finch.setOnGround(true);
            pose(swift,38,300);
            scene(mc,graphics,finch,swift);
            graphics.flush();
            var file=mc.gameDirectory.toPath().resolve("screenshots/mod-icon.png");
            Files.createDirectories(file.getParent());
            try(var image=Screenshot.takeScreenshot(target)){image.writeToFile(file);}
            LogUtils.getLogger().info("BIRD ICON CAPTURE PASS: native perched Finch, grass block and flying Swift saved to {}",file);
        }catch(Exception error){throw new IllegalStateException("Native bird icon capture failed",error);}
        finally {
            view.popMatrix();RenderSystem.applyModelViewMatrix();RenderSystem.restoreProjectionMatrix();
            mc.getMainRenderTarget().bindWrite(true);target.destroyBuffers();
        }
        mc.stop();
    }
    private static void background(GuiGraphics graphics) {
        graphics.fillGradient(0,0,1024,1024,0xFF9BCCED,0xFFDAEEF5);
        // Restrained block-shaped sky details keep the real models prominent at thumbnail size.
        graphics.fill(748,92,900,244,0xFFE9D6A3);
        graphics.fill(764,108,884,228,0xFFFFEDB5);
        cloud(graphics,700,266,1);
        cloud(graphics,44,70,.65f);
        graphics.flush();
    }
    private static void cloud(GuiGraphics graphics,int x,int y,float size) {
        graphics.pose().pushPose();graphics.pose().translate(x,y,0);graphics.pose().scale(size,size,1);
        graphics.fill(0,32,260,64,0xFFD2DFD9);
        graphics.fill(16,8,88,40,0xFFF7F3DE);
        graphics.fill(72,-16,172,40,0xFFF7F3DE);
        graphics.fill(152,0,228,40,0xFFF7F3DE);
        graphics.fill(0,24,260,48,0xFFF7F3DE);
        graphics.pose().popPose();
    }
    private static void pose(SmallBird bird,int phase,float yaw) {
        bird.setUUID(new UUID(0,phase));bird.setNoAi(true);bird.setNoGravity(true);bird.setOnGround(false);
        bird.tickCount=99;bird.yBodyRot=bird.yBodyRotO=bird.yHeadRot=bird.yHeadRotO=yaw;
        bird.setYRot(yaw);bird.yRotO=yaw;
    }
    private static void scene(Minecraft mc,GuiGraphics graphics,SmallBird finch,SmallBird swift) {
        var pose=graphics.pose();pose.pushPose();
        pose.translate(300,965,1000);pose.scale(500,-500,500);
        pose.mulPose(new Quaternionf().rotateX((float)Math.toRadians(22)).rotateY((float)Math.toRadians(-25)));
        pose.translate(-.5,0,-.5);
        Lighting.setupForEntityInInventory();
        var dispatcher=mc.getEntityRenderDispatcher();dispatcher.setRenderShadow(false);
        try {
            RenderSystem.runAsFancy(() -> {
                mc.getBlockRenderer().renderSingleBlock(Blocks.GRASS_BLOCK.defaultBlockState(),pose,
                    graphics.bufferSource(),15728880,OverlayTexture.NO_OVERLAY);
                draw(mc,graphics,finch,.58,1,.48,1.25f);
                draw(mc,graphics,swift,1.615,.71,.8,1.3f);
                graphics.flush();
            });
        } finally {
            dispatcher.setRenderShadow(true);pose.popPose();Lighting.setupFor3DItems();
        }
    }
    private static void draw(Minecraft mc,GuiGraphics graphics,SmallBird bird,double x,double y,double z,float scale) {
        var pose=graphics.pose();pose.pushPose();pose.translate(x,y,z);pose.scale(scale,scale,scale);
        mc.getEntityRenderDispatcher().render(bird,0,0,0,0,1,pose,graphics.bufferSource(),15728880);
        pose.popPose();
    }
    private BirdIconCapture() {}
}
