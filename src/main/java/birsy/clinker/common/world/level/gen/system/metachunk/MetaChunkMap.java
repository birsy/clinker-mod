package birsy.clinker.common.world.level.gen.system.metachunk;

import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeature;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeaturePlacement;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeaturePlacementContext;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeatureSet;
import birsy.clinker.core.registry.ClinkerRegistries;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.google.common.collect.ImmutableMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.*;
import java.util.function.Consumer;

public class MetaChunkMap {
    public static final int MAX_DEPTH_EXCLUSIVE = 16;
    private final int maxUsedDepth;
    private final ObjectArrayList<WorldFeaturePlacement>[] placementsByDepth;
    private final ImmutableMap<WorldFeaturePlacement, PositionalRandomFactory> placementRandomFactories;
    private final Cache<Long, MetaChunk>[] metaChunkCache;

    public MetaChunkMap(RandomState randomState) {
        int[] maxDepth = {0};

        ImmutableMap.Builder<WorldFeaturePlacement, PositionalRandomFactory> placementRandomFactories =
                ImmutableMap.builderWithExpectedSize(ClinkerRegistries.WORLD_FEATURE_PLACEMENT_REGISTRY.size());

        this.placementsByDepth = new ObjectArrayList[MAX_DEPTH_EXCLUSIVE];
        for (int i = 0; i < this.placementsByDepth.length; i++)
            this.placementsByDepth[i] = new ObjectArrayList<>();

        ClinkerRegistries.WORLD_FEATURE_PLACEMENT_REGISTRY.entrySet().forEach(entry -> {
            WorldFeaturePlacement placement = entry.getValue();
            ResourceKey<WorldFeaturePlacement> key = entry.getKey();

            if (placement.depth >= 0 && placement.depth < MAX_DEPTH_EXCLUSIVE) this.placementsByDepth[placement.depth].add(placement);
            else throw new RuntimeException("world feature placement " + key.location() + " has invalid depth! Must be greater than or equal to 0 and less than " + MAX_DEPTH_EXCLUSIVE);

            maxDepth[0] = Math.max(maxDepth[0], placement.depth);
            placementRandomFactories.put(placement, randomState.getOrCreateRandomFactory(key.location()));
        });

        this.maxUsedDepth = maxDepth[0];
        this.placementRandomFactories = placementRandomFactories.build();

        this.metaChunkCache = new Cache[MAX_DEPTH_EXCLUSIVE];
        for (int i = 0; i < this.metaChunkCache.length; i++) {
            this.metaChunkCache[i] = Caffeine.newBuilder()
                    .maximumSize(512)
                    .executor(Runnable::run)
                    .build();
        }
    }

    void generateWorldFeatures(MetaChunkPos pos, WorldFeaturePlacementContext ctx, Consumer<WorldFeature<?,?>> collector) {
        List<WorldFeaturePlacement> placements = this.placementsByDepth[pos.depth()];
        for (WorldFeaturePlacement placement : placements) {
            placement.place(pos, placementRandomFactories.get(placement), ctx, collector);
        }
    }

    public MetaChunk getOrCreateMetaChunk(int metaChunkX, int metaChunkZ, int depth, WorldFeaturePlacementContext ctx) {
        return metaChunkCache[depth].get(MetaChunkPos.key(metaChunkX, metaChunkZ, depth), k -> {
            MetaChunkPos pos = new MetaChunkPos(metaChunkX, metaChunkZ, depth);
            Set<WorldFeature<?,?>> features = new HashSet<>(16);

            if (pos.depth() < maxUsedDepth) {
                int parentX = Math.floorDiv(pos.x(), 2),
                    parentZ = Math.floorDiv(pos.z(), 2);
                for (int dX = -1; dX <= 1; dX++) {
                    for (int dZ = -1; dZ <= 1; dZ++) {
                        MetaChunk parent = getOrCreateMetaChunk(parentX + dX, parentZ + dZ, pos.depth() + 1, ctx);
                        for (WorldFeature<?,?> feature : parent.worldFeatures)
                            if (feature.within(pos.minX(), pos.minZ(), pos.maxX(), pos.maxZ())) features.add(feature);
                    }
                }
            }
            generateWorldFeatures(pos, ctx, features::add);
            return new MetaChunk(pos, features);
        });
    }

    public Optional<BlockPos> findNearestWorldFeature(WorldFeature.Type<?,?> type, int x, int y, int z, int searchRadius, WorldFeaturePlacementContext ctx) {
        List<WorldFeaturePlacement> placements = Arrays.stream(this.placementsByDepth)
                .<WorldFeaturePlacement>mapMulti(ObjectArrayList::forEach)
                .filter(placement -> {
                    Set<WorldFeature.Type> set = new HashSet<>();
                    placement.collectPossibleTypes(set::add);
                    return set.contains(type);
                }).toList();
        if (placements.isEmpty()) return Optional.empty();

        BlockPos winningPos = null;
        double winningSqrDist = Double.POSITIVE_INFINITY;
        int radius = searchRadius;
        for (WorldFeaturePlacement placement : placements) {
            Optional<BlockPos> result = placement.findNearestOfType(type, x, y, z, radius, placementRandomFactories.get(placement), ctx);
            if (result.isEmpty()) continue;

            BlockPos pos = result.get();
            double sqrDist = pos.distToCenterSqr(x, y, z);
            if (sqrDist < winningSqrDist) {
                winningPos = pos;
                winningSqrDist = sqrDist;
                // once we have a winner, other placements only need to beat it
                radius = (int) Math.ceil(Math.sqrt(winningSqrDist));
            }
        }

        return Optional.ofNullable(winningPos);
    }

    public WorldFeatureSet getWorldFeatures(int blockX, int blockZ, WorldFeaturePlacementContext ctx) {
        return getOrCreateMetaChunk(MetaChunkPos.toMetaChunkCoord(blockX, 0), MetaChunkPos.toMetaChunkCoord(blockZ, 0), 0, ctx)
                .compiledWorldFeatures.get();
    }
}
