package birsy.clinker.core.registry.worldgen;

import birsy.clinker.common.world.level.gen.OthershoreGenerationConstants;
import birsy.clinker.common.world.level.gen.content.worldfeature.CrackleCaveWorldFeature;
import birsy.clinker.common.world.level.gen.content.worldfeature.OreVeinWorldFeature;
import birsy.clinker.common.world.level.gen.content.worldfeature.TestCaveBiomeWorldFeature;
import birsy.clinker.common.world.level.gen.content.worldfeature.UndergroundLakeWorldFeature;
import birsy.clinker.common.world.level.gen.content.worldfeature.placement.JitteredGridWorldFeaturePlacement;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeature;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeaturePlacement;
import birsy.clinker.core.Clinker;
import birsy.clinker.core.registry.ClinkerBlocks;
import birsy.clinker.core.registry.ClinkerRegistries;
import net.minecraft.util.random.SimpleWeightedRandomList;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.util.valueproviders.WeightedListInt;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.heightproviders.TrapezoidHeight;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ClinkerWorldFeatures {
    public static final class Types {
        public static final DeferredRegister<WorldFeature.Type<?,?>> WORLD_FEATURE_TYPES = DeferredRegister.create(ClinkerRegistries.WORLD_FEATURE_REGISTRY, Clinker.MOD_ID);

        public static final DeferredHolder<WorldFeature.Type<?,?>, UndergroundLakeWorldFeature.Type> UNDERGROUND_LAKE =
                WORLD_FEATURE_TYPES.register("underground_lake", () -> new UndergroundLakeWorldFeature.Type(0));

        public static final DeferredHolder<WorldFeature.Type<?,?>, CrackleCaveWorldFeature.Type> CRACKLE_CAVE =
                WORLD_FEATURE_TYPES.register("crackle_cave", () -> new CrackleCaveWorldFeature.Type(0));

        public static final DeferredHolder<WorldFeature.Type<?,?>, TestCaveBiomeWorldFeature.Type> TEST_CAVE_BIOME =
                WORLD_FEATURE_TYPES.register("test_cave_biome", () -> new TestCaveBiomeWorldFeature.Type(0));

        public static final DeferredHolder<WorldFeature.Type<?,?>, OreVeinWorldFeature.Type> LEAD_ORE_VEIN =
                WORLD_FEATURE_TYPES.register("lead_ore_vein", () -> new OreVeinWorldFeature.Type(0,
                        new OreVeinWorldFeature.Configuration(
                                () -> ClinkerBlocks.LEAD_ORE.get().defaultBlockState(),
                                () -> ClinkerBlocks.RAW_LEAD_BLOCK.get().defaultBlockState(),
                                () -> ClinkerBlocks.CALAMINE.get().defaultBlockState(),
                                UniformInt.of(25, 50),
                                TrapezoidHeight.of(
                                        VerticalAnchor.absolute(OthershoreGenerationConstants.AQUIFER_MAX_HEIGHT + 20),
                                        VerticalAnchor.absolute(OthershoreGenerationConstants.UPPER_SHELF_HEIGHT - 30)
                                ),
                                UniformInt.of(10, 25),
                                VerticalAnchor.absolute(OthershoreGenerationConstants.AQUIFER_MAX_HEIGHT),
                                VerticalAnchor.absolute(OthershoreGenerationConstants.UPPER_SHELF_HEIGHT - 10),
                                8F
                        )
                ));
    }

    public static final class Spawns {
        public static final DeferredRegister<WorldFeaturePlacement> WORLD_FEATURE_PLACEMENTS = DeferredRegister.create(ClinkerRegistries.WORLD_FEATURE_PLACEMENT_REGISTRY, Clinker.MOD_ID);

        public static final DeferredHolder<WorldFeaturePlacement, JitteredGridWorldFeaturePlacement> UNDERGROUND_LAKES =
                WORLD_FEATURE_PLACEMENTS.register("underground_lakes",
                        () -> JitteredGridWorldFeaturePlacement.of(
                                60, 256, 0,
                                UniformInt.of(4, 12),
                                SimpleWeightedRandomList.single(Types.UNDERGROUND_LAKE::get)
                        )
                );

        public static final DeferredHolder<WorldFeaturePlacement, JitteredGridWorldFeaturePlacement> CRACKLE_CAVES =
                WORLD_FEATURE_PLACEMENTS.register("crackle_caves",
                        () -> JitteredGridWorldFeaturePlacement.of(
                                120, 256, 0,
                                new WeightedListInt(SimpleWeightedRandomList.<IntProvider>builder()
                                        .add(ConstantInt.ZERO)
                                        .add(ConstantInt.of(1), 3)
                                        .build()
                                ),
                                SimpleWeightedRandomList.single(Types.CRACKLE_CAVE::get)
                        )
                );

        public static final DeferredHolder<WorldFeaturePlacement, JitteredGridWorldFeaturePlacement> ORE_VEINS =
                WORLD_FEATURE_PLACEMENTS.register("ore_veins",
                        () -> JitteredGridWorldFeaturePlacement.of(
                                50, 128, 0,
                                UniformInt.of(1, 4),
                                SimpleWeightedRandomList.single(Types.LEAD_ORE_VEIN::get)
                        )
                );
    }
}
