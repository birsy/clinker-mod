package birsy.clinker.common.world.level.gen.system.worldfeature.capabilities;

import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeatureGenerationContext;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.Synthesizer;

public interface ModifiesFinalSynthesizer extends WorldFeatureCapability {
    Synthesizer.Pass finalSynthesizerPass(int minY, int maxY, WorldFeatureGenerationContext worldContext);
}
