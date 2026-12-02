package fr.takuma.backrooms.client.screen;

import fr.takuma.backrooms.TakumaBackrooms;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/** Charte du menu Backrooms : couleurs, typographie, logo et ses deux places (démarrage, accueil). */
public final class Brand {
    public static final int INK = 0x16120A, PAPER = 0xF3EEDF, YELLOW = 0xF2CF4A, WALL = 0xE3CB72, REC = 0xE5322D,
            GLASS = 0x131008, GREY = 0xA39C88, CYAN = 0x2AB7C9;
    /** Tailles Poppins validées (unités d'interface) et approche des capitales. */
    public static final float BTN = 8.5f, TIP = 6.5f, OSD = 7f, TRACK = .12f;

    public static final Identifier WORDMARK = TakumaBackrooms.id("textures/gui/wordmark.png");
    public static final Identifier WORDMARK_GLOW = TakumaBackrooms.id("textures/gui/wordmark_glow.png");
    public static final Identifier VIGNETTE = TakumaBackrooms.id("textures/gui/vignette.png");
    public static final Identifier GLOW = TakumaBackrooms.id("textures/gui/glow.png");
    public static final Identifier GRAIN = TakumaBackrooms.id("textures/gui/grain_soft.png");
    public static final Identifier SCANLINES = TakumaBackrooms.id("textures/gui/scanlines.png");
    private static final int WM_W = 1558, WM_H = 264, GLOW_PAD = 48;

    private Brand() {}

    public static Identifier icon(String name) {
        return TakumaBackrooms.id("textures/gui/icons/" + name + ".png");
    }

    public record Box(float x, float y, float w, float h) {
        public Box offset(float dx, float dy) {
            return new Box(x + dx, y + dy, w, h);
        }

        public static Box lerp(Box a, Box b, float k) {
            return new Box(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k, a.w + (b.w - a.w) * k, a.h + (b.h - a.h) * k);
        }
    }

    /** La place exacte du logo Mojang sur l'écran de chargement. */
    public static Box mojang(int width, int height) {
        double d = Math.min(width * .75, height) * .25;
        int q = (int) (d * .5), r = (int) (d * 4 * .5);
        return new Box((int) (width * .5) - r, (int) (height * .5) - q, 2 * r, (int) d);
    }

    /** BACKROOMS prend la place de MOJANG STUDIOS, un peu plus large. */
    public static Box wordBoot(int width, int height) {
        Box b = mojang(width, height);
        float w = Math.min(width * .8f, b.w() * 1.32f), h = w * WM_H / WM_W;
        return new Box(width / 2f - w / 2, b.y() + b.h() * .5f - h * .52f, w, h);
    }

    /** La place du logo sur l'accueil. */
    public static Box wordTitle(int width, int height) {
        float w = Math.min(width * .52f, 340), h = w * WM_H / WM_W;
        return new Box(width / 2f - w / 2, Math.round(height * .27f), w, h);
    }

    public static void word(DrawContext c, Box b, int argb) {
        Gfx.image(c, WORDMARK, b.x(), b.y(), b.w(), b.h(), argb);
    }

    /** Halo flou derrière le logo, pour le détacher du décor. */
    public static void wordGlow(DrawContext c, Box b, int argb) {
        float p = GLOW_PAD * b.w() / WM_W;
        Gfx.plain(c, WORDMARK_GLOW, b.x() - p, b.y() - p, b.w() + 2 * p, b.h() + 2 * p, argb);
    }
}
