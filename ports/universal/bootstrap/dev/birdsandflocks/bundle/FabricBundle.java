package dev.birdsandflocks.bundle;

import java.util.List;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class FabricBundle implements ModInitializer, ClientModInitializer {
    private static String minecraft() {
        return FabricLoader.getInstance().getModContainer("minecraft").orElseThrow()
            .getMetadata().getVersion().getFriendlyString();
    }

    @Override public void onInitialize() {
        String version = minecraft();
        var entry = (ModInitializer) Variant.initialize(Variant.implementation(version, "fabric"), "BirdsAndFlocks", new Class<?>[0]);
        entry.onInitialize();
    }

    @Override public void onInitializeClient() {
        var entry = (ClientModInitializer) Variant.initialize(Variant.implementation(minecraft(), "fabric"), "client.BirdClient", new Class<?>[0]);
        entry.onInitializeClient();
    }

    public static final class Mixins implements IMixinConfigPlugin {
        @Override public List<String> getMixins() {
            return List.of("fabric." + Variant.subpackage(minecraft()) + ".SpawnPlacementsAccessor");
        }

        @Override public void onLoad(String mixinPackage) {}
        @Override public String getRefMapperConfig() { return null; }
        @Override public boolean shouldApplyMixin(String target, String mixin) { return true; }
        @Override public void acceptTargets(Set<String> own, Set<String> other) {}
        @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
        @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    }
}
