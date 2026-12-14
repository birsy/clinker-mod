package birsy.clinker.common.world.level.gen.system.worldfeature;

import birsy.clinker.common.world.level.gen.system.metachunk.MetaChunkPos;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;

import java.util.Optional;
import java.util.function.Consumer;

public abstract class WorldFeaturePlacement {
    // metachunk sizes:
    // depth  |  size (blocks)
    //   0         16
    //   1         32
    //   2         64
    //   3         128
    //   4         256
    //   5         512
    //   6         1024
    //   7         2048
    //   8         4096
    public final int depth;

    public WorldFeaturePlacement(int depth) {
        this.depth = depth;
    }

    public abstract void place(MetaChunkPos pos, PositionalRandomFactory randomFactory, WorldFeaturePlacementContext ctx, Consumer<WorldFeature<?,?>> collector);
    public abstract void collectPossibleTypes(Consumer<WorldFeature.Type<?,?>> collector);

    public Optional<BlockPos> findNearestOfType(WorldFeature.Type<?,?> type, int x, int y, int z, int searchRadius, PositionalRandomFactory randomFactory, WorldFeaturePlacementContext ctx) {
        final int size = MetaChunkPos.sizeForDepth(this.depth);
        final int originX = Math.floorDiv(x, size), originZ = Math.floorDiv(z, size);

        WorldFeature<?,?>[] winner = {null};
        double[] winningSqrDist = {Double.POSITIVE_INFINITY};

        Consumer<WorldFeature<?,?>> collector = feature -> {
            if (!feature.type().equals(type)) return;
            double sqrDist = Mth.lengthSquared(feature.centerX - x, feature.centerY - y, feature.centerZ - z);
            if (sqrDist < winningSqrDist[0]) {
                winningSqrDist[0] = sqrDist;
                winner[0] = feature;
            }
        };

        for (int ring = 0; ; ring++) {
            double ringMin = Math.max(0, ring - 1) * (double) size;

            double limit = Math.min(searchRadius, Math.sqrt(winningSqrDist[0]));
            if (ringMin > limit) break;

            for (int dX = -ring; dX <= ring; dX++) {
                int step = (Math.abs(dX) == ring) ? 1 : Math.max(1, 2 * ring);
                for (int dZ = -ring; dZ <= ring; dZ += step) {
                    MetaChunkPos pos = new MetaChunkPos(originX + dX, originZ + dZ, this.depth);
                    this.place(pos, randomFactory, ctx, collector);
                }
            }
        }

        return Optional.ofNullable(winner[0]).map(feature -> new BlockPos(feature.centerX, feature.centerY, feature.centerZ));
    }
}
