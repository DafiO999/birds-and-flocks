package dev.birdsandflocks.qa;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import dev.birdsandflocks.BirdsAndFlocks;
import dev.birdsandflocks.bird.Birds;
import dev.birdsandflocks.client.SmallBirdRenderer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Development-only bootstrap and independent namespace/load checks. Never included in release JARs. */
@EventBusSubscriber(modid=BirdsAndFlocks.ID,value=Dist.CLIENT)
final class ClientQa {
    private static boolean booted,created,assetsChecked;
    static boolean captureEnabled(String name) {
        String selection=System.getProperty("birdsandflocks.qaCapture","none");
        return selection.equals("*") || Arrays.asList(selection.split(",")).contains(name);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if(!Boolean.getBoolean("birdsandflocks.birdsQa"))return;
        var mc=Minecraft.getInstance();mc.options.pauseOnLostFocus=false;
        if(!booted && mc.screen instanceof TitleScreen) {
            booted=true;
            for(var id:List.of("witchcraft","particlefxlib","terrablender"))
                require(!ModList.get().isLoaded(id),"Standalone validation must run without "+id);
            mc.options.renderDistance().set(Boolean.getBoolean("birdsandflocks.birdsReleaseGallery")?6:4);mc.options.simulationDistance().set(5);
            CreateWorldScreen.openFresh(mc,mc.screen);
        }
        if(!created && mc.screen instanceof CreateWorldScreen screen) {
            created=true;var ui=screen.getUiState();
            ui.setName("Birds and flocks standalone QA");ui.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);ui.setAllowCommands(true);
            var registry=ui.getSettings().worldgenLoadContext().registryOrThrow(Registries.WORLD_PRESET);
            boolean gallery=Boolean.getBoolean("birdsandflocks.birdsReleaseGallery"),world=Boolean.getBoolean("birdsandflocks.birdsWorldQa");
            ui.setWorldType(new WorldCreationUiState.WorldTypeEntry(registry.getHolderOrThrow(gallery||world?WorldPresets.NORMAL:WorldPresets.FLAT)));
            if(gallery){ui.setName("Birds and flocks release gallery");ui.setSeed("2401105");}
            else if(world){ui.setName("Birds and flocks world spawn QA");ui.setSeed("2401105");}
            else ui.updateDimensions((access,dimensions) -> {
                boolean spawnQa=Boolean.getBoolean("birdsandflocks.birdsSpawnQa");
                var biome=spawnQa?BirdBiomeSpawnQa.ARID_FLATS:Biomes.PLAINS;
                var settings=new FlatLevelGeneratorSettings(Optional.of(HolderSet.direct(List.of())),access.registryOrThrow(Registries.BIOME).getHolderOrThrow(biome),List.of());
                settings.getLayersInfo().addAll(List.of(new FlatLayerInfo(1,Blocks.BEDROCK),new FlatLayerInfo(Boolean.getBoolean("birdsandflocks.birdsGrowthQa")?151:117,Blocks.STONE),new FlatLayerInfo(1,Blocks.DIRT),new FlatLayerInfo(1,Blocks.GRASS_BLOCK)));
                settings.updateLayers();return dimensions.replaceOverworldGenerator(access,new FlatLevelSource(settings));
            });
            screen.children().stream().filter(w -> w instanceof Button b && b.getMessage().getString().equals(Component.translatable("selectWorld.create").getString()))
                .map(w -> (Button)w).findFirst().orElseThrow().onPress();
        }
        if(mc.level==null || mc.player==null)return;
        checkAssets(mc);BirdsClientQa.tick(mc);
    }
    private static void checkAssets(Minecraft mc) {
        if(assetsChecked)return;assetsChecked=true;
        require(BuiltInRegistries.ITEM.keySet().stream().noneMatch(id -> id.getNamespace().equals(BirdsAndFlocks.ID) && id.getPath().endsWith("_feather")),"Removed feather items must not be registered");
        for(var entry:Birds.ALL) {
            require(BuiltInRegistries.ENTITY_TYPE.getKey(entry.type().get()).getNamespace().equals(BirdsAndFlocks.ID),"Bird type must have its own namespace");
            var bird=entry.type().get().create(mc.level);
            require(mc.getEntityRenderDispatcher().getRenderer(bird) instanceof SmallBirdRenderer,"Standalone bird renderer missing");
            var renderer=(SmallBirdRenderer)mc.getEntityRenderDispatcher().getRenderer(bird);
            try(var input=mc.getResourceManager().getResource(renderer.getTextureLocation(bird)).orElseThrow().open();var image=NativeImage.read(input)) {
                require(image.getWidth()==64 && image.getHeight()==64,"Standalone skin missing or wrong dimensions");
                int[] eyes=switch(entry.kind()){
                    case DUSK_OWL -> new int[]{5,21,7,21};case SABLE_RAVEN -> new int[]{1,21,10,21};case MARSH_HERON -> new int[]{1,20,6,20};case GLACIER_PENGUIN -> new int[]{2,21,9,21};default -> new int[]{1,20,7,20};};
                for(int i=0;i<eyes.length;i+=2)require((image.getPixelRGBA(eyes[i],eyes[i+1])&0xFFFFFF)==0x202020,"Each species needs small flat pixel eyes");
            }catch(Exception error){throw new IllegalStateException("Standalone skin binding failed",error);}
            for(var item:List.of(entry.egg().get())) {
                var stack=new ItemStack(item);
                require(BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(BirdsAndFlocks.ID),"Item must have its own namespace");
                require(!stack.getHoverName().getString().startsWith("item.birdsandflocks."),"Standalone item translation missing");
                require(mc.getItemRenderer().getModel(stack,mc.level,bird,0)!=mc.getModelManager().getMissingModel(),"Standalone item model missing");
            }
        }
        LogUtils.getLogger().info("STANDALONE QA PASS: {} species; independent IDs, names, renderers, skins, flat eyes and eggs resolve; feather items absent",Birds.ALL.size());
    }
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException(message);}
    private ClientQa() {}
}
