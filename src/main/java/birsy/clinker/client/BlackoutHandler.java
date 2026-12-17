package birsy.clinker.client;

import birsy.clinker.core.util.MathUtils;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;

public class BlackoutHandler {
    public static final int BLACK_OUT_TIME = 7 * 20, BLACK_IN_TIME = 12 * 20;
    public static final BlackoutHandler INSTANCE = new BlackoutHandler();

    private State currentState = State.NONE;
    private int stateTicks = 0;

    private BlackoutHandler() {}

    public void fallAsleep() {
        this.changeState(State.BLACKOUT);
    }

    public void awaken() {
        this.changeState(State.BLACKIN);
    }

    private void changeState(State newState) {
        currentState = newState;
        stateTicks = 0;
    }

    public void tick() {
        if (this.currentState == State.NONE)
            return;
        stateTicks++;
        if (this.currentState == State.BLACKIN && stateTicks > BLACK_IN_TIME)
            this.changeState(State.NONE);
    }

    private float getTransitionTime(float partialTicks) {
        if (this.currentState == State.NONE)
            return 0;
        int totalTime = currentState == State.BLACKOUT ? BLACK_OUT_TIME : BLACK_IN_TIME;
        return (stateTicks + partialTicks) / totalTime;
    }

    public void transformCamera(ViewportEvent.ComputeCameraAngles event) {
        if (this.currentState == State.NONE)
            return;
        float time = Math.clamp(getTransitionTime((float) event.getPartialTick()), 0, 1);
        Vec3 cameraPos = event.getCamera().getPosition();

        if (this.currentState == State.BLACKOUT) {
            float rollTime = Mth.clampedMap(time, 0, 0.7F, 0F, 1.0F);
            rollTime = rollTime * rollTime * rollTime * rollTime;//MathUtils.ease(time, MathUtils.EasingType.easeInCubic);
            event.setRoll(event.getRoll() + rollTime * 90);
            event.getCamera().setPosition(cameraPos.x(), cameraPos.y() - event.getCamera().getEntity().getEyeHeight() * 0.8 * time, cameraPos.z());
        } else if (this.currentState == State.BLACKIN) {
            float iTime = 1 - time;
            float rollTime = MathUtils.ease(iTime, MathUtils.EasingType.easeInOutCubic);
            event.setRoll(event.getRoll() + rollTime * 90);
            event.getCamera().setPosition(cameraPos.x(), cameraPos.y() - event.getCamera().getEntity().getEyeHeight() * 0.8 * iTime, cameraPos.z());
        }
    }

    public void drawBlackoutOverlay(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        if (this.currentState == State.NONE)
            return;

        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(true);

        float time = Math.clamp(getTransitionTime(partialTick), 0, 1);
        if ((time == 0 && this.currentState == State.BLACKOUT) || (time >= 1 && this.currentState == State.BLACKIN))
            return;

        if (this.currentState == State.BLACKIN) time = Mth.clampedMap(time, 0.0F, 1.0F, 1.0F, 0.0F);
        else time = Mth.clampedMap(time, 0.5F, 1.0F, 0.0F, 1.0F);
        float alpha = (float) Mth.smoothstep(time);

        guiGraphics.fill(RenderType.guiOverlay(), 0, 0, guiGraphics.guiWidth(), guiGraphics.guiHeight(), FastColor.ARGB32.colorFromFloat(alpha,0,0,0));
    }

    public float getNauseaIntensity(float partialTicks) {
        if (this.currentState == State.NONE) return 0;
        return this.currentState == State.BLACKOUT ?
                this.getTransitionTime(partialTicks) :
                1 - this.getTransitionTime(partialTicks);
    }

    private enum State { NONE, BLACKOUT, BLACKIN }
}
