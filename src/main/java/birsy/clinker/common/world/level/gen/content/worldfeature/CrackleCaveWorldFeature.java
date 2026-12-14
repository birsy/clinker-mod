package birsy.clinker.common.world.level.gen.content.worldfeature;

import birsy.clinker.common.world.level.gen.OthershoreGenerationConstants;
import birsy.clinker.common.world.level.gen.content.synthesizers.OthershoreCaveSynthesizers;
import birsy.clinker.common.world.level.gen.content.synthesizers.UtilitySynthesizers;
import birsy.clinker.common.world.level.gen.system.biome.BiomeGenerationInfo;
import birsy.clinker.common.world.level.gen.system.fluid.CellularFluidField;
import birsy.clinker.common.world.level.gen.system.fluid.FluidLevel;
import birsy.clinker.common.world.level.gen.system.metachunk.MetaChunkPos;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeature;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeatureGenerationContext;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeaturePlacementContext;
import birsy.clinker.common.world.level.gen.system.worldfeature.capabilities.ModifiesCaveSynthesizer;
import birsy.clinker.common.world.level.gen.system.worldfeature.capabilities.ModifiesFluids;
import birsy.clinker.common.world.level.gen.system.sampling.field.InterpolatingFieldResolution;
import birsy.clinker.common.world.level.gen.system.sampling.noise.FNLNoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.noise.NoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.noise.VoronoiNoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.DependencyRetriever;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.Synthesizer;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.SynthesizerContext;
import birsy.clinker.core.registry.worldgen.ClinkerWorldFeatures;
import birsy.clinker.core.util.MathUtils;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;

import java.util.Optional;

public class CrackleCaveWorldFeature extends CylindricalBoundsWorldFeature<CrackleCaveWorldFeature, CrackleCaveWorldFeature.Type> implements ModifiesCaveSynthesizer, ModifiesFluids {
    final int height;
    protected CrackleCaveWorldFeature(int depth, int centerX, int centerZ, int radius, int height) {
        super(depth, centerX, height, centerZ, radius, 24);
        this.height = height;
    }

    protected static final NoiseProvider CELL_NOISE = VoronoiNoiseProvider.create("cave_crackle_cells", 1, 2),
                                         OFFSET_NOISE = FNLNoiseProvider.create("cave_crackle_offset");
    protected static final Synthesizer CELL_EDGE_DIST_SYNTHESIZER = Synthesizer.builder("cave_crackle_cell_edge_dist")
            .withNoises(CELL_NOISE, OFFSET_NOISE)
            .build(InterpolatingFieldResolution.COARSE_2D, ctx -> {
                double freq = 53.0, x = ctx.x() / freq, z = ctx.z() / freq;
                float[] sample = sampleCells(ctx, x, z);
                return (sample[4] - sample[3]) * (float) freq * 0.5F;
            });
    protected static final Synthesizer CELL_VALUE_SYNTHESIZER = Synthesizer.builder("cave_crackle_cell_value")
            .withNoises(CELL_NOISE, OFFSET_NOISE)
            .build(InterpolatingFieldResolution.COARSE_2D, ctx -> {
                double freq = 53.0, x = ctx.x() / freq, z = ctx.z() / freq;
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
            upperBound = Math.min(maxY, height + maxTubeRadius + 20);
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
                    float verticalOffset = ctx.y() - (height + heightOffset);

                    float tube = (float) -Mth.length(cellEdge, Math.max(verticalOffset * 0.5, 0)) + tubeRadius,
                          floor = ctx.y() - (height + heightOffset - tubeRadius * 2),
                          platforms = -Math.abs(ctx.y() - (height + heightOffset)) + cellVal * tubeRadius;
                    float crackleCaveDistance = Math.min(tube, floor);

                    // apply aquifer intrusion prevention
                    crackleCaveDistance = MathUtils.smoothMin(crackleCaveDistance, ctx.y() - OthershoreGenerationConstants.AQUIFER_MAX_HEIGHT, 5);

                    // apply speleothems
                    platforms = Math.min(platforms, speleothems + platforms * 0.1F);

                    crackleCaveDistance = Math.max(platforms, crackleCaveDistance);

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
        int minY = (this.height - 8) - field.cellHeight,
            maxY = (this.height + 8) + field.cellHeight;
        FluidLevel fluid = new FluidLevel(this.height - 6, Blocks.WATER.defaultBlockState());
        DependencyRetriever cellFieldRetriever = new DependencyRetriever.Field(
                context.chunkPos().getMinBlockX(),
                context.heightAccessor().getMinBuildHeight(),
                context.chunkPos().getMinBlockZ(),
                context.cache().sampleThisChunk(CELL_EDGE_DIST_SYNTHESIZER, field.paddingBlocksXZ + 1)
        );

        for(CellularFluidField.FluidCell cell : ModifiesFluids.cellsBetweenHeights(field, minY, maxY)) {
            double x = cell.centerX, y = cell.centerY, z = cell.centerZ;

            if (y > this.height + 8 || y < this.height - 16)
                continue;

            double surfaceY = seaFloorHeightRetriever.retrieve((int) x, 0, (int) z) - 10;
            if (y > surfaceY || fluid.height() > surfaceY)
                continue;

            double horizontalDistance = Mth.length(x - centerX, z - centerZ);
            if (horizontalDistance - radius > 0)
                continue;

            FluidLevel currentFluidLevel = cell.fluidLevel();
            if (currentFluidLevel.height() > fluid.height()) continue;

            float cellDist = cellFieldRetriever.retrieve((int) x, (int) y, (int) z);
            if (cellDist - 12 > 0) continue;

            field.setCellFluidLevel(cell, fluid);
        }
    }

    @Override
    public Type type() {
        return ClinkerWorldFeatures.Types.CRACKLE_CAVE.get();
    }

    public static class Type extends WorldFeature.Type<CrackleCaveWorldFeature, Type> {
        public Type(int priority) {
            super(priority);
        }

        @Override
        public Optional<CrackleCaveWorldFeature> create(int centerX, int centerZ, MetaChunkPos metaChunk, RandomSource random, WorldFeaturePlacementContext ctx) {
            Holder<Biome> biome = ctx.biomeSource().getSurfaceBiome(QuartPos.fromBlock(centerX), QuartPos.fromBlock(centerZ));
            BiomeGenerationInfo generationInfo = BiomeGenerationInfo.fromBiome(biome);
            int height = random.nextIntBetweenInclusive(0, generationInfo.shaper().baseHeight + 16);
            int radius = (int) random.triangle(100, 20);
            return Optional.of(new CrackleCaveWorldFeature(metaChunk.depth(), centerX, centerZ, radius, height));
        }
    }
}
