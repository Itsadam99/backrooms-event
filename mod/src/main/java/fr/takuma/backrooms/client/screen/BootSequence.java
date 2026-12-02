package fr.takuma.backrooms.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;

/**
 * Le démarrage du jeu, une seule fois au lancement.
 * <ol>
 * <li>L'écran Mojang vanilla, dont le logo grésille vers la fin du chargement.</li>
 * <li>MOJANG et BACKROOMS se disputent l'écran en glitch.</li>
 * <li>Les néons s'allument en clignotant et tout passe au jaune des Backrooms.</li>
 * <li>L'accueil prend le relais depuis ce même écran jaune.</li>
 * </ol>
 */
public final class BootSequence {
    public static final long LENGTH = 2350;
    private static final long[][] FLICK = {{1000, 1}, {1060, 0}, {1150, 1}, {1190, 0}, {1350, 1}, {1430, 0}, {1490, 1}};
    private static final SoundEvent GLITCH = SoundEvent.of(new Identifier("spb-revamped", "glitch"));
    private static final SoundEvent BLINK = SoundEvent.of(new Identifier("spb-revamped", "light_blink"));
    private static final SoundEvent LIGHTS_ON = SoundEvent.of(new Identifier("spb-revamped", "lights_on"));

    private static long lastU = -1;
    private static boolean wasLit;
    private static SoundInstance glitch;

    private BootSequence() {}

    public static void reset() {
        lastU = -1;
        wasLit = false;
        glitch = null;
    }

    private static boolean lit(long u) {
        long s = 0;
        for (long[] f : FLICK) if (u >= f[0]) s = f[1];
        return s == 1;
    }

    /** Pendant le chargement : l'écran Mojang, dont le logo grésille un peu passé 70 %. */
    public static void loading(DrawContext c, int w, int h, Identifier logo, int brand, float progress, long now) {
        c.fill(0, 0, w, h, brand | 0xFF000000);
        float g = progress > .72f && Math.sin(now / 37.0) > .7 ? .25f : 0f;
        mojang(c, w, h, logo, 0xFFFFFFFF, g, 0, now);
    }

    /** u : millisecondes écoulées depuis la fin du chargement. */
    public static void sequence(DrawContext c, int w, int h, Identifier logo, int brand, long u, long now) {
        sounds(u);
        if (u < 650) {
            c.fill(0, 0, w, h, brand | 0xFF000000);
            boolean word = (u / 65) % 3 == 0 || u > 470;
            float g = u < 470 ? .95f : 1 - Gfx.seg(u, 470, 650);
            float split = 1 - Gfx.seg(u, 420, 650);
            if (word) wordmark(c, Brand.wordBoot(w, h), 0xFFFFFFFF, g, split, now);
            else mojang(c, w, h, logo, 0xFFFFFFFF, g, split, now);
            long seed = now / 55;
            for (int i = 0; i < 4; i++) {
                double r = Math.sin((seed * 3.1 + i * 7.7) * 53.3) * .5 + .5;
                if (r < .5) continue;
                int y = (int) (r * h * 1.7) % h;
                c.fill(0, y, w, y + 1 + (int) (r * 3), Gfx.argb(.10f + .15f * g, 0xFFFFFF));
            }
            return;
        }
        boolean y = lit(u);
        c.fill(0, 0, w, h, y ? 0xFF000000 | Brand.WALL : brand | 0xFF000000);
        if (y) Gfx.plain(c, Brand.GLOW, w / 2f - h * 1.4f, -h * .2f - h * 1.4f, h * 2.8f, h * 2.8f, Gfx.argb(.55f, 0xFFFAE1));
        Brand.Box b = Brand.wordBoot(w, h);
        if (u < 1000) b = b.offset((float) Math.sin(u / 23.0) * .4f, 0);
        Brand.word(c, b, y ? 0xFF000000 | Brand.INK : 0xFFFFFFFF);
    }

