package fr.takuma.backrooms.mixin;

import fr.takuma.backrooms.client.hud.Zoom;
import fr.takuma.backrooms.client.tournage.Tournage;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Le zoom divise le champ de vision ; pendant la cinématique du tournage, la caméra a son propre cadrage. */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void takuma$zoom(Camera camera, float tickDelta, boolean changingFov, CallbackInfoReturnable<Double> cir) {
        if (Tournage.active()) {
            cir.setReturnValue(Tournage.fov());
            return;
        }
        if (!changingFov) return;
        double d = Zoom.divisor(tickDelta);
        if (d != 1.0) cir.setReturnValue(cir.getReturnValue() / d);
    }

    /** L'horizon qui penche (caméra à l'épaule, chute). */
    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"))
    private void takuma$roll(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        if (Tournage.active()) matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(Tournage.roll()));
    }

    /** Pas de main à l'écran : on voit par le caméscope. */
    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void takuma$noHand(MatrixStack matrices, Camera camera, float tickDelta, CallbackInfo ci) {
        if (Tournage.active()) ci.cancel();
    }
}
