package birsy.clinker.common.world.level.gen.system.metachunk.worldfeature;

import birsy.clinker.common.world.level.gen.OthershoreBiomeSource;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.SynthesizerCache;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.RandomState;

public record WorldFeatureGenerationContext(WorldFeatureRealizationContext realizationContext, ChunkPos chunkPos, SynthesizerCache cache) {
    public WorldFeatureGenerationContext(OthershoreBiomeSource biomeSource,
                                         LevelHeightAccessor heightAccessor,
                                         RandomState randomState,
                                         ChunkPos chunkPos,
                                         SynthesizerCache cache) {
        this(new WorldFeatureRealizationContext(biomeSource, heightAccessor, randomState), chunkPos, cache);
    }

    public OthershoreBiomeSource biomeSource() { return realizationContext.biomeSource(); }
    public LevelHeightAccessor heightAccessor() { return realizationContext.heightAccessor(); }
    public RandomState randomState() { return realizationContext.randomState(); }
}
