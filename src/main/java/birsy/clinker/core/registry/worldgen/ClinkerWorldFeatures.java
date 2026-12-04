package birsy.clinker.core.registry.worldgen;

import birsy.clinker.common.world.level.gen.content.worldfeature.CrackleCaveWorldFeature;
import birsy.clinker.common.world.level.gen.content.worldfeature.TestCaveBiomeWorldFeature;
import birsy.clinker.common.world.level.gen.content.worldfeature.UndergroundLakeWorldFeature;
import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.WorldFeatureSpawnSet;
import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.WorldFeatureType;
import birsy.clinker.core.Clinker;
import birsy.clinker.core.registry.ClinkerRegistries;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ClinkerWorldFeatures {
    public static final class Types {
        public static final DeferredRegister<WorldFeatureType<?>> WORLD_FEATURE_TYPES = DeferredRegister.create(ClinkerRegistries.WORLD_FEATURE_REGISTRY, Clinker.MOD_ID);

        public static final DeferredHolder<WorldFeatureType<?>, WorldFeatureType<UndergroundLakeWorldFeature>> UNDERGROUND_LAKE =
                WORLD_FEATURE_TYPES.register("underground_lake", () -> new WorldFeatureType<>(0, 0, UndergroundLakeWorldFeature::realize));

        public static final DeferredHolder<WorldFeatureType<?>, WorldFeatureType<CrackleCaveWorldFeature>> CRACKLE_CAVE =
                WORLD_FEATURE_TYPES.register("crackle_cave", () -> new WorldFeatureType<>(0, 100, CrackleCaveWorldFeature::realize));

        public static final DeferredHolder<WorldFeatureType<?>, WorldFeatureType<TestCaveBiomeWorldFeature>> TEST_CAVE_BIOME =
                WORLD_FEATURE_TYPES.register("test_cave_biome", () -> new WorldFeatureType<>(0, 0, TestCaveBiomeWorldFeature::realize));
    }

    public static final class Spawns {
        public static final DeferredRegister<WorldFeatureSpawnSet> WORLD_FEATURE_SPAWNS = DeferredRegister.create(ClinkerRegistries.WORLD_FEATURE_SPAWN_SET_REGISTRY, Clinker.MOD_ID);

        public static final DeferredHolder<WorldFeatureSpawnSet, WorldFeatureSpawnSet> UNDERGROUND_LAKE =
                WORLD_FEATURE_SPAWNS.register("underground_lake",
                        () -> WorldFeatureSpawnSet.builder(4)
                                .add(Types.UNDERGROUND_LAKE.get(), 4, 12)
                                .build()
                );

        public static final DeferredHolder<WorldFeatureSpawnSet, WorldFeatureSpawnSet> CRACKLE_CAVE =
                WORLD_FEATURE_SPAWNS.register("crackle_cave",
                        () -> WorldFeatureSpawnSet.builder(5)
                                .add(Types.CRACKLE_CAVE.get(), UniformInt.of(0, 8))
                                .build()
                );

        // want to add cave biomes?? go here!!!
//        public static final DeferredHolder<WorldFeatureSpawnSet, WorldFeatureSpawnSet> CAVE_BIOMES =
//                WORLD_FEATURE_SPAWNS.register("cave_biomes",
//                        () -> WorldFeatureSpawnSet.builder(4)
//                                .add(Types.TEST_CAVE_BIOME.get(), 4, 8)
//                                .build()
//                );
    }
}
