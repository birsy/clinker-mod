package birsy.clinker.common.world.level.gen.content.worldfeature;

import birsy.clinker.common.world.level.gen.system.biome.BiomeGenerationInfo;
import birsy.clinker.common.world.level.gen.system.fluid.CellularFluidField;
import birsy.clinker.common.world.level.gen.system.fluid.FluidLevel;
import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.WorldFeatureGenerationContext;
import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.WorldFeatureRealizationContext;
import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.capabilities.ModifiesFluids;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.DependencyRetriever;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.Optional;

public class UndergroundLakeWorldFeature extends CylindricalBoundsWorldFeature implements ModifiesFluids {
    final int waterLevel, fountainLevel;
    final BlockState fluid;

    public UndergroundLakeWorldFeature(int centerX, int centerZ, int radius, int waterLevel, int fountainLevel, BlockState fluid) {
        super(centerX, centerZ, radius, 8);
        this.waterLevel = waterLevel;
        this.fountainLevel = fountainLevel;
        this.fluid = fluid;
    }

    public static Optional<UndergroundLakeWorldFeature> realize(@Nullable BlockPos center, int minX, int minZ, int maxX, int maxZ, int metaChunkDepth, RandomSource randomSource, WorldFeatureRealizationContext ctx) {
        int centerX, centerZ;
        if (center != null) {
            centerX = center.getX();
            centerZ = center.getZ();
        } else {
            centerX = randomSource.nextIntBetweenInclusive(minX, maxX);
            centerZ = randomSource.nextIntBetweenInclusive(minZ, maxZ);
        }

        Holder<Biome> biome = ctx.biomeSource().getSurfaceBiome(QuartPos.fromBlock(centerX), QuartPos.fromBlock(centerZ));
        BiomeGenerationInfo generationInfo = BiomeGenerationInfo.fromBiome(biome);
        int biomeHeight = generationInfo.shaper().baseHeight - 20;
        int biomeSeaLevel = generationInfo.seaLevel();

        int radius = (int) randomSource.triangle(40, 20);
        int waterLevel = randomSource.nextInt(4, Math.max(5, biomeHeight));
        // todo: replace with weighted list
        BlockState fluid = randomSource.nextInt(3) != 0 ? Blocks.WATER.defaultBlockState() : Blocks.LAVA.defaultBlockState();

        // if we're close to the surface and the sea level is close to the base height, then this is a "fountain"
        // fountains are wedding-cake shaped "lakes" that connect surface lakes to underground lakes.
        // like so:
        //
        // ------------ sea level ------------
        //           water
        // ########\       /##################
        //         #       #         caves
        //         #       #        are here
        //   #-----#       #-----#
        //   #\                 /#
        //    \#\             /#/
        //      \#############/
        boolean fountain = biomeSeaLevel > waterLevel &&
                Math.abs(biomeSeaLevel - biomeHeight) < 12 &&
                generationInfo.seaBlock().get() == fluid;
        return Optional.of(new UndergroundLakeWorldFeature(centerX, centerZ, radius, waterLevel, fountain ? biomeSeaLevel : waterLevel, fluid));
    }

    @Override
    public void modifyFluidField(CellularFluidField field, WorldFeatureGenerationContext context, DependencyRetriever seaFloorHeightRetriever) {
        int minY = Math.min(this.waterLevel, this.fountainLevel) - 25 - field.cellHeight,
            maxY = Math.max(this.waterLevel, this.fountainLevel) + 20 + field.cellHeight;

        for(CellularFluidField.FluidCell cell : ModifiesFluids.cellsBetweenHeights(field, minY, maxY)) {
            double x = cell.centerX, y = cell.centerY, z = cell.centerZ;

            double horizontalDistance = Mth.length(x - centerX, z - centerZ);
            if (horizontalDistance - radius > 0)
                continue;

            boolean fountainColumn = (horizontalDistance - (radius * 0.4) < 0) && this.fountainLevel > this.waterLevel;
            int level = fountainColumn ? this.fountainLevel : this.waterLevel;

            FluidLevel currentFluidLevel = cell.fluidLevel();
            if (currentFluidLevel.height() > level)
                continue;
            if (y > level + 20 || y < this.waterLevel - 25)
                continue;

            double surfaceY = seaFloorHeightRetriever.retrieve((int) x, 0, (int) z);
            if ((!fountainColumn && y > surfaceY - 32) || (fountainColumn && y > surfaceY))
                continue;

            double lakeFloor = Mth.clampedMap(horizontalDistance, 0, radius, this.waterLevel - 20, this.waterLevel - 5);
            if (y < lakeFloor - 4)
                continue;

            field.setCellFluidLevel(cell, new FluidLevel(level, this.fluid));
        }
    }
}