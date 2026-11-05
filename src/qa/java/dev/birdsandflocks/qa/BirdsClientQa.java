package dev.birdsandflocks.qa;

import dev.birdsandflocks.client.*;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Screenshot;
import com.mojang.logging.LogUtils;
import dev.birdsandflocks.bird.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import com.mojang.math.Transformation;
import org.joml.Vector3f;

/** Actual spawn eggs, living attributes/save round-trip, model/skin binding and one native gallery. */
final class BirdsClientQa {
    private static final List<UUID> BIRDS=new ArrayList<>();
    private static boolean started;
    private static volatile boolean ready;
    private static volatile String failure;
    private static int frame,waiting;
    static void tick(Minecraft mc) {
        if(Boolean.getBoolean("birdsandflocks.birdsFlockQa")){BirdFlockClientQa.tick(mc);return;}
        if(Boolean.getBoolean("birdsandflocks.birdsSkyQa")){BirdSkyClientQa.tick(mc);return;}
        if(!started && mc.getSingleplayerServer()!=null) {
            started=true;
            mc.getSingleplayerServer().execute(() -> {
                try {
                    var player=mc.getSingleplayerServer().getPlayerList().getPlayers().getFirst();var level=player.serverLevel();
                    level.setDayTime(6000);level.setWeatherParameters(6000,0,false,false);
                    level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,level.getServer());
                    player.setGameMode(GameType.CREATIVE);player.getAbilities().flying=true;player.onUpdateAbilities();
                    player.getInventory().clearContent();
                    for(int x=-5;x<=5;x++)for(int z=-4;z<=4;z++) {
                        level.setBlock(new BlockPos(x,159,z),Blocks.MOSS_BLOCK.defaultBlockState(),2);
                        for(int y=160;y<=166;y++)level.setBlock(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState(),2);
                    }
                    for(int i=0;i<Birds.ALL.size();i++) {
                        var entry=Birds.ALL.get(i);var floor=new BlockPos(i*2-2,159,0);
                        level.setBlockAndUpdate(floor,Blocks.SMOOTH_STONE.defaultBlockState());
                        var egg=new ItemStack(entry.egg().get());player.setItemInHand(InteractionHand.MAIN_HAND,egg);
                        var hit=new BlockHitResult(Vec3.atCenterOf(floor).add(0,.5,0),Direction.UP,floor,false);
                        require(egg.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit)).consumesAction(),"Spawn egg was rejected: "+entry.kind());
                        var matches=level.getEntitiesOfClass(SmallBird.class,new AABB(floor).inflate(2),b -> b.getType()==entry.type().get());
                        require(matches.size()==1,"Egg must create its primary bird: "+entry.kind());
                        var bird=matches.getFirst();
                        bird.tick();
                        var flock=level.getEntitiesOfClass(SmallBird.class,new AABB(floor).inflate(6),b -> b.getType()==entry.type().get());
                        require(flock.size()>=4 && flock.size()<=6,"Egg must form a flock of its own species");
                        flock.stream().filter(other -> other!=bird).forEach(Entity::discard);
                        require(bird.kind()==entry.kind() && bird.getMaxHealth()==6 && bird.getNavigation() instanceof FlyingPathNavigation,"Living attributes/navigation missing");
                        require(bird.getBbWidth()<.5 && bird.getBbHeight()<=.61,"Birds must remain small");
                        var saved=new CompoundTag();require(bird.save(saved),"Bird could not save");
                        var restored=EntityType.loadEntityRecursive(saved,level,entity -> entity);
                        require(restored instanceof SmallBird other && other.kind()==entry.kind(),"Species did not survive a save/load round-trip");
                        restored.discard();bird.setNoAi(true);bird.setPersistenceRequired();
                        checkShedding(bird,entry);
                        bird.setPos(floor.getX()+.5,160+(entry.kind()==BirdKind.AZURE_SWIFT?.65:0),.5);
                        bird.setNoGravity(entry.kind()==BirdKind.AZURE_SWIFT);
                        float angle=i==0?155:i==1?205:200;
                        bird.setYRot(angle);bird.yBodyRot=angle;bird.yHeadRot=angle;
                        bird.setCustomName(net.minecraft.network.chat.Component.translatable("entity.birdsandflocks."+entry.kind().id));bird.setCustomNameVisible(true);
                        BIRDS.add(bird.getUUID());
                        var display=new Display.ItemDisplay(EntityType.ITEM_DISPLAY,level);
                        var displayTag=display.saveWithoutId(new CompoundTag());
                        displayTag.put("item",new ItemStack(entry.feather().get()).save(level.registryAccess()));
                        displayTag.putString("item_display","gui");displayTag.putString("billboard","center");
                        displayTag.put("transformation",Transformation.EXTENDED_CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,new Transformation(null,null,new Vector3f(.6f),null)).getOrThrow());
                        display.load(displayTag);
                        display.setPos(floor.getX()+.5,161.35,.5);level.addFreshEntity(display);
                    }
                    player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);player.teleportTo(5.5,160.5,-3);
                    player.containerMenu.broadcastChanges();
                    LogUtils.getLogger().info("BIRDS QA server PASS: three real eggs, species/save-load and rare live feather drops, tick cadence, failed roll, dead guard and doMobLoot");
                } catch(Throwable error){failure=error.toString();}
                ready=true;
            });
        }
        if(!ready || mc.screen!=null)return;
        require(failure==null,failure);
        var birds=new ArrayList<SmallBird>();
        for(var entity:mc.level.entitiesForRendering())if(entity instanceof SmallBird bird && BIRDS.contains(bird.getUUID()))birds.add(bird);
        if(birds.size()!=3){require(++waiting<200,"Client never received all birds");return;}
        frame++;
        if(frame==1) {
            mc.options.fov().set(50);mc.options.hideGui=true;
            var camera=new ArmorStand(mc.level,.5,161.1,-3.6);
            camera.setPos(.5,161.05-camera.getEyeHeight(),-3.6);
            camera.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,new Vec3(.5,160.7,.5));
            if("owl".equals(System.getProperty("birdsandflocks.qaCapture"))) {
                var owl=birds.stream().filter(bird -> bird.kind()==BirdKind.DUSK_OWL).findFirst().orElseThrow();
                camera.setPos(owl.getX()-.65,owl.getY()+.58-camera.getEyeHeight(),owl.getZ()-1.8);
                camera.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,owl.position().add(0,.36,0));
            }
            camera.xo=camera.getX();camera.yo=camera.getY();camera.zo=camera.getZ();camera.yRotO=camera.getYRot();camera.xRotO=camera.getXRot();
            mc.setCameraEntity(camera);
        }
        if(frame==70) {
            require(mc.player.distanceToSqr(mc.getCameraEntity())>9,"QA observer must stay outside the model gallery");
            for(var bird:birds) {
                require(mc.getEntityRenderDispatcher().getRenderer(bird) instanceof SmallBirdRenderer,"Species renderer is missing");
                var renderer=(SmallBirdRenderer)mc.getEntityRenderDispatcher().getRenderer(bird);var model=renderer.getModel();
                require(model.root().getAllParts().count()>=11,"Bird needs head, body, layered wings, tail and feet");
                var head=model.root().getChild("bird").getChild("head");
                require(!head.hasChild("left_eye") && !head.hasChild("right_eye") && !head.hasChild("face"),"Eyes and facial markings must be flat textures");
                try(var input=mc.getResourceManager().getResource(renderer.getTextureLocation(bird)).orElseThrow().open();var image=NativeImage.read(input)) {
                    require(image.getWidth()==64 && image.getHeight()==64,"Bird skin must be a native 64x64 atlas");
                    int[] eyes=bird.kind()==BirdKind.DUSK_OWL?new int[]{5,21,7,21}:new int[]{1,20,7,20};
                    for(int i=0;i<eyes.length;i+=2)require((image.getPixelRGBA(eyes[i],eyes[i+1])&0xFFFFFF)==0x202020,"Skin needs two small vanilla-style pixel eyes");
                }catch(Exception error){throw new IllegalStateException("BIRDS QA skin failure",error);}
                var entry=Birds.ALL.stream().filter(e -> e.kind()==bird.kind()).findFirst().orElseThrow();
                require((mc.getItemColors().getColor(new ItemStack(entry.egg().get()),0)&0xFFFFFF)==entry.kind().eggBase,"Spawn egg tint is missing");
                var feather=new ItemStack(entry.feather().get());
                require(feather.getMaxStackSize()==64 && !feather.getHoverName().getString().startsWith("item.birdsandflocks."),"Feather needs a translated name and normal stack size");
                require(mc.getItemRenderer().getModel(feather,mc.level,bird,0)!=mc.getModelManager().getMissingModel(),"Feather item model is missing");
                var texture=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("birdsandflocks","textures/item/"+bird.kind().id+"_feather.png");
                try(var input=mc.getResourceManager().getResource(texture).orElseThrow().open();var image=NativeImage.read(input)) {
                    require(image.getWidth()==16 && image.getHeight()==16,"Feathers need native 16px item art");
                }catch(Exception error){throw new IllegalStateException("BIRDS QA feather texture failure",error);}
                if(bird.kind()==BirdKind.AZURE_SWIFT) {
                    float min=9,max=-9;
                    for(int t=0;t<8;t++){model.setupAnim(bird,0,0,t,0,0);float rotation=model.root().getChild("bird").getChild("left_wing").zRot;min=Math.min(min,rotation);max=Math.max(max,rotation);}
                    require(max-min>1,"Powered flight needs a full wing stroke");
                }
            }
        }
        if(frame==100 && ClientQa.captureEnabled("birds"))Screenshot.grab(mc.gameDirectory,"birds.png",mc.getMainRenderTarget(),message -> {});
        if(frame==100 && "owl".equals(System.getProperty("birdsandflocks.qaCapture")))Screenshot.grab(mc.gameDirectory,"owl.png",mc.getMainRenderTarget(),message -> {});
        if(frame==115) {
            LogUtils.getLogger().info("BIRDS QA PASS: live feather shedding and guards, three named feather items/models/16px icons, native spawn eggs, small mobs and animated flight");
            mc.setCameraEntity(mc.player);mc.stop();
        }
    }
    private static void checkShedding(SmallBird bird,Birds.Entry entry) {
        var level=bird.level();var area=bird.getBoundingBox().inflate(2);
        var random=bird.getRandom();long hit=0;
        while(true){random.setSeed(hit);if(random.nextInt(1800)==0)break;hit++;}
        long miss=hit+1;
        while(true){random.setSeed(miss);if(random.nextInt(1800)!=0)break;miss++;}
        var rule=level.getGameRules().getRule(GameRules.RULE_DOMOBLOOT);boolean original=rule.get();
        try {
            rule.set(true,level.getServer());
            bird.tickCount=20;random.setSeed(miss);bird.aiStep();
            require(level.getEntitiesOfClass(ItemEntity.class,area).isEmpty(),"A failed rare roll must not drop a feather");
            bird.tickCount=21;random.setSeed(hit);bird.aiStep();
            require(level.getEntitiesOfClass(ItemEntity.class,area).isEmpty(),"Shedding must roll only once a second");
            bird.tickCount=40;random.setSeed(hit);bird.aiStep();
            var drops=level.getEntitiesOfClass(ItemEntity.class,area);
            require(drops.size()==1 && drops.getFirst().getItem().is(entry.feather().get()) && drops.getFirst().getItem().getCount()==1,"A successful roll must drop one feather from the correct species");
            require(bird.isAlive() && bird.getHealth()==bird.getMaxHealth(),"Shedding must not hurt the bird");
            drops.forEach(Entity::discard);
            rule.set(false,level.getServer());bird.tickCount=60;random.setSeed(hit);bird.aiStep();
            require(level.getEntitiesOfClass(ItemEntity.class,area).isEmpty(),"doMobLoot=false must suppress shedding");
            rule.set(true,level.getServer());bird.setHealth(0);bird.tickCount=80;random.setSeed(hit);bird.aiStep();
            require(level.getEntitiesOfClass(ItemEntity.class,area).isEmpty(),"Dead birds must not shed feathers");
        } finally {bird.setHealth(bird.getMaxHealth());rule.set(original,level.getServer());}
    }
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException("BIRDS QA FAIL: "+message);}
    private BirdsClientQa() {}
}
