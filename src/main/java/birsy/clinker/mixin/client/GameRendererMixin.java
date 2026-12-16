package birsy.clinker.mixin.client;

import birsy.clinker.client.BlackoutHandler;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Shadow @Final Minecraft minecraft;

    @ModifyVariable(
            method = "renderLevel",
            at = @At("STORE"),
            ordinal = 3
    )
    private float clinker$modifySpinningIntensity(float value, @Local(argsOnly = true) DeltaTracker tracker) {
        float intensity = this.minecraft.options.screenEffectScale().get().floatValue();
        return Math.max(value, BlackoutHandler.INSTANCE.getNauseaIntensity(tracker.getGameTimeDeltaPartialTick(true)) * intensity * intensity);
    }

    @ModifyVariable(
            method = "renderLevel",
            at = @At("STORE"),
            ordinal = 0
    )
    private int clinker$modifySpinningSpeed(int value, @Local(argsOnly = true) DeltaTracker tracker) {
        float intensity = BlackoutHandler.INSTANCE.getNauseaIntensity(tracker.getGameTimeDeltaPartialTick(true));
        return intensity > 0 ? 7 : value;
    }
}
