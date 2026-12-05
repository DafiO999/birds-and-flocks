package dev.birdsandflocks.qa;

import dev.birdsandflocks.client.*;

import com.mojang.logging.LogUtils;
import dev.birdsandflocks.bird.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/** Samples real moving birds over time; captures at most one actual banked glide. */
final class BirdFlightVisualQa {
    private static final int COUNT=Birds.ALL.size();
    private static final int[] glides=new int[COUNT],beats=new int[COUNT],clientGlides=new int[COUNT],clientBeats=new int[COUNT];
    private static final float[] wingMin=new float[COUNT],wingMax=new float[COUNT],bankMax=new float[COUNT];
    static {Arrays.fill(wingMin,9);Arrays.fill(wingMax,-9);}
    private static float maxYawStep,tipFold;
    private static ArmorStand camera;
    private static UUID subject;
    private static int cameraTicks;
    private static boolean captured;

    static void observeServer(List<SmallBird> birds) {
        for(var bird:birds)if(!bird.isRemoved() && bird.isFlying() && bird.tickCount>30) {
            int i=bird.kind().ordinal();float glide=bird.flightGlide(1);
            if(glide>.9)glides[i]++;if(glide<.1)beats[i]++;
            maxYawStep=Math.max(maxYawStep,Math.abs(Mth.wrapDegrees(bird.getYRot()-bird.yRotO)));
            require(maxYawStep<=7.1,"Flight heading must turn gradually instead of snapping at path nodes");
        }
    }
    static void sample(Minecraft mc,boolean cruising) {
        var birds=new ArrayList<SmallBird>();
        for(var entity:mc.level.entitiesForRendering())if(entity instanceof SmallBird bird && bird.isFlying())birds.add(bird);
        for(var bird:birds) {
            int i=bird.kind().ordinal();var renderer=(SmallBirdRenderer)mc.getEntityRenderDispatcher().getRenderer(bird);var model=renderer.getModel();
            model.setupAnim(bird,0,0,bird.tickCount+.5f,0,bird.getXRot());var root=model.root().getChild("bird");
            var left=root.getChild("left_wing");var right=root.getChild("right_wing");float glide=bird.flightGlide(.5f);
            bankMax[i]=Math.max(bankMax[i],Math.abs(root.zRot));
            if(glide<.1) {
                clientBeats[i]++;
                wingMin[i]=Math.min(wingMin[i],-left.zRot);wingMax[i]=Math.max(wingMax[i],-left.zRot);
                tipFold=Math.max(tipFold,Math.abs(left.getChild("wingtip").zRot));
            }
            if(glide>.98) {
                require(left.zRot< -1.6 && right.zRot>1.6,"Gliding wings must hold a raised V");
                require(Math.abs(left.getChild("wingtip").zRot)<.02,"Gliding wing tips must spread rather than keep folding");clientGlides[i]++;
            }
            require(root.getChild("left_leg").xRot>1,"Flight must tuck feet behind the body");
        }
        if(!cruising || !ClientQa.captureEnabled("bird-flight"))return;
        if(subject==null)subject=birds.stream().filter(b -> b.kind()==BirdKind.AZURE_SWIFT).map(SmallBird::getUUID).findFirst().orElse(null);
        var bird=birds.stream().filter(b -> b.getUUID().equals(subject)).findFirst().orElse(null);
        if(bird==null)return;
        if(camera==null){camera=new ArmorStand(mc.level,0,0,0);mc.options.hideGui=true;mc.options.fov().set(45);mc.setCameraEntity(camera);}
        var forward=Vec3.directionFromRotation(0,bird.getYRot());var side=new Vec3(-forward.z,0,forward.x);
        var eye=bird.position().add(forward.scale(2.4)).add(side.scale(1.8)).add(0,.9,0);
        camera.setPos(eye.x,eye.y-camera.getEyeHeight(),eye.z);
        camera.lookAt(EntityAnchorArgument.Anchor.EYES,bird.position().add(0,.3,0));
        camera.xo=camera.getX();camera.yo=camera.getY();camera.zo=camera.getZ();camera.yRotO=camera.getYRot();camera.xRotO=camera.getXRot();
        if(++cameraTicks>12 && !captured && ClientQa.captureEnabled("bird-flight") && bird.flightGlide(1)>.95 && Math.abs(bird.flightBank(1))>.08) {
            Screenshot.grab(mc.gameDirectory,"bird-flight.png",mc.getMainRenderTarget(),message -> {});captured=true;
        }
    }
    static void finishServer() {
        for(int i=0;i<COUNT;i++)if(BirdKind.values()[i].flies())require(glides[i]>20 && beats[i]>20,"Every species must alternate powered flight and actual gliding: "+Arrays.toString(glides));
        LogUtils.getLogger().info("BIRD FLIGHT QA server PASS: glide ticks={}, powered ticks={}, maximum yaw step={}",Arrays.toString(glides),Arrays.toString(beats),maxYawStep);
    }
    static void finishClient() {
        LogUtils.getLogger().info("BIRD FLIGHT QA poses: wing min={}, max={}, powered samples={}, glide samples={}, bank={}",Arrays.toString(wingMin),Arrays.toString(wingMax),Arrays.toString(clientBeats),Arrays.toString(clientGlides),Arrays.toString(bankMax));
        for(int i=0;i<COUNT;i++) {
            if(!BirdKind.values()[i].flies())continue;
            require(wingMax[i]-wingMin[i]>1.6,"Every bird needs a wide visible power stroke: species="+i+" min="+wingMin[i]+" max="+wingMax[i]);
            require(clientGlides[i]>5 && bankMax[i]>.08,"Every bird needs held glides and visible banking");
        }
        require(tipFold>.3,"Wing tips must articulate on recovery");
        require(!ClientQa.captureEnabled("bird-flight") || captured,"One real banked glide must be captured");
        LogUtils.getLogger().info("BIRD FLIGHT QA client PASS: wing sweep {}, glide samples {}, peak bank {}",Arrays.toString(wingMax),Arrays.toString(clientGlides),Arrays.toString(bankMax));
    }
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException("BIRD FLIGHT QA FAIL: "+message);}
    private BirdFlightVisualQa() {}
}
