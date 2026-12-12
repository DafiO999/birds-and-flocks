package dev.birdsandflocks.bundle;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.LoadingModList;

@Mod("birdsandflocks")
public final class NeoForgeBundle {
    public NeoForgeBundle(IEventBus bus, Dist dist) {
        String minecraft = LoadingModList.get().getModFileById("minecraft").getMods().stream()
            .filter(mod -> mod.getModId().equals("minecraft"))
            .findFirst().orElseThrow().getVersion().toString();
        String implementation = Variant.implementation(minecraft, "neoforge");
        Variant.initialize(implementation, "BirdsAndFlocks", new Class<?>[]{IEventBus.class}, bus);
        if (dist == Dist.CLIENT) {
            try {
                Class.forName(implementation + ".client.BirdClient")
                    .getMethod("register", IEventBus.class).invoke(null, bus);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Could not register Birds and Flocks renderers", ex);
            }
        }
    }
}
