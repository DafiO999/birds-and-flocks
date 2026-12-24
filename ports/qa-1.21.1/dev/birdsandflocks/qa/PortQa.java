package dev.birdsandflocks.qa;
import com.mojang.logging.LogUtils;
import dev.birdsandflocks.bird.*;
import dev.birdsandflocks.client.SmallBirdRenderer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.*;

/** Opt-in native load, asset, egg, persistence and all-species ground/air lifecycle probe. */
public final class PortQa {
    private static boolean boot,created,started,checked;
    private static volatile boolean done;
    private static volatile String failure;
    private static volatile Set<UUID> ids=Set.of();
    private static BlockPos base;
    private static long startTime;
    private static int callbacks;
    private static final List<Case> cases=new ArrayList<>();
    private static final class Case {
        final List<SmallBird> birds;final Map<UUID,Vec3> positions=new HashMap<>();
        int phase,samples,pecks;long since;double walked;boolean initialRest;
        Case(List<SmallBird> birds){this.birds=birds;}
    }
    public static void tick(Minecraft mc){
        mc.options.pauseOnLostFocus=false;
        if(!boot && mc.screen instanceof TitleScreen){boot=true;mc.options.renderDistance().set(4);mc.options.simulationDistance().set(5);CreateWorldScreen.openFresh(mc,mc.screen);}
        if(!created && mc.screen instanceof CreateWorldScreen screen){
            created=true;var ui=screen.getUiState();ui.setName("Bird ports QA");ui.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);ui.setAllowCommands(true);
            var r=ui.getSettings().worldgenLoadContext().registryOrThrow(Registries.WORLD_PRESET);
            ui.setWorldType(new WorldCreationUiState.WorldTypeEntry(r.getHolderOrThrow(WorldPresets.FLAT)));
            ui.updateDimensions((a,d) -> {
                var flat=new FlatLevelGeneratorSettings(Optional.of(HolderSet.direct(List.of())),a.registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.PLAINS),List.of());
                flat.getLayersInfo().addAll(List.of(new FlatLayerInfo(1,Blocks.BEDROCK),new FlatLayerInfo(117,Blocks.STONE),new FlatLayerInfo(1,Blocks.DIRT),new FlatLayerInfo(1,Blocks.GRASS_BLOCK)));flat.updateLayers();
                return d.replaceOverworldGenerator(a,new FlatLevelSource(flat));
            });
            screen.children().stream().filter(w -> w instanceof Button b && b.getMessage().getString().equals(Component.translatable("selectWorld.create").getString())).map(w -> (Button)w).findFirst().orElseThrow().onPress();
        }
        if(failure!=null)throw new IllegalStateException("PORT QA FAIL: "+failure);
        if(mc.level==null || mc.player==null || mc.screen!=null)return;
        if(!checked){
            checked=true;
            require(BuiltInRegistries.ITEM.keySet().stream().noneMatch(id -> id.getNamespace().equals("birdsandflocks") && id.getPath().endsWith("_feather")),"No retired feathers");
            for(var e:Birds.ALL){
                var b=e.type().get().create(mc.level);
                require(mc.getEntityRenderDispatcher().getRenderer(b) instanceof SmallBirdRenderer,"Renderer registered: "+e.kind());
                var stack=new ItemStack(e.egg().get());
                require(!stack.getHoverName().getString().startsWith("item.birdsandflocks."),"Egg translation");
                require(mc.getItemRenderer().getModel(stack,mc.level,b,0)!=mc.getModelManager().getMissingModel(),"Egg model registered");
            }
            LogUtils.getLogger().info("PORT QA assets PASS: all entities, egg names/models and renderers; no feathers");
        }
        if(!started){started=true;mc.getSingleplayerServer().execute(() -> {try{setup(mc);}catch(Throwable t){failure=t.toString();}});}
        if(done){
            var received=new HashSet<UUID>();
            for(var e:mc.level.entitiesForRendering())if(e instanceof SmallBird b && ids.contains(b.getUUID())){received.add(b.getUUID());PortQaBridge.checkPose(mc,b);}
            if(!received.containsAll(ids))return;
            LogUtils.getLogger().info("PORT QA client PASS: all returning birds tracked; animation poses valid");mc.stop();return;
        }
        mc.getSingleplayerServer().execute(() -> {try{advance(mc);}catch(Throwable t){failure=t.toString();}});
    }
    private static void setup(Minecraft mc){
        var s=mc.getSingleplayerServer();var level=s.overworld();var p=s.getPlayerList().getPlayers().getFirst();
        p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);level.setDayTime(6000);
        base=p.blockPosition().offset(0,0,12);startTime=level.getGameTime();
        level.getEntitiesOfClass(SmallBird.class,new AABB(base).inflate(100,256,100)).forEach(Entity::discard);
        for(int x=-40;x<=40;x++)for(int z=-40;z<=40;z++)level.setBlock(base.offset(x,-1,z),Blocks.GRASS_BLOCK.defaultBlockState(),2);
        for(int i=0;i<Birds.ALL.size();i++){
            var floor=base.offset((i%3-1)*10,-1,i/3*16-24);var egg=new ItemStack(Birds.ALL.get(i).egg().get());p.setItemInHand(InteractionHand.MAIN_HAND,egg);
            require(egg.useOn(new UseOnContext(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(floor).add(0,.5,0),Direction.UP,floor,false))).consumesAction(),"Real flock egg must spawn");
        }
        p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);s.tickRateManager().setTickRate(80);
    }
    private static void advance(Minecraft mc){
        if(base==null || done)return;
        var level=mc.getSingleplayerServer().overworld();long elapsed=level.getGameTime()-startTime;
        require(elapsed<8000,"All lifecycle cases must finish");
        if(cases.isEmpty() && elapsed>=30){
            for(var entry:Birds.ALL){
                var birds=level.getEntitiesOfClass(SmallBird.class,new AABB(base).inflate(100,256,100),b -> b.kind()==entry.kind());
                require(birds.size()>=4 && birds.size()<=6,"Egg pack 4–6: "+entry.kind());
                require(PortQaBridge.habitats(level,entry.type().get())>0,"Native habitat spawns present: "+entry.kind());
                cases.add(new Case(birds));
            }
            ids=Set.copyOf(cases.stream().flatMap(c -> c.birds.stream()).map(Entity::getUUID).toList());
        }
        for(var c:cases){
            for(var b:c.birds)require(b.isAlive() && b.getHealth()==6,"Healthy birds through flight/landing");
            if(c.phase==0){
                if(c.birds.stream().allMatch(b -> b.onGround() && b.isGroundActivity()))c.initialRest=true;
                // Flightless flocks skip the climb: after resting they move straight on to a relocation on foot.
                if(c.initialRest && !c.birds.getFirst().kind().flies()){PortQaBridge.expire(c.birds.getFirst().flockLeader());c.phase=1;}
                else if(c.birds.stream().allMatch(b -> !b.isGroundActivity() && b.getY()>base.getY()+b.kind().minFlightHeight-6)){
                    require(c.initialRest,"Initial resting phase");PortQaBridge.expire(c.birds.getFirst().flockLeader());c.phase=1;
                }
            }else if(c.phase==1 && c.birds.stream().allMatch(b -> b.onGround() && b.getNavigation() instanceof GroundPathNavigation)){
                c.phase=2;c.since=level.getGameTime();for(var b:c.birds)c.positions.put(b.getUUID(),b.position());
                require(PortQaBridge.persistence(c.birds.getFirst()),"Saved ground phase restores");
            }else if(c.phase==2){
                c.samples++;
                for(var b:c.birds){
                    require(b.isGroundActivity() && !b.isNoGravity(),"Ground navigation and gravity");
                    var previous=c.positions.put(b.getUUID(),b.position());if(previous!=null)c.walked+=b.position().subtract(previous).horizontalDistance();
                    if(b.groundPeck(1)>.2)c.pecks++;
                }
                // A small flock can spend the whole first window walking, so give it longer to stop and peck.
                long rested=level.getGameTime()-c.since;if(rested>=(c.pecks>0?180:360)){
                    require(c.walked>1 && c.pecks>0,"Ground walking and pecking: "+c.birds.getFirst().kind()+" walked="+c.walked+" pecks="+c.pecks+" samples="+c.samples);
                    var leader=c.birds.getFirst().flockLeader();
                    if(c.birds.getFirst().kind()==BirdKind.GROVE_FINCH)PortQaBridge.alarm(c.birds.stream().filter(b -> b!=leader).findFirst().orElseThrow());
                    else PortQaBridge.expire(leader);
                    c.phase=3;c.since=level.getGameTime();for(var b:c.birds)c.positions.put(b.getUUID(),b.position());
                }
            }else if(c.phase==3 && !c.birds.getFirst().kind().flies()){
                // A relocation keeps penguins grounded and together while the flock waddles to its new spot.
                for(var b:c.birds)require(b.isGroundActivity() && !b.isFlying(),"Flightless birds stay on foot");
                double moved=c.birds.stream().mapToDouble(b -> b.position().subtract(c.positions.get(b.getUUID())).horizontalDistance()).average().orElse(0);
                if(moved>3 && c.birds.stream().allMatch(b -> b.distanceToSqr(b.flockLeader())<256)){
                    c.phase=4;LogUtils.getLogger().info("PORT QA cycle PASS: {}, members={}, walked={}, pecks={}, relocated={}",c.birds.getFirst().kind(),c.birds.size(),c.walked,c.pecks,moved);
                }
            }else if(c.phase==3 && c.birds.stream().allMatch(b -> !b.isGroundActivity() && b.getY()>base.getY()+b.kind().minFlightHeight-6 && b.distanceToSqr(b.flockLeader())<256)){
                c.phase=4;LogUtils.getLogger().info("PORT QA cycle PASS: {}, members={}, walked={}, pecks={}",c.birds.getFirst().kind(),c.birds.size(),c.walked,c.pecks);
            }
        }
        if(++callbacks%160==0)LogUtils.getLogger().info("PORT QA progress: ticks={} phases={}",elapsed,cases.stream().map(c -> c.phase).toList());
        if(cases.size()==Birds.ALL.size() && cases.stream().allMatch(c -> c.phase==4)){
            done=true;level.getServer().tickRateManager().setTickRate(20);LogUtils.getLogger().info("PORT QA server PASS: all egg flocks, habitats, ground/air cycles, pecking, persistence and alarm in {} ticks",elapsed);
        }
    }
    private static void require(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
}
