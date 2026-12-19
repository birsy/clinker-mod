package birsy.clinker.client;

import birsy.clinker.core.Clinker;
import birsy.clinker.core.util.MathUtils;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.ints.Int2ObjectArrayMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;

public class BlackoutHandler {
    public static final BlackoutHandler INSTANCE = new BlackoutHandler();
    private final Int2ObjectMap<TrackedBlackout> blackoutsByEntityId = new Int2ObjectArrayMap<>();

    private BlackoutHandler() {}

    public void fallAsleep(LivingEntity entity) {
        blackoutsByEntityId.put(entity.getId(), new TrackedBlackout(entity, State.BLACKOUT));
    }

    public void awaken(LivingEntity entity) {
        blackoutsByEntityId.put(entity.getId(), new TrackedBlackout(entity, State.BLACKIN));
    }

    @Nullable
    private TrackedBlackout getSelf() {
        Entity cameraEntity = Minecraft.getInstance().cameraEntity;
        if (cameraEntity != null && blackoutsByEntityId.containsKey(cameraEntity.getId()))
            return blackoutsByEntityId.get(cameraEntity.getId());
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && blackoutsByEntityId.containsKey(player.getId()))
            return blackoutsByEntityId.get(player.getId());
        return null;
    }

    public void tick() {
        blackoutsByEntityId.values().removeIf(TrackedBlackout::shouldBeRemoved);
    }

    public void transformCamera(ViewportEvent.ComputeCameraAngles event) {
        TrackedBlackout self = getSelf();
        if (self == null) return;

        if (!Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;

        float time = Math.clamp(self.transitionTime((float) event.getPartialTick()), 0, 1);
        Vec3 cameraPos = event.getCamera().getPosition();

        if (self.state == State.BLACKOUT) {
            float rollTime = Mth.clampedMap(time, 0, 0.7F, 0F, 1.0F);
            rollTime = rollTime * rollTime * rollTime * rollTime;
            event.setRoll(event.getRoll() + rollTime * 90);
            event.getCamera().setPosition(cameraPos.x(), cameraPos.y() - event.getCamera().getEntity().getEyeHeight() * 0.8 * time, cameraPos.z());
        } else if (self.state == State.BLACKIN) {
            float iTime = 1 - time;
            float rollTime = MathUtils.ease(iTime, MathUtils.EasingType.easeInOutCubic);
            event.setRoll(event.getRoll() + rollTime * 90);
            event.getCamera().setPosition(cameraPos.x(), cameraPos.y() - event.getCamera().getEntity().getEyeHeight() * 0.8 * iTime, cameraPos.z());
        }
    }

    public void drawBlackoutOverlay(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        TrackedBlackout self = getSelf();
        if (self == null) return;

        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(true);

        float time = Math.clamp(self.transitionTime(partialTick), 0, 1);
        if ((time == 0 && self.state == State.BLACKOUT) || (time >= 1 && self.state == State.BLACKIN))
            return;

        if (self.state == State.BLACKIN) time = Mth.clampedMap(time, 0.0F, 1.0F, 1.0F, 0.0F);
        else time = Mth.clampedMap(time, 0.5F, 1.0F, 0.0F, 1.0F);
        float alpha = (float) Mth.smoothstep(time);

        guiGraphics.fill(RenderType.guiOverlay(), 0, 0, guiGraphics.guiWidth(), guiGraphics.guiHeight(), FastColor.ARGB32.colorFromFloat(alpha,0,0,0));
    }

    public float getNauseaIntensity(float partialTicks) {
        TrackedBlackout self = getSelf();
        if (self == null) return 0;
        return self.state == State.BLACKOUT ?
                self.transitionTime(partialTicks) :
                1 - self.transitionTime(partialTicks);
    }

    public void transformEntityPre(LivingEntity entity, PoseStack poseStack, float partialTicks) {
        poseStack.pushPose();
        TrackedBlackout trackedBlackout = blackoutsByEntityId.getOrDefault(entity.getId(), null);
        if (trackedBlackout == null || trackedBlackout.shouldBeRemoved()) return;
        float rotZ = 0, rotX = 0;
        float time = trackedBlackout.transitionTime(partialTicks);

        if (trackedBlackout.state == State.BLACKOUT) {
            float fallFactor = Mth.clampedMap(time, 0.6F, 0.9F, 0.0F, 1.0F);
            fallFactor = fallFactor * fallFactor * fallFactor * fallFactor;
            float fallOverRot = 90F * fallFactor;

            float wobbleIntensity = Mth.clampedMap(time, 0.0F, 0.5F, 0.0F, 1.0F) * (1.0F - fallFactor);
            float wobbleTime = trackedBlackout.time(partialTicks) / 20.0F;
            float wobbleRotX = AnimationUtilities.nSin(wobbleTime) * 20 * wobbleIntensity,
                  wobbleRotZ = AnimationUtilities.nSin(wobbleTime + 0.5F) * 20F * wobbleIntensity;

            rotZ = wobbleRotZ + fallOverRot;
            rotX = wobbleRotX;
        } else if (trackedBlackout.state == State.BLACKIN) {
            float wakeUpFactor = Mth.clampedMap(time, 0.0F, 0.8F, 1.0F, 0.0F);
            wakeUpFactor = MathUtils.ease(wakeUpFactor, MathUtils.EasingType.easeInOutCubic);
            float wakeUpRot = 90F * wakeUpFactor;
            rotZ = wakeUpRot;
        }

        poseStack.mulPose(Axis.XP.rotationDegrees(rotX));
        poseStack.mulPose(Axis.ZP.rotationDegrees(rotZ));
    }
    public void transformEntityPost(LivingEntity entity, PoseStack poseStack, float partialTicks) {
        poseStack.popPose();
    }

    private enum State {
        BLACKOUT(7 * 20), BLACKIN(12 * 20);
        final int time;
        State(int time) { this.time = time; }
    }

    private record TrackedBlackout(LivingEntity entity, State state, int startTime) {
        TrackedBlackout(LivingEntity entity, State state) {
            this(entity, state, entity.tickCount);
        }
        float time(float partialTicks) {
            return (entity.tickCount - startTime) + partialTicks;
        }
        float transitionTime(float partialTicks) {
            return Math.clamp(this.time(partialTicks) / state.time, 0.0F, 1.0F);
        }
        boolean shouldBeRemoved() {
            return entity.isRemoved() || (state == State.BLACKIN && time(0.0F) >= State.BLACKIN.time);
        }
    }
}
