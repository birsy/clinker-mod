package birsy.clinker.client.render.world.blockentity;

import birsy.clinker.common.block.blockentity.HeatDuctBlockEntity;
import birsy.clinker.core.Clinker;
import birsy.clinker.core.util.CubicBezierSpline;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class HeatDuctBlockEntityRenderer implements BlockEntityRenderer<HeatDuctBlockEntity.Output> {
    public static final ResourceLocation TEXTURE = Clinker.resource("textures/entity/heat_duct.png");
    public HeatDuctBlockEntityRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(HeatDuctBlockEntity.Output blockEntity, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (blockEntity.getPartnerPos() == null) return;
        poseStack.pushPose();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutout(TEXTURE));
        buildDuctMesh(blockEntity, poseStack, consumer);
        poseStack.popPose();
    }

    static final float WIDTH = 8.0F / 16.0F, RADIUS = WIDTH * 0.5F;
    static final float BLOCKS_PER_SEGMENT = 0.5F;
    static final float TEXTURE_WIDTH = 4F;
    static void buildDuctMesh(HeatDuctBlockEntity entity, PoseStack poseStack, VertexConsumer consumer) {
        Direction aDir = entity.dir, bDir = entity.getPartnerDir();
        BlockPos aPos = entity.getBlockPos(), bPos = entity.getPartnerPos();
        int dX = bPos.getX() - aPos.getX(),
            dY = bPos.getY() - aPos.getY(),
            dZ = bPos.getZ() - aPos.getZ();
        float aX = 0.5F + aDir.getStepX() * -0.5F,
              aY = 0.5F + aDir.getStepY() * -0.5F,
              aZ = 0.5F + aDir.getStepZ() * -0.5F;
        float bX = 0.5F + bDir.getStepX() * -0.5F + dX,
              bY = 0.5F + bDir.getStepY() * -0.5F + dY,
              bZ = 0.5F + bDir.getStepZ() * -0.5F + dZ;
        CubicBezierSpline spline = new CubicBezierSpline(
                aX, aY, aZ,
                aX + aDir.getStepX() * 2, aY + aDir.getStepY() * 2, aZ + aDir.getStepZ() * 2,
                bX + bDir.getStepX() * 2, bY + bDir.getStepY() * 2, bZ + bDir.getStepZ() * 2,
                bX, bY, bZ
        );
        float[] tValues = spline.evenlySpacedT(BLOCKS_PER_SEGMENT, 64);

        int last = tValues.length - 1;
        Vector3f[] posArray = new Vector3f[tValues.length];
        Vector3f pos = new Vector3f();
        for (int i = 0; i <= last; i++) {
            float fac = i / (float) last;
            spline.at(tValues[i], pos);
            pos.add(0, Mth.cos(fac * Mth.PI * 2.0F) * 0.5F - 0.5F, 0);
            posArray[i] = new Vector3f(pos);
        }

        Vector3f pFacing = new Vector3f(aDir.getStepX(), aDir.getStepY(), aDir.getStepZ()),
                facing = new Vector3f(pFacing);
        Quaternionf[] rotArray = new Quaternionf[tValues.length];
        Quaternionf rot = aDir.getOpposite().getRotation(),
                sRot = new Quaternionf();
        for (int i = 0; i <= last; i++) {
            if (i == 0) facing.set(aDir.getStepX(), aDir.getStepY(), aDir.getStepZ());
            else if (i == last) facing.set(-bDir.getStepX(), -bDir.getStepY(), -bDir.getStepZ());
            else posArray[i + 1].sub(posArray[i - 1], facing);

            sRot.rotationTo(pFacing, facing);
            rot.premul(sRot).normalize();
            rotArray[i] = new Quaternionf(rot);
            pFacing.set(facing);
        }

        Quaternionf rotCorrection = rotArray[last].difference(bDir.getRotation(), new Quaternionf());
        float roll = 2F * (float) Math.atan2(rotCorrection.y, rotCorrection.w);
        roll -= Mth.HALF_PI * Math.round(roll / Mth.HALF_PI);
        for (int i = 0; i <= last; i++) rotArray[i].rotateY(roll * i / last);

        Vector3f p = new Vector3f();
        Vector3f n = new Vector3f(), nT = new Vector3f(),
                 t = new Vector3f();
        BlockPos.MutableBlockPos mPos = entity.getBlockPos().mutable();
        int packedLight = getLight(entity.getLevel(), entity.getBlockPos(), posArray[0], mPos);
        float length = (entity.hashCode() % TEXTURE_WIDTH);
        PoseStack.Pose pose = poseStack.last();
        for (int i = 0; i < tValues.length - 1; i++) {
            Vector3f tubePos = posArray[i], nextTubePos = posArray[i + 1];
            Quaternionf tubeRot = rotArray[i], nextTubeRot = rotArray[i + 1];
            float nextLength = length + (tubePos.distance(nextTubePos));
            int nextPackedLight = getLight(entity.getLevel(), entity.getBlockPos(), nextTubePos, mPos);

            for (Direction direction : Direction.Plane.HORIZONTAL) {
                n.set(direction.getStepX(), direction.getStepY(), direction.getStepZ());
                Direction clockwise = direction.getClockWise();
                t.set(clockwise.getStepX(), clockwise.getStepY(), clockwise.getStepZ());

                tubeRot.transform(p.set(0).add(n).sub(t).mul(RADIUS)).add(tubePos);
                tubeRot.transform(n, nT);
                consumer.addVertex(pose, p)
                        .setColor(1F, 1F, 1F, 1F)
                        .setUv(length / TEXTURE_WIDTH, 0.5F)
                        .setLight(packedLight)
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setNormal(pose, nT.x, nT.y, nT.z);
                tubeRot.transform(p.set(0).add(n).add(t).mul(RADIUS)).add(tubePos);
                consumer.addVertex(pose, p)
                        .setColor(1F, 1F, 1F, 1F)
                        .setUv(length / TEXTURE_WIDTH, 1.0F)
                        .setLight(packedLight)
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setNormal(pose, nT.x, nT.y, nT.z);
                nextTubeRot.transform(p.set(0).add(n).add(t).mul(RADIUS)).add(nextTubePos);
                nextTubeRot.transform(n, nT);
                consumer.addVertex(pose, p)
                        .setColor(1F, 1F, 1F, 1F)
                        .setUv(nextLength / TEXTURE_WIDTH, 1.0F)
                        .setLight(nextPackedLight)
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setNormal(pose, nT.x, nT.y, nT.z);
                nextTubeRot.transform(p.set(0).add(n).sub(t).mul(RADIUS)).add(nextTubePos);
                consumer.addVertex(pose, p)
                        .setColor(1F, 1F, 1F, 1F)
                        .setUv(nextLength / TEXTURE_WIDTH, 0.5F)
                        .setLight(nextPackedLight)
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setNormal(pose, nT.x, nT.y, nT.z);
            }

            packedLight = nextPackedLight;
            length = nextLength;
        }
    }

    static final Vec3i[] OFFSETS = new Vec3i[]{
            new Vec3i(0,0,0),
            new Vec3i(0,0,1), new Vec3i(1,0,0), new Vec3i(0,1,0),
            new Vec3i(1,0,1), new Vec3i(1,1,0), new Vec3i(0,1,1),
            new Vec3i(1,1,1)
    };
    static int getLight(@Nullable BlockAndTintGetter level, BlockPos start, Vector3f tubePos, BlockPos.MutableBlockPos mPos) {
        if (level == null) return LightTexture.FULL_BRIGHT;
        int x = start.getX() + Mth.floor(tubePos.x), y = start.getY() + Mth.floor(tubePos.y), z = start.getZ() + Mth.floor(tubePos.z);
        for (Vec3i offset : OFFSETS) {
            mPos.setWithOffset(offset, x, y, z);
            if (level.getBlockState(mPos).getLightBlock(level, mPos) < level.getMaxLightLevel())
                return LevelRenderer.getLightColor(level, mPos);
        }
        mPos.set(x, y, z);
        return LevelRenderer.getLightColor(level, mPos);
    }

    @Override
    public AABB getRenderBoundingBox(HeatDuctBlockEntity.Output blockEntity) {
        BlockPos pos = blockEntity.getBlockPos(), partnerPos = blockEntity.getPartnerPos();
        if (partnerPos == null) return BlockEntityRenderer.super.getRenderBoundingBox(blockEntity);
        return AABB.encapsulatingFullBlocks(pos, partnerPos);
    }
}
