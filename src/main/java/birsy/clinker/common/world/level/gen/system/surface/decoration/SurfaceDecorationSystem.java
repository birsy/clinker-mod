package birsy.clinker.common.world.level.gen.system.surface.decoration;

import birsy.clinker.common.world.level.gen.system.biome.BiomeGenerationInfo;
import birsy.clinker.common.world.level.gen.system.biome.placement.BiomeList;
import birsy.clinker.common.world.level.gen.system.sampling.noise.FNLNoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.noise.NoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.noise.NoiseSampler;
import birsy.clinker.core.Clinker;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.*;

public class SurfaceDecorationSystem {
    private static final ResourceLocation SURFACE_BUILDER_RANDOM = Clinker.resource("surface_builder_random");

    protected final BlockState defaultBlock;

    public SurfaceDecorationSystem(BlockState defaultBlock, BiomeList biomes) {
        this.defaultBlock = defaultBlock;
        for (Holder<Biome> biome : biomes.possibleBiomes()) {
            BiomeGenerationInfo.fromBiome(biome).decorator().initialize();
        }
    }

    public void decorate(WorldGenLevel level, ChunkAccess chunk, RandomState randomState) {
        List<BlockSpan>[][] spans = this.buildSpansForChunk(level, chunk);

        ChunkPos chunkPos = chunk.getPos();
        int minX = chunkPos.getMinBlockX(), minZ = chunkPos.getMinBlockZ();
        List<BlockSpan>[] adjacencies = new List[4];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        PositionalRandomFactory randomFactory = randomState.getOrCreateRandomFactory(SURFACE_BUILDER_RANDOM);
        RandomSource random = randomFactory.at(chunk.getPos().x, 0, chunk.getPos().z);

        SurfaceDecorationContext surfaceDecorationContext = new SurfaceDecorationContext(level, chunk, random);
        NoiseSampler biomeOffsetSampler = FNLNoiseProvider.create("biomeOffset").fromRandom(randomFactory.fromHashOf("biomeOffset"));

        Map<SurfaceDecorator, NoiseSampler[]> decoratorToSamplers = new HashMap<>(4);

        fillChunk(decoratorToSamplers, randomFactory, level, chunk);
        for (int z = 0; z < 16; z++) {
            int cZ = z + 1,
                wZ = z + minZ;
            for (int x = 0; x < 16; x++) {
                int cX = x + 1,
                    wX = x + minX;
                List<BlockSpan> column = spans[cX][cZ];
                int i = 0;
                for (Direction direction : Direction.Plane.HORIZONTAL)
                    adjacencies[i++] = spans[cX + direction.getStepX()][cZ + direction.getStepZ()];

                double biomeOffsetX = biomeOffsetSampler.sample(wX / 4.0, wZ / 4.0) * 5,
                       biomeOffsetY = biomeOffsetSampler.sample(wX / 32.0 + 500, wZ / 32.0) * 5,
                       biomeOffsetZ = biomeOffsetSampler.sample(wX / 4.0, wZ / 4.0 + 500) * 5;
                int qX = QuartPos.fromBlock(minX + (int) Math.round(x + biomeOffsetX)),
                    qZ = QuartPos.fromBlock(minZ + (int) Math.round(z + biomeOffsetZ));
                decorateColumn(pos, wX, wZ, qX, qZ, biomeOffsetY, column, adjacencies, decoratorToSamplers, randomFactory, level, chunk, surfaceDecorationContext);
            }
        }
    }

