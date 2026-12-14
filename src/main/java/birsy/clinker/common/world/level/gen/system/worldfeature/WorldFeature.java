package birsy.clinker.common.world.level.gen.system.worldfeature;

import birsy.clinker.common.world.level.gen.system.metachunk.MetaChunkPos;
import birsy.clinker.core.registry.ClinkerRegistries;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

public abstract class WorldFeature<W extends WorldFeature<W,T>, T extends WorldFeature.Type<W,T>> {
    public final int depth;
    public final int centerX, centerY, centerZ;

    protected WorldFeature(int depth, int centerX, int centerY, int centerZ) {
        this.depth = depth;
        this.centerX = centerX;
        this.centerY = centerY;
        this.centerZ = centerZ;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof WorldFeature<?,?> that)) return false;
        return depth == that.depth && centerX == that.centerX && centerY == that.centerY && centerZ == that.centerZ && Objects.equals(type(), that.type());
    }

    @Override
    public int hashCode() {
        return Objects.hash(type(), depth, centerX, centerY, centerZ);
    }

    // might remove this
    public void collectCollisionBoundingBoxes(Consumer<BoundingBox> collector) {}

    public abstract boolean within(int minX, int minZ, int maxX, int maxZ);

    public abstract T type();

    public static abstract class Type<W extends WorldFeature<W,T>, T extends WorldFeature.Type<W,T>> {
        private final Holder.Reference<Type<?,?>> builtInRegistryHolder = ClinkerRegistries.WORLD_FEATURE_REGISTRY.createIntrusiveHolder(this);
        public final int priority;

        public Type(int priority) {
            this.priority = priority;
        }

        public abstract Optional<W> create(int centerX, int centerZ, MetaChunkPos metaChunk, RandomSource random, WorldFeaturePlacementContext ctx);

        // defaults: NOTHING!
        public void collectPossibleBiomes(Consumer<ResourceKey<Biome>> collector) {}

        @Override
        public final boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            Type<?,?> other = (Type<?,?>) o;
            return builtInRegistryHolder.equals(other.builtInRegistryHolder);
        }
        @Override
        public final int hashCode() {
            return Objects.hashCode(builtInRegistryHolder.hashCode());
        }
    }
}
