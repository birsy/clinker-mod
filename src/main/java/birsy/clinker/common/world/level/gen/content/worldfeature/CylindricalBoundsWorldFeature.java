package birsy.clinker.common.world.level.gen.content.worldfeature;

import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeature;

public abstract class CylindricalBoundsWorldFeature<W extends CylindricalBoundsWorldFeature<W,T>, T extends WorldFeature.Type<W,T>>
        extends WorldFeature<W,T> {
    protected final int radius, sqrRadius, boundsOffset;

    protected CylindricalBoundsWorldFeature(int depth, int centerX, int centerY, int centerZ, int radius, int boundsOffset) {
        super(depth, centerX, centerY, centerZ);
        this.radius = radius;
        this.sqrRadius = radius * radius;
        this.boundsOffset = boundsOffset;
    }

    @Override
    public boolean within(int minX, int minZ, int maxX, int maxZ) {
        int nearestX = Math.max(Math.max(minX - centerX, centerX - maxX), 0),
            nearestZ = Math.max(Math.max(minZ - centerZ, centerZ - maxZ), 0);
        int dx = Math.max(nearestX - boundsOffset - 1, 0),
            dz = Math.max(nearestZ - boundsOffset - 1, 0);
        return dx * dx + dz * dz <= sqrRadius;
    }
}
