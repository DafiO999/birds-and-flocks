package dev.birdsandflocks.client;

import dev.birdsandflocks.BirdsAndFlocks;
import dev.birdsandflocks.bird.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;

public final class SmallBirdRenderer extends MobRenderer<SmallBird,SmallBirdModel> {
    private final ResourceLocation texture;
    public SmallBirdRenderer(EntityRendererProvider.Context context,BirdKind kind) {
        super(context,new SmallBirdModel(context.bakeLayer(SmallBirdModel.layer(kind)),kind),.13f);
        texture=ResourceLocation.fromNamespaceAndPath(BirdsAndFlocks.ID,"textures/entity/"+kind.id+".png");
    }
    @Override public ResourceLocation getTextureLocation(SmallBird bird){return texture;}
}
