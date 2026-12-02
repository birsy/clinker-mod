package birsy.clinker.common.world.level.gen.content.worldfeature;

import birsy.clinker.common.world.level.gen.system.biome.BiomeGenerationInfo;
import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.WorldFeatureRealizationContext;
import birsy.clinker.core.Clinker;
import birsy.clinker.core.registry.worldgen.ClinkerBiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;

import javax.annotation.Nullable;
import java.util.Optional;

// basic demo cave biome that literally just places the biome underground
public class TestCaveBiomeWorldFeature extends CaveBiomeWorldFeature {
    public TestCaveBiomeWorldFeature(int centerX, int centerZ, int minHeight, int maxHeight, int radius) {
        super(centerX, centerZ, minHeight, maxHeight, radius);
    }

    @Override
    public ResourceKey<Biome> biome() {
        return ClinkerBiomes.BRINE_SWAMP;
    }

    public static Optional<TestCaveBiomeWorldFeature> realize(@Nullable BlockPos center, int minX, int minZ, int maxX, int maxZ, int metaChunkDepth, RandomSource randomSource, WorldFeatureRealizationContext ctx) {
        int centerX, centerZ;
        if (center != null) {
            centerX = center.getX();
            centerZ = center.getZ();
        } else {
            centerX = randomSource.nextIntBetweenInclusive(minX, maxX);
            centerZ = randomSource.nextIntBetweenInclusive(minZ, maxZ);
        }

        Holder<Biome> biome = ctx.biomeSource().getSurfaceBiome(QuartPos.fromBlock(centerX), QuartPos.fromBlock(centerZ));
        BiomeGenerationInfo generationInfo = BiomeGenerationInfo.fromBiome(biome);

        int maxHeight = generationInfo.shaper().baseHeight, minHeight = maxHeight / 2,
                radius = randomSource.nextIntBetweenInclusive(100, 180);

        Clinker.LOGGER.info("{} {} {}", centerX, (minHeight + maxHeight) / 2, centerZ);

        return Optional.of(new TestCaveBiomeWorldFeature(centerX, centerZ, minHeight, maxHeight, radius));
    }
}
