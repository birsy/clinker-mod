package birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.capabilities;

import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.WorldFeatureGenerationContext;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.Synthesizer;

public interface ModifiesWaterfallSynthesizer extends WorldFeatureCapability {
    Synthesizer.PassBuilder waterfallSynthesizerPass(int minY, int maxY, WorldFeatureGenerationContext worldContext);

}
