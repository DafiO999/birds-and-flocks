package dev.birdsandflocks.client;

import dev.birdsandflocks.BirdsAndFlocks;
import dev.birdsandflocks.bird.*;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Original small cuboid birds; each species has its own body, head, feathers and tail silhouette. */
public final class SmallBirdModel extends HierarchicalModel<SmallBird> {
    private final ModelPart root,bird,head,leftWing,rightWing,leftTip,rightTip,tail,leftLeg,rightLeg;
    private final BirdKind kind;
    private final ModelPart[] parts;
    public SmallBirdModel(ModelPart root,BirdKind kind) {
        this.root=root;this.kind=kind;parts=root.getAllParts().toArray(ModelPart[]::new);bird=root.getChild("bird");head=bird.getChild("head");
        leftWing=bird.getChild("left_wing");rightWing=bird.getChild("right_wing");tail=bird.getChild("tail");
        leftTip=leftWing.getChild("wingtip");rightTip=rightWing.getChild("wingtip");
        leftLeg=bird.getChild("left_leg");rightLeg=bird.getChild("right_leg");
    }
    public static ModelLayerLocation layer(BirdKind kind){return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(BirdsAndFlocks.ID,kind.id),"main");}
    public static LayerDefinition createLayer(BirdKind kind) {
        var mesh=new MeshDefinition();var bird=mesh.getRoot().addOrReplaceChild("bird",CubeListBuilder.create(),PartPose.offset(0,24,0));
        switch(kind) {
            case GROVE_FINCH -> finch(bird);
            case AZURE_SWIFT -> swift(bird);
            case DUSK_OWL -> owl(bird);
            case VERDANT_PARAKEET -> parakeet(bird);
            case CLOUD_DOVE -> dove(bird);
            case SABLE_RAVEN -> raven(bird);
            case MARSH_HERON -> heron(bird);
            case DUNE_HOOPOE -> hoopoe(bird);
            case FROST_PUFFIN -> puffin(bird);
            case RIVER_MALLARD -> mallard(bird);
            case GLACIER_PENGUIN -> penguin(bird);
            case SHORE_GULL -> gull(bird);
        }
        return LayerDefinition.create(mesh,64,64);
    }
    private static void finch(PartDefinition bird) {
        bird.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-2,-2,-2.5f,4,4,5),PartPose.offset(0,-4,0));
        chest(bird,0,-4.25f,-2.55f,3,2);
        var head=bird.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,16).addBox(-1.5f,-2.5f,-1.5f,3,3,3),PartPose.offset(0,-6.5f,-1.8f));
        head.addOrReplaceChild("beak",CubeListBuilder.create().texOffs(48,0).addBox(-.5f,-.45f,-1.3f,1,1,1.5f),PartPose.offset(0,-.25f,-1.5f));
        wings(bird,1.85f,-5.3f,0,3,4,false);
        bird.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(24,20).addBox(-1,-.4f,0,2,1,3)
            .texOffs(24,20).addBox(-1.5f,-.25f,1.8f,1,1,2).addBox(.5f,-.25f,1.8f,1,1,2),PartPose.offset(0,-3.8f,2.1f));
        legs(bird,.85f,-2,1.5f);
    }
    private static void swift(PartDefinition bird) {
        bird.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-1.5f,-1.5f,-3,3,3,6),PartPose.offset(0,-3.1f,.5f));
        chest(bird,0,-3.7f,-2.55f,2,1.5f);
        var head=bird.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,16).addBox(-1.5f,-2,-1.5f,3,3,3),PartPose.offset(0,-4.6f,-2));
        head.addOrReplaceChild("beak",CubeListBuilder.create().texOffs(48,0).addBox(-.5f,-.3f,-1.2f,1,.75f,1.25f),PartPose.offset(0,-.1f,-1.5f));
        wings(bird,1.4f,-4.1f,.2f,3,5,true);
        bird.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(24,20).addBox(-1,-.5f,0,2,1,1.5f)
            .addBox(-1.25f,-.5f,1,1,1,4).addBox(.25f,-.5f,1,1,1,4),PartPose.offset(0,-3,3));
        legs(bird,.65f,-1.5f,1);
    }
    private static void owl(PartDefinition bird) {
        bird.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-2.5f,-2.5f,-2,5,5,4),PartPose.offset(0,-4,.4f));
        chest(bird,0,-4.4f,-1.66f,3,2.5f);
        var head=bird.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,16).addBox(-2.5f,-3,-2,5,4,4),PartPose.offset(0,-6.3f,-.5f));
        head.addOrReplaceChild("beak",CubeListBuilder.create().texOffs(48,0).addBox(-.35f,-.25f,-.8f,.7f,.9f,.8f),PartPose.offset(0,.1f,-2.15f));
        head.addOrReplaceChild("tufts",CubeListBuilder.create().texOffs(36,12).addBox(-2.2f,-4,-.2f,1,1.5f,1)
            .addBox(1.2f,-4,-.2f,1,1.5f,1),PartPose.ZERO);
        wings(bird,2.3f,-5.5f,.6f,3.5f,3.5f,false);
        bird.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(24,20).addBox(-1.5f,-.5f,0,3,1,2.5f)
            .addBox(-1,-.3f,1.5f,2,1,1.5f),PartPose.offset(0,-2.8f,2.1f));
        legs(bird,1,-1.5f,1);
    }
    private static void parakeet(PartDefinition bird) {
        bird.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-2,-2,-2.5f,4,4,5),PartPose.offset(0,-4.2f,.2f));
        chest(bird,0,-4.6f,-2.4f,3,2.5f);
        var head=bird.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,16).addBox(-1.5f,-2.7f,-1.5f,3,3,3),PartPose.offset(0,-6.4f,-1.9f));
        head.addOrReplaceChild("beak",CubeListBuilder.create().texOffs(48,0).addBox(-.55f,-.55f,-1.45f,1.1f,1,1.5f)
            .texOffs(48,4).addBox(-.35f,.15f,-1.5f,.7f,.65f,.65f),PartPose.offset(0,-.2f,-1.5f));
        head.addOrReplaceChild("crest",CubeListBuilder.create().texOffs(36,12).addBox(-.8f,-3.55f,.1f,.7f,1,1.4f)
            .addBox(.1f,-3.3f,.4f,.7f,.8f,1.4f),PartPose.ZERO);
        wings(bird,1.8f,-5.5f,.3f,3.5f,4.5f,true);
        bird.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(24,20).addBox(-1,-.4f,0,2,1,3)
            .addBox(-.75f,-.3f,2,1.5f,1,3).addBox(-.45f,-.2f,4.5f,.9f,.7f,2),PartPose.offset(0,-3.9f,2.2f));
        legs(bird,.8f,-2,1.5f);
    }
    private static void dove(PartDefinition bird) {
        bird.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-2,-2,-3,4,4,6),PartPose.offset(0,-3.9f,.4f));
        chest(bird,0,-4.2f,-2.65f,3,2.8f);
        var head=bird.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,16).addBox(-1.5f,-2.5f,-1.5f,3,3,3),PartPose.offset(0,-5.9f,-1.9f));
        head.addOrReplaceChild("beak",CubeListBuilder.create().texOffs(48,0).addBox(-.4f,-.3f,-1.25f,.8f,.7f,1.3f),PartPose.offset(0,-.1f,-1.5f));
        wings(bird,1.85f,-5.2f,.5f,3.5f,4.5f,false);
        bird.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(24,20).addBox(-1,-.4f,0,2,1,3)
            .addBox(-1.6f,-.3f,1,1,1,2.5f).addBox(.6f,-.3f,1,1,1,2.5f)
            .addBox(-2,-.2f,2.1f,.8f,.8f,1).addBox(1.2f,-.2f,2.1f,.8f,.8f,1),PartPose.offset(0,-3.5f,2.6f));
        legs(bird,.85f,-1.5f,1);
    }
    private static void raven(PartDefinition bird) {
        bird.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-2.5f,-2.5f,-3,5,5,6),PartPose.offset(0,-4.8f,.4f));
        chest(bird,0,-5.2f,-2.65f,3.5f,3);
        var head=bird.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,16).addBox(-2,-3,-2,4,3.5f,4),PartPose.offset(0,-7.3f,-2.1f));
        head.addOrReplaceChild("beak",CubeListBuilder.create().texOffs(48,0).addBox(-.65f,-.55f,-2.2f,1.3f,1,2.3f)
            .addBox(-.45f,.1f,-1.9f,.9f,.55f,1.8f),PartPose.offset(0,-.2f,-2));
        head.addOrReplaceChild("ruff",CubeListBuilder.create().texOffs(40,24).addBox(-1.2f,0,-.5f,2.4f,1.1f,1.5f)
            .addBox(-.65f,.7f,-.25f,1.3f,.8f,1),PartPose.offset(0,.1f,-1.1f));
        wings(bird,2.35f,-6.4f,.5f,4.5f,5.5f,false);
        bird.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(24,20).addBox(-1.5f,-.4f,0,3,1,4)
            .addBox(-2,-.25f,2,1,1,2).addBox(1,-.25f,2,1,1,2),PartPose.offset(0,-3.7f,2.8f));
        legs(bird,1,-2,1.5f);
    }
    private static void heron(PartDefinition bird) {
        bird.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-2,-2,-3,4,4,6),PartPose.offset(0,-6,.5f));
        chest(bird,0,-6.3f,-2.65f,3,2.5f);
        // The head pivots at the base of the neck, so looking and pecking swing the whole neck.
        var head=bird.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,16).addBox(-1,-6.5f,-2,2,3,3)
            .texOffs(40,24).addBox(-.75f,-4,-.75f,1.5f,4,1.5f),PartPose.offset(0,-7.5f,-2.2f));
        head.addOrReplaceChild("beak",CubeListBuilder.create().texOffs(48,0).addBox(-.4f,-.4f,-3,.8f,.8f,3.2f),PartPose.offset(0,-4.7f,-2));
        head.addOrReplaceChild("plume",CubeListBuilder.create().texOffs(36,12).addBox(-.4f,-6.3f,.8f,.8f,.7f,2.2f),PartPose.ZERO);
        wings(bird,1.9f,-7.6f,.5f,4,5.5f,false);
        bird.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(24,20).addBox(-1.5f,-.4f,0,3,1,2),PartPose.offset(0,-6.2f,3.3f));
        legs(bird,.9f,-4,3.5f);
    }
    private static void hoopoe(PartDefinition bird) {
        bird.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-2,-2,-2.5f,4,4,5),PartPose.offset(0,-4,0));
        chest(bird,0,-4.3f,-2.55f,3,2.2f);
        var head=bird.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,16).addBox(-1.5f,-2.5f,-1.5f,3,3,3),PartPose.offset(0,-6.4f,-1.8f));
        head.addOrReplaceChild("beak",CubeListBuilder.create().texOffs(48,0).addBox(-.3f,-.3f,-2.6f,.6f,.6f,2.8f)
            .addBox(-.3f,0,-3.4f,.6f,.6f,1),PartPose.offset(0,-.6f,-1.5f));
        // A tall black-tipped fan along the crown gives the hoopoe its silhouette.
        head.addOrReplaceChild("crest",CubeListBuilder.create().texOffs(36,12).addBox(-.4f,-4.5f,-1.3f,.8f,2,.8f)
            .addBox(-.4f,-5.1f,-.4f,.8f,2.6f,.8f).addBox(-.4f,-4.7f,.5f,.8f,2.2f,.8f).addBox(-.4f,-3.9f,1.3f,.8f,1.4f,.8f),PartPose.ZERO);
        wings(bird,1.85f,-5.4f,.1f,3.5f,4.5f,false);
        bird.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(24,20).addBox(-1.5f,-.4f,0,3,1,3.5f),PartPose.offset(0,-3.8f,2.1f));
        legs(bird,.85f,-2,1.5f);
    }
    private static void puffin(PartDefinition bird) {
        bird.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-2,-2.5f,-2,4,5,4),PartPose.offset(0,-3.75f,.3f));
        chest(bird,0,-3.6f,-1.86f,3.4f,4.4f);
        var head=bird.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,16).addBox(-1.5f,-2.75f,-1.5f,3,3,3),PartPose.offset(0,-6.25f,-.3f));
        // Deep, narrow, banded bill; the tip uses the plain lower half of the beak texture.
        head.addOrReplaceChild("beak",CubeListBuilder.create().texOffs(48,0).addBox(-.5f,-1.25f,-1.8f,1,2.2f,2)
            .texOffs(48,5).addBox(-.4f,-.9f,-2.5f,.8f,1.5f,.8f),PartPose.offset(0,-.9f,-1.5f));
        wings(bird,1.9f,-5.6f,.3f,3.5f,3,false);
        bird.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(24,20).addBox(-1.25f,-.4f,0,2.5f,1,1.5f),PartPose.offset(0,-2,2.2f));
        legs(bird,.9f,-1.5f,1);
    }
    private static void mallard(PartDefinition bird) {
        // A low, broad, boat-shaped body that sits well on water.
        bird.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-2.25f,-1.75f,-3,4.5f,3.5f,6),PartPose.offset(0,-3.2f,.4f));
        chest(bird,0,-3.5f,-2.75f,3.6f,2.4f);
        var head=bird.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,16).addBox(-1.5f,-2.5f,-1.5f,3,3,3),PartPose.offset(0,-5.2f,-2.2f));
        // A flat, broad bill.
        head.addOrReplaceChild("beak",CubeListBuilder.create().texOffs(48,0).addBox(-.75f,-.3f,-1.9f,1.5f,.6f,2.1f),PartPose.offset(0,-.6f,-1.5f));
        wings(bird,2.2f,-4.6f,.4f,3,4.5f,true);
        // A short tail with the drake's small upturned curl.
        bird.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(24,20).addBox(-1.25f,-.4f,0,2.5f,1,2)
            .addBox(-.3f,-1.3f,1.1f,.6f,1,.6f),PartPose.offset(0,-3.7f,3.1f));
        legs(bird,.9f,-1.5f,1);
    }
    private static void penguin(PartDefinition bird) {
        // The largest bird, still kept simple: one 5x7x5 body box with the white front painted on,
        // a 4x4x4 head, flat flippers and plain feet.
        bird.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-2.5f,-3.5f,-2.5f,5,7,5),PartPose.offset(0,-5,.3f));
        var head=bird.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,16).addBox(-2,-3.5f,-2,4,4,4),PartPose.offset(0,-8.2f,-.5f));
        head.addOrReplaceChild("beak",CubeListBuilder.create().texOffs(48,0).addBox(-.4f,-.4f,-2,.8f,.8f,2.2f),PartPose.offset(0,-1.5f,-2));
        for(int side:new int[]{-1,1}) {
            var flipper=bird.addOrReplaceChild(side<0?"right_wing":"left_wing",CubeListBuilder.create().texOffs(24,0)
                .addBox(side<0?-.6f:0,0,-1.3f,.6f,4.8f,2.6f),PartPose.offset(side*2.5f,-7.6f,.3f));
            // The shared animation expects wing-tip and tail parts; penguins leave them empty.
            flipper.addOrReplaceChild("wingtip",CubeListBuilder.create(),PartPose.ZERO);
        }
        bird.addOrReplaceChild("tail",CubeListBuilder.create(),PartPose.offset(0,-2,2.8f));
        legs(bird,1.1f,-1.5f,1);
    }
    private static void gull(PartDefinition bird) {
        bird.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-2,-2,-3,4,4,6),PartPose.offset(0,-4.2f,.4f));
        chest(bird,0,-4.5f,-2.65f,3,2.6f);
        var head=bird.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,16).addBox(-1.5f,-2.5f,-1.5f,3,3,3),PartPose.offset(0,-6.4f,-2.2f));
        // A stout yellow bill; the lower box carries the red gonys spot.
        head.addOrReplaceChild("beak",CubeListBuilder.create().texOffs(48,0).addBox(-.4f,-.4f,-1.9f,.8f,.8f,2.1f)
            .texOffs(48,5).addBox(-.35f,.3f,-1.7f,.7f,.45f,.5f),PartPose.offset(0,-.4f,-1.5f));
        // Long, narrow, swept wings for soaring along the coast.
        wings(bird,1.9f,-5.6f,.6f,3.5f,6,true);
        bird.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(24,20).addBox(-1.5f,-.4f,0,3,1,2.5f),PartPose.offset(0,-3.8f,3.2f));
        legs(bird,.85f,-2.2f,1.7f);
    }
    private static void chest(PartDefinition bird,float x,float y,float z,float width,float height) {
        bird.addOrReplaceChild("chest",CubeListBuilder.create().texOffs(40,24).addBox(-width/2,-height/2,-.15f,width,height,.3f),PartPose.offset(x,y,z));
    }
    private static void wings(PartDefinition bird,float x,float y,float z,float height,float depth,boolean swept) {
        for(int side:new int[]{-1,1}) {
            var wing=bird.addOrReplaceChild(side<0?"right_wing":"left_wing",CubeListBuilder.create().texOffs(24,0)
                .addBox(side<0?-1:0,0,-depth/2,1,height,depth),PartPose.offset(side*x,y,z));
            wing.addOrReplaceChild("wingtip",CubeListBuilder.create().texOffs(24,10)
                .addBox(side<0?-1.15f:.15f,0,0,1,swept?3:2,swept?3:2)
                .addBox(side<0?-1.3f:.3f,swept?1:1.1f,1.5f,1,1,swept?2.5f:1.5f),PartPose.offset(0,1,depth/2-1));
        }
    }
    private static void legs(PartDefinition bird,float x,float y,float length) {
        for(int side:new int[]{-1,1})bird.addOrReplaceChild(side<0?"right_leg":"left_leg",CubeListBuilder.create().texOffs(56,0)
            .addBox(-.25f,0,-.25f,.5f,length,.5f).addBox(-.5f,length,-1,1,.5f,1.5f),PartPose.offset(side*x,y,.1f));
    }
    @Override public ModelPart root(){return root;}
    @Override public void setupAnim(SmallBird entity,float limbSwing,float limbSwingAmount,float age,float yaw,float pitch) {
        for(var part:parts)part.resetPose();
        boolean flying=entity.isFlying();
        head.yRot=Mth.clamp(yaw,kind==BirdKind.DUSK_OWL?-65:-40,kind==BirdKind.DUSK_OWL?65:40)*Mth.DEG_TO_RAD;
        head.xRot=Mth.clamp(pitch,-25,25)*Mth.DEG_TO_RAD;
        if(flying) {
            float partial=Mth.clamp(age-entity.tickCount,0,1),glide=entity.flightGlide(partial),bank=entity.flightBank(partial);
            float frequency=switch(kind){
                case GROVE_FINCH -> .27f;case AZURE_SWIFT -> .23f;case DUSK_OWL -> .14f;
                case VERDANT_PARAKEET -> .25f;case CLOUD_DOVE -> .21f;case SABLE_RAVEN -> .16f;
                case MARSH_HERON -> .12f;case DUNE_HOOPOE -> .24f;case FROST_PUFFIN -> .34f;
                case RIVER_MALLARD -> .32f;case SHORE_GULL -> .13f;case GLACIER_PENGUIN -> .30f;};
            float phase=(age*frequency+(entity.getUUID().getLeastSignificantBits()&255)/256f)%1;
            // Quick power stroke, softer recovery; individuals keep their own beat phase.
            float lift=phase<.4f?1-smooth(phase/.4f):smooth((phase-.4f)/.6f);
            float sweep=Mth.lerp(glide,Mth.lerp(lift,.35f,2.55f),1.77f);
            leftWing.zRot=-sweep+bank*.12f;rightWing.zRot=sweep+bank*.12f;
            float fold=phase>.4f?smooth((phase-.4f)/.6f)*(1-glide):0;
            leftTip.zRot=-fold*.5f;rightTip.zRot=fold*.5f;
            leftTip.yRot=.12f+fold*.25f;rightTip.yRot=-leftTip.yRot;
            leftWing.xRot=rightWing.xRot=.10f*(1-glide)*Mth.sin(phase*Mth.TWO_PI);
            float lean=switch(kind){case AZURE_SWIFT -> .52f;case DUSK_OWL -> .30f;case GROVE_FINCH -> .38f;case VERDANT_PARAKEET -> .40f;case CLOUD_DOVE -> .35f;case SABLE_RAVEN -> .45f;
                case MARSH_HERON -> .50f;case DUNE_HOOPOE -> .38f;case FROST_PUFFIN -> .55f;
                case RIVER_MALLARD -> .45f;case SHORE_GULL -> .42f;case GLACIER_PENGUIN -> 0;};
            bird.xRot=lean+entity.flightPitch(partial)*.8f;
            bird.zRot=bank;
            // Rotate around the breast, so pitching and banking do not swing the whole bird around its feet.
            bird.x-=4*Mth.cos(bird.xRot)*Mth.sin(bank);
            bird.y-=4*(1-Mth.cos(bird.xRot)*Mth.cos(bank));bird.z+=4*Mth.sin(bird.xRot);
            bird.y+=.06f*(1-glide)*Mth.sin(phase*Mth.TWO_PI);
            head.xRot=head.xRot*.35f-bird.xRot*.65f;head.zRot=-bank*.55f;
            // Herons fly with the long neck drawn back over the shoulders rather than held upright.
            if(kind==BirdKind.MARSH_HERON)head.xRot=head.xRot*.2f-bird.xRot-.3f;
            tail.xRot=-.05f-entity.flightPitch(partial)*.25f;tail.yRot=-bank*.25f;
            leftLeg.xRot=rightLeg.xRot=1.15f;
            leftLeg.y-=.4f;rightLeg.y-=.4f;leftLeg.z+=.3f;rightLeg.z+=.3f;
        } else {
            float peck=entity.groundPeck(Mth.clamp(age-entity.tickCount,0,1));
            head.xRot+=peck*1.05f;head.y+=peck*.65f;bird.xRot=peck*.08f;
            leftWing.zRot=-.08f;rightWing.zRot=.08f;tail.xRot=.10f+.025f*Mth.sin(age*.12f);
            leftLeg.xRot=Mth.cos(limbSwing*1.75f)*limbSwingAmount*.8f;rightLeg.xRot=Mth.cos(limbSwing*1.75f+Mth.PI)*limbSwingAmount*.8f;
            if(kind==BirdKind.GLACIER_PENGUIN) {
                // Penguins waddle: the body rocks from foot to foot with flippers held slightly out.
                float rock=Mth.sin(limbSwing*1.75f)*Math.min(1,limbSwingAmount*2);
                bird.zRot=rock*.18f;leftLeg.xRot*=.5f;rightLeg.xRot*=.5f;
                leftWing.zRot=-.22f-Math.abs(rock)*.15f;rightWing.zRot=.22f+Math.abs(rock)*.15f;
            }
        }
    }
    private static float smooth(float t){return t*t*(3-2*t);}
}
