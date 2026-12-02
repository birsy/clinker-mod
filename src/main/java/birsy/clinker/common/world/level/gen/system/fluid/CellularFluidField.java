package birsy.clinker.common.world.level.gen.system.fluid;

import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.WorldFeatureGenerationContext;
import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.capabilities.ModifiesFluids;
import birsy.clinker.common.world.level.gen.system.sampling.field.InterpolatingField;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.DependencyRetriever;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.Arrays;
import java.util.List;

// state map with cells, but nothing to compute borders
// not really needed but i'm trying out a couple different strategies for
// computing container borders right now so it's useful to have the base
// cell logic separated.
public class CellularFluidField implements FluidField {
    static final int[][] NEIGHBOR_OFFSETS = {
            // faces
            { 1,  0,  0}, {-1,  0,  0}, { 0,  1,  0}, { 0, -1,  0}, { 0,  0,  1}, { 0,  0, -1},
            // edges
            { 1,  1,  0}, { 1, -1,  0}, {-1,  1,  0}, {-1, -1,  0},
            { 1,  0,  1}, { 1,  0, -1}, {-1,  0,  1}, {-1,  0, -1},
            { 0,  1,  1}, { 0,  1, -1}, { 0, -1,  1}, { 0, -1, -1},
            // corners
            { 1,  1,  1}, { 1,  1, -1}, { 1, -1,  1}, { 1, -1, -1},
            {-1,  1,  1}, {-1,  1, -1}, {-1, -1,  1}, {-1, -1, -1},
    };

    final int cellWidth, cellHeight;
    final int halfCellWidth, halfCellHeight;
    final int paddingCells;

    final int cellCountXZ, cellCountY;
    final int cellLayerSize;
    final int minCellX, minCellY, minCellZ;
    final FluidCell[] cells;

    final int minX, minY, minZ;
    final int paddingBlocksXZ, paddingBlocksY;
    final int blockCountXZ, blockCountY;
    final int blockLayerSize;
    final BlockState[] fluidStates;

    final PositionalRandomFactory aquiferRandom;
    final FluidFieldFiller fluidFieldFiller;

    public CellularFluidField(
            RandomState randomState,
            LevelHeightAccessor level,
            ChunkPos chunkPos,
            FluidFieldFiller baseFluidFieldFiller,
            int cellWidth, int cellHeight,
            int paddingCells) {
        this.aquiferRandom = randomState.aquiferRandom();
        this.fluidFieldFiller = baseFluidFieldFiller;

        this.cellWidth = cellWidth;
        this.cellHeight = cellHeight;
        this.halfCellWidth = cellWidth / 2;
        this.halfCellHeight = cellHeight / 2;
        this.paddingCells = paddingCells;

        this.minX = chunkPos.getMinBlockX();
        this.minY = level.getMinBuildHeight();
        this.minZ = chunkPos.getMinBlockZ();
        this.paddingBlocksXZ = this.paddingCells * this.cellWidth;
        this.paddingBlocksY = this.paddingCells * this.cellHeight;
        this.blockCountXZ = 16 + this.paddingBlocksXZ * 2;
        this.blockCountY = level.getHeight() + this.paddingBlocksY * 2;
        this.blockLayerSize = this.blockCountXZ * this.blockCountXZ;
        this.fluidStates = new BlockState[this.blockLayerSize * this.blockCountY];
        Arrays.fill(this.fluidStates, Blocks.AIR.defaultBlockState());

        this.minCellX = Math.floorDiv(this.minX, this.cellWidth);
        this.minCellY = Math.floorDiv(this.minY, this.cellHeight);
        this.minCellZ = Math.floorDiv(this.minZ, this.cellWidth);
        this.cellCountXZ = (16 / this.cellWidth) + this.paddingCells * 2;
        this.cellCountY = (level.getHeight() / this.cellHeight) + this.paddingCells * 2;
        this.cellLayerSize = this.cellCountXZ * this.cellCountXZ;
        this.cells = new FluidCell[this.cellLayerSize * this.cellCountY];
    }

    @Override
    public double getBorderDistance(int localX, int localY, int localZ) {
        throw new UnsupportedOperationException();
    }

    @Override
    public BlockState getFluidState(int x, int y, int z) {
        int bX = x - this.minX + this.paddingBlocksXZ,
            bY = y - this.minY + this.paddingBlocksY,
            bZ = z - this.minZ + this.paddingBlocksXZ;
        int blockIndex = index(bX, bY, bZ, this.blockCountXZ, this.blockCountY);
        return this.fluidStates[blockIndex];
    }

    @Override
    public void fill(InterpolatingField waterfallPresence, DependencyRetriever seaFloorHeightRetriever, List<ModifiesFluids> fluidModifyingWorldFeatures, WorldFeatureGenerationContext worldFeatureContext) {
        this.initializeCells(seaFloorHeightRetriever, fluidModifyingWorldFeatures, worldFeatureContext);
        this.computeNeighborHomogeneity();
        this.computeFluidStates();
    }

