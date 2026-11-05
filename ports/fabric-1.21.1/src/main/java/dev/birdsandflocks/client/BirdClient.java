package dev.birdsandflocks.client;
import dev.birdsandflocks.bird.Birds;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
public final class BirdClient implements ClientModInitializer {
    @Override public void onInitializeClient(){
        for(var e:Birds.ALL){
            EntityModelLayerRegistry.registerModelLayer(SmallBirdModel.layer(e.kind()),() -> SmallBirdModel.createLayer(e.kind()));
            EntityRendererRegistry.register(e.type().get(),context -> new SmallBirdRenderer(context,e.kind()));
        }
    }
}
