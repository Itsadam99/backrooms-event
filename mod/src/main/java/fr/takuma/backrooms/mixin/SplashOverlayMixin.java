package fr.takuma.backrooms.mixin;

import fr.takuma.backrooms.client.screen.BackroomsTitleScreen;
import fr.takuma.backrooms.client.screen.BootSequence;
import fr.takuma.backrooms.client.screen.Gfx;
import fr.takuma.backrooms.client.screen.VideoBackdrop;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.resource.ResourceReload;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

/**
 * Au tout premier chargement du jeu, l'écran Mojang mène à la séquence BACKROOMS (voir {@link BootSequence}).
 * Les rechargements suivants (F3+T, packs de ressources) gardent l'écran vanilla. La logique de fin de
 * chargement est la même que celle du jeu : erreurs transmises, écran courant réinitialisé.
 */
@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {
    @Shadow @Final static Identifier LOGO;
    @Shadow @Final private static IntSupplier BRAND_ARGB;
    @Shadow @Final private MinecraftClient client;
    @Shadow @Final private ResourceReload reload;
    @Shadow @Final private Consumer<Optional<Throwable>> exceptionHandler;
    @Shadow @Final private boolean reloading;
    @Shadow private float progress;
    @Shadow private long reloadCompleteTime;

    @Shadow
    protected abstract void renderProgressBar(DrawContext context, int minX, int minY, int maxX, int maxY, float opacity);

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void takuma$boot(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (this.reloading) return;
        ci.cancel();
        int w = context.getScaledWindowWidth(), h = context.getScaledWindowHeight();
        long now = Util.getMeasuringTimeMs();
        int brand = BRAND_ARGB.getAsInt();
        if (this.reloadCompleteTime < 0) {
            BootSequence.loading(context, w, h, LOGO, brand, this.progress, now);
            this.progress = MathHelper.clamp(this.progress * 0.95f + this.reload.getProgress() * 0.050000012f, 0f, 1f);
            int r = (int) (Math.min(w * .75, h) * .25 * 4 * .5);
            int s = (int) (h * 0.8325);
            this.renderProgressBar(context, w / 2 - r, s - 5, w / 2 + r, s + 5, 1f);
            if (this.reload.isComplete()) {
                try {
                    this.reload.throwException();
                    this.exceptionHandler.accept(Optional.empty());
                } catch (Throwable e) {
                    this.exceptionHandler.accept(Optional.of(e));
                }
                this.reloadCompleteTime = Util.getMeasuringTimeMs();
                if (this.client.currentScreen != null) this.client.currentScreen.init(this.client, w, h);
                BootSequence.reset();
                VideoBackdrop.preload();
                Gfx.warmUp();
            }
            return;
        }
        long u = now - this.reloadCompleteTime;
        if (u >= BootSequence.LENGTH) {
            BootSequence.sequence(context, w, h, LOGO, brand, BootSequence.LENGTH - 1, now);
            BackroomsTitleScreen.bootHandoff = now;
            this.client.setOverlay(null);
            return;
        }
        BootSequence.sequence(context, w, h, LOGO, brand, u, now);
    }
}
