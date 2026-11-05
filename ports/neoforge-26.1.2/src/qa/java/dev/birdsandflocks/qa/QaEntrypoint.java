package dev.birdsandflocks.qa;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
@EventBusSubscriber(modid="birdsandflocks",value=Dist.CLIENT)
public final class QaEntrypoint {
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){PortQa.tick(Minecraft.getInstance());}
}
