package dev.birdsandflocks.client;

import dev.birdsandflocks.BirdsAndFlocks;
import dev.birdsandflocks.bird.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.Identifier;

public final class SmallBirdRenderer extends MobRenderer<SmallBird,SmallBirdRenderState,SmallBirdModel> {
    private final Identifier texture;
    public SmallBirdRenderer(EntityRendererProvider.Context context,BirdKind kind) {
        super(context,new SmallBirdModel(context.bakeLayer(SmallBirdModel.layer(kind)),kind),.13f);
        texture=Identifier.fromNamespaceAndPath(BirdsAndFlocks.ID,"textures/entity/"+kind.id+".png");
    }
    @Override public Identifier getTextureLocation(SmallBirdRenderState state){return texture;}
    @Override public SmallBirdRenderState createRenderState(){return new SmallBirdRenderState();}
    @Override public void extractRenderState(SmallBird bird,SmallBirdRenderState state,float partial){
        super.extractRenderState(bird,state,partial);state.flying=bird.isFlying();
        state.glide=bird.flightGlide(partial);state.bank=bird.flightBank(partial);state.flightPitch=bird.flightPitch(partial);
        state.peck=bird.groundPeck(partial);state.beatOffset=(bird.getUUID().getLeastSignificantBits()&255)/256f;
    }
}
