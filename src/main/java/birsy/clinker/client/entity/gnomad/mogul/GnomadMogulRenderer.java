package birsy.clinker.client.entity.gnomad.mogul;

import birsy.clinker.client.entity.gnomad.mogul.layer.GnomadMogulWeaponRenderLayer;
import birsy.clinker.client.entity.layer.BasicSkinnedEntityLayer;
import birsy.clinker.client.entity.layer.DebugSurveyorWheelRenderer;
import birsy.clinker.common.entity.gnomad.mogul.GnomadMogulEntity;
import birsy.clinker.core.Clinker;
import com.mojang.blaze3d.vertex.PoseStack;
import foundry.veil.api.client.necromancer.animation.Animator;
import foundry.veil.api.client.necromancer.render.NecromancerEntityRenderer;
import foundry.veil.api.client.render.rendertype.VeilRenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public class GnomadMogulRenderer extends NecromancerEntityRenderer<GnomadMogulEntity, GnomadMogulSkeleton> {
    public static final ResourceLocation RENDERTYPE = Clinker.resource("entity/clinker_entity");
    private static final ResourceLocation CLOAK_RENDERTYPE = Clinker.resource("entity/clinker_entity_layer");

    private static final ResourceLocation TEXTURE_LOCATION = Clinker.resource("textures/entity/gnomad/mogul/gnomad_mogul.png");
    private static final ResourceLocation ROBE_TEXTURE_LOCATION = Clinker.resource("textures/entity/gnomad/mogul/gnomad_mogul_robes.png");

    public GnomadMogulRenderer(EntityRendererProvider.Context context) {
        super(context, 2.0F);

        this.addLayer(new BasicSkinnedEntityLayer<>(this, e -> VeilRenderType.get(RENDERTYPE, TEXTURE_LOCATION), e -> GnomadMogulSkin.INSTANCE));
        this.addLayer(new BasicSkinnedEntityLayer<>(this,
                e -> VeilRenderType.get(CLOAK_RENDERTYPE, ROBE_TEXTURE_LOCATION), e -> GnomadMogulSkin.INSTANCE)
                .preRender((entity, skin, renderer) -> {
                    int packedRobeColor = entity.getRobeColor();
                    if (packedRobeColor == 0) packedRobeColor = 0x4d423c;
                    Vec3 robeColor = Vec3.fromRGB24(packedRobeColor);
                    renderer.setColor((float) robeColor.x, (float) robeColor.y, (float) robeColor.z, 1.0F);
                })
        );
        this.addLayer(new GnomadMogulWeaponRenderLayer(this));
        this.addLayer(new DebugSurveyorWheelRenderer<>(this, (entity) -> entity.getAnimator().stepCounter));
    }

    @Override
    public GnomadMogulSkeleton createSkeleton(GnomadMogulEntity parent) {
        return new GnomadMogulSkeleton();
    }

    @Override
    public Animator<GnomadMogulEntity, GnomadMogulSkeleton> createAnimator(GnomadMogulEntity parent, GnomadMogulSkeleton skeleton) {
        return new GnomadMogulAnimator(parent, skeleton);
    }

    @Override
    public void render(GnomadMogulEntity pEntity, float pEntityYaw, float pPartialTicks, PoseStack poseStack, MultiBufferSource pBuffer, int pPackedLight) {
        poseStack.pushPose();
        poseStack.scale(0.95F, 0.95F, 0.95F);
        super.render(pEntity, pEntityYaw, pPartialTicks, poseStack, pBuffer, pPackedLight);
        poseStack.popPose();
    }

    @Override
    public Vec3 getRenderOffset(GnomadMogulEntity entity, float partialTicks) {
        double y = Mth.lerp(partialTicks, entity.yOld, entity.getY());
        float now = entity.tickCount + partialTicks;

        if (now != entity.visualTime) {
            double ground = sampleGroundHeight(entity, y, partialTicks);
            float dt = now - entity.visualTime;

            if (Float.isNaN(dt) || dt < 0 || dt > 5) {
                entity.visualY = ground;
                entity.visualFallVel = 0;
            } else if (ground >= entity.visualY) {
                entity.visualY = ground;
                entity.visualFallVel = 0;
            } else {
                entity.visualFallVel += entity.getGravity() * dt;
                entity.visualY = Math.max(ground, entity.visualY - entity.visualFallVel * dt);
                if (entity.visualY <= ground) entity.visualFallVel = 0;
            }
            entity.visualY = Math.max(entity.visualY, y - entity.maxUpStep());
            entity.visualTime = now;
        }

        return new Vec3(0, entity.visualY - y, 0);
    }

    double sampleGroundHeight(GnomadMogulEntity entity, double y, float partialTicks) {
        double x = Mth.lerp(partialTicks, entity.xOld, entity.getX()), z = Mth.lerp(partialTicks, entity.zOld, entity.getZ());

        double radius = entity.getBbWidth() * 0.5;
        double minX = x - radius, maxX = x + radius, minZ = z - radius, maxZ = z + radius;
        int x0 = Mth.floor(minX), x1 = Mth.floor(maxX);
        int z0 = Mth.floor(minZ), z1 = Mth.floor(maxZ);

        float step = entity.maxUpStep();
        double refY = Math.max(entity.yOld, entity.getY()) + step;
        int startY = Mth.floor(refY);
        int searchDepth = (int) Math.ceil(step) + 3;

        Level level = entity.level();

        double weightedHeight = 0, totalWeight = 0;

        BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();
        for (int bX = x0; bX <= x1; bX++) {
            double overlapX = Math.min(maxX, bX + 1) - Math.max(minX, bX);
            if (overlapX <= 0) continue;

            for (int bZ = z0; bZ <= z1; bZ++) {
                double overlapZ = Math.min(maxZ, bZ + 1) - Math.max(minZ, bZ);
                if (overlapZ <= 0) continue;

                for (int bY = startY; bY > startY - searchDepth; bY--) {
                    mPos.set(bX, bY, bZ);
                    VoxelShape shape = level.getBlockState(mPos).getCollisionShape(level, mPos);
                    if (!shape.isEmpty()) {
                        double top = Math.min(shape.max(Direction.Axis.Y) + bY, refY);
                        double weight = overlapX * overlapZ;
                        weightedHeight += top * weight;
                        totalWeight += weight;
                        break;
                    }
                }
            }
        }

        if (totalWeight <= 0) return y;
        return weightedHeight / totalWeight;
    }

    @Override
    public ResourceLocation getTextureLocation(GnomadMogulEntity entity) {
        return TEXTURE_LOCATION;
    }
}
