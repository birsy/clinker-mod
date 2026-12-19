package birsy.clinker.common.world;

import birsy.clinker.common.networking.packet.ClientboundBlackOutPacket;
import birsy.clinker.core.Clinker;
import birsy.clinker.core.registry.ClinkerTags;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class OthershoreTransitionHandler {
    public static final OthershoreTransitionHandler INSTANCE = new OthershoreTransitionHandler();
    public static final int TRANSITION_TIME = 8 * 20;
    final List<Transition> activeTransitions = new ArrayList<>();

    private OthershoreTransitionHandler() {}

    public void beginTransition(ServerLevel currentLevel, ServerLevel targetLevel, Entity targetEntity) {
        double coordinateScale = targetLevel.dimensionType().coordinateScale() / currentLevel.dimensionType().coordinateScale();
        Vec3 targetPos = targetEntity.position().multiply(coordinateScale, 1, coordinateScale);
        Transition newTransition = new Transition(targetLevel, targetEntity, BlockPos.containing(targetPos));
        newTransition.begin();
        activeTransitions.add(newTransition);
    }

    public void tick() {
        for (Transition activeTransition : this.activeTransitions)
            activeTransition.tick();
        activeTransitions.removeIf(transition -> (transition.timeRemaining <= 0 && transition.searchCompleted));
    }

    private static class Transition {
        final ServerLevel targetLevel;
        final Entity targetEntity;
        BlockPos targetPos;
        int timeRemaining = TRANSITION_TIME;
        boolean searchCompleted = false;

        private Transition(ServerLevel targetLevel, Entity targetEntity, BlockPos targetPos) {
            this.targetLevel = targetLevel;
            this.targetEntity = targetEntity;
            this.targetPos = targetPos;
        }

        void begin() {
            if (targetEntity instanceof ServerPlayer player) PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new ClientboundBlackOutPacket(player.getId(), false));
            CompletableFuture.supplyAsync(() -> targetLevel.getChunkSource().getGenerator().getBiomeSource().findBiomeHorizontal(
                    targetPos.getX(), targetPos.getY(), targetPos.getZ(), 120,
                    (holder) -> !holder.is(ClinkerTags.Biomes.AVOID_PLAYER_SPAWN),
                    targetLevel.getRandom().fork(), targetLevel.getChunkSource().chunkMap.randomState().sampler()
            )).whenComplete((result, error) -> {
                if (result != null) targetPos = result.getFirst();
                searchCompleted = true;
            });
        }

        void tick() {
            this.timeRemaining--;
            if (this.timeRemaining <= 0 && this.searchCompleted)
                this.complete();
        }

        void complete() {
            int targetHeight = targetLevel.getLogicalHeight();
            BlockPos finalTargetPos = targetPos.atY(targetHeight);
            targetEntity.changeDimension(
                    new DimensionTransition(
                            targetLevel,
                            targetEntity.adjustSpawnLocation(targetLevel, finalTargetPos).getBottomCenter(),
                            Vec3.ZERO,
                            targetEntity.getYRot(),
                            targetEntity.getXRot(),
                            (entity) -> {
                                if (entity instanceof ServerPlayer player)
                                    PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new ClientboundBlackOutPacket(player.getId(), true));
                            }
                    )
            );
        }
    }
}
