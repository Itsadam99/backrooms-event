package fr.takuma.backrooms.mixin;

import fr.takuma.backrooms.client.screen.BackroomsTitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** L'écran titre de Minecraft laisse la place à l'accueil Backrooms. */
@Mixin(TitleScreen.class)
public class TitleScreenMixin {
    @Inject(method = "init", at = @At("HEAD"), cancellable = true)
    private void takuma$replace(CallbackInfo ci) {
        MinecraftClient.getInstance().setScreen(new BackroomsTitleScreen());
        ci.cancel();
    }
}
