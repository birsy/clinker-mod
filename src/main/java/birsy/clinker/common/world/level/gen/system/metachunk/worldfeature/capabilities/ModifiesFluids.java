package birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.capabilities;

import birsy.clinker.common.world.level.gen.system.fluid.CellularFluidField;
import birsy.clinker.common.world.level.gen.system.fluid.FluidLevel;
import birsy.clinker.common.world.level.gen.system.metachunk.worldfeature.WorldFeatureGenerationContext;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.DependencyRetriever;
import net.minecraft.util.Mth;

import java.util.Iterator;
import java.util.NoSuchElementException;

public interface ModifiesFluids extends WorldFeatureCapability {
    void modifyFluidField(CellularFluidField field, WorldFeatureGenerationContext context, DependencyRetriever seaFloorHeightRetriever);

    static Iterable<CellularFluidField.FluidCell> cellsBetweenHeights(CellularFluidField field, int minY, int maxY) {
        int minCellY = Math.clamp(Math.floorDiv(minY, field.cellHeight) - field.minCellY + field.paddingCells, 0, field.cellCountY),
            maxCellY = Math.clamp(Math.floorDiv(maxY, field.cellHeight) - field.minCellY + field.paddingCells, 0, field.cellCountY);

        return () -> new Iterator<>() {
            int cY = minCellY, cZ = 0, cX = 0;
            CellularFluidField.FluidCell next = advance();

            private CellularFluidField.FluidCell advance() {
                while (cY < maxCellY) {
                    CellularFluidField.FluidCell cell = field.getCell(cX, cY, cZ);
                    if (++cX == field.cellCountXZ) {
                        cX = 0;
                        if (++cZ == field.cellCountXZ) {
                            cZ = 0;
                            cY++;
                        }
                    }
                    if (cell.centerY >= minY && cell.centerY <= maxY)
                        return cell;
                }
                return null;
            }

            @Override
            public boolean hasNext() {
                return next != null;
            }
            @Override
            public CellularFluidField.FluidCell next() {
                CellularFluidField.FluidCell result = next;
                next = advance();
                return result;
            }
        };
    }
}
