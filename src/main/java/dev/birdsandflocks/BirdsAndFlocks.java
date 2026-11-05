package dev.birdsandflocks;

import dev.birdsandflocks.bird.Birds;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(BirdsAndFlocks.ID)
public final class BirdsAndFlocks {
    public static final String ID="birdsandflocks";
    private static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,ID);
    static {
        TABS.register("birdsandflocks",() -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.birdsandflocks"))
            .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
            .icon(() -> new ItemStack(Birds.FINCH.egg().get()))
            .displayItems((parameters,output) -> {
                Birds.ALL.forEach(entry -> output.accept(entry.egg().get()));
                Birds.ALL.forEach(entry -> output.accept(entry.feather().get()));
            }).build());
    }
    public BirdsAndFlocks(IEventBus bus){Birds.register(bus);TABS.register(bus);}
}
