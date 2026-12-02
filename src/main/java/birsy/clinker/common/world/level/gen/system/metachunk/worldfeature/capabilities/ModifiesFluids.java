package birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.capabilities;

import birsy.clinker.common.world.level.gen.system.fluid.FluidLevel;
import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.WorldFeatureGenerationContext;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.DependencyRetriever;

public interface ModifiesFluids extends WorldFeatureCapability {
    FluidLevel modifyFluidLevel(double x, double y, double z,
                                FluidLevel currentFluidLevel,
                                WorldFeatureGenerationContext context,
                                DependencyRetriever seaFloorHeightRetriever);
}