    protected void initializeCells(DependencyRetriever seaFloorHeightRetriever, List<ModifiesFluids> fluidModifyingWorldFeatures, WorldFeatureGenerationContext worldFeatureContext) {
        for (int cY = 0; cY < this.cellCountY; cY++) {
            int globalCellY = cY + this.minCellY - this.paddingCells;
            for (int cZ = 0; cZ < this.cellCountXZ; cZ++) {
                int globalCellZ = cZ + this.minCellZ - this.paddingCells;
                for (int cX = 0; cX < this.cellCountXZ; cX++) {
                    int globalCellX = cX + this.minCellX - this.paddingCells;
                    // create a new cell!
                    RandomSource cellRandom = aquiferRandom.at(globalCellX, globalCellY, globalCellZ);
                    double centerX = globalCellX * this.cellWidth +  cellRandom.triangle(this.halfCellWidth, this.halfCellWidth),
                           centerY = globalCellY * this.cellHeight + cellRandom.triangle(this.halfCellWidth, this.halfCellWidth),
                           centerZ = globalCellZ * this.cellWidth +  cellRandom.triangle(this.halfCellWidth, this.halfCellWidth);
                    FluidLevel fluidLevel = this.fluidFieldFiller.compute((int)centerX, (int)centerY, (int)centerZ);
                    for (ModifiesFluids fluidModifyingWorldFeature : fluidModifyingWorldFeatures) {
                        fluidLevel = fluidModifyingWorldFeature.modifyFluidLevel(
                                centerX, centerY, centerZ,
                                fluidLevel, worldFeatureContext,
                                seaFloorHeightRetriever
                        );
                    }
                    this.cells[index(cX, cY, cZ, this.cellCountXZ, this.cellCountY)] =
                            new FluidCell(centerX, centerY, centerZ, fluidLevel, this.cellHeight);
                }
            }
        }
    }

    // accelerates some computations by telling if a cell has all required neighbors, etc.
    protected void computeNeighborHomogeneity() {
        for (int cY = 1; cY < this.cellCountY - 1; cY++) {
            for (int cZ = 0; cZ < this.cellCountXZ; cZ++) {
                NEXT_CELL:
                for (int cX = 0; cX < this.cellCountXZ; cX++) {
                    int cellIndex = index(cX, cY, cZ, this.cellCountXZ, this.cellCountY);
                    FluidCell cell = this.cells[cellIndex];
                    switch (cell.cellType) {
                        case FULL:
                            // if the cell is completely filled, check if all neighbors are completely full of the same state.
                            // if so, the cell is homogenous.
                            for (int[] neighborOffset : NEIGHBOR_OFFSETS) {
                                int nX = cX + neighborOffset[0], nY = cY + neighborOffset[1], nZ = cZ + neighborOffset[2];
                                if (outOfRange(nX, nY, nZ, cellCountXZ, cellCountY)) continue;
                                int neighborIndex = index(nX, nY, nZ, this.cellCountXZ, this.cellCountY);

                                FluidCell neighborCell = this.cells[neighborIndex];
                                if (neighborCell.fluidType() != cell.fluidType() ||
                                        neighborCell.cellType != CellType.FULL) {
                                    continue NEXT_CELL;
                                }
                            }
                            break;
                        case EMPTY:
                            // if the cell is completely empty, check if all neighbors are empty.
                            // if so, the cell is homogenous.
                            for (int[] neighborOffset : NEIGHBOR_OFFSETS) {
                                int nX = cX + neighborOffset[0], nY = cY + neighborOffset[1], nZ = cZ + neighborOffset[2];
                                if (outOfRange(nX, nY, nZ, cellCountXZ, cellCountY)) continue;
                                int neighborIndex = index(nX, nY, nZ, this.cellCountXZ, this.cellCountY);

                                FluidCell neighborCell = this.cells[neighborIndex];
                                if (neighborCell.cellType != CellType.EMPTY) {
                                    continue NEXT_CELL;
                                }
                            }
                            break;
                        case SURFACE:
                            for (int[] neighborOffset : NEIGHBOR_OFFSETS) {
                                int nX = cX + neighborOffset[0], nY = cY + neighborOffset[1], nZ = cZ + neighborOffset[2];
                                if (outOfRange(nX, nY, nZ, cellCountXZ, cellCountY)) continue;
                                int neighborIndex = index(nX, nY, nZ, this.cellCountXZ, this.cellCountY);
                                if (!cells[neighborIndex].fluidLevel.equals(cell.fluidLevel)) {
                                    continue NEXT_CELL;
                                }
                            }
                    }
                    // if it passes all tests, it's homogenous.
                    cell.homogenousWithNeighbors = true;
                }
            }
        }
    }

