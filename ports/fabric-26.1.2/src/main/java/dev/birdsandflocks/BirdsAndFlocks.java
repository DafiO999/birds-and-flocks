package dev.birdsandflocks;
import dev.birdsandflocks.bird.BirdNaturalSpawns;
import dev.birdsandflocks.bird.Birds;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
public final class BirdsAndFlocks implements ModInitializer {
    public static final String ID="birdsandflocks";
    @Override public void onInitialize(){
        Birds.register();
        ServerTickEvents.END_LEVEL_TICK.register(level -> BirdNaturalSpawns.tick(level,
            level.getGameRules().get(GameRules.SPAWN_MOBS)));
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,Identifier.fromNamespaceAndPath(ID,ID),FabricCreativeModeTab.builder()
            .title(Component.translatable("itemGroup.birdsandflocks"))
            .icon(() -> new ItemStack(Birds.FINCH.egg().get()))
            .displayItems((parameters,output) -> Birds.ALL.forEach(e -> output.accept(e.egg().get()))).build());
    }
}
