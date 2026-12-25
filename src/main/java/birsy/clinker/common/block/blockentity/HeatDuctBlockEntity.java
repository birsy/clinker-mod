package birsy.clinker.common.block.blockentity;

import birsy.clinker.common.block.HeatDuctBlock;
import birsy.clinker.core.registry.ClinkerBlocks;
import birsy.clinker.core.registry.entity.ClinkerBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public abstract class HeatDuctBlockEntity extends BlockEntity {
    @Nullable BlockPos partnerPos = null;
    Direction partnerDir = Direction.NORTH;

    protected HeatDuctBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
    }

    public void setPartner(BlockPos pos, Direction dir) {
        partnerPos = pos;
        partnerDir = dir;
        sendUpdate();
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
        sendUpdate();
    }

    public boolean isPartnerValid() {
        if (partnerPos == null) return true;
        if (partnerPos.distSqr(getBlockPos()) > HeatDuctBlock.MAX_DISTANCE_SQR) return false;
        // can't assume anything about an unloaded partner!
        if (level == null || !hasLoadedPartner()) return true;
        return level.getBlockState(partnerPos).is(getPartnerBlock());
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

    public void sendUpdate() {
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
