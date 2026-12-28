package birsy.clinker.common.world.level.gen;

import birsy.clinker.common.world.level.gen.content.synthesizers.OthershoreCaveSynthesizers;
import birsy.clinker.common.world.level.gen.system.biome.BiomeGenerationInfo;
import birsy.clinker.common.world.level.gen.system.biome.placement.BiomeCache2d;
import birsy.clinker.common.world.level.gen.system.biome.placement.BiomeList;
import birsy.clinker.common.world.level.gen.system.fluid.BFSBorderFluidField;
import birsy.clinker.common.world.level.gen.system.fluid.FluidField;
import birsy.clinker.common.world.level.gen.system.fluid.FluidFieldFiller;
import birsy.clinker.common.world.level.gen.system.fluid.FluidLevel;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeaturePlacementContext;
import birsy.clinker.common.world.level.gen.system.sampling.noise.FNLNoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.noise.NoiseSampler;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.DependencyRetriever;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.Synthesizer;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.SynthesizerCache;
import birsy.clinker.common.world.level.gen.system.surface.decoration.SurfaceDecorationSystem;
import birsy.clinker.common.world.level.gen.system.sampling.field.*;
import birsy.clinker.common.world.level.gen.system.metachunk.MetaChunkMapHolder;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeatureGenerationContext;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeatureSet;
import birsy.clinker.common.world.level.gen.system.surface.shape.SurfaceShapeSystem;
import birsy.clinker.common.world.level.gen.system.worldfeature.capabilities.*;
import birsy.clinker.core.Clinker;
import birsy.clinker.core.registry.ClinkerBlocks;
import birsy.clinker.core.registry.worldgen.ClinkerWorldFeatureCapabilities;
import birsy.clinker.core.util.MathUtils;
import birsy.clinker.core.util.profiling.ThreadSafeRunningAverageTracker;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.Util;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.joml.Vector2i;
import org.joml.Vector2ic;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

public class OthershoreChunkGenerator extends ChunkGenerator {
    public static final ThreadSafeRunningAverageTracker TIME_TRACKER = new ThreadSafeRunningAverageTracker();

    public static final MapCodec<OthershoreChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(
            obj -> obj.group(RegistryOps.retrieveGetter(Registries.BIOME),
                            OthershoreBiomeSource.CODEC.fieldOf("biome_source")
                                    .forGetter(OthershoreChunkGenerator::getBiomeSource))
                    .apply(obj, obj.stable(OthershoreChunkGenerator::new))
    );
    private static final ResourceLocation BEDROCK_RANDOM = Clinker.resource("bedrock");
    private static final BlockState BRIMSTONE = ClinkerBlocks.BRIMSTONE.get().defaultBlockState();

    private final Cache<Long, SynthesizerCache> synthesizerCaches = CacheBuilder.newBuilder().maximumSize(32).build();
    private final Cache<Long, NoiseFields> finalFieldsCache = CacheBuilder.newBuilder().maximumSize(32).build();

    final BiomeList biomeList;
    final SurfaceDecorationSystem surfaceDecorationSystem;
    final SurfaceShapeSystem surfaceShapeSystem;

    public OthershoreChunkGenerator(HolderGetter<Biome> biomeGetter, OthershoreBiomeSource biomeSource) {
        super(biomeSource);
        this.biomeList = biomeSource.biomeList;
        this.surfaceDecorationSystem = new SurfaceDecorationSystem(ClinkerBlocks.BRIMSTONE.get().defaultBlockState(), biomeList);
        this.surfaceShapeSystem = new SurfaceShapeSystem();
        biomeSource.initFromChunkGenerator(this);
    }

    // cache access
    private SynthesizerCache synthesizerCacheForChunk(LevelHeightAccessor level, RandomState randomState, ChunkPos pos) {
        int minX = pos.getMinBlockX(),
            minY = level.getMinBuildHeight(),
            minZ = pos.getMinBlockZ();
        int chunkHeight = level.getHeight();
        try {
            return synthesizerCaches.get(pos.toLong(), () -> new SynthesizerCache(minX, minY, minZ, chunkHeight, randomState));
        } catch (ExecutionException e) {
            throw new RuntimeException(e.getCause());
        }
    }
    private NoiseFields noiseFieldsForChunk(LevelHeightAccessor level, RandomState randomState, ChunkPos pos, boolean cacheResult) {
        if (cacheResult) {
            try {
                return finalFieldsCache.get(pos.toLong(), () -> computeNoiseFields(level, randomState, pos));
            } catch (ExecutionException e) {
                throw new RuntimeException(e.getCause());
            }
        } else {
            NoiseFields result = finalFieldsCache.getIfPresent(pos.toLong());
            if (result == null) result = computeNoiseFields(level, randomState, pos);
            return result;
        }
    }

