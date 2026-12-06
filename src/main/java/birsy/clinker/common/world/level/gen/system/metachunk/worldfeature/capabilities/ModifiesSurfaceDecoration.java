package birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.capabilities;

import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.WorldFeatureGenerationContext;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;

public interface ModifiesSurfaceDecoration extends WorldFeatureCapability {
    void modifySurfaceDecoration(WorldGenLevel level, ChunkAccess chunk, WorldFeatureGenerationContext worldContext);
}
