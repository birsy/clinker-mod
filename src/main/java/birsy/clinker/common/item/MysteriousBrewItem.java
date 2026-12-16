package birsy.clinker.common.item;

import birsy.clinker.client.BlackoutHandler;
import birsy.clinker.common.world.OthershoreTransitionHandler;
import birsy.clinker.core.registry.worldgen.ClinkerWorld;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

public class MysteriousBrewItem extends Item {
    public MysteriousBrewItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        Player player = entity instanceof Player ? (Player) entity : null;

        if (player instanceof ServerPlayer serverPlayer) {
            CriteriaTriggers.CONSUME_ITEM.trigger(serverPlayer, stack);
        }
        if (player != null) {
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
        }
        if (player == null || !player.hasInfiniteMaterials()) {
            if (stack.isEmpty())
                return new ItemStack(Items.GLASS_BOTTLE);
            if (player != null)
                player.getInventory().add(new ItemStack(Items.GLASS_BOTTLE));
        }

        if (level instanceof ServerLevel serverLevel) {
            // serverside: transport da player
            boolean inOthershore = serverLevel.dimension() == ClinkerWorld.OTHERSHORE;
            ServerLevel homeLevel = (player instanceof ServerPlayer serverPlayer) ?
                    serverLevel.getServer().getLevel(serverPlayer.getRespawnDimension()) :
                    serverLevel.getServer().overworld();
            ServerLevel newLevel = inOthershore ? homeLevel : serverLevel.getServer().getLevel(ClinkerWorld.OTHERSHORE);
            if (newLevel != null && entity.canUsePortal(true) && entity.canChangeDimensions(serverLevel, newLevel)) {
                OthershoreTransitionHandler.INSTANCE.beginTransition(serverLevel, newLevel, entity);
            }
        }

        entity.gameEvent(GameEvent.DRINK);
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 32;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player.canUsePortal(true))
            return ItemUtils.startUsingInstantly(level, player, hand);
        return InteractionResultHolder.fail(player.getItemInHand(hand));
    }
}
