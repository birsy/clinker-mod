package birsy.clinker.common.world.level.gen.content.worldfeature.placement;

import birsy.clinker.common.world.level.gen.system.metachunk.MetaChunkPos;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeature;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeaturePlacement;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeaturePlacementContext;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.SimpleWeightedRandomList;
import net.minecraft.util.random.WeightedEntry;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

public abstract class MultiTryWorldFeaturePlacement extends WorldFeaturePlacement {
    private final List<SimpleWeightedRandomList<Supplier<WorldFeature.Type<?,?>>>> types;

    @SafeVarargs
    public MultiTryWorldFeaturePlacement(int depth, SimpleWeightedRandomList<Supplier<WorldFeature.Type<?,?>>>... types) {
        super(depth);
        this.types = List.of(types);
    }

    protected void attemptPlacementAt(int x, int z, MetaChunkPos pos, RandomSource random, WorldFeaturePlacementContext ctx, Consumer<WorldFeature<?,?>> collector) {
        // try from each factory and use the first one that works
        // handles like wrong biomes etc
        for (SimpleWeightedRandomList<Supplier<WorldFeature.Type<?,?>>> typeList : types) {
            Optional<Supplier<WorldFeature.Type<?,?>>> factory = typeList.getRandomValue(random);
            if (factory.isEmpty()) continue;

            Optional<WorldFeature<?,?>> worldFeature = (Optional<WorldFeature<?, ?>>) factory.get().get().create(x, z, pos, random, ctx);
            if (worldFeature.isEmpty()) continue;

            collector.accept(worldFeature.get());
            return;
        }
    }

    @Override
    public void collectPossibleTypes(Consumer<WorldFeature.Type<?,?>> collector) {
        for (SimpleWeightedRandomList<Supplier<WorldFeature.Type<?,?>>> typeList : types)
            for (WeightedEntry.Wrapper<Supplier<WorldFeature.Type<?,?>>> type : typeList.items)
                collector.accept(type.data().get());
    }
}