    List<BlockSpan>[][] buildSpansForChunk(WorldGenLevel level, ChunkAccess chunk) {
        List<BlockSpan>[][] spans = new List[18][18];

        int minBuildHeight = chunk.getMinBuildHeight();
        ChunkPos chunkPos = chunk.getPos();
        int minBlockX = chunkPos.getMinBlockX() - 1,
            minBlockZ = chunkPos.getMinBlockZ() - 1;

        ChunkAccess[][] neighboringChunks = new ChunkAccess[3][3];
        neighboringChunks[1][1] = chunk;

        for (int localX = 0; localX < 18; localX++) {
            int worldX = localX + minBlockX;
            int chunkOffsetX = 1 + (localX == 0 ? -1 : (localX == 17 ? 1 : 0));

            for (int localZ = 0; localZ < 18; localZ++) {
                int worldZ = localZ + minBlockZ;
                int chunkOffsetZ = 1 + (localZ == 0 ? -1 : (localZ == 17 ? 1 : 0));

                ChunkAccess targetChunk = neighboringChunks[chunkOffsetX][chunkOffsetZ];
                if (targetChunk == null) {
                    targetChunk = level.getChunk(chunkPos.x + (chunkOffsetX - 1), chunkPos.z + (chunkOffsetZ - 1));
                    neighboringChunks[chunkOffsetX][chunkOffsetZ] = targetChunk;
                }

                int startY = level.getHeight(Heightmap.Types.OCEAN_FLOOR, worldX, worldZ);
                spans[localX][localZ] = buildSpansForColumn(targetChunk, worldX, worldZ, startY, minBuildHeight);
            }
        }

        return spans;
    }
    List<BlockSpan> buildSpansForColumn(ChunkAccess chunk, int worldX, int worldZ, int startY, int minBuildHeight) {
        List<BlockSpan> result = new ArrayList<>();
        boolean solid = false;
        BlockState spanTopState = Blocks.VOID_AIR.defaultBlockState();
        int spanTopY = Integer.MAX_VALUE;
        BlockState previousState = Blocks.VOID_AIR.defaultBlockState();
        BlockState airState = Blocks.AIR.defaultBlockState();

        int sx = SectionPos.sectionRelative(worldX),
            sz = SectionPos.sectionRelative(worldZ);

        int y = startY;
        while (y >= minBuildHeight) {
            int sectionIndex = chunk.getSectionIndex(y);
            if (sectionIndex < 0 || sectionIndex >= chunk.getSectionsCount()) {
                if (solid) {
                    result.add(new BlockSpan(previousState, y + 1, spanTopState, spanTopY, true));
                    solid = false;
                    spanTopState = airState;
                    spanTopY = y;
                }
                previousState = airState;
                y--;
                continue;
            }

            LevelChunkSection section = chunk.getSection(sectionIndex);
            int sy = SectionPos.sectionRelative(y);
            int sectionMinY = y - sy;

            if (section.hasOnlyAir()) {
                // whole section is air, can mostly skip
                if (solid) {
                    result.add(new BlockSpan(previousState, y + 1, spanTopState, spanTopY, true));
                    solid = false;
                    spanTopState = airState;
                    spanTopY = y;
                }
                previousState = airState;
                y = sectionMinY - 1;
            } else {
                // section has content
                for (; sy >= 0 && y >= minBuildHeight; sy--, y--) {
                    BlockState currentState = section.getBlockState(sx, sy, sz);
                    boolean nextSolid = currentState.isSolid();
                    if (solid != nextSolid) {
                        result.add(new BlockSpan(previousState, y + 1, spanTopState, spanTopY, solid));
                        solid = nextSolid;
                        spanTopState = currentState;
                        spanTopY = y;
                    }
                    previousState = currentState;
                }
            }
        }
        // finish off the final span
        result.add(new BlockSpan(Blocks.VOID_AIR.defaultBlockState(), minBuildHeight, spanTopState, spanTopY, solid));
        // void span
        result.add(new BlockSpan(Blocks.VOID_AIR.defaultBlockState(), Integer.MIN_VALUE, Blocks.VOID_AIR.defaultBlockState(), minBuildHeight, solid));

        return result;
    }

    void decorateColumn(BlockPos.MutableBlockPos pos, int x, int z, int qX, int qZ, double biomeOffsetY,
                        List<BlockSpan> column, List<BlockSpan>[] adjacentColumns, Map<SurfaceDecorator, NoiseSampler[]> decoratorToSamplers,
                        PositionalRandomFactory randomFactory, WorldGenLevel level, ChunkAccess chunk, SurfaceDecorationContext context) {
        // skip the first span, as it is always air
        // the last span, too, is the void
        for (int i = 1; i < column.size() - 1; i++) {
            BlockSpan previousSpan = column.get(i - 1);
            BlockSpan span = column.get(i);
            BlockSpan nextSpan = column.get(i + 1);
            decorateSpan(pos, x, z, qX, qZ, i == 1,
                    previousSpan, span, nextSpan, adjacentColumns,
                    decoratorToSamplers, randomFactory, level, context
            );
        }
    }

    void fillChunk(Map<SurfaceDecorator, NoiseSampler[]> decoratorToSamplers, PositionalRandomFactory randomFactory, WorldGenLevel level, ChunkAccess chunk) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minSection = chunk.getMinSection(), maxSection = chunk.getMaxSection();
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();

