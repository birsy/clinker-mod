package birsy.clinker.common.world.level.gen.content.worldfeature.placement;

import birsy.clinker.common.world.level.gen.system.metachunk.MetaChunkPos;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeature;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeaturePlacementContext;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.SimpleWeightedRandomList;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;

import java.util.function.Consumer;
import java.util.function.Supplier;

public class JitteredGridWorldFeaturePlacement extends MultiTryWorldFeaturePlacement {
    private final int spacing, separation;
    private final IntProvider countProvider;

    public static JitteredGridWorldFeaturePlacement of(int maxFeatureRadius, int spacing, int separation, IntProvider count,
                                                       SimpleWeightedRandomList<Supplier<WorldFeature.Type<?,?>>>... types) {
        int depth = Math.max(MetaChunkPos.depthForSize(spacing), MetaChunkPos.depthForSize(maxFeatureRadius));
        return new JitteredGridWorldFeaturePlacement(depth, spacing, separation, count, types);
    }

    protected JitteredGridWorldFeaturePlacement(int depth, int spacing, int separation, IntProvider count,
                                                SimpleWeightedRandomList<Supplier<WorldFeature.Type<?,?>>>... types) {
        super(depth, types);
        this.countProvider = count;
        this.spacing = spacing;
        this.separation = separation;
    }

    @Override
    public void place(MetaChunkPos pos, PositionalRandomFactory randomFactory, WorldFeaturePlacementContext ctx, Consumer<WorldFeature<?,?>> collector) {
        int minX = pos.minX(), maxX = pos.maxX();
        int minZ = pos.minZ(), maxZ = pos.maxZ();

        int cellMinX = Math.floorDiv(minX, spacing), cellMaxX = Math.floorDiv(maxX, spacing);
        int cellMinZ = Math.floorDiv(minZ, spacing), cellMaxZ = Math.floorDiv(maxZ, spacing);

        for (int cx = cellMinX; cx <= cellMaxX; cx++) {
            for (int cz = cellMinZ; cz <= cellMaxZ; cz++) {
                RandomSource random = randomFactory.at(cx, pos.depth(), cz);
                int count = countProvider.sample(random);

                for (int i = 0; i < count; i++) {
                    int x = cx * spacing + random.nextInt(spacing - separation + 1),
                        z = cz * spacing + random.nextInt(spacing - separation + 1);
                    if (x < minX || x > maxX || z < minZ || z > maxZ) continue;
                    this.attemptPlacementAt(x, z, pos, random, ctx, collector);
                }
            }
        }
    }
}
