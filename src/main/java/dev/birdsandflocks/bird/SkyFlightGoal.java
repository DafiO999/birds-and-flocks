package dev.birdsandflocks.bird;

import java.util.ArrayList;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/** Persistent sky cruising, reached through short paths within the normal flight navigator's range. */
final class SkyFlightGoal extends Goal {
    private final SmallBird bird;
    private Vec3 center,destination;
    private Path path;
    private double angle,radius;
    private int height,retry;
    private boolean low;

    SkyFlightGoal(SmallBird bird) {this.bird=bird;setFlags(EnumSet.of(Flag.MOVE));}

    private boolean allowed() {
        return bird.kind().flies() && !bird.isGroundActivity() && !bird.level().dimensionType().hasCeiling() && !bird.isPassenger()
            && !bird.isLeashed() && !bird.unsafeLiquid();
    }

    @Override public boolean canUse() {
        if(retry>0){retry--;return false;}
        if(!allowed())return false;
        var arrival=bird.activity().arrival();
        boolean lost=arrival!=null?center!=arrival:center==null || bird.position().subtract(center).horizontalDistanceSqr()>48*48;
        if(lost || low!=bird.activity().low()) {
            center=arrival!=null?arrival:bird.position();low=bird.activity().low();angle=bird.getRandom().nextDouble()*Math.PI*2;destination=null;
            radius=16+bird.getRandom().nextDouble()*6;
            height=bird.cruiseFloor()+bird.getRandom().nextInt(bird.cruiseCeiling()-bird.cruiseFloor()+1);
        }
        if(destination==null || bird.position().subtract(destination).horizontalDistanceSqr()<16) {
            angle+=.45+bird.getRandom().nextDouble()*.2;
            double arcRadius=radius+Math.sin(angle*.5)*2;
            destination=new Vec3(center.x+Math.cos(angle)*arcRadius,0,center.z+Math.sin(angle)*arcRadius);
        }
        var level=bird.level();var current=bird.blockPosition();var end=BlockPos.containing(destination);
        // Height queries and the navigator's search region must stay in loaded chunks.
        if(!level.hasChunkAt(end) || !level.hasChunkAt(BlockPos.containing(center))
            || !canPlan(bird)) {
            retry=20;destination=null;return false;
        }
        int surface=Math.max(level.getHeight(Heightmap.Types.MOTION_BLOCKING,current.getX(),current.getZ()),
            Math.max(level.getHeight(Heightmap.Types.MOTION_BLOCKING,end.getX(),end.getZ()),
                level.getHeight(Heightmap.Types.MOTION_BLOCKING,Mth.floor(center.x),Mth.floor(center.z))));
        double cruise=Mth.clamp(height+Math.sin(angle*.75)*2,bird.cruiseFloor(),bird.cruiseCeiling());
        double y=Mth.clamp(surface+cruise,level.getMinBuildHeight()+2,level.getMaxBuildHeight()-4);
        destination=new Vec3(destination.x,y,destination.z);
        path=planPath(bird,destination);
        if(path==null) {
            // Let ordinary local flight search for an exit from shelter before trying the sky again.
            destination=null;retry=20;return false;
        }
        return true;
    }

    @Override public boolean canContinueToUse(){return allowed() && !bird.getNavigation().isDone();}
    @Override public void start(){bird.getNavigation().moveTo(path,1);}
    @Override public void stop(){bird.getNavigation().stop();}

    static boolean canPlan(SmallBird bird) {
        var pos=bird.blockPosition();
        int radius=Mth.ceil(bird.getAttributeValue(Attributes.FOLLOW_RANGE))+8;
        return bird.level().hasChunksAt(pos.offset(-radius,0,-radius),pos.offset(radius,0,radius));
    }
    static Path pathToward(SmallBird bird,Vec3 destination){return canPlan(bird)?planPath(bird,destination):null;}
    /** For callers that have already passed {@link #canPlan} in this tick. */
    static Path planPath(SmallBird bird,Vec3 destination) {
        var offset=destination.subtract(bird.position());
        double scale=Math.min(1,8/Math.max(1,offset.horizontalDistance()));
        // Gain height along the circuit instead of aiming nearly straight up at the final sky band.
        var waypoint=bird.position().add(offset.x*scale,Mth.clamp(offset.y,-4,4),offset.z*scale);
        var end=BlockPos.containing(waypoint);var straight=openSkyPath(bird,end);if(straight!=null)return straight;
        var path=bird.getNavigation().createPath(end,0);
        return path!=null && path.canReach() && path.getNodeCount()>1?path:null;
    }
    /** Most of a flight has nothing in its way, where searching around obstacles is wasted work. */
    private static Path openSkyPath(SmallBird bird,BlockPos end) {
        // Start at the nearest height like the flight navigator, or a bird just under a block edge dips a whole block.
        var level=bird.level();var start=BlockPos.containing(bird.getX(),bird.getY()+.5,bird.getZ());
        int dx=end.getX()-start.getX(),dy=end.getY()-start.getY(),dz=end.getZ()-start.getZ();
        int steps=Math.max(Math.abs(dx),Math.max(Math.abs(dy),Math.abs(dz)));if(steps==0)return null;
        // One spare block on every side covers the bird's own width and its curved turns.
        int bottom=level.getSectionIndex(Math.min(start.getY(),end.getY())-1),top=level.getSectionIndex(Math.max(start.getY(),end.getY())+1);
        boolean clear=true;
        for(int x=Math.min(start.getX(),end.getX())-1>>4;x<=Math.max(start.getX(),end.getX())+1>>4;x++)
            for(int z=Math.min(start.getZ(),end.getZ())-1>>4;z<=Math.max(start.getZ(),end.getZ())+1>>4;z++) {
                var chunk=level.getChunk(x,z);if(bottom<0 || top>=chunk.getSectionsCount())return null;
                for(int section=bottom;section<=top && clear;section++)clear=chunk.getSection(section).hasOnlyAir();
            }
        // Low flights share their sections with the ground and trees, so ask whether they pass above all of it.
        if(!clear)for(int x=Math.min(start.getX(),end.getX())-1;x<=Math.max(start.getX(),end.getX())+1;x++)
            for(int z=Math.min(start.getZ(),end.getZ())-1;z<=Math.max(start.getZ(),end.getZ())+1;z++)
                if(level.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z)>Math.min(start.getY(),end.getY())-1)return null;
        var nodes=new ArrayList<Node>(steps+1);
        for(int i=0;i<=steps;i++) {
            double part=i/(double)steps;
            var node=new Node(start.getX()+(int)Math.round(dx*part),start.getY()+(int)Math.round(dy*part),start.getZ()+(int)Math.round(dz*part));
            node.type=PathType.OPEN;nodes.add(node);
        }
        return new Path(nodes,end,true);
    }
}
