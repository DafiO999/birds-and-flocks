package dev.birdsandflocks;
import dev.birdsandflocks.bird.BirdNaturalSpawns;
import dev.birdsandflocks.bird.Birds;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
public final class BirdsAndFlocks implements ModInitializer {
    public static final String ID="birdsandflocks";
    @Override public void onInitialize(){
        Birds.register();
        ServerTickEvents.END_WORLD_TICK.register(level -> BirdNaturalSpawns.tick(level,
            level.getServer().isSpawningAnimals() && level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)));
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,ResourceLocation.fromNamespaceAndPath(ID,ID),FabricItemGroup.builder()
            .title(Component.translatable("itemGroup.birdsandflocks"))
            .icon(() -> new ItemStack(Birds.FINCH.egg().get()))
            .displayItems((parameters,output) -> Birds.ALL.forEach(e -> output.accept(e.egg().get()))).build());
    }
}