    @Override
    public OthershoreBiomeSource getBiomeSource() {
        return (OthershoreBiomeSource) super.getBiomeSource();
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public void createStructures(RegistryAccess registryAccess, ChunkGeneratorStructureState structureState, StructureManager structureManager, ChunkAccess chunk, StructureTemplateManager structureTemplateManager) {
        super.createStructures(registryAccess, structureState, structureManager, chunk, structureTemplateManager);
    }

    @Override
    public CompletableFuture<ChunkAccess> createBiomes(RandomState randomState, Blender blender, StructureManager structureManager, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(Util.wrapThreadWithTaskName("clinker_wgen_fill_biomes",
                () -> doBiomeFillTask(this.getBiomeSource(), blender, randomState, structureManager, chunk)), Util.backgroundExecutor()
        );
    }

    private static final int BIOME_SPREAD_RADIUS = 32, QUART_BIOME_SPREAD_RADIUS = QuartPos.fromBlock(BIOME_SPREAD_RADIUS);
    private static final List<Vector2ic> BIOME_SPREAD_OFFSETS = Util.make(() -> {
        ArrayList<Vector2ic> list = new ArrayList<>();
        for (int x = -QUART_BIOME_SPREAD_RADIUS; x <= QUART_BIOME_SPREAD_RADIUS; x++) {
            for (int z = -QUART_BIOME_SPREAD_RADIUS; z <= QUART_BIOME_SPREAD_RADIUS; z++) {
                if (x == 0 && z == 0) continue;
                if (Mth.length(x, z) > QUART_BIOME_SPREAD_RADIUS) continue;
                list.add(new Vector2i(x, z));
            }
        }
        list.sort(Comparator.comparingDouble(Vector2ic::length));
        return list;
    });
    private record SurfaceBiomeSpan(Holder<Biome> biome, int startHeight) {}
    private static List<SurfaceBiomeSpan>[] createSurfaceBiomeColumns(BiomeCache2d surfaceBiomes, ChunkPos chunkPos) {
        int minQuartX = QuartPos.fromBlock(chunkPos.getMinBlockX());
        int minQuartZ = QuartPos.fromBlock(chunkPos.getMinBlockZ());
        int size = QuartPos.fromSection(1);

        List<SurfaceBiomeSpan>[] map = new List[size * size];

        for (int qX = 0; qX < size; qX++) {
            for (int qZ = 0; qZ < size; qZ++) {
                int x = minQuartX + qX, z = minQuartZ + qZ;

                List<SurfaceBiomeSpan> column = new ArrayList<>(3);
                Holder<Biome> own = surfaceBiomes.retrieve(x, z);
                BiomeGenerationInfo ownInfo = BiomeGenerationInfo.fromBiome(own);
                int top = ownInfo.shaper().minSurfaceY + ownInfo.verticalExtent();
                column.add(new SurfaceBiomeSpan(own, Integer.MIN_VALUE));

                for (Vector2ic offset : BIOME_SPREAD_OFFSETS) {
                    Holder<Biome> other = surfaceBiomes.retrieve(x + offset.x(), z + offset.y());
                    BiomeGenerationInfo otherInfo = BiomeGenerationInfo.fromBiome(other);
                    int otherTop = otherInfo.shaper().minSurfaceY + otherInfo.verticalExtent();

                    if (otherTop > top) {
                        column.add(new SurfaceBiomeSpan(other, top + 1));
                        top = otherTop;
                    }
                }

                map[qX * size + qZ] = column;
            }
        }
        return map;
    }
    private static Holder<Biome> biomeInColumn(List<SurfaceBiomeSpan> column, int y) {
        for (int i = column.size() - 1; i > 0; i--) {
            if (y >= column.get(i).startHeight()) return column.get(i).biome();
        }
        return column.get(0).biome();
    }

    private ChunkAccess doBiomeFillTask(OthershoreBiomeSource biomeSource, Blender blender, RandomState randomState, StructureManager structureManager, ChunkAccess chunk) {
        ChunkPos chunkPos = chunk.getPos();
        int minX = chunkPos.getMinBlockX(),
            minY = chunk.getMinBuildHeight(),
            minZ = chunkPos.getMinBlockZ();
        int sectionQuartSize = QuartPos.fromSection(1);

        int minQX = QuartPos.fromBlock(minX), minQZ = QuartPos.fromBlock(minZ);
        int padding = QUART_BIOME_SPREAD_RADIUS;
        BiomeCache2d surfaceBiomes = biomeSource.createSurfaceBiomeCache(
                minQX - padding, minQZ - padding,
                minQX + sectionQuartSize + padding, minQZ + sectionQuartSize + padding);
        List<SurfaceBiomeSpan>[] spreadSurfaceBiomes = createSurfaceBiomeColumns(surfaceBiomes, chunkPos);

        for (int section = chunk.getMinSection(); section < chunk.getMaxSection(); section++) {
            LevelChunkSection levelchunksection = chunk.getSection(chunk.getSectionIndexFromSectionY(section));
            PalettedContainer<Holder<Biome>> palettedcontainer = (PalettedContainer<Holder<Biome>>) levelchunksection.getBiomes();

            for (int qX = 0; qX < sectionQuartSize; qX++) {
                int globalBlockX = QuartPos.toBlock(qX) + minX;
                int globalQuartX = QuartPos.fromBlock(globalBlockX);
                for (int qY = 0; qY < sectionQuartSize; qY++) {
                    int globalBlockY = qY * QuartPos.SIZE + section * SectionPos.SECTION_SIZE;
                    int globalQuartY = QuartPos.fromBlock(globalBlockY);
                    for (int qZ = 0; qZ < sectionQuartSize; qZ++) {
                        int globalBlockZ = QuartPos.toBlock(qZ) + minZ;
                        int globalQuartZ = QuartPos.fromBlock(globalBlockZ);
                        List<SurfaceBiomeSpan> column = spreadSurfaceBiomes[qX * sectionQuartSize + qZ];
                        Holder<Biome> biome = biomeSource.modifySurfaceBiome(
                                globalQuartX, globalQuartY, globalQuartZ,
                                biomeInColumn(column, globalBlockY),
                                column.getFirst().biome()
                        );
                        palettedcontainer.getAndSetUnchecked(qX, qY, qZ, biome);
                    }
                }
            }
            levelchunksection.biomes = palettedcontainer;
        }

        SynthesizerCache cache = this.synthesizerCacheForChunk(chunk, randomState, chunkPos);
        WorldFeaturePlacementContext wfrContext = new WorldFeaturePlacementContext(this, this.getBiomeSource(), chunk, randomState);
        WorldFeatureGenerationContext wfgContext = new WorldFeatureGenerationContext(wfrContext, chunkPos, cache);
        WorldFeatureSet worldFeatures = ((MetaChunkMapHolder) (Object) randomState).clinker$metaChunkMap()
                .getWorldFeatures(minX, minZ, wfrContext);
        List<ModifiesBiome> biomeModifyingWorldFeatures = worldFeatures.byCapability(ClinkerWorldFeatureCapabilities.MODIFIES_BIOME.get());
        for (ModifiesBiome worldFeature : biomeModifyingWorldFeatures)
            worldFeature.modifyBiomes(chunk, surfaceBiomes, wfgContext);

        return chunk;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState, StructureManager structureManager, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(Util.wrapThreadWithTaskName("clinker_wgen_fill_noise",
                () -> this.doNoiseFillTask(blender, randomState, structureManager, chunk)), Util.backgroundExecutor()
        );
    }

    private record NoiseFields(InterpolatingField density, FluidField fluid) {
        BlockState stateAt(int localX, int localY, int localZ, int globalX, int globalY, int globalZ) {
            double noise = density.retrieve(localX, localY, localZ);
            double borderDistance = fluid.getBorderDistance(localX, localY, localZ);
            noise = MathUtils.smoothMin(noise, borderDistance, 2);

            if (noise <= 0) return BRIMSTONE;
            BlockState fluidState = fluid.getFluidState(globalX, globalY, globalZ);
            return fluidState != null ? fluidState : Blocks.AIR.defaultBlockState();
        }
    }

    private NoiseFields computeNoiseFields(LevelHeightAccessor level, RandomState randomState, ChunkPos chunkPos) {
        int minX = chunkPos.getMinBlockX(),
            minY = level.getMinBuildHeight(),
            minZ = chunkPos.getMinBlockZ();

        SynthesizerCache cache = synthesizerCacheForChunk(level, randomState, chunkPos);
        WorldFeaturePlacementContext wfrContext = new WorldFeaturePlacementContext(this, this.getBiomeSource(), level, randomState);
        WorldFeatureGenerationContext wfgContext = new WorldFeatureGenerationContext(wfrContext, chunkPos, cache);
        WorldFeatureSet worldFeatures = ((MetaChunkMapHolder) (Object) randomState).clinker$metaChunkMap()
                .getWorldFeatures(minX, minZ, wfrContext);

        int fluidCellWidth = 4, fluidCellHeight = 12;

        // the ultimate goal of biome construction will be to create the master Surface Synthesizer...
        int biomeMapPadding = surfaceShapeSystem.getBiomeCachePadding(fluidCellWidth * 2);
        BiomeCache2d biomeMap = this.getBiomeSource().createSurfaceBiomeCache(
                QuartPos.fromBlock(minX) - biomeMapPadding,
                QuartPos.fromBlock(minZ) - biomeMapPadding,
                QuartPos.fromBlock(minX + 16) + biomeMapPadding,
                QuartPos.fromBlock(minZ + 16) + biomeMapPadding
        );
        Synthesizer surfaceSynth = surfaceShapeSystem.createMasterSurfaceSynthesizer(chunkPos, biomeMap, worldFeatures, wfgContext);

        int seaFloorScanSize = Math.max(fluidCellWidth, surfaceSynth.resolution.yScale());
        int[] neighborhoodOffset = {0,0,  0,-1,  0,1,  -1,0,  1,0};
        for (int i = 0; i < neighborhoodOffset.length; i++) neighborhoodOffset[i] *= 3;
        Synthesizer seaFloorHeight = Synthesizer.builder("sea_floor_height")
                .withDependencies(surfaceSynth)
                .build(InterpolatingFieldResolution.COARSE_2D,
                        ctx -> {
                            int x = ctx.x(), z = ctx.z();
                            float resultHeight = surfaceSynth.maxY;

                            NEXT_OFFSET:
                            for (int i = 0; i < neighborhoodOffset.length; i += 2) {
                                int offsetX = x + neighborhoodOffset[i + 0],
                                    offsetZ = z + neighborhoodOffset[i + 1];
                                int y = surfaceSynth.minY, pY = y;
                                float dist = ctx.retrieveFromDependency(0, offsetX, y, offsetZ), pDist = dist;

                                if (dist > 0) {
                                    resultHeight = Math.min(resultHeight, y);
                                    continue NEXT_OFFSET;
                                }

                                for (; y <= resultHeight; y += seaFloorScanSize) {
                                    dist = ctx.retrieveFromDependency(0, offsetX, y, offsetZ);
                                    if (dist > 0) {
                                        float potentialResultHeight = Mth.lerp(
                                                Math.clamp(dist / (dist - pDist), 0, 1), y, pY
                                        );
                                        resultHeight = Math.min(resultHeight, potentialResultHeight);
                                        continue NEXT_OFFSET;
                                    }
                                    pY = y;
                                    pDist = dist;
                                }
                            }

                            return resultHeight;
                        }
                );
        DependencyRetriever seaFloorHeightRetriever = new DependencyRetriever.Field(minX, minY, minZ,
                cache.sampleThisChunk(seaFloorHeight, fluidCellWidth * 2)
        );

        // fluid field
        FluidFieldFiller filler = (x, y, z) -> {
            Holder<Biome> surfaceBiome = biomeMap.retrieve(QuartPos.fromBlock(x), QuartPos.fromBlock(z));
            BiomeGenerationInfo genInfo = BiomeGenerationInfo.fromBiome(surfaceBiome);
            int seaLevel = genInfo.seaLevel();
            double floorHeight = seaFloorHeightRetriever.retrieve(x, y, z) - fluidCellHeight * 2;
            if (seaLevel > floorHeight && y > floorHeight)
                return new FluidLevel(genInfo.seaLevel(), genInfo.seaBlock().get());
            if (y < 0)
                return new FluidLevel(-40, Blocks.WATER.defaultBlockState());
            return FluidLevel.EMPTY;
        };
        FluidField fluidField = new BFSBorderFluidField(randomState, level, chunkPos, filler, fluidCellWidth, fluidCellHeight, 1);
        fluidField.fill(
                null,
                seaFloorHeightRetriever,
                worldFeatures.byCapability(ModifiesFluids.class),
                wfgContext
        );

        int medianSurfaceY = (surfaceSynth.minY + surfaceSynth.maxY) / 2;
        Synthesizer caveEntranceMaskSynth = Synthesizer.builder("cave_entrances")
                .withDependencies(seaFloorHeight, OthershoreCaveSynthesizers.ENTRANCE_MASK)
                .withRange(surfaceSynth.minY - 20, surfaceSynth.maxY)
                .withDefaultValue(100F, -100F, medianSurfaceY)
                .build(InterpolatingFieldResolution.COARSE,
                        ctx -> {
                            float surfaceDistance = (ctx.dependentValue(0) - 20) - ctx.y();
                            return MathUtils.smoothMax(ctx.dependentValue(1), surfaceDistance, 6);
                        });

        Synthesizer caveSynth = Synthesizer.builder("caves")
                .withDependencies(OthershoreCaveSynthesizers.CAVES)
                .withRange(Integer.MIN_VALUE, surfaceSynth.maxY)
                .withDefaultValue(-100F)
                .withPasses(
                        worldFeatures.byCapability(ModifiesCaveSynthesizer.class).stream()
                                .map(modifier -> modifier.caveSynthesizerPass(Integer.MIN_VALUE, surfaceSynth.maxY, wfgContext))
                                .toArray(Synthesizer.Pass[]::new)
                ).build(InterpolatingFieldResolution.COARSE_XZ_FINE_Y, (ctx) -> ctx.dependentValue(0));

        Synthesizer surfaceAdjustedCaves = Synthesizer.builder("surface_adjusted_caves")
                .withDependencies(caveEntranceMaskSynth, caveSynth)
                .withRange(Integer.MIN_VALUE, surfaceSynth.maxY)
                .withDefaultValue(-100F)
                .build(InterpolatingFieldResolution.COARSE_XZ_FINE_Y,
                        (ctx) -> MathUtils.smoothMin(ctx.dependentValue(0), ctx.dependentValue(1), 4.0F)
                );

        // and combine that with the cave synthesizer to create the Final Density Synthesizer:tm:
        Synthesizer finalSynth = Synthesizer.builder("final_density")
                .withDependencies(surfaceSynth, surfaceAdjustedCaves)
                .withRange(Integer.MIN_VALUE, surfaceSynth.maxY + 4)
                .withDefaultValue(-100F, 100F, medianSurfaceY)
                .withPasses(
                        worldFeatures.byCapability(ModifiesFinalSynthesizer.class).stream()
                                .map(modifier -> modifier.finalSynthesizerPass(Integer.MIN_VALUE, surfaceSynth.maxY + 4, wfgContext))
                                .toArray(Synthesizer.Pass[]::new)
                ).build(InterpolatingFieldResolution.FINE,
                        (ctx) -> MathUtils.smoothMax(ctx.dependentValue(0), ctx.dependentValue(1), 4.0F)
                );

        InterpolatingField finalDensityField = cache.sampleThisChunk(finalSynth, 0);

        return new NoiseFields(finalDensityField, fluidField);
    }

    private ChunkAccess doNoiseFillTask(Blender blender, RandomState randomState, StructureManager structureManager, ChunkAccess chunk) {
        NoiseFields noiseFields = noiseFieldsForChunk(chunk, randomState, chunk.getPos(), false);
        InterpolatingField field = noiseFields.density();
        FluidField fluidField = noiseFields.fluid();

        ChunkPos chunkPos = chunk.getPos();
        int minX = chunkPos.getMinBlockX(),
                minY = chunk.getMinBuildHeight(),
                minZ = chunkPos.getMinBlockZ();
        int chunkHeight = chunk.getHeight();

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean[] filledWorldSurfaceHeight = new boolean[16 * 16],
                filledOceanFloorHeight = new boolean[16 * 16];
        Arrays.fill(filledWorldSurfaceHeight, false);
        Arrays.fill(filledOceanFloorHeight, false);
        Heightmap worldSurfaceHeightmap = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG),
                oceanFloorHeightmap = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);

