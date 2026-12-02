package fr.takuma.backrooms.mixin;

import fr.takuma.backrooms.client.screen.MenuAmbience;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MusicTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dans les menus, pas de musique de Minecraft : seulement le bourdonnement des Backrooms. En jeu, on l'arrête. */
@Mixin(MusicTracker.class)
public abstract class MusicTrackerMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void takuma$menuSilence(CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) {
            ((MusicTracker) (Object) this).stop();
            ci.cancel();
        } else {
            MenuAmbience.stopSound();
            fr.takuma.backrooms.client.screen.VideoBackdrop.release();
        }
    }
}