        for (int sectionIndex = minSection; sectionIndex < maxSection; sectionIndex++) {
            LevelChunkSection section = chunk.getSection(sectionIndex - minSection);
            if (section.hasOnlyAir()) continue;
            int sectionY = SectionPos.sectionToBlockCoord(sectionIndex);

            // precompute all biome samplers...
            section.getBiomes().getAll(
                    biome -> decoratorToSamplers.computeIfAbsent(BiomeGenerationInfo.fromBiome(biome).decorator(), key -> fillNoiseSamplers(randomFactory, key))
            );

            for (int sY = 0; sY < SectionPos.SECTION_SIZE; sY++) {
                int y = sectionY + sY;
                pos.setY(y);
                int qY = QuartPos.fromBlock(sY);

                for (int sZ = 0; sZ < SectionPos.SECTION_SIZE; sZ++) {
                    int z = minZ + sZ;
                    pos.setZ(z);
                    int qZ = QuartPos.fromBlock(sZ);

                    for (int sX = 0; sX < SectionPos.SECTION_SIZE; sX++) {
                        int x = minX + sX;
                        pos.setX(x);
                        int qX = QuartPos.fromBlock(sX);

                        Holder<Biome> biome = section.getNoiseBiome(qX, qY, qZ);
                        SurfaceDecorator decorator = BiomeGenerationInfo.fromBiome(biome).decorator();

                        if (!section.getBlockState(sX, sY, sZ).isSolid()) continue;
                        BlockState state = decorator.getFillBlock(pos, decoratorToSamplers.get(decorator));
                        if (state == null) continue;
                        section.setBlockState(sX, sY, sZ, state);
                    }
                }
            }
        }
    }

    void decorateSpan(BlockPos.MutableBlockPos pos, int x, int z, int qX, int qZ, boolean visibleToSky,
                      BlockSpan previousSpan, BlockSpan span, BlockSpan nextSpan, List<BlockSpan>[] adjacentColumns,
                      Map<SurfaceDecorator, NoiseSampler[]> decoratorToSamplers, PositionalRandomFactory randomFactory, WorldGenLevel level,
                      SurfaceDecorationContext context) {
        int surfaceY = span.topY();
        boolean floor = span.solid();
        if (!floor) surfaceY++;
        // determine biome
        int qY = QuartPos.fromBlock(surfaceY);
        Holder<Biome> biome = level.getNoiseBiome(qX, qY, qZ);
        SurfaceDecorator decorator = BiomeGenerationInfo.fromBiome(biome).decorator();

        // determine slope
        int maxUpwardsOffset = 0, maxDownwardsOffset = 0;
        for (int j = 0; j < adjacentColumns.length; j++) {
            BlockSpan adjacentSpan = BlockSpan.spanAtY(adjacentColumns[j], surfaceY);
            if (floor) {
                int sY = surfaceY + 1;
                if (adjacentSpan.solid()) maxUpwardsOffset = Math.max(maxUpwardsOffset, adjacentSpan.topY() - sY + 1);
                else maxDownwardsOffset = Math.max(maxDownwardsOffset, sY - adjacentSpan.bottomY());
            } else {
                int sY = surfaceY - 1;
                if (adjacentSpan.solid()) maxDownwardsOffset = Math.max(maxDownwardsOffset, sY - adjacentSpan.bottomY());
                else maxUpwardsOffset = Math.max(maxUpwardsOffset, adjacentSpan.topY() - sY);
            }
        }

        int maximumDepth = floor ? span.height() : previousSpan.height();
        Direction surfaceNormal = floor ? Direction.DOWN : Direction.UP;
        BlockState surfaceState = floor ? previousSpan.bottomState() : nextSpan.topState();

        context.updateForSurface(
                surfaceY, surfaceNormal, surfaceState,
                maxUpwardsOffset, maxDownwardsOffset, maximumDepth, visibleToSky,
                decoratorToSamplers.computeIfAbsent(decorator, key -> fillNoiseSamplers(randomFactory, key))
        );
        pos.set(x, surfaceY, z);
        decorator.decorateSurface(pos, context);
    }

    static NoiseSampler[] fillNoiseSamplers(PositionalRandomFactory randomFactory, SurfaceDecorator decorator) {
        List<NoiseProvider> noiseProviders = new ArrayList<>();
        decorator.declareDependencies(noiseProviders::add);
        NoiseSampler[] samplers = new NoiseSampler[noiseProviders.size()];
        for (int j = 0; j < noiseProviders.size(); j++) {
            NoiseProvider provider = noiseProviders.get(j);
            samplers[j] = provider.fromRandom(randomFactory.fromHashOf(provider.name()));
        }
        return samplers;
    }

    record BlockSpan(BlockState bottomState, int bottomY, BlockState topState, int topY, boolean solid) {
        public int height() { return topY - bottomY + 1; }

        public static int spanIndexAtY(List<BlockSpan> column, int y) {
            for (int i = 0; i < column.size(); i++) {
                if (column.get(i).bottomY <= y) return i;
            }
            return column.size() - 1;
        }
        public static BlockSpan spanAtY(List<BlockSpan> column, int y) {
            return column.get(spanIndexAtY(column, y));
        }
    }
}
