package birsy.clinker.common.networking.packet.debug;

import birsy.clinker.core.Clinker;
import birsy.clinker.core.registry.entity.ClinkerMemoryModules;
import io.netty.buffer.ByteBuf;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.BrainDebugPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.DebugEntityNameGenerator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.Target;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.tslat.smartbrainlib.util.BrainUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public record ClientboundBrainDebugPacket(BrainDebugPayload.BrainDump dump) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ClientboundBrainDebugPacket> TYPE = new CustomPacketPayload.Type<>(Clinker.resource("debug/brain"));
    public static final StreamCodec<FriendlyByteBuf, ClientboundBrainDebugPacket> STREAM_CODEC = StreamCodec.composite(
            StreamCodec.of((buf, payload) -> payload.write(buf), BrainDebugPayload.BrainDump::new), ClientboundBrainDebugPacket::dump,
            ClientboundBrainDebugPacket::new
    );

    public ClientboundBrainDebugPacket(Mob entity) {
        this(Util.make(() -> {
            String inventory = "";
            if (entity instanceof InventoryCarrier inv) inventory = inv.getInventory().toString();
            List<String> activities = new ArrayList<>();
            for (Activity activeActivity : entity.getBrain().getActiveActivities()) activities.add(activeActivity.getName());
            List<String> behaviors = new ArrayList<>();
            for (BehaviorControl<?> behavior : entity.getBrain().getRunningBehaviors()) activities.add(behavior.debugString());
            List<String> memories = new ArrayList<>();
            for (MemoryModuleType<?> memoryModuleType : entity.getBrain().getMemories().keySet()) memories.add(memoryModuleType.toString());

            Set<BlockPos> POIs = new HashSet<>();

            Path path = entity.getNavigation().getPath();
            if (path != null) {
                Path.DebugData debugData = path.debugData();
                if (debugData == null)
                    path.setDebug(new Node[0], new Node[0], Set.of(new Target(path.getEndNode())));
                debugData = path.debugData();
                if (debugData == null || debugData.targetNodes().isEmpty())
                    path = null;
            }
            return new BrainDebugPayload.BrainDump(
                    entity.getUUID(), entity.getId(),
                    DebugEntityNameGenerator.getEntityName(entity),
                    "N/A", entity.getExperienceReward((ServerLevel) entity.level(), null),
                    entity.getHealth(), entity.getMaxHealth(),
                    entity.position(), inventory, path,
                    false,
                    entity.isAggressive() ? 1 : 0,
                    activities, behaviors, memories,
                    List.of(),
                    POIs, Set.of());
        }));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public void handle(final IPayloadContext context) {
        context.enqueueWork(() -> ClientHandler.handle(this, context));
    }

    @OnlyIn(Dist.CLIENT)
    public static class ClientHandler {
        public static void handle(ClientboundBrainDebugPacket packet, final IPayloadContext context) {
            if (!SharedConstants.IS_RUNNING_IN_IDE) return;
            Minecraft mc = Minecraft.getInstance();
            if (!mc.getEntityRenderDispatcher().shouldRenderHitBoxes()) {
                mc.debugRenderer.brainDebugRenderer.clear();
                return;
            }
            mc.debugRenderer.brainDebugRenderer.addOrUpdateBrainDump(packet.dump);
        }
    }
}
