package fr.takuma.backrooms.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.EntryListWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hors partie, les listes vanilla (serveurs, packs…) perdent leurs bandes de terre : un voile sombre à la place. */
@Mixin(EntryListWidget.class)
public abstract class EntryListWidgetMixin {
    @Shadow protected int left;
    @Shadow protected int right;
    @Shadow protected int top;
    @Shadow protected int bottom;

    @Shadow public abstract void setRenderBackground(boolean renderBackground);

    @Shadow public abstract void setRenderHorizontalShadows(boolean renderHorizontalShadows);

    @Inject(method = "render", at = @At("HEAD"))
    private void takuma$glass(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (MinecraftClient.getInstance().world != null) return;
        setRenderBackground(false);
        setRenderHorizontalShadows(false);
        context.fill(left, top, right, bottom, 0x66000000);
        context.fill(left, top, right, top + 1, 0x1FF3EEDF);
        context.fill(left, bottom - 1, right, bottom, 0x1FF3EEDF);
    }
}
