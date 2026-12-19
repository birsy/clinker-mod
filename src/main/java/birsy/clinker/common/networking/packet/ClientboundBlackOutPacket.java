package birsy.clinker.common.networking.packet;

import birsy.clinker.client.BlackoutHandler;
import birsy.clinker.core.Clinker;
import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ClientboundBlackOutPacket(int entityId, boolean awaken) implements CustomPacketPayload {
    public static final Type<ClientboundBlackOutPacket> TYPE = new Type<>(Clinker.resource("client/awaken"));
    public static final StreamCodec<ByteBuf, ClientboundBlackOutPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ClientboundBlackOutPacket::entityId,
            ByteBufCodecs.BOOL, ClientboundBlackOutPacket::awaken,
            ClientboundBlackOutPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(final IPayloadContext context) {
        context.enqueueWork(() -> ClientboundBlackOutPacket.ClientHandler.handle(this, context));
    }

    @OnlyIn(Dist.CLIENT)
    public static class ClientHandler {
        public static void handle(ClientboundBlackOutPacket packet, final IPayloadContext context) {
            context.enqueueWork(() -> {
                Entity entity = Minecraft.getInstance().level.getEntity(packet.entityId());
                if (entity instanceof LivingEntity livingEntity) {
                    if (packet.awaken()) BlackoutHandler.INSTANCE.awaken(livingEntity);
                    else BlackoutHandler.INSTANCE.fallAsleep(livingEntity);
                }
            });
        }
    }
}
