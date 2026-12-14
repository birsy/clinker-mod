package birsy.clinker.common.world.level.gen.content.worldfeature;

import birsy.clinker.common.world.level.gen.system.biome.BiomeGenerationInfo;
import birsy.clinker.common.world.level.gen.system.metachunk.MetaChunkPos;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeature;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeaturePlacementContext;
import birsy.clinker.core.Clinker;
import birsy.clinker.core.registry.worldgen.ClinkerBiomes;
import birsy.clinker.core.registry.worldgen.ClinkerWorldFeatures;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;

import java.util.Optional;

// basic demo cave biome that literally just places the biome underground
public class TestCaveBiomeWorldFeature extends CaveBiomeWorldFeature<TestCaveBiomeWorldFeature, TestCaveBiomeWorldFeature.Type> {
    public TestCaveBiomeWorldFeature(int depth, int centerX, int centerZ, int minHeight, int maxHeight, int radius) {
        super(ClinkerBiomes.BRINE_SWAMP, depth, centerX, centerZ, minHeight, maxHeight, radius);
    }

    @Override
    public TestCaveBiomeWorldFeature.Type type() {
        return ClinkerWorldFeatures.Types.TEST_CAVE_BIOME.get();
    }

    public static class Type extends WorldFeature.Type<TestCaveBiomeWorldFeature, TestCaveBiomeWorldFeature.Type> {
        public Type(int priority) {
            super(priority);
        }

        @Override
        public Optional<TestCaveBiomeWorldFeature> create(int centerX, int centerZ, MetaChunkPos metaChunk, RandomSource random, WorldFeaturePlacementContext ctx) {
            Holder<Biome> biome = ctx.biomeSource().getSurfaceBiome(QuartPos.fromBlock(centerX), QuartPos.fromBlock(centerZ));
            BiomeGenerationInfo generationInfo = BiomeGenerationInfo.fromBiome(biome);

            int maxHeight = generationInfo.shaper().baseHeight, minHeight = maxHeight / 2,
                    radius = random.nextIntBetweenInclusive(100, 180);

            Clinker.LOGGER.info("{} {} {}", centerX, (minHeight + maxHeight) / 2, centerZ);

            return Optional.of(new TestCaveBiomeWorldFeature(metaChunk.depth(), centerX, centerZ, minHeight, maxHeight, radius));
        }
    }
}
