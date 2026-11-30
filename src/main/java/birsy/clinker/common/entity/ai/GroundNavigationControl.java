package birsy.clinker.common.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.tslat.smartbrainlib.api.core.navigation.MultiFluidSmoothGroundNavigation;

public class GroundNavigationControl extends MultiFluidSmoothGroundNavigation {
    private Path lastBuiltPath;
    private Vec3[] nodePositions;
    private double[] arcLengthAtNode;
    private int currentSegmentIndex;
    private double pathProgress;

    public GroundNavigationControl(Mob mob, Level level) {
        super(mob, level);
    }

    @Override
    protected void followThePath() {
        Path currentPath = this.path;
        if (currentPath == null) return;
        if (currentPath != lastBuiltPath) rebuildPathCache(currentPath);

        Vec3 mobPosition = this.getTempMobPos();
        updatePathProgress(mobPosition);

        // the target is the first node that is still ahead of us along the path
        int nodeCount = currentPath.getNodeCount();
        int targetNodeIndex = currentPath.getNextNodeIndex();
        while (targetNodeIndex < nodeCount - 1 && arcLengthAtNode[targetNodeIndex] <= pathProgress + 0.01)
            targetNodeIndex++;

        this.maxDistanceToWaypoint = this.mob.getBbWidth() > 0.75F ? this.mob.getBbWidth() / 2.0F : 0.75F - this.mob.getBbWidth() / 2.0F;
        if (targetNodeIndex < nodeCount) {
            BlockPos targetNodePos = currentPath.getNode(targetNodeIndex).asBlockPos();
            boolean closeEnoughOnX = Math.abs(this.mob.getX() - (targetNodePos.getX() + 0.5)) <= this.maxDistanceToWaypoint;
            boolean closeEnoughOnZ = Math.abs(this.mob.getZ() - (targetNodePos.getZ() + 0.5)) <= this.maxDistanceToWaypoint;
            boolean closeEnoughOnY = Math.abs(this.mob.getY() - targetNodePos.getY()) < 1.0;
            if (closeEnoughOnX && closeEnoughOnZ && closeEnoughOnY) targetNodeIndex++;
        }

        // dont move backwards...
        currentPath.setNextNodeIndex(Math.max(targetNodeIndex, currentPath.getNextNodeIndex()));
        this.doStuckDetection(mobPosition);
    }

    private void rebuildPathCache(Path path) {
        int nodeCount = path.getNodeCount();
        nodePositions = new Vec3[nodeCount];
        arcLengthAtNode = new double[nodeCount];

        for (int nodeIndex = 0; nodeIndex < nodeCount; nodeIndex++) {
            nodePositions[nodeIndex] = path.getEntityPosAtNode(this.mob, nodeIndex);
            if (nodeIndex == 0) continue;
            double segmentLength = nodePositions[nodeIndex].distanceTo(nodePositions[nodeIndex - 1]);
            arcLengthAtNode[nodeIndex] = arcLengthAtNode[nodeIndex - 1] + segmentLength;
        }

        lastBuiltPath = path;
        currentSegmentIndex = 0;
        pathProgress = 0;
    }

    private void updatePathProgress(Vec3 mobPosition) {
        int nodeCount = nodePositions.length;
        if (nodeCount < 2) return;

        int firstSegmentToSearch = currentSegmentIndex;
        int lastSegmentToSearch = Math.min(nodeCount - 2, currentSegmentIndex + 6);

        double closestDistanceSqr = Double.MAX_VALUE;
        int closestSegmentIndex = currentSegmentIndex;
        double closestArcLength = pathProgress;

        for (int segmentIndex = firstSegmentToSearch; segmentIndex <= lastSegmentToSearch; segmentIndex++) {
            Vec3 segmentStart = nodePositions[segmentIndex];
            Vec3 segmentVector = nodePositions[segmentIndex + 1].subtract(segmentStart);
            double segmentLengthSqr = segmentVector.lengthSqr();

            double projectionFraction = segmentLengthSqr < 1e-9
                    ? 0
                    : Mth.clamp(mobPosition.subtract(segmentStart).dot(segmentVector) / segmentLengthSqr, 0, 1);
            Vec3 closestPointOnSegment = segmentStart.add(segmentVector.scale(projectionFraction));

            double offsetX = mobPosition.x - closestPointOnSegment.x,
                   offsetY = (mobPosition.y - closestPointOnSegment.y) * 2,
                   offsetZ = mobPosition.z - closestPointOnSegment.z;
            double weightedDistanceSqr = offsetX * offsetX + offsetY * offsetY + offsetZ * offsetZ;

            if (weightedDistanceSqr < closestDistanceSqr) {
                closestDistanceSqr = weightedDistanceSqr;
                closestSegmentIndex = segmentIndex;
                closestArcLength = arcLengthAtNode[segmentIndex] + projectionFraction * Math.sqrt(segmentLengthSqr);
            }
        }

        currentSegmentIndex = closestSegmentIndex;
        pathProgress = Math.max(pathProgress, closestArcLength);
    }
}
