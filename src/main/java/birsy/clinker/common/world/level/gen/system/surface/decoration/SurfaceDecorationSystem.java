package birsy.clinker.common.world.level.gen.system.surface.decoration;

import birsy.clinker.common.world.level.gen.system.biome.BiomeGenerationInfo;
import birsy.clinker.common.world.level.gen.system.biome.placement.BiomeList;
import birsy.clinker.common.world.level.gen.system.sampling.noise.NoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.noise.NoiseSampler;
import birsy.clinker.common.world.level.gen.system.sampling.noise.OpenSimplex2NoiseProvider;
import birsy.clinker.core.Clinker;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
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

public final class SurfaceDecorationSystem {
    private static final ResourceLocation SURFACE_BUILDER_RANDOM = Clinker.resource("surface_builder_random");
    private static final NoiseProvider BIOME_OFFSET_PROVIDER = OpenSimplex2NoiseProvider.create("biome_offset", 1.0 / 20.0, 4.0 / 20.0);

    public SurfaceDecorationSystem(BiomeList biomes) {
        for (Holder<Biome> biome : biomes.possibleBiomes())
            BiomeGenerationInfo.fromBiome(biome).decorator().initialize();
    }

    public void decorate(WorldGenLevel level, ChunkAccess chunk, RandomState randomState) {
        new Runner(level, chunk, randomState).decorate();
    }

    private static final class Runner {
        private final WorldGenLevel level;
        private final ChunkAccess chunk;
        private final int minX, minZ;
        private final ChunkAccess[][] neighboringChunks = new ChunkAccess[3][3];
        private final PositionalRandomFactory randomFactory;
        private final SurfaceDecorationContext context;
        private final List<BlockSpan>[][] spans;
        private final Map<SurfaceDecorator, NoiseSampler[]> decoratorToSamplers = new HashMap<>(4);
        private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        private final NoiseSampler biomeOffsetNoise;

        public Runner(WorldGenLevel level, ChunkAccess chunk, RandomState randomState) {
            this.level = level;
            this.chunk = chunk;

            ChunkPos chunkPos = chunk.getPos();
            this.minX = chunkPos.getMinBlockX();
            this.minZ = chunkPos.getMinBlockZ();

            for (int dx = 0; dx < 3; dx++) {
                for (int dz = 0; dz < 3; dz++) {
                    neighboringChunks[dx][dz] = dx == 1 && dz == 1
                            ? chunk
                            : level.getChunk(chunkPos.x + dx - 1, chunkPos.z + dz - 1);
                }
            }

            this.randomFactory = randomState.getOrCreateRandomFactory(SURFACE_BUILDER_RANDOM);
            this.context = new SurfaceDecorationContext(level, chunk, randomFactory.at(chunkPos.x, 0, chunkPos.z));
            this.biomeOffsetNoise = BIOME_OFFSET_PROVIDER.fromRandom(randomFactory);

            this.spans = buildSpansForChunk();
        }

        public void decorate() {
            fillChunk();
            for (int z = 0; z < 16; z++)
                for (int x = 0; x < 16; x++)
                    decorateColumn(x, z);
        }

        private NoiseSampler[] samplersFor(SurfaceDecorator decorator) {
            return decoratorToSamplers.computeIfAbsent(decorator, (dec) -> {
                List<NoiseProvider> noiseProviders = new ArrayList<>();
                dec.declareDependencies(noiseProviders::add);
                NoiseSampler[] samplers = new NoiseSampler[noiseProviders.size()];
                for (int j = 0; j < noiseProviders.size(); j++) {
                    NoiseProvider provider = noiseProviders.get(j);
                    samplers[j] = provider.fromRandom(randomFactory.fromHashOf(provider.name()));
                }
                return samplers;
            });
        }

