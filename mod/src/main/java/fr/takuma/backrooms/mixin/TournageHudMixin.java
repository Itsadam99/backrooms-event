package fr.takuma.backrooms.mixin;

import fr.takuma.backrooms.client.tournage.Tournage;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pendant la cinématique, l'interface du jeu laisse la place à l'image du caméscope. */
@Mixin(InGameHud.class)
public class TournageHudMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void takuma$camcorder(DrawContext context, float tickDelta, CallbackInfo ci) {
        if (!Tournage.active()) return;
        Tournage.renderOverlay(context, tickDelta);
        ci.cancel();
    }
}