    // computes the value for each fluid state in our output array
    private final int[] cellNeighborIndices = new int[26];
    protected void computeFluidStates() {
        for (int cY = 0; cY < this.cellCountY; cY++) {
            for (int cZ = 0; cZ < this.cellCountXZ; cZ++) {
                for (int cX = 0; cX < this.cellCountXZ; cX++) {
                    int cellIndex = index(cX, cY, cZ, this.cellCountXZ, this.cellCountY);
                    FluidCell cell = this.cells[cellIndex];
                    int blockStartX = cX * this.cellWidth,
                        blockStartY = cY * this.cellHeight,
                        blockStartZ = cZ * this.cellWidth;

                    if (cell.cellType == CellType.EMPTY && cell.homogenousWithNeighbors)
                        continue;
                    if (cell.homogenousWithNeighbors) {
                        int blockEndY = Math.min(blockStartY + this.cellHeight, this.blockCountY);
                        int localSurfaceHeight = Math.min(
                                cell.fluidHeight() - this.minY + this.paddingBlocksY,
                                blockEndY
                        );
                        BlockState fluid = cell.fluidType();

                        // fill blocks directly
                        for (int bY = blockStartY; bY < localSurfaceHeight; bY++) {
                            for (int z = blockStartZ; z < blockStartZ + cellWidth; z++) {
                                int rowStart = index(blockStartX, bY, z, blockCountXZ, blockCountY),
                                    rowEnd = rowStart + cellWidth;
                                Arrays.fill(fluidStates, rowStart, rowEnd, fluid);
                            }
                        }
                    } else {
                        // create cell neighbors array
                        int validCellNeighborCount = 0;
                        for (int[] neighborOffset : NEIGHBOR_OFFSETS) {
                            int nX = cX + neighborOffset[0], nY = cY + neighborOffset[1], nZ = cZ + neighborOffset[2];
                            if (outOfRange(nX, nY, nZ, this.cellCountXZ, this.cellCountY)) continue;
                            cellNeighborIndices[validCellNeighborCount++] = index(nX, nY, nZ, this.cellCountXZ, this.cellCountY);
                        }

                        // fill blocks with voronoi testing
                        for (int bY = blockStartY; bY < blockStartY + cellHeight; bY++) {
                            int globalBlockY = bY - this.paddingBlocksY + this.minY;
                            for (int bZ = blockStartZ; bZ < blockStartZ + cellWidth; bZ++) {
                                int globalBlockZ = bZ - this.paddingBlocksXZ + this.minZ;
                                for (int bX = blockStartX; bX < blockStartX + cellWidth; bX++) {
                                    int globalBlockX = bX - this.paddingBlocksXZ + this.minX;

                                    FluidCell bestCell = cell;
                                    double bestDistance = cell.distanceSq(globalBlockX, globalBlockY, globalBlockZ);
                                    for (int i = 0; i < validCellNeighborCount; i++) {
                                        int neighborIndex = cellNeighborIndices[i];
                                        FluidCell neighborCell = this.cells[neighborIndex];
                                        double neighborDistance = neighborCell.distanceSq(globalBlockX, globalBlockY, globalBlockZ);
                                        if (neighborDistance < bestDistance) {
                                            bestCell = neighborCell;
                                            bestDistance = neighborDistance;
                                        }
                                    }

                                    BlockState state = bestCell.resolve(globalBlockY);
                                    int blockIndex = index(bX, bY, bZ, this.blockCountXZ, this.blockCountY);
                                    this.fluidStates[blockIndex] = state;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    static int index(int x, int y, int z, int sizeXZ, int sizeY) {
        return x + z * sizeXZ + y * sizeXZ * sizeXZ;
    }
    static boolean outOfRange(int x, int y, int z, int sizeXZ, int sizeY) {
        return x < 0 || x >= sizeXZ || y < 0 || y >= sizeY || z < 0 || z >= sizeXZ;
    }

    protected static final class FluidCell {
        final double centerX, centerY, centerZ;
        final FluidLevel fluidLevel;
        final CellType cellType;
        boolean homogenousWithNeighbors;

        FluidCell(double centerX, double centerY, double centerZ, FluidLevel fluidLevel, int cellHeight) {
            this.centerX = centerX;
            this.centerY = centerY;
            this.centerZ = centerZ;
            this.fluidLevel = fluidLevel;
            if (this.fluidLevel.height() > this.centerY + cellHeight) {
                this.cellType = CellType.FULL;
            } else if (this.fluidLevel.height() < this.centerY - cellHeight) {
                this.cellType = CellType.EMPTY;
            } else {
                this.cellType = CellType.SURFACE;
            }
        }
        int fluidHeight() {
            return this.fluidLevel.height();
        }
        BlockState fluidType() {
            return this.fluidLevel.fluid();
        }
        double distanceSq(int x, int y, int z) {
            double dx = x - centerX, dy = y - centerY, dz = z - centerZ;
            return dx * dx + dy * dy + dz * dz;
        }
        BlockState resolve(int y) {
            return y < fluidLevel.height() ? fluidLevel.fluid() : AIR;
        }
    }

    enum CellType {
        FULL, EMPTY, SURFACE
    }
}