        private void fillChunk() {
            int minSection = chunk.getMinSection(), maxSection = chunk.getMaxSection();

            for (int sectionY = minSection; sectionY < maxSection; sectionY++) {
                int index = sectionY - minSection;
                LevelChunkSection section = chunk.getSection(index);
                if (section.hasOnlyAir()) continue;
                int minY = SectionPos.sectionToBlockCoord(sectionY);

                if (isNearBiomeBorder(index)) fillNonUniformSection(section, minY);
                else fillUniformSection(section, minY);
            }
        }
        private void fillUniformSection(LevelChunkSection section, int startY) {
            Holder<Biome> biome = section.getBiomes().get(0, 0, 0);
            SurfaceDecorator decorator = BiomeGenerationInfo.fromBiome(biome).decorator();
            NoiseSampler[] samplers = samplersFor(decorator);

            for (int sY = 0; sY < SectionPos.SECTION_SIZE; sY++) {
                int y = startY + sY;
                for (int sZ = 0; sZ < SectionPos.SECTION_SIZE; sZ++) {
                    int z = minZ + sZ;
                    for (int sX = 0; sX < SectionPos.SECTION_SIZE; sX++) {
                        int x = minX + sX;
                        if (!section.getBlockState(sX, sY, sZ).isSolid()) continue;

                        BlockState state = decorator.getFillBlock(x, y, z, samplers);
                        if (state != null) section.setBlockState(sX, sY, sZ, state, false);
                    }
                }
            }
        }
        private void fillNonUniformSection(LevelChunkSection section, int startY) {
            for (int sY = 0; sY < SectionPos.SECTION_SIZE; sY++) {
                int y = startY + sY;
                for (int sZ = 0; sZ < SectionPos.SECTION_SIZE; sZ++) {
                    int z = minZ + sZ;
                    for (int sX = 0; sX < SectionPos.SECTION_SIZE; sX++) {
                        int x = minX + sX;
                        if (!section.getBlockState(sX, sY, sZ).isSolid()) continue;

                        Holder<Biome> biome = sampleBiome(x, y, z);
                        SurfaceDecorator decorator = BiomeGenerationInfo.fromBiome(biome).decorator();

                        BlockState state = decorator.getFillBlock(x, y, z, samplersFor(decorator));
                        if (state != null) section.setBlockState(sX, sY, sZ, state, false);
                    }
                }
            }
        }
        private boolean isNearBiomeBorder(int index) {
            Holder<Biome> expected = chunk.getSection(index).getBiomes().get(0, 0, 0);

            for (ChunkAccess[] row : neighboringChunks) {
                for (ChunkAccess neighbor : row) {
                    LevelChunkSection[] sections = neighbor.getSections();
                    int from = Math.max(0, index - 1), to = Math.min(sections.length - 1, index + 1);
                    for (int sY = from; sY <= to; sY++) {
                        if (sections[sY].getBiomes().maybeHas(biome -> biome != expected)) return true;
                    }
                }
            }
            return false;
        }

