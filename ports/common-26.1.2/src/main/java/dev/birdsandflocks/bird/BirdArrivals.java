package dev.birdsandflocks.bird;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Chooses a species for a place and brings a complete flock there, or nothing at all. */
public final class BirdArrivals {
    private static final int TRIES_PER_BIRD=6;

    /** Draws from the live spawn list, so habitat tags, datapacks and other mods keep their say. Null when no bird fits. */
    static Birds.Entry species(ServerLevel level,BlockPos pos,Predicate<BirdKind> wanted) {
        var entries=new ArrayList<Birds.Entry>();var weights=new ArrayList<Integer>();int total=0;
        var spawns=level.getChunkSource().getGenerator().getMobsAt(level.getBiome(pos),level.structureManager(),MobCategory.CREATURE,pos);
        for(var spawn:spawns.unwrap())for(var entry:Birds.ALL)
            if(entry.type().get()==spawn.value().type() && wanted.test(entry.kind())) {
                int weight=spawn.weight();entries.add(entry);weights.add(weight);total+=weight;
            }
        if(total<=0)return null;
        int roll=level.getRandom().nextInt(total),index=0;
        while((roll-=weights.get(index))>=0)index++;
        return entries.get(index);
    }
    /** A flock standing around a spot, every bird on its own piece of ground. Empty when fewer than four fit. */
    public static List<SmallBird> onGround(ServerLevel level,Birds.Entry species,BlockPos center,int room) {
        var random=level.getRandom();int size=size(level,room);var spots=new ArrayList<Vec3>();
        for(int i=0;i<size*TRIES_PER_BIRD && spots.size()<size;i++) {
            int x=center.getX()+random.nextInt(13)-6,z=center.getZ()+random.nextInt(13)-6;
            if(!awake(level,x,z))continue;
            var pos=new BlockPos(x,level.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z),z);
            if(Math.abs(pos.getY()-center.getY())<=8 && apart(spots,Vec3.atBottomCenterOf(pos))
                && SpawnPlacements.checkSpawnRules(species.type().get(),level,EntitySpawnReason.EVENT,pos,random))spots.add(Vec3.atBottomCenterOf(pos));
        }
        return arrive(level,species,spots,null);
    }
    /** A flock already on the wing above one place and bound for another. Empty when fewer than four fit. */
    public static List<SmallBird> inAir(ServerLevel level,Birds.Entry species,BlockPos entrance,BlockPos home,int room) {
        var random=level.getRandom();int size=size(level,room);var spots=new ArrayList<Vec3>();
        for(int i=0;i<size*TRIES_PER_BIRD && spots.size()<size;i++) {
            int x=entrance.getX()+random.nextInt(13)-6,z=entrance.getZ()+random.nextInt(13)-6;
            if(!awake(level,x,z))continue;
            var spot=new Vec3(x+.5,Math.max(entrance.getY(),level.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z))+BirdKind.LOW_FLIGHT_MIN+2+random.nextInt(5),z+.5);
            if(spot.y<(level.getMaxY()+1)-4 && apart(spots,spot) && level.noCollision(species.type().get().getSpawnAABB(spot.x,spot.y,spot.z)))spots.add(spot);
        }
        return arrive(level,species,spots,Vec3.atBottomCenterOf(home));
    }
    private static int size(ServerLevel level,int room) {
        return BirdFlock.MIN_SPAWN+level.getRandom().nextInt(Math.min(room,BirdFlock.MAX_SPAWN)-BirdFlock.MIN_SPAWN+1);
    }
    private static boolean awake(ServerLevel level,int x,int z) {
        var pos=new BlockPos(x,0,z);
        return level.hasChunkAt(pos) && level.isPositionEntityTicking(pos) && level.getWorldBorder().isWithinBounds(pos);
    }
    private static boolean apart(List<Vec3> spots,Vec3 spot){return spots.stream().noneMatch(other -> other.distanceToSqr(spot)<2.25);}
    private static List<SmallBird> arrive(ServerLevel level,Birds.Entry species,List<Vec3> spots,Vec3 home) {
        if(spots.size()<BirdFlock.MIN_SPAWN)return List.of();
        var flock=new ArrayList<SmallBird>();SpawnGroupData data=null;
        float yaw=home==null?level.getRandom().nextFloat()*360:(float)Math.toDegrees(Math.atan2(home.z-spots.getFirst().z,home.x-spots.getFirst().x))-90;
        for(var spot:spots) {
            var bird=species.type().get().create(level,EntitySpawnReason.EVENT);
            if(bird==null)break;
            bird.snapTo(spot.x,spot.y,spot.z,home==null?level.getRandom().nextFloat()*360:yaw,0);
            data=bird.finalizeSpawn(level,level.getCurrentDifficultyAt(bird.blockPosition()),EntitySpawnReason.EVENT,data);
            bird.activity().joinMidway();if(home!=null)bird.activity().arriveAt(home);
            if(level.addFreshEntity(bird))flock.add(bird);
        }
        return flock;
    }
    private BirdArrivals() {}
}
