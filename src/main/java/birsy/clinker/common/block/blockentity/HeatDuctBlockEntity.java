package birsy.clinker.common.block.blockentity;

import birsy.clinker.common.block.HeatDuctBlock;
import birsy.clinker.core.registry.ClinkerBlocks;
import birsy.clinker.core.registry.entity.ClinkerBlockEntities;
import birsy.clinker.core.util.CubicBezierSpline;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

public abstract class HeatDuctBlockEntity extends BlockEntity {
    public final Direction dir;
    @Nullable BlockPos partnerPos = null;
    Direction partnerDir = Direction.NORTH;
    VoxelShape cachedShape;

    protected HeatDuctBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
        this.dir = blockState.getValue(HeatDuctBlock.FACING);
    }

    public void setPartner(BlockPos pos, Direction dir) {
        partnerPos = pos;
        partnerDir = dir;
        markUpdated();
    }

    @Nullable
    public BlockPos getPartnerPos() { return partnerPos; }
    public Direction getPartnerDir() { return partnerDir; }

    public boolean hasLoadedPartner() {
        return level != null && partnerPos != null && level.isLoaded(partnerPos);
    }

    public void destroyPartner() {
        if (level != null && partnerPos != null)
            level.destroyBlock(partnerPos, false, null);
        partnerPos = null;
        markUpdated();
    }

    public boolean isPartnerValid() {
        if (partnerPos == null) return true;
        if (partnerPos.distSqr(getBlockPos()) > HeatDuctBlock.MAX_DISTANCE_SQR) return false;
        // can't assume anything about an unloaded partner!
        if (level == null || !hasLoadedPartner()) return true;
        return level.getBlockState(partnerPos).is(getPartnerBlock());
    }

    public VoxelShape getOrCreateShape() {
        if (this.cachedShape != null) return this.cachedShape;
        Direction aDir = dir, bDir = getPartnerDir();
        BlockPos aPos = getBlockPos(), bPos = getPartnerPos();
        int dX = bPos.getX() - aPos.getX(),
                dY = bPos.getY() - aPos.getY(),
                dZ = bPos.getZ() - aPos.getZ();
        float aX = 0.5F + aDir.getStepX() * -0.5F,
                aY = 0.5F + aDir.getStepY() * -0.5F,
                aZ = 0.5F + aDir.getStepZ() * -0.5F;
        float bX = 0.5F + bDir.getStepX() * -0.5F + dX,
                bY = 0.5F + bDir.getStepY() * -0.5F + dY,
                bZ = 0.5F + bDir.getStepZ() * -0.5F + dZ;
        CubicBezierSpline spline = new CubicBezierSpline(
                aX, aY, aZ,
                aX + aDir.getStepX() * 2, aY + aDir.getStepY() * 2, aZ + aDir.getStepZ() * 2,
                bX + bDir.getStepX() * 2, bY + bDir.getStepY() * 2, bZ + bDir.getStepZ() * 2,
                bX, bY, bZ
        );
        float[] tValues = spline.evenlySpacedT(0.5F, 64);
        VoxelShape shape = Shapes.empty();
        Vector3f pos = new Vector3f();
        double radius = HeatDuctBlock.WIDTH * 0.5;
        for (int i = 0; i < tValues.length; i++) {
            float t = tValues[i];
            float fac = i / (tValues.length - 1F);
            spline.at(t, pos);
            pos.add(0, Mth.cos(fac * Mth.PI * 2.0F) * 0.5F - 0.5F, 0);
            shape = Shapes.or(shape,
                    Shapes.box(
                            pos.x - radius, pos.y - radius, pos.z - radius,
                            pos.x + radius, pos.y + radius, pos.z + radius
                    )
            );
        }
        this.cachedShape = shape.optimize();
        return this.cachedShape;
    }

    public abstract Block getPartnerBlock();

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (partnerPos != null) tag.put("PartnerPos", NbtUtils.writeBlockPos(partnerPos));
        tag.putInt("PartnerDir", partnerDir.get3DDataValue());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.setPartner(
                NbtUtils.readBlockPos(tag, "PartnerPos").orElse(null),
                tag.contains("PartnerDir") ? Direction.from3DDataValue(tag.getInt("PartnerDir")) : Direction.NORTH
        );
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public void markUpdated() {
        this.cachedShape = null;
        this.setChanged();
        if (this.level != null)
            this.level.sendBlockUpdated(this.getBlockPos(), this.getBlockState(), this.getBlockState(), 3);
    }

    public static class Input extends HeatDuctBlockEntity {
        public Input(BlockPos pos, BlockState blockState) {
            super(ClinkerBlockEntities.HEAT_DUCT_INPUT.get(), pos, blockState);
        }

        public static void tickServer(Level level, BlockPos pos, BlockState state, HeatDuctBlockEntity self) {
            if (!self.isPartnerValid()) {
                level.destroyBlock(pos, false);
                return;
            }
        }

        @Override public Block getPartnerBlock() { return ClinkerBlocks.HEAT_DUCT_OUTPUT.get(); }
    }

    public static class Output extends HeatDuctBlockEntity {
        public Output(BlockPos pos, BlockState blockState) {
            super(ClinkerBlockEntities.HEAT_DUCT_OUTPUT.get(), pos, blockState);
        }

        public static void tickServer(Level level, BlockPos pos, BlockState state, HeatDuctBlockEntity self) {
            if (!self.hasLoadedPartner()) return;
            if (!self.isPartnerValid()) {
                level.destroyBlock(pos, false);
                return;
            }
            // do stuff here eventually
        }

        @Override public Block getPartnerBlock() { return ClinkerBlocks.HEAT_DUCT_INPUT.get(); }
    }
}
