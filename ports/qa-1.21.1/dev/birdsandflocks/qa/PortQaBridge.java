package dev.birdsandflocks.qa;
import dev.birdsandflocks.bird.*;
import dev.birdsandflocks.client.SmallBirdRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;

final class PortQaBridge {
    private static CompoundTag save(SmallBird bird){return bird.saveWithoutId(new CompoundTag());}
    static void expire(SmallBird bird){var tag=save(bird);tag.putInt("BirdActivityTicks",1);bird.readAdditionalSaveData(tag);}
    static boolean persistence(SmallBird bird){
        var tag=save(bird);var restored=(SmallBird)bird.getType().create(bird.level());restored.load(tag);
        return restored.isGroundActivity() && restored.kind()==bird.kind() && restored.getHealth()==6;
    }
    static void alarm(SmallBird bird){bird.hurt(bird.damageSources().generic(),1);bird.setHealth(6);}
    static long habitats(ServerLevel level,EntityType<?> type){
        return level.registryAccess().registryOrThrow(Registries.BIOME).stream().filter(b -> b.getMobSettings().getMobs(MobCategory.CREATURE).unwrap().stream().anyMatch(e -> e.type==type && e.minCount==4 && e.maxCount==6)).count();
    }
    static void checkPose(Minecraft mc,SmallBird bird){
        var renderer=(SmallBirdRenderer)mc.getEntityRenderDispatcher().getRenderer(bird);renderer.getModel().setupAnim(bird,0,0,bird.tickCount+.5f,0,0);
        var head=renderer.getModel().root().getChild("bird").getChild("head");
        if(!Float.isFinite(head.xRot) || !Float.isFinite(head.yRot))throw new IllegalStateException("Invalid bird pose");
    }
    
}
