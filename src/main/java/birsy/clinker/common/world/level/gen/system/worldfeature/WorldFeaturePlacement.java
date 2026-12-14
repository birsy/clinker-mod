package birsy.clinker.common.world.level.gen.system.worldfeature;

import birsy.clinker.common.world.level.gen.system.metachunk.MetaChunkPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;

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

    public abstract void place(MetaChunkPos pos, PositionalRandomFactory randomFactory, WorldFeaturePlacementContext context, Consumer<WorldFeature<?,?>> collector);
    public abstract void collectPossibleTypes(Consumer<WorldFeature.Type<?,?>> collector);
}
