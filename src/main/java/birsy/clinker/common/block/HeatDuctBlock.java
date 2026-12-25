package birsy.clinker.common.block;

import birsy.clinker.common.block.blockentity.HeatDuctBlockEntity;
import birsy.clinker.core.registry.entity.ClinkerBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.jetbrains.annotations.Nullable;

public abstract class HeatDuctBlock extends DirectionalBlock {
    public static final int MAX_DISTANCE = 16,
            MAX_DISTANCE_SQR = MAX_DISTANCE * MAX_DISTANCE;

    protected HeatDuctBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())
                && level.getBlockEntity(pos) instanceof HeatDuctBlockEntity duct)
            duct.destroyPartner();
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    // the input block is basically just a placeholder
    // it doesn't really have any functionality - because an input without an output does nothing!
    public static class Input extends HeatDuctBlock implements EntityBlock {
        public static final MapCodec<HeatDuctBlock.Input> CODEC = simpleCodec(HeatDuctBlock.Input::new);

        public Input(Properties properties) {
            super(properties);
        }

        @Override
        public @Nullable BlockEntity newBlockEntity(BlockPos blockPos, BlockState blockState) {
            return new HeatDuctBlockEntity.Input(blockPos, blockState);
        }

        @Override
        public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
            return level.isClientSide() ? null : BaseEntityBlock.createTickerHelper(blockEntityType, ClinkerBlockEntities.HEAT_DUCT_INPUT.get(), HeatDuctBlockEntity.Input::tickServer);
        }

        @Override
        protected MapCodec<? extends DirectionalBlock> codec() { return CODEC; }
    }

    // the output does most of the actual work, and holds the actual tile entity
    public static class Output extends HeatDuctBlock implements EntityBlock {
        public static final MapCodec<HeatDuctBlock.Output> CODEC = simpleCodec(HeatDuctBlock.Output::new);

        public Output(Properties properties) {
            super(properties);
        }

        @Override
        public @Nullable BlockEntity newBlockEntity(BlockPos blockPos, BlockState blockState) {
            return new HeatDuctBlockEntity.Output(blockPos, blockState);
        }

        @Override
        public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
            return level.isClientSide() ? null : BaseEntityBlock.createTickerHelper(blockEntityType, ClinkerBlockEntities.HEAT_DUCT_OUTPUT.get(), HeatDuctBlockEntity.Output::tickServer);
        }

        @Override
        protected MapCodec<? extends DirectionalBlock> codec() { return CODEC; }
    }
}
