package fr.takuma.backrooms.mixin;

import fr.takuma.backrooms.client.screen.Brand;
import fr.takuma.backrooms.client.screen.Gfx;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hors partie, les boutons vanilla (options, serveurs…) prennent le style verre du menu Backrooms.
 * En partie (menu Échap compris), ils restent vanilla.
 */
@Mixin(PressableWidget.class)
public abstract class PressableWidgetMixin extends ClickableWidget {
    PressableWidgetMixin(int x, int y, int width, int height, Text message) {
        super(x, y, width, height, message);
    }

    @Inject(method = "renderButton", at = @At("HEAD"), cancellable = true)
    private void takuma$glass(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null) return;
        boolean hover = isSelected() && active;
        float a = alpha;
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        Gfx.round(context, x, y, w, h, 3, Gfx.argb(a * (active ? (hover ? .88f : .74f) : .45f), Brand.GLASS));
        Gfx.stroke(context, x, y, w, h, 3, hover ? Gfx.argb(.85f * a, Brand.YELLOW) : Gfx.argb(.16f * a, Brand.PAPER));
        int color = !active ? Brand.GREY : hover ? Brand.YELLOW : Brand.PAPER;
        ((PressableWidget) (Object) this).drawMessage(context, mc.textRenderer, color | ((int) Math.ceil(a * 255) << 24));
        ci.cancel();
    }
}
