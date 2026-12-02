package fr.takuma.backrooms.mixin;

import fr.takuma.backrooms.client.screen.MenuAmbience;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hors partie, les menus vanilla (serveurs, options…) ont le couloir assombri en fond au lieu de la terre. */
@Mixin(Screen.class)
public abstract class ScreenBackgroundMixin {
    @Shadow public int width;
    @Shadow public int height;

    @Inject(method = "renderBackgroundTexture", at = @At("HEAD"), cancellable = true)
    private void takuma$corridor(DrawContext context, CallbackInfo ci) {
        if (MinecraftClient.getInstance().world != null) return;
        MenuAmbience.draw(context, width, height);
        context.fill(0, 0, width, height, 0xB80A0803);
        ci.cancel();
    }
}
