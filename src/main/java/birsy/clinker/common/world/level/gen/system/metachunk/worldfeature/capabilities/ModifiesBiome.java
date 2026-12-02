package birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.capabilities;

import birsy.clinker.common.world.level.gen.system.biome.placement.BiomeCache2d;
import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.WorldFeatureGenerationContext;
import net.minecraft.world.level.chunk.ChunkAccess;

public interface ModifiesBiome extends WorldFeatureCapability {
    void modifyBiomes(ChunkAccess chunk, BiomeCache2d surfaceBiomeCache, WorldFeatureGenerationContext context);
}