        private List<BlockSpan>[][] buildSpansForChunk() {
            List<BlockSpan>[][] result = new List[18][18];

            for (int localX = 0; localX < 18; localX++) {
                int worldX = minX + localX - 1;
                int chunkOffsetX = localX == 0 ? 0 : (localX == 17 ? 2 : 1);

                for (int localZ = 0; localZ < 18; localZ++) {
                    int worldZ = minZ + localZ - 1;
                    int chunkOffsetZ = localZ == 0 ? 0 : (localZ == 17 ? 2 : 1);

                    int startY = level.getHeight(Heightmap.Types.OCEAN_FLOOR, worldX, worldZ);
                    result[localX][localZ] = buildSpansForColumn(neighboringChunks[chunkOffsetX][chunkOffsetZ], worldX, worldZ, startY);
                }
            }

            return result;
        }
        private List<BlockSpan> buildSpansForColumn(ChunkAccess target, int worldX, int worldZ, int startY) {
            List<BlockSpan> result = new ArrayList<>();
            int minBuildHeight = chunk.getMinBuildHeight();
            boolean solid = false;
            BlockState spanTopState = Blocks.VOID_AIR.defaultBlockState();
            int spanTopY = Integer.MAX_VALUE;
            BlockState previousState = Blocks.VOID_AIR.defaultBlockState();
            BlockState airState = Blocks.AIR.defaultBlockState();

            int sx = SectionPos.sectionRelative(worldX),
                sz = SectionPos.sectionRelative(worldZ);

            int y = startY;
            while (y >= minBuildHeight) {
                int sectionIndex = target.getSectionIndex(y);
                if (sectionIndex < 0 || sectionIndex >= target.getSectionsCount()) {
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

                LevelChunkSection section = target.getSection(sectionIndex);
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

            return result;
        }
        private void decorateColumn(int localX, int localZ) {
            List<BlockSpan> column = spans[localX + 1][localZ + 1];
            // skip the first span, as it is always air
            // iterate in reverse order so that ceilings don't override floors on thin surfaces
            for (int i = column.size() - 1; i >= 1; i--) {
                // decorate each span!
                BlockSpan previousSpan = column.get(i - 1);
                BlockSpan span = column.get(i);

                int x = minX + localX, z = minZ + localZ;
                boolean floor = span.solid();
                int surfaceY = floor ? span.topY() : span.topY() + 1;

                Holder<Biome> biome = sampleBiome(x, surfaceY, z);
                SurfaceDecorator decorator = BiomeGenerationInfo.fromBiome(biome).decorator();

                int maxUpwardsOffset = 0, maxDownwardsOffset = 0;
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    List<BlockSpan> adjacentColumn = spans[localX + 1 + direction.getStepX()][localZ + 1 + direction.getStepZ()];
                    BlockSpan adjacentSpan = BlockSpan.spanAtY(adjacentColumn, surfaceY);
                    if (floor) {
                        int sY = surfaceY + 1;
                        if (adjacentSpan.solid()) maxUpwardsOffset = Math.max(maxUpwardsOffset, adjacentSpan.topY() - sY + 1);
                        else maxDownwardsOffset = Math.max(maxDownwardsOffset, sY - adjacentSpan.bottomY());
                    } else {
                        int sY = surfaceY - 1;
                        if (adjacentSpan.solid()) maxDownwardsOffset = Math.max(maxDownwardsOffset, sY - adjacentSpan.bottomY() + 1);
                        else maxUpwardsOffset = Math.max(maxUpwardsOffset, adjacentSpan.topY() - sY);
                    }
                }

                int maximumDepth = floor ? span.height() : previousSpan.height();
                Direction surfaceNormal = floor ? Direction.DOWN : Direction.UP;
                BlockState surfaceState = floor ? previousSpan.bottomState() : span.topState();

                context.updateForSurface(
                        surfaceY, surfaceNormal, surfaceState,
                        maxUpwardsOffset, maxDownwardsOffset, maximumDepth, i == 1,
                        samplersFor(decorator)
                );
                pos.set(x, surfaceY, z);
                decorator.decorateSurface(pos, context);
            }
        }

        Holder<Biome> sampleBiome(int x, int y, int z) {
            float[] sample = biomeOffsetNoise.sampleSet(x, y, z);
            float biomeOffsetX = sample[0] * 4, biomeOffsetZ = sample[1] * 4, biomeOffsetY = sample[2] * 4 + 4;
            int qX = QuartPos.fromBlock(Math.round(x + biomeOffsetX)),
                qY = QuartPos.fromBlock(Math.round(Mth.clamp(y + biomeOffsetY, level.getMinBuildHeight(), level.getMaxBuildHeight() - 1))),
                qZ = QuartPos.fromBlock(Math.round(z + biomeOffsetZ));
            return level.getNoiseBiome(qX, qY, qZ);
        }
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
