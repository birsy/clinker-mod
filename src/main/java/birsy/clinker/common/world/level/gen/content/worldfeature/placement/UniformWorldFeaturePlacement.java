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

public class UniformWorldFeaturePlacement extends MultiTryWorldFeaturePlacement {
    final IntProvider countProvider;

    public UniformWorldFeaturePlacement(int depth, IntProvider count, SimpleWeightedRandomList<Supplier<WorldFeature.Type<?,?>>>... types) {
        super(depth, types);
        this.countProvider = count;
    }

    @Override
    public void place(MetaChunkPos pos, PositionalRandomFactory randomFactory, WorldFeaturePlacementContext ctx, Consumer<WorldFeature<?,?>> types) {
        RandomSource random = randomFactory.at(pos.minX(), pos.depth(), pos.minZ());

        int count = countProvider.sample(random);
        int minX = pos.minX(), maxX = pos.maxX();
        int minZ = pos.minZ(), maxZ = pos.maxZ();

        for (int i = 0; i < count; i++) {
            int x = random.nextIntBetweenInclusive(minX, maxX), z = random.nextIntBetweenInclusive(minZ, maxZ);
            this.attemptPlacementAt(x, z, pos, random, ctx, types);
        }
    }
}
