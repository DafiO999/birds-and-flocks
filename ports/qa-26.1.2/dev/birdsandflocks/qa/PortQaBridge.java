package dev.birdsandflocks.qa;
import dev.birdsandflocks.bird.*;
import dev.birdsandflocks.client.SmallBirdRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.storage.*;
import net.minecraft.util.ProblemReporter;
import dev.birdsandflocks.client.SmallBirdRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.*;

final class PortQaBridge {
    private static CompoundTag save(SmallBird bird){var out=TagValueOutput.createWithContext(ProblemReporter.DISCARDING,bird.registryAccess());bird.saveWithoutId(out);return out.buildResult();}
    static void expire(SmallBird bird){var tag=save(bird);tag.putInt("BirdActivityTicks",1);bird.readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING,bird.registryAccess(),tag));}
    static boolean persistence(SmallBird bird){
        var tag=save(bird);var restored=(SmallBird)bird.getType().create(bird.level(),EntitySpawnReason.LOAD);restored.load(TagValueInput.create(ProblemReporter.DISCARDING,bird.registryAccess(),tag));
        return restored.isGroundActivity() && restored.kind()==bird.kind() && restored.getHealth()==6;
    }
    static void alarm(SmallBird bird){bird.hurtServer((ServerLevel)bird.level(),bird.damageSources().generic(),1);bird.setHealth(6);}
    static long habitats(ServerLevel level,EntityType<?> type){
        return level.registryAccess().lookupOrThrow(Registries.BIOME).stream().filter(b -> b.getMobSettings().getMobs(MobCategory.CREATURE).unwrap().stream().anyMatch(e -> e.value().type()==type && e.value().minCount()==4 && e.value().maxCount()==6)).count();
    }
    static void checkPose(Minecraft mc,SmallBird bird){
        var renderer=(SmallBirdRenderer)mc.getEntityRenderDispatcher().getRenderer(bird);var state=new SmallBirdRenderState();renderer.extractRenderState(bird,state,.5f);renderer.getModel().setupAnim(state);
        var head=renderer.getModel().root().getChild("bird").getChild("head");
        if(!Float.isFinite(head.xRot) || !Float.isFinite(head.yRot))throw new IllegalStateException("Invalid bird pose");
    }
    public static void checkEgg(Minecraft mc,ItemStack stack){
        var state=new ItemStackRenderState();mc.getItemModelResolver().updateForLiving(state,stack,ItemDisplayContext.GUI,mc.player);
        if(state.isEmpty())throw new IllegalStateException("Missing egg item state");
    }
}
