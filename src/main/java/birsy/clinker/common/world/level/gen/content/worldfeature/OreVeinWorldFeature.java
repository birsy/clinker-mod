package birsy.clinker.common.world.level.gen.content.worldfeature;

import birsy.clinker.common.world.level.gen.system.metachunk.MetaChunkPos;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeature;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeatureGenerationContext;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeaturePlacementContext;
import birsy.clinker.common.world.level.gen.system.worldfeature.capabilities.ModifiesSurfaceDecoration;
import birsy.clinker.common.world.level.gen.system.sampling.field.InterpolatingFieldResolution;
import birsy.clinker.common.world.level.gen.system.sampling.noise.FNLNoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.DependencyRetriever;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.Synthesizer;
import birsy.clinker.core.registry.ClinkerTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.Supplier;

public class OreVeinWorldFeature extends CylindricalBoundsWorldFeature<OreVeinWorldFeature, OreVeinWorldFeature.Type> implements ModifiesSurfaceDecoration {
    final Supplier<OreVeinWorldFeature.Type> type;
    final Configuration configuration;
    final int minY, maxY;

    protected OreVeinWorldFeature(Supplier<OreVeinWorldFeature.Type> type,
                                  Configuration configuration,
                                  int depth,
                                  int centerX, int centerZ,
                                  int minY, int maxY, int radius) {
        super(depth, centerX, (minY + maxY) / 2, centerZ, radius, 0);
        this.type = type;
        this.configuration = configuration;
        this.minY = minY;
        this.maxY = maxY;
    }

    protected static final float ORE_VEIN_NOISE_FREQUENCY = 1 / 48.0F;
    protected static final Synthesizer ORE_VEIN_TUBES_A = Synthesizer.builder("ore_vein_tubes_a")
            .withNoises(FNLNoiseProvider.create("ore_vein_tubes_a", ORE_VEIN_NOISE_FREQUENCY))
            .build(InterpolatingFieldResolution.COARSE, ctx -> {
                float noise = ctx.noise(0).sample(ctx.x(), ctx.y(), ctx.z()) / ORE_VEIN_NOISE_FREQUENCY;
                return noise * noise;
            });
    protected static final Synthesizer ORE_VEIN_TUBES_B = Synthesizer.builder("ore_vein_tubes_b")
            .withNoises(FNLNoiseProvider.create("ore_vein_tubes_b", ORE_VEIN_NOISE_FREQUENCY))
            .build(InterpolatingFieldResolution.COARSE, ctx -> {
                float noise = ctx.noise(0).sample(ctx.x(), ctx.y(), ctx.z()) / ORE_VEIN_NOISE_FREQUENCY;
                return noise * noise;
            });

