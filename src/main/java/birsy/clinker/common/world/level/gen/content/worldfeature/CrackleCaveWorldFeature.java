package birsy.clinker.common.world.level.gen.content.worldfeature;

import birsy.clinker.common.world.level.gen.content.synthesizers.OthershoreCaveSynthesizers;
import birsy.clinker.common.world.level.gen.content.synthesizers.UtilitySynthesizers;
import birsy.clinker.common.world.level.gen.system.biome.BiomeGenerationInfo;
import birsy.clinker.common.world.level.gen.system.fluid.CellularFluidField;
import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.WorldFeatureGenerationContext;
import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.WorldFeatureRealizationContext;
import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.capabilities.ModifiesCaveSynthesizer;
import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.capabilities.ModifiesFluids;
import birsy.clinker.common.world.level.gen.system.sampling.field.InterpolatingFieldResolution;
import birsy.clinker.common.world.level.gen.system.sampling.noise.FNLNoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.noise.NoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.noise.VoronoiNoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.DependencyRetriever;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.Synthesizer;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.SynthesizerContext;
import birsy.clinker.core.Clinker;
import birsy.clinker.core.util.MathUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;

import javax.annotation.Nullable;
import java.util.Optional;

public class CrackleCaveWorldFeature extends CylindricalBoundsWorldFeature implements ModifiesCaveSynthesizer, ModifiesFluids {
    final int height;
    protected CrackleCaveWorldFeature(int centerX, int centerZ, int radius, int height) {
        super(centerX, centerZ, radius, 24);
        this.height = height;
    }

    public static Optional<CrackleCaveWorldFeature> realize(@Nullable BlockPos center, int minX, int minZ, int maxX, int maxZ, int metaChunkDepth, RandomSource randomSource, WorldFeatureRealizationContext ctx) {
        int centerX, centerZ;
        if (center != null) {
            centerX = center.getX(); centerZ = center.getZ();
        } else {
            centerX = randomSource.nextIntBetweenInclusive(minX, maxX);
            centerZ = randomSource.nextIntBetweenInclusive(minZ, maxZ);
        }
        Holder<Biome> biome = ctx.biomeSource().getSurfaceBiome(QuartPos.fromBlock(centerX), QuartPos.fromBlock(centerZ));
        BiomeGenerationInfo generationInfo = BiomeGenerationInfo.fromBiome(biome);
        int height = randomSource.nextIntBetweenInclusive(0, generationInfo.shaper().baseHeight + 16);
        int radius = (int) randomSource.triangle(100, 20);
        Clinker.LOGGER.info("{} {} {}", centerX, height, centerZ);
        return Optional.of(new CrackleCaveWorldFeature(centerX, centerZ, radius, height));
    }

    protected static final NoiseProvider CELL_NOISE = VoronoiNoiseProvider.create("cave_crackle_cells", 1, 2),
                                         OFFSET_NOISE = FNLNoiseProvider.create("cave_crackle_offset");
    protected static final Synthesizer CELL_EDGE_DIST_SYNTHESIZER = Synthesizer.builder("cave_crackle_cell_edge_dist")
            .withNoises(CELL_NOISE, OFFSET_NOISE)
            .build(InterpolatingFieldResolution.COARSE_2D, ctx -> {
                double freq = 48.0, x = ctx.x() / freq, z = ctx.z() / freq;
                float[] sample = sampleCells(ctx, x, z);
                return (sample[4] - sample[3]) * (float) freq * 0.5F;
            });
    protected static final Synthesizer CELL_VALUE_SYNTHESIZER = Synthesizer.builder("cave_crackle_cell_value")
            .withNoises(CELL_NOISE, OFFSET_NOISE)
            .build(InterpolatingFieldResolution.COARSE_2D, ctx -> {
                double freq = 48.0, x = ctx.x() / freq, z = ctx.z() / freq;
                return Mth.clampedMap(sampleCells(ctx, x, z)[2], 0.0F, 1.0F, 0.0F, 1.0F);
            });
    protected static float[] sampleCells(SynthesizerContext ctx, double x, double z) {
        double offset = ctx.noise(1).sample(x, z) * 0.2;
        return ctx.noise(0).sampleSet(x + offset, z + offset);
    }

    @Override
    public Synthesizer.Pass caveSynthesizerPass(int minY, int maxY, WorldFeatureGenerationContext worldContext) {
        int maxTubeRadius = 4;
        Synthesizer distSynth = Synthesizer.builder("cave_crackle_dist")
                .build(InterpolatingFieldResolution.COARSE_2D, ctx -> {
                    return (float) Mth.length(ctx.x() - centerX, ctx.z() - centerZ);
                });
        int lowerBound = Math.max(minY, height - maxTubeRadius - 10),
            upperBound = Math.min(maxY, height + maxTubeRadius + 10);
        return Synthesizer.passBuilder("cave_crackle")
                .withDependencies(CELL_EDGE_DIST_SYNTHESIZER, CELL_VALUE_SYNTHESIZER, distSynth, UtilitySynthesizers.HEIGHT_OFFSET, OthershoreCaveSynthesizers.VORONOI_SPELEOTHEMS)
                .withRange(lowerBound, upperBound)
                .build(ctx -> {
                    float cellEdge = ctx.dependentValue(0),
                          cellVal = ctx.dependentValue(1),
                          dist = ctx.dependentValue(2),
                          heightOffset = ctx.dependentValue(3) * 3,
                          speleothems = ctx.dependentValue(4);

                    if (dist > radius + 10) return ctx.oldValue();

                    float tubeRadius = Mth.clampedMap(dist, radius - 20, radius, maxTubeRadius, 0);
                    float verticalOffset = ctx.y() - (height + heightOffset),
                          verticalDist = Math.abs(verticalOffset);

                    float tube = (float) -Mth.length(cellEdge, verticalDist * (verticalOffset > 0 ? 0.25 : 0.5)) + tubeRadius,
                          floor = ctx.y() - (height + heightOffset - tubeRadius * 2),
                          platforms = -Math.abs(ctx.y() - (height + heightOffset + 4)) + cellVal * tubeRadius;
                    float crackleCaveDistance = Math.max(Math.min(tube, floor), platforms);

                    // apply aquifer intrusion prevention
                    crackleCaveDistance = MathUtils.smoothMin(crackleCaveDistance, ctx.y() - OthershoreCaveSynthesizers.AQUIFER_START_HEIGHT, 5);

                    // apply speleothems
                    speleothems = speleothems + crackleCaveDistance;
                    crackleCaveDistance = Math.min(crackleCaveDistance, speleothems);

                    // "fill in" the existing cave values, in parts
                    float filled = Mth.clampedLerp(
                            ctx.oldValue(),
                            MathUtils.smoothMin(ctx.oldValue(), -cellEdge + tubeRadius, 3),
                            Math.min(tubeRadius, heightOffset) / maxTubeRadius
                    );

                    return MathUtils.smoothMax(filled, crackleCaveDistance, 3);
                });
    }

    @Override
    public void modifyFluidField(CellularFluidField field, WorldFeatureGenerationContext context, DependencyRetriever seaFloorHeightRetriever) {
        // todo
    }
}
