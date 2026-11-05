package dev.birdsandflocks.client;

import dev.birdsandflocks.BirdsAndFlocks;
import dev.birdsandflocks.bird.Birds;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid=BirdsAndFlocks.ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class BirdClient {
    @SubscribeEvent public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for(var entry:Birds.ALL)event.registerLayerDefinition(SmallBirdModel.layer(entry.kind()),() -> SmallBirdModel.createLayer(entry.kind()));
    }
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        for(var entry:Birds.ALL)event.registerEntityRenderer(entry.type().get(),context -> new SmallBirdRenderer(context,entry.kind()));
    }
    private BirdClient() {}
}