        // create a placeholder noise field just for proper cell size, etc.
        InterpolatingFieldSampler sampler = InterpolatingFieldSampler.create(field, new InterpolatingField(0, 0, chunkHeight, 0));
        int y = chunk.getHeight() - 1;
        int globalY = y + minY;
        int sectionY = SectionPos.sectionRelative(globalY);
        int sectionIndex = chunk.getSectionIndex(globalY);
        LevelChunkSection section = chunk.getSection(sectionIndex);

        for (; y >= 0; y--) {
            pos.setY(globalY);

            // we actually iterate in reverse y order (for heightmap computation)
            // so we set the slice directly instead of advancing
            sampler.setSlice(y);

            // update section, if necessary
            int nextSectionIndex = chunk.getSectionIndex(globalY);
            if (nextSectionIndex != sectionIndex) {
                sectionIndex = nextSectionIndex;
                sectionY = SectionPos.sectionRelative(globalY);
                section = chunk.getSection(sectionIndex);
            }

            for (int z = 0; z < 16; z++) {
                int globalZ = z + minZ;
                pos.setZ(globalZ);

                for (int x = 0; x < 16; x++) {
                    int globalX = x + minX;
                    pos.setX(globalX);

                    double noise = sampler.sample();
                    double borderDistance = fluidField.getBorderDistance(x, y, z);
                    noise = MathUtils.smoothMin(noise, borderDistance, 2);

                    BlockState state = noise <= 0 ? BRIMSTONE : fluidField.getFluidState(globalX, globalY, globalZ);

                    if (state != null && !state.isAir()) {
                        section.setBlockState(x, sectionY, z, state, false);
                        // fill heightmaps
                        int heightmapIndex = x + z * 16;
                        if (!filledWorldSurfaceHeight[heightmapIndex]) {
                            worldSurfaceHeightmap.update(x, pos.getY(), z, state);
                            filledWorldSurfaceHeight[heightmapIndex] = true;
                        }
                        if (!filledOceanFloorHeight[heightmapIndex]) {
                            oceanFloorHeightmap.update(x, pos.getY(), z, state);
                            filledOceanFloorHeight[heightmapIndex] = true;
                        }
                    }
                    sampler.advanceX();
                }
                sampler.advanceZ();
            }
            globalY--;
            sectionY--;
        }

