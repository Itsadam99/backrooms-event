package fr.takuma.backrooms.mixin;

import fr.takuma.backrooms.client.tournage.Tournage;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.DownloadingTerrainScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pendant la cinématique, le passage au Level 0 ne montre pas l'écran « Chargement du terrain » : on garde la
 * neige de la cassette, dessinée juste en dessous par l'interface du jeu.
 */
@Mixin(DownloadingTerrainScreen.class)
public class TournageLoadingMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void takuma$keepTape(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (Tournage.active()) ci.cancel();
    }
}
