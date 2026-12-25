package birsy.clinker.common.item;

import birsy.clinker.common.block.HeatDuctBlock;
import birsy.clinker.common.block.blockentity.HeatDuctBlockEntity;
import birsy.clinker.common.item.components.InProgressHeatDuct;
import birsy.clinker.core.registry.ClinkerBlocks;
import birsy.clinker.core.registry.ClinkerDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.shapes.CollisionContext;

public class HeatDuctBlockItem extends BlockItem {
    public HeatDuctBlockItem(Properties properties) {
        super(ClinkerBlocks.HEAT_DUCT_INPUT.get(), properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide() || !(entity instanceof Player player)) return;
        if (!stack.has(ClinkerDataComponents.IN_PROGRESS_HEAT_DUCT)) return;
        if ((player.getMainHandItem() != stack && player.getOffhandItem() != stack))
            stack.remove(ClinkerDataComponents.IN_PROGRESS_HEAT_DUCT);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (!context.canPlace()) return InteractionResult.FAIL;

        Level level = context.getLevel();
        if (level.isClientSide()) return InteractionResult.SUCCESS;

        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        BlockPos pos = context.getClickedPos();
        InProgressHeatDuct input = stack.get(ClinkerDataComponents.IN_PROGRESS_HEAT_DUCT);

        if (input == null || !input.pos().dimension().equals(level.dimension())) {
            stack.set(ClinkerDataComponents.IN_PROGRESS_HEAT_DUCT, new InProgressHeatDuct(
                    GlobalPos.of(level.dimension(), pos), context.getClickedFace())
            );
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        BlockPos inputPos = input.pos().pos(), outputPos = pos;
        Direction inputDir = input.facing(), outputDir = context.getClickedFace();
        BlockState inputState = ClinkerBlocks.HEAT_DUCT_INPUT.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, inputDir);
        BlockState outputState = ClinkerBlocks.HEAT_DUCT_OUTPUT.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, outputDir);

        boolean valid = !inputPos.equals(outputPos)
                && inputPos.distSqr(outputPos) < HeatDuctBlock.MAX_DISTANCE_SQR
                && level.isLoaded(inputPos)
                && level.getBlockState(inputPos).canBeReplaced()
                && level.isUnobstructed(inputState, inputPos, CollisionContext.empty())
                && (player == null || (level.mayInteract(player, inputPos)
                && player.mayUseItemAt(inputPos, input.facing(), stack)));

        stack.remove(ClinkerDataComponents.IN_PROGRESS_HEAT_DUCT);
        if (!valid) return InteractionResult.FAIL;

        if (!level.setBlock(inputPos, inputState, 3)) {
            return InteractionResult.FAIL;
        }
        if (!level.setBlock(outputPos, outputState, 3)) {
            level.removeBlock(inputPos, false);
            return InteractionResult.FAIL;
        }

        if (level.getBlockEntity(inputPos) instanceof HeatDuctBlockEntity inputEntity
            && level.getBlockEntity(outputPos) instanceof HeatDuctBlockEntity outputEntity) {
            inputEntity.setPartner(outputPos, outputDir);
            outputEntity.setPartner(inputPos, inputDir);
        }

        SoundType soundtype = outputState.getSoundType(level, outputPos, context.getPlayer());
        level.playSound(
                player, outputPos,
                this.getPlaceSound(outputState, level, outputPos, context.getPlayer()),
                SoundSource.BLOCKS,
                (soundtype.getVolume() + 1.0F) / 2.0F,
                soundtype.getPitch() * 0.8F
        );
        level.gameEvent(GameEvent.BLOCK_PLACE, outputPos, GameEvent.Context.of(player, outputState));
        stack.consume(1, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
