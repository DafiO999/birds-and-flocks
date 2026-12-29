package dev.birdsandflocks.bird;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;

/** Local social memory: no global flock registry, forced chunks or cross-species leaders. */
final class BirdFlock {
    static final int MIN_SPAWN=4,MAX_SPAWN=6;
    /** Flocks that meet join up only while they stay this small together. */
    private static final int MAX_FLOCK=8;
    /** Fewer birds than this are strays, and they are given this many ticks to find company. */
    static final int MIN_FLOCK=3;
    private static final int STRAY_TICKS=400;
    private final SmallBird bird;
    private SmallBird leader;
    private List<SmallBird> neighbors=List.of();
    /** Birds that joined this one; those that left since are dropped when the flock is counted. */
    private final List<SmallBird> followers=new ArrayList<>();
    private int scan,alone;

    BirdFlock(SmallBird bird){this.bird=bird;}
    static boolean social(SmallBird bird){return bird.isAlive() && !bird.isRemoved() && !bird.isNoAi() && !bird.isLeashed() && !bird.isPassenger();}
    private boolean nearby(SmallBird other) {
        return other!=null && other.level()==bird.level() && other.kind()==bird.kind() && social(other)
            && horizontalDistanceSqr(other)<=64*64 && Math.abs(other.getY()-bird.getY())<=112;
    }
    private double horizontalDistanceSqr(SmallBird other) {
        double dx=other.getX()-bird.getX(),dz=other.getZ()-bird.getZ();return dx*dx+dz*dz;
    }
    SmallBird leader(){return nearby(leader)?leader:bird;}
    boolean stray(){return alone>=STRAY_TICKS;}
    void join(SmallBird leader) {
        this.leader=leader;scan=20;
        if(leader!=bird && !leader.flock().followers.contains(bird))leader.flock().followers.add(bird);
    }
    private int size(){followers.removeIf(other -> other.flockLeader()!=bird || !social(other));return followers.size()+1;}
    void tick() {
        if(!social(bird)){leader=null;neighbors=List.of();return;}
        if(--scan>0 && nearby(leader))return;
        neighbors=bird.level().getEntitiesOfClass(SmallBird.class,bird.getBoundingBox().inflate(48,96,48),other ->
            other.kind()==bird.kind() && social(other) && horizontalDistanceSqr(other)<=48*48);
        var current=leader();int own=current.flock().size();var best=current.flock().leader();
        for(var other:neighbors) {
            var candidate=other.flock().leader();
            // Only a bird that leads itself can take others in, so everyone ends up behind the same one.
            if(candidate.flock().leader()==candidate && nearby(candidate) && candidate.getUUID().compareTo(best.getUUID())<0
                && candidate!=best && candidate.flock().size()+own<=MAX_FLOCK)best=candidate;
        }
        alone=best==current && own<MIN_FLOCK?alone+20:0;
        join(best);
    }
    Vec3 separation() {
        double x=0,y=0,z=0;
        for(var other:neighbors)if(other!=bird && nearby(other)) {
            double dx=bird.getX()-other.getX(),dy=bird.getY()-other.getY(),dz=bird.getZ()-other.getZ();
            double distance=Math.sqrt(dx*dx+dy*dy+dz*dz);
            if(distance>.01 && distance<2.5){double scale=(2.5-distance)/(distance*2.5);x+=dx*scale;y+=dy*scale;z+=dz*scale;}
        }
        var push=new Vec3(x,y,z);
        return push.lengthSqr()>4?push.normalize().scale(2):push;
    }
    static final class SpawnData implements SpawnGroupData {
        private final List<SmallBird> members=new ArrayList<>();
        void add(SmallBird bird) {
            members.add(bird);var leader=members.stream().min(Comparator.comparing(SmallBird::getUUID)).orElseThrow();
            for(var member:members)member.flock().join(leader);
        }
    }
    static void companions(SmallBird source,int count) {
        if(!(source.level() instanceof ServerLevel level))return;
        var data=new SpawnData();data.add(source);
        for(int i=0;i<count;i++)for(int attempt=0;attempt<12;attempt++) {
            double angle=(i+attempt*.37)*Math.PI*2/Math.max(1,count),radius=2+attempt*.2;
            var mate=(SmallBird)source.getType().create(level,EntitySpawnReason.MOB_SUMMONED);
            if(mate==null)return;
            mate.snapTo(source.getX()+Math.cos(angle)*radius,source.getY()+.15,source.getZ()+Math.sin(angle)*radius,source.getYRot(),0);
            if(!level.hasChunkAt(mate.blockPosition()) || !level.getWorldBorder().isWithinBounds(mate.blockPosition()) || !level.noCollision(mate))continue;
            mate.finalizeSpawn(level,level.getCurrentDifficultyAt(mate.blockPosition()),EntitySpawnReason.MOB_SUMMONED,data);
            level.addFreshEntity(mate);break;
        }
    }
}
