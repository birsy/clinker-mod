package birsy.clinker.client.render.world.blockentity;

import birsy.clinker.common.block.blockentity.HeatDuctBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

public class HeatDuctBlockEntityRenderer implements BlockEntityRenderer<HeatDuctBlockEntity.Output> {
    public HeatDuctBlockEntityRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(HeatDuctBlockEntity.Output blockEntity, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockPos pos = blockEntity.getBlockPos(), partnerPos = blockEntity.getPartnerPos();
        if (partnerPos == null) return;
        int dX = partnerPos.getX() - pos.getX(),
            dY = partnerPos.getY() - pos.getY(),
            dZ = partnerPos.getZ() - pos.getZ();
        double length = Mth.length(dX, dY, dZ);
        float r = 0.2F;
        int steps = (int) Math.round(length / r);
        for (int i = 0; i <= steps; i++) {
            float factor = (float) i / steps;
            float x = dX * factor + 0.5F,
                  y = dY * factor + 0.5F + (Mth.cos(factor * Mth.PI * 2.0F) * 0.5F - 0.5F),
                  z = dZ * factor + 0.5F;
            DebugRenderer.renderFilledBox(
                    poseStack, bufferSource,
                    x - r, y - r, z - r,
                    x + r, y + r, z + r,
                    factor, factor, factor, 1F
            );
        }
    }

    @Override
    public AABB getRenderBoundingBox(HeatDuctBlockEntity.Output blockEntity) {
        BlockPos pos = blockEntity.getBlockPos(), partnerPos = blockEntity.getPartnerPos();
        if (partnerPos == null) return BlockEntityRenderer.super.getRenderBoundingBox(blockEntity);
        return AABB.encapsulatingFullBlocks(pos, partnerPos);
    }
}
