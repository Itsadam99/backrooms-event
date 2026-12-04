package fr.takuma.backrooms.mixin;

import fr.takuma.backrooms.client.tournage.Tournage;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pendant la cinématique, on ne bouge pas : on la regarde. */
@Mixin(KeyboardInput.class)
public class TournageInputMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void takuma$freeze(boolean slowDown, float slowDownFactor, CallbackInfo ci) {
        if (!Tournage.active()) return;
        Input in = (Input) (Object) this;
        in.movementForward = 0;
        in.movementSideways = 0;
        in.pressingForward = in.pressingBack = in.pressingLeft = in.pressingRight = false;
        in.jumping = false;
        in.sneaking = false;
    }
}