    @Override
    public void modifySurfaceDecoration(WorldGenLevel level, ChunkAccess chunk, WorldFeatureGenerationContext worldContext) {
        BlockState ore = configuration.ore.get(), core = configuration.core.get(), filler = configuration.filler == null ? null : configuration.filler.get();
        float veinThickness = configuration.veinThickness();

        ChunkPos chunkPos = worldContext.chunkPos();
        int minX = chunkPos.getMinBlockX(), minZ = chunkPos.getMinBlockZ();
        int minSection = Math.max(chunk.getMinSection(), SectionPos.blockToSectionCoord(minY)),
            maxSection = Math.min(chunk.getMaxSection() - 1, SectionPos.blockToSectionCoord(maxY));

        Synthesizer tubeNoiseSynth = Synthesizer.builder("ore_vein_tube_radius")
                .withDependencies(ORE_VEIN_TUBES_A, ORE_VEIN_TUBES_B)
                .withRange(minY, maxY)
                .withDefaultValue(100)
                .build(InterpolatingFieldResolution.COARSE, ctx -> {
                    float tubeRadius = veinThickness;
                    tubeRadius *= Mth.clampedMap(ctx.y(), minY, minY + 10, 0, 1);
                    tubeRadius *= Mth.clampedMap(ctx.y(), maxY, maxY - 10, 0, 1);
                    double dist = Mth.length(this.centerX - ctx.x(), this.centerZ - ctx.z());
                    tubeRadius *= (float) Mth.clampedMap(dist, this.radius, this.radius * 0.8, 0, 1);
                    return Mth.sqrt(ctx.dependentValue(0) + ctx.dependentValue(1)) - tubeRadius;
                });
        DependencyRetriever tubeNoiseRetriever = new DependencyRetriever.Field(minX, chunk.getMinBuildHeight(), minZ,
                worldContext.cache().sampleThisChunk(tubeNoiseSynth, 0)
        );

        RandomSource random = worldContext.randomState().random.fromHashOf("ore_vein_" + ore + "_[" + new BlockPos(centerX, (minY + maxY) / 2, centerZ) + "]_" + chunkPos);

        for (int sectionIndex = minSection; sectionIndex <= maxSection; sectionIndex++) {
            LevelChunkSection section = chunk.getSection(chunk.getSectionIndexFromSectionY(sectionIndex));
            if (section.hasOnlyAir()) continue;
            int sectionY = SectionPos.sectionToBlockCoord(sectionIndex);

            for (int sY = 0; sY < SectionPos.SECTION_SIZE; sY++) {
                int y = sectionY + sY;

                for (int sZ = 0; sZ < SectionPos.SECTION_SIZE; sZ++) {
                    int z = minZ + sZ;

                    for (int sX = 0; sX < SectionPos.SECTION_SIZE; sX++) {
                        int x = minX + sX;

                        BlockState currentState = section.getBlockState(sX, sY, sZ);
                        if (!currentState.is(ClinkerTags.Blocks.OTHERSHORE_ORE_REPLACEABLES)) continue;

                        float noise = tubeNoiseRetriever.retrieve(x, y, z);
                        if (noise >= 2) continue;

                        BlockState veinState = filler;
                        if (random.nextInt(3) == 0 && noise >= 0)
                            veinState = -noise >= veinThickness * 0.43F && random.nextInt(3) == 0 ? core : ore;
                        if (veinState != null)
                            section.setBlockState(sX, sY, sZ, veinState, false);
                    }
                }
            }
        }
    }

    public record Configuration(Supplier<BlockState> ore, Supplier<BlockState> core, @Nullable Supplier<BlockState> filler,
                                IntProvider horizontalRadius, HeightProvider centerY, IntProvider verticalRadius,
                                VerticalAnchor minY, VerticalAnchor maxY, float veinThickness) {}

    @Override
    public OreVeinWorldFeature.Type type() {
        return type.get();
    }

    public static class Type extends WorldFeature.Type<OreVeinWorldFeature, OreVeinWorldFeature.Type> {
        final Configuration configuration;

        public Type(int priority, Configuration configuration) {
            super(priority);
            this.configuration = configuration;
        }

        @Override
        public Optional<OreVeinWorldFeature> create(int centerX, int centerZ, MetaChunkPos metaChunk, RandomSource random, WorldFeaturePlacementContext ctx) {
            int xzRadius = configuration.horizontalRadius().sample(random);
            WorldGenerationContext heightResolutionContext = new WorldGenerationContext(ctx.chunkGenerator(), ctx.heightAccessor());
            int y = configuration.centerY().sample(random, heightResolutionContext),
                yRadius = configuration.verticalRadius().sample(random);
            int minY = Math.max(configuration.minY().resolveY(heightResolutionContext), y - yRadius),
                maxY = Math.min(configuration.maxY().resolveY(heightResolutionContext), y + yRadius);
            if (minY >= maxY) return Optional.empty();
            return Optional.of(new OreVeinWorldFeature(() -> this, configuration, metaChunk.depth(), centerX, centerZ, minY, maxY, xzRadius));
        }
    }
}