        return chunk;
    }

    @Override
    public void buildSurface(WorldGenRegion level, StructureManager structureManager, RandomState randomState, ChunkAccess chunk) {
        ChunkPos chunkPos = chunk.getPos();
        int minX = chunkPos.getMinBlockX(),
            minY = chunk.getMinBuildHeight(),
            minZ = chunkPos.getMinBlockZ();

        SynthesizerCache cache = this.synthesizerCacheForChunk(chunk, randomState, chunkPos);
        WorldFeaturePlacementContext wfrContext = new WorldFeaturePlacementContext(this, this.getBiomeSource(), level, randomState);
        WorldFeatureGenerationContext wfgContext = new WorldFeatureGenerationContext(wfrContext, chunkPos, cache);
        WorldFeatureSet worldFeatures = ((MetaChunkMapHolder) (Object) randomState).clinker$metaChunkMap()
                .getWorldFeatures(minX, minZ, wfrContext);
        surfaceDecorationSystem.decorate(level, chunk, randomState);

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(minX, minY, minZ);

        for (ModifiesSurfaceDecoration modifiesSurfaceDecoration : worldFeatures.byCapability(ClinkerWorldFeatureCapabilities.MODIFIES_SURFACE_DECORATION.get())) {
            modifiesSurfaceDecoration.modifySurfaceDecoration(level, chunk, wfgContext);
        }

        PositionalRandomFactory randomFactory = randomState.getOrCreateRandomFactory(BEDROCK_RANDOM);
        createBarrierrockLayer(chunk, randomFactory, pos, minX, minY, minZ);
        createBedrockLayer(chunk, randomFactory, pos, minX, minY, minZ);
    }

    private void createBedrockLayer(ChunkAccess chunk, PositionalRandomFactory random,
            BlockPos.MutableBlockPos pos, int minX, int minY, int minZ) {
        // bedrock
        // transition
        for (int y = 1; y < 4; y++) {
            pos.setY(minY + y);
            double bedrockFactor = 1.0 - (y / 4.0);
            for (int x = 0; x < 16; x++) {
                pos.setX(minX + x);
                for (int z = 0; z < 16; z++) {
                    pos.setZ(minZ + z);
                    double randomValue = random.at(pos.getX(), pos.getY(), pos.getZ()).nextDouble();
                    if (randomValue < bedrockFactor) {
                        chunk.setBlockState(pos, Blocks.BEDROCK.defaultBlockState(), false);
                    }
                }
            }
        }
        // base
        pos.setY(minY);
        for (int x = 0; x < 16; x++) {
            pos.setX(minX + x);
            for (int z = 0; z < 16; z++) {
                pos.setZ(minZ + z);
                chunk.setBlockState(pos, Blocks.BEDROCK.defaultBlockState(), false);
            }
        }
    }
    private void createBarrierrockLayer(ChunkAccess chunk, PositionalRandomFactory random, BlockPos.MutableBlockPos pos, int minX, int minY, int minZ) {
        NoiseSampler barrierRockSampler = FNLNoiseProvider.create("barrierRock").fromRandom(random.fromHashOf("barrierRock"));
        for (int x = 0; x < 16; x++) {
            pos.setX(minX + x);
            for (int z = 0; z < 16; z++) {
                pos.setZ(minZ + z);
                double noiseValue = Math.abs(barrierRockSampler.sample((x + minX) / 16.0, (z + minZ) / 16.0));
                for (int y = -3; y <= 3; y++) {
                    pos.setY(y);
                    double mixFactor = 1.0 - (Math.abs(y) / 4.0);
                    if (!chunk.getBlockState(pos).isSolid()) {
                        mixFactor -= 0.5;
                    }
                    if (noiseValue < mixFactor) {
                        chunk.setBlockState(pos, ClinkerBlocks.BARRIERROCK.get().defaultBlockState(), false);
                    }
                }
            }
        }
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
        super.applyBiomeDecoration(level, chunk, structureManager);
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        ChunkPos chunkPos = new ChunkPos(new BlockPos(x, 0, z));
        NoiseFields fields = noiseFieldsForChunk(level, random, chunkPos, true);
        int lX = x - chunkPos.getMinBlockX(), lZ = z - chunkPos.getMinBlockZ();
        BlockState[] column = new BlockState[level.getHeight()];
        for (int lY = 0; lY < level.getHeight(); lY++) {
            int y = lY + level.getMinBuildHeight();
            column[lY] = fields.stateAt(lX, lY, lZ, x, y, z);
        }
        return new NoiseColumn(level.getMinBuildHeight(), column);
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        NoiseColumn column = this.getBaseColumn(x, z, level, random);
        for (int y = level.getMaxBuildHeight() - 1; y >= level.getMinBuildHeight(); y--) {
            BlockState block = column.getBlock(y);
            if (type.isOpaque().test(block)) return y;
        }
        return level.getMinBuildHeight();
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {}

    @Override
    public void applyCarvers(
            WorldGenRegion level,
            long seed,
            RandomState random,
            BiomeManager biomeManager,
            StructureManager structureManager,
            ChunkAccess chunk,
            GenerationStep.Carving step
    ) {}

    @Override
    public void spawnOriginalMobs(WorldGenRegion level) {}

    @Override
    public int getMinY() {
        return -63;
    }

    @Override
    public int getGenDepth() {
        return 512;
    }

    @Override
    public int getSeaLevel() {
        return OthershoreGenerationConstants.SEA_HEIGHT;
    }
}
