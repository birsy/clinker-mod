package birsy.clinker.common.item.components;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

public record InProgressHeatDuct(GlobalPos pos, Direction facing) {
    public static final Codec<InProgressHeatDuct> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            GlobalPos.CODEC.fieldOf("pos").forGetter(InProgressHeatDuct::pos),
            Direction.CODEC.fieldOf("facing").forGetter(InProgressHeatDuct::facing)
    ).apply(instance, InProgressHeatDuct::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, InProgressHeatDuct> STREAM_CODEC = StreamCodec.composite(
            GlobalPos.STREAM_CODEC, InProgressHeatDuct::pos,
            Direction.STREAM_CODEC, InProgressHeatDuct::facing,
            InProgressHeatDuct::new
    );
}
