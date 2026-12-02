package birsy.clinker.common.world.level.gen.system.metachunk.worldfeature;

import birsy.clinker.common.world.level.gen.OthershoreBiomeSource;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.RandomState;

public record WorldFeatureRealizationContext(OthershoreBiomeSource biomeSource, LevelHeightAccessor heightAccessor, RandomState randomState) {}
