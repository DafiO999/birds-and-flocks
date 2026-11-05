package dev.birdsandflocks;
import dev.birdsandflocks.bird.Birds;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
public final class BirdsAndFlocks implements ModInitializer {
    public static final String ID="birdsandflocks";
    @Override public void onInitialize(){
        Birds.register();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,ResourceLocation.fromNamespaceAndPath(ID,ID),FabricItemGroup.builder()
            .title(Component.translatable("itemGroup.birdsandflocks"))
            .icon(() -> new ItemStack(Birds.FINCH.egg().get()))
            .displayItems((parameters,output) -> Birds.ALL.forEach(e -> output.accept(e.egg().get()))).build());
    }
}
