package birsy.clinker.common.world.level.gen;

import birsy.clinker.common.world.level.gen.content.biome.placement.BiomeLayerOperations;
import birsy.clinker.common.world.level.gen.content.biome.placement.ReplaceOperation;
import birsy.clinker.common.world.level.gen.system.biome.BiomeGenerationInfo;
import birsy.clinker.common.world.level.gen.system.biome.placement.BiomeCache2d;
import birsy.clinker.common.world.level.gen.system.biome.placement.BiomeList;
import birsy.clinker.common.world.level.gen.system.biome.placement.resolver.LayeredBiomeResolver;
import birsy.clinker.common.world.level.gen.system.biome.placement.resolver.ProtoBiome;
import birsy.clinker.common.world.level.gen.system.sampling.noise.FNLNoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.noise.NoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.noise.OpenSimplex2NoiseProvider;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeature;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeaturePlacement;
import birsy.clinker.core.registry.ClinkerRegistries;
import birsy.clinker.core.registry.worldgen.ClinkerBiomes;
import com.google.common.collect.Sets;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomState;

import javax.annotation.Nullable;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static birsy.clinker.core.registry.worldgen.ClinkerProtoBiomes.*;

public class OthershoreBiomeSource extends BiomeSource {
    public static final MapCodec<OthershoreBiomeSource> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(RegistryOps.retrieveGetter(Registries.BIOME))
                        .apply(instance, instance.stable(OthershoreBiomeSource::new))
    );
    private final HolderGetter<Biome> biomeGetter;
    private final Holder<Biome>[] biomeByProtoBiomeId;
    // placeholder, todo: underground biome source!
    // somehow adapt it to 3d...
    private final Holder.Reference<Biome> voidBiome, underground, aquifer;

    private LayeredBiomeResolver surfaceBiomeResolver;
    public final BiomeList biomeList;

    public OthershoreBiomeSource(HolderGetter<Biome> biomeGetter) {
        super();
        this.biomeGetter = biomeGetter;

        biomeByProtoBiomeId = new Holder[ClinkerRegistries.PROTO_BIOME_REGISTRY.size()];
        underground = biomeGetter.getOrThrow(ClinkerBiomes.UNDERGROUND);
        aquifer = biomeGetter.getOrThrow(ClinkerBiomes.AQUIFER);
        voidBiome = biomeGetter.getOrThrow(Biomes.THE_VOID);
        for (ProtoBiome protoBiome : ClinkerRegistries.PROTO_BIOME_REGISTRY) {
            biomeByProtoBiomeId[protoBiome.id] = protoBiome.biome.map(biomeGetter::getOrThrow).orElse((Holder.Reference<Biome>) voidBiome);
        }

        this.biomeList = new BiomeList(this);
    }

    public void initRandomState(RandomState randomState) {
        this.surfaceBiomeResolver = createSurfaceBiomeResolver(randomState::getOrCreateRandomFactory);
    }

    public void initFromChunkGenerator(OthershoreChunkGenerator chunkGenerator) {}

    public static LayeredBiomeResolver createSurfaceBiomeResolver(Function<ResourceLocation, PositionalRandomFactory> randomState) {
        float scale = 1.5F;
        PositionalRandomFactory noiseRandom = randomState.apply(NoiseProvider.NOISE_GEN_SEED);

        if (true) {
            return LayeredBiomeResolver.builder(7)
                    // shape layer
                    .layer(
                            ReplaceOperation.builder()
                                    .noise(noiseRandom, OpenSimplex2NoiseProvider.createFbm("shelf_large", scale/12000F, 2))
                                    .replaceAll().between(-0.05F, 0.05F).with(SEA)
                                    .replaceAll().between(-0.055F, 0.055F).with(LOWER_SHELF)
                                    .replaceAll().with(UPPER_SHELF)
                                    .build(),
                            ReplaceOperation.builder()
                                    .noise(noiseRandom, OpenSimplex2NoiseProvider.createFbm("ocean", scale/3000F, 2))
                                    .replaceAll().below(-0.5F).with(SEA)
                                    .build(),
                            ReplaceOperation.builder()
                                    .noise(noiseRandom, OpenSimplex2NoiseProvider.createFbm("shelf", scale/2000F, 2))
                                    .replace(UPPER_SHELF).between(-0.2F, 0.1F).with(LOWER_SHELF)
                                    .build(),
                            ReplaceOperation.builder()
                                    .noise(noiseRandom, OpenSimplex2NoiseProvider.createFbm("plateaus", scale/2000F, 2))
                                    .replace(UPPER_SHELF).above(0.7F).with(UPPER_SHELF_PLATEAU)
                                    .replace(UPPER_SHELF).below(-0.7F).with(UPPER_SHELF_PLATEAU)
                                    .build()
                    )
                    .zoom()
                    .layer(new BiomeLayerOperations.RandomizeIntoNeighbor(0.5))
                    .layer(new BiomeLayerOperations.Smooth())
                    .zoom()
                    // most of the actual biomes
                    .layer(
                            new BiomeLayerOperations.CreateBorders(
                                    Set.of(UPPER_SHELF.get(), UPPER_SHELF_PLATEAU.get()),
                                    Set.of(LOWER_SHELF.get()),
                                    SHELF_BORDER.get()
                            ),
                            ReplaceOperation.builder()
                                    .noise(noiseRandom, OpenSimplex2NoiseProvider.create("crackle", scale/1000F))
                                    .replace(SHELF_BORDER).above(0.5F).with(SHELF_BORDER_CRACKLE)
                                    .build(),
                            ReplaceOperation.builder()
                                    .replace(UPPER_SHELF).with(ASH_DUNES)
                                    .build(),
                            ReplaceOperation.builder()
                                    .noise(noiseRandom, OpenSimplex2NoiseProvider.createFbm("ash_steppe", scale/3000F, 2))
                                    .replace(ASH_DUNES).above(0.2F).with(ASH_STEPPE)
                                    .build(),
                            ReplaceOperation.builder()
                                    .noise(noiseRandom, OpenSimplex2NoiseProvider.createFbm("heath", scale/3000F, 2))
                                    .replace(ASH_DUNES, ASH_STEPPE).above(0.3F).with(HEATH)
                                    .replace(LOWER_SHELF, SHELF_BORDER).above(0.4F).with(HEATH_THICKET)
                                    .build(),
                            ReplaceOperation.builder()
                                    .noise(noiseRandom, OpenSimplex2NoiseProvider.createFbm("swamp", scale/1000F, 3))
                                    .replace(SEA).above(0.3F).with(BRINE_SWAMP)
                                    .build()
                    )
                    .zoom()
                    .layer(new BiomeLayerOperations.Expand(SHELF_BORDER.get(), SHELF_BORDER_CRACKLE.get()))
                    .layer(new BiomeLayerOperations.RandomizeIntoNeighbor(1))
                    .layer(new BiomeLayerOperations.Smooth())
                    .layer(
                            new BiomeLayerOperations.Erode(SHELF_BORDER.get(), SHELF_BORDER_CRACKLE.get()),
                            new BiomeLayerOperations.CreateBorders(
                                    Set.of(UPPER_SHELF.get(), UPPER_SHELF_PLATEAU.get(),
                                            LOWER_SHELF.get(), SHELF_BORDER.get(), ASH_DUNES.get(), ASH_STEPPE.get(), HEATH.get(), HEATH_THICKET.get()),
                                    Set.of(SEA.get(), BRINE_SWAMP.get()),
                                    BEACH.get()
                            ),
                            ReplaceOperation.builder()
                                    .noise(noiseRandom, OpenSimplex2NoiseProvider.create("beachiness", scale/500F))
                                    .replace(BEACH).above(0.0F).with(LOWER_SHELF)
                                    .build()
                    )
                    .zoom()
                    .layer(new BiomeLayerOperations.RandomizeIntoNeighbor(1))
                    .zoom()
                    .layer(new BiomeLayerOperations.RandomizeIntoNeighbor(1))
                    .layer(new BiomeLayerOperations.Smooth())
                    // final smooth op, to remove any weird micro-biomes
                    .layer(new BiomeLayerOperations.Smooth())
                    .build(randomState);
        }

        return LayeredBiomeResolver.builder(7)
                // shape layer
                .layer(
                        ReplaceOperation.builder()
                                .noise(noiseRandom, FNLNoiseProvider.create("shelf_large", scale/12000F, 2))
                                .replaceAll().between(-0.05F, 0.05F).with(SEA)
                                .replaceAll().between(-0.055F, 0.055F).with(LOWER_SHELF)
                                .replaceAll().with(UPPER_SHELF)
                                .build(),
                        ReplaceOperation.builder()
                                .noise(noiseRandom, FNLNoiseProvider.create("ocean", scale/3000F, 2))
                                .replaceAll().below(-0.5F).with(SEA)
                                .build(),
                        ReplaceOperation.builder()
                                .noise(noiseRandom, FNLNoiseProvider.create("shelf", scale/2000F, 2))
                                .replace(UPPER_SHELF).between(-0.2F, 0.1F).with(LOWER_SHELF)
                                .build(),
                        ReplaceOperation.builder()
                                .noise(noiseRandom, FNLNoiseProvider.create("plateaus", scale/2000F, 2))
                                .replace(UPPER_SHELF).above(0.7F).with(UPPER_SHELF_PLATEAU)
                                .replace(UPPER_SHELF).below(-0.7F).with(UPPER_SHELF_PLATEAU)
                                .build()
                )
                .zoom()
                .layer(new BiomeLayerOperations.RandomizeIntoNeighbor(0.5))
                .layer(new BiomeLayerOperations.Smooth())
                .zoom()
                // most of the actual biomes
                .layer(
                        new BiomeLayerOperations.CreateBorders(
                                Set.of(UPPER_SHELF.get(), UPPER_SHELF_PLATEAU.get()),
                                Set.of(LOWER_SHELF.get()),
                                SHELF_BORDER.get()
                        ),
                        ReplaceOperation.builder()
                                .noise(noiseRandom, FNLNoiseProvider.create("crackle", scale/1000F))
                                .replace(SHELF_BORDER).above(0.5F).with(SHELF_BORDER_CRACKLE)
                                .build(),
                        ReplaceOperation.builder()
                                .replace(UPPER_SHELF).with(ASH_DUNES)
                                .build(),
                        ReplaceOperation.builder()
                                .noise(noiseRandom, FNLNoiseProvider.create("ash_steppe", scale/3000F, 2))
                                .replace(ASH_DUNES).above(0.2F).with(ASH_STEPPE)
                                .build(),
                        ReplaceOperation.builder()
                                .noise(noiseRandom, FNLNoiseProvider.create("heath", scale/3000F, 2))
                                .replace(ASH_DUNES, ASH_STEPPE).above(0.3F).with(HEATH)
                                .replace(LOWER_SHELF, SHELF_BORDER).above(0.4F).with(HEATH_THICKET)
                                .build(),
                        ReplaceOperation.builder()
                                .noise(noiseRandom, FNLNoiseProvider.create("swamp", scale/1000F, 3))
                                .replace(SEA).above(0.3F).with(BRINE_SWAMP)
                                .build()
                )
                .zoom()
                .layer(new BiomeLayerOperations.Expand(SHELF_BORDER.get(), SHELF_BORDER_CRACKLE.get()))
                .layer(new BiomeLayerOperations.RandomizeIntoNeighbor(1))
                .layer(new BiomeLayerOperations.Smooth())
                .layer(
                        new BiomeLayerOperations.Erode(SHELF_BORDER.get(), SHELF_BORDER_CRACKLE.get()),
                        new BiomeLayerOperations.CreateBorders(
                                Set.of(UPPER_SHELF.get(), UPPER_SHELF_PLATEAU.get(),
                                       LOWER_SHELF.get(), SHELF_BORDER.get(), ASH_DUNES.get(), ASH_STEPPE.get(), HEATH.get(), HEATH_THICKET.get()),
                                Set.of(SEA.get(), BRINE_SWAMP.get()),
                                BEACH.get()
                        ),
                        ReplaceOperation.builder()
                                .noise(noiseRandom, FNLNoiseProvider.create("beachiness", scale/500F))
                                .replace(BEACH).above(0.0F).with(LOWER_SHELF)
                                .build()
                )
                .zoom()
                .layer(new BiomeLayerOperations.RandomizeIntoNeighbor(1))
                .zoom()
                .layer(new BiomeLayerOperations.RandomizeIntoNeighbor(1))
                .layer(new BiomeLayerOperations.Smooth())
                // final smooth op, to remove any weird micro-biomes
                .layer(new BiomeLayerOperations.Smooth())
                .build(randomState);
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        Set<Holder<Biome>> possibleBiomes = new HashSet<>();
        // base biomes
        Collections.addAll(possibleBiomes, underground, aquifer);

        // biomes from surface resolution
        for (ProtoBiome protoBiome : ClinkerRegistries.PROTO_BIOME_REGISTRY)
            possibleBiomes.add(protoBiome.biome.map(biomeGetter::getOrThrow).orElse(voidBiome));

        // biomes from world features
        ClinkerRegistries.WORLD_FEATURE_PLACEMENT_REGISTRY.stream()
                .mapMulti(WorldFeaturePlacement::collectPossibleTypes)
                .<ResourceKey<Biome>>mapMulti(WorldFeature.Type::collectPossibleBiomes)
                .map(biomeGetter::getOrThrow)
                .forEach(possibleBiomes::add);

        return possibleBiomes.stream();
    }
    @Override
    public Holder<Biome> getNoiseBiome(int qX, int qY, int qZ, Climate.Sampler sampler) {
        return getNoiseBiome(qX, qY, qZ, (BiomeCache2d) null);
    }
    @Override
    public Set<Holder<Biome>> getBiomesWithin(int x, int y, int z, int radius, Climate.Sampler sampler) {
        return this.getBiomesWithin(x, y, z, x + radius, y + radius, z + radius);
    }
    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    public BiomeCache2d createSurfaceBiomeCache(int minQX, int minQZ, int maxQX, int maxQZ) {
        BiomeCache2d cache = new BiomeCache2d(minQX, minQZ, maxQX, maxQZ);
        ProtoBiome[] protoBiomes = surfaceBiomeResolver.getProtoBiomeArea(minQX, minQZ, maxQX, maxQZ);
        for (int i = 0; i < protoBiomes.length; i++) {
            Holder<Biome> biome = biomeByProtoBiomeId[protoBiomes[i].id];
            cache.biomes[i] = biome;
            cache.containedBiomes.add(biome);
        }
        return cache;
    }

    public Holder<Biome> getSurfaceBiome(int qX, int qZ) {
        return biomeByProtoBiomeId[surfaceBiomeResolver.getProtoBiome(qX, qZ).id];
    }
    public Holder<Biome> modifySurfaceBiome(int qX, int qY, int qZ, Holder<Biome> surfaceBiome, Holder<Biome> groundBiome) {
        if (qY < 0) return aquifer;
        int baseHeight = BiomeGenerationInfo.fromBiome(groundBiome).shaper().baseHeight;
        if (qY < QuartPos.fromBlock(baseHeight) - 4) return underground;
        return surfaceBiome;
    }
    public Holder<Biome> getNoiseBiome(int qX, int qY, int qZ, @Nullable BiomeCache2d surfaceBiomeCache) {
        Holder<Biome> surfaceBiome = surfaceBiomeCache == null ? getSurfaceBiome(qX, qZ) : surfaceBiomeCache.retrieve(qX, qZ);
        return modifySurfaceBiome(qX, qY, qZ, surfaceBiome, surfaceBiome);
    }
    public Set<Holder<Biome>> getBiomesWithin(int bX1, int bY1, int bZ1, int bX2, int bY2, int bZ2) {
        int minQX = QuartPos.fromBlock(Math.min(bX1, bX2)),
            minQY = QuartPos.fromBlock(Math.min(bY1, bY2)),
            minQZ = QuartPos.fromBlock(Math.min(bZ1, bZ2));
        int maxQX = QuartPos.fromBlock(Math.max(bX1, bX2)) + 1,
            maxQY = QuartPos.fromBlock(Math.max(bY1, bY2)) + 1,
            maxQZ = QuartPos.fromBlock(Math.max(bZ1, bZ2)) + 1;
        BiomeCache2d surfaceCache = createSurfaceBiomeCache(minQX, minQZ, maxQX, maxQZ);
        Set<Holder<Biome>> set = Sets.newHashSet();
        for (int qX = minQX; qX <= maxQX; qX++) {
            for (int qY = minQY; qY <= maxQY; qY++) {
                for (int qZ = minQZ; qZ <= maxQZ; qZ++) {
                    set.add(this.getNoiseBiome(qX, qY, qZ, surfaceCache));
                }
            }
        }
        return set;
    }
}
