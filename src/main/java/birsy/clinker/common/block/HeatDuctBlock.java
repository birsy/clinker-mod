package birsy.clinker.common.block;

import birsy.clinker.common.block.blockentity.HeatDuctBlockEntity;
import birsy.clinker.core.registry.entity.ClinkerBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public abstract class HeatDuctBlock extends DirectionalBlock {
    public static final int MAX_DISTANCE = 16,
            MAX_DISTANCE_SQR = MAX_DISTANCE * MAX_DISTANCE;
    public static final double WIDTH = 0.5;
    private static final VoxelShape[] SHAPE_BY_DIRECTION = makeShapes(WIDTH);

    protected HeatDuctBlock(Properties properties) {
        super(properties);
    }

    private static VoxelShape[] makeShapes(double width) {
        Direction[] directions = Direction.values();
        VoxelShape[] shapes = new VoxelShape[directions.length];
        double radius = width / 2, offset = 0.5 - radius;
        for (Direction direction : directions) {
            double centerX = 0.5 - direction.getStepX() * offset,
                   centerY = 0.5 - direction.getStepY() * offset,
                   centerZ = 0.5 - direction.getStepZ() * offset;
            shapes[direction.get3DDataValue()] = Shapes.box(
                    centerX - radius, centerY - radius, centerZ - radius,
                    centerX + radius, centerY + radius, centerZ + radius
            );
        }
        return shapes;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE_BY_DIRECTION[state.getValue(FACING).get3DDataValue()];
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

//        @Override
//        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
//            BlockEntity blockentity = level.getBlockEntity(pos);
//            return blockentity instanceof HeatDuctBlockEntity heatDuct ? heatDuct.getOrCreateShape() : super.getShape(state, level, pos, context);
//        }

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
