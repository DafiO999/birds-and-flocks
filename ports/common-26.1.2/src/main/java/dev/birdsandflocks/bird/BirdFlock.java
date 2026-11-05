package dev.birdsandflocks.bird;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;

/** Local social memory: no global flock registry, forced chunks or cross-species leaders. */
final class BirdFlock {
    static final int MIN_SPAWN=4,MAX_SPAWN=6;
    private final SmallBird bird;
    private SmallBird leader;
    private List<SmallBird> neighbors=List.of();
    private int scan;

    BirdFlock(SmallBird bird){this.bird=bird;}
    static boolean social(SmallBird bird){return bird.isAlive() && !bird.isRemoved() && !bird.isNoAi() && !bird.isLeashed() && !bird.isPassenger();}
    private boolean nearby(SmallBird other) {
        return other!=null && other.level()==bird.level() && other.kind()==bird.kind() && social(other)
            && other.position().subtract(bird.position()).horizontalDistanceSqr()<=64*64 && Math.abs(other.getY()-bird.getY())<=112;
    }
    SmallBird leader(){return nearby(leader)?leader:bird;}
    void join(SmallBird leader){this.leader=leader;scan=20;}
    void tick() {
        if(!social(bird)){leader=null;neighbors=List.of();return;}
        if(--scan>0 && nearby(leader))return;
        scan=20;
        neighbors=bird.level().getEntitiesOfClass(SmallBird.class,bird.getBoundingBox().inflate(48,96,48),other ->
            other.kind()==bird.kind() && social(other) && other.position().subtract(bird.position()).horizontalDistanceSqr()<=48*48);
        leader=neighbors.stream().min(Comparator.comparing(SmallBird::getUUID)).orElse(bird);
    }
    Vec3 separation() {
        var push=Vec3.ZERO;
        for(var other:neighbors)if(other!=bird && nearby(other)) {
            var delta=bird.position().subtract(other.position());double distance=delta.length();
            if(distance>.01 && distance<2.5)push=push.add(delta.scale((2.5-distance)/(distance*2.5)));
        }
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
