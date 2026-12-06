package birsy.clinker.common.world.level.gen.system.metachunk.worldfeature;

import birsy.clinker.common.world.level.gen.OthershoreBiomeSource;
import birsy.clinker.common.world.level.gen.OthershoreChunkGenerator;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.RandomState;

public record WorldFeatureRealizationContext(OthershoreChunkGenerator chunkGenerator, OthershoreBiomeSource biomeSource, LevelHeightAccessor heightAccessor, RandomState randomState) {}