    private static void sounds(long u) {
        var sm = MinecraftClient.getInstance().getSoundManager();
        if (lastU < 0) {
            glitch = PositionedSoundInstance.master(GLITCH, 1.0f, .7f);
            sm.play(glitch);
            wasLit = false;
        }
        if (u >= 700 && glitch != null) {
            sm.stop(glitch);
            glitch = null;
        }
        boolean y = u >= 650 && lit(u);
        if (y && !wasLit) sm.play(PositionedSoundInstance.master(u >= 1490 ? LIGHTS_ON : BLINK, 1.0f, u >= 1490 ? .8f : .6f));
        wasLit = y;
        if (u >= 1490 && lastU < 1490) MenuAmbience.startSound();
        lastU = u;
    }

    /** Le logo Mojang tel que le jeu le dessine (deux moitiés de la texture), découpé en bandes si g > 0. */
    private static void mojang(DrawContext c, int w, int h, Identifier logo, int argb, float g, float split, long now) {
        Brand.Box b = Brand.mojang(w, h);
        float half = b.w() / 2;
        if (split > 0) {
            additive(true);
            tintDraw(c, logo, b.x() - 3 * split, b.y(), half, b.h(), 0, 0, 1, .5f, Gfx.argb(.5f * split, 0xFF3030), g, now);
            tintDraw(c, logo, b.x() + half - 3 * split, b.y(), half, b.h(), 0, .5f, 1, 1, Gfx.argb(.5f * split, 0xFF3030), g, now);
            tintDraw(c, logo, b.x() + 3 * split, b.y(), half, b.h(), 0, 0, 1, .5f, Gfx.argb(.5f * split, 0x30FFFF), g, now);
            tintDraw(c, logo, b.x() + half + 3 * split, b.y(), half, b.h(), 0, .5f, 1, 1, Gfx.argb(.5f * split, 0x30FFFF), g, now);
            additive(false);
        }
        tintDraw(c, logo, b.x(), b.y(), half, b.h(), 0, 0, 1, .5f, argb, g, now);
        tintDraw(c, logo, b.x() + half, b.y(), half, b.h(), 0, .5f, 1, 1, argb, g, now);
    }

    private static void wordmark(DrawContext c, Brand.Box b, int argb, float g, float split, long now) {
        Gfx.mip(Brand.WORDMARK);
        if (split > 0) {
            additive(true);
            tintDraw(c, Brand.WORDMARK, b.x() - 3 * split, b.y(), b.w(), b.h(), 0, 0, 1, 1, Gfx.argb(.5f * split, 0xFF3030), g, now);
            tintDraw(c, Brand.WORDMARK, b.x() + 3 * split, b.y(), b.w(), b.h(), 0, 0, 1, 1, Gfx.argb(.5f * split, 0x30FFFF), g, now);
            additive(false);
        }
        tintDraw(c, Brand.WORDMARK, b.x(), b.y(), b.w(), b.h(), 0, 0, 1, 1, argb, g, now);
    }

    private static void additive(boolean on) {
        RenderSystem.enableBlend();
        if (on) RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        else RenderSystem.defaultBlendFunc();
    }

    /** Une image en bandes horizontales, certaines décalées (glitch d'intensité g). */
    private static void tintDraw(DrawContext c, Identifier tex, float x, float y, float w, float h,
                                 float u0, float v0, float u1, float v1, int argb, float g, long now) {
        RenderSystem.enableBlend();
        c.setShaderColor((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
        if (g <= 0) {
            Gfx.quad(c, tex, x, y, x + w, y + h, u0, v0, u1, v1);
        } else {
            int n = 14;
            long seed = now / 55;
            for (int i = 0; i < n; i++) {
                float a = i / (float) n, e = (i + 1) / (float) n;
                double r = Math.sin((seed * 7.3 + i * 13.37) * 91.7) * .5 + .5;
                float dx = r > .55 ? (float) (Math.sin(i * 7.1 + seed * 3.3) * 34 * g) : 0;
                Gfx.quad(c, tex, x + dx, y + h * a, x + w + dx, y + h * e, u0, v0 + (v1 - v0) * a, u1, v0 + (v1 - v0) * e);
            }
        }
        c.setShaderColor(1, 1, 1, 1);
    }
}
