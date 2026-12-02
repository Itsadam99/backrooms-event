package fr.takuma.backrooms.client.screen;

import fr.takuma.backrooms.TakumaBackrooms;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Outils de dessin de l'interface : police Inter / Poppins, rectangles arrondis nets au pixel réel. */
public final class Ui {
    public static final Identifier FONT = TakumaBackrooms.id("ui");
    public static final Identifier FONT_BOLD = TakumaBackrooms.id("ui_bold");
    public static final Identifier KITSUNE = TakumaBackrooms.id("textures/gui/kitsune.png");
    public static final int KITSUNE_W = 385, KITSUNE_H = 433;

    private Ui() {}

    public static MutableText text(String s) {
        return Text.literal(s).setStyle(Style.EMPTY.withFont(FONT));
    }

    public static MutableText bold(String s) {
        return Text.literal(s).setStyle(Style.EMPTY.withFont(FONT_BOLD));
    }

    private static double scale() {
        return MinecraftClient.getInstance().getWindow().getScaleFactor();
    }

    /**
     * Rectangle aux coins arrondis, dessiné au pixel réel de l'écran (et pas au pixel d'interface) pour que les
     * arrondis restent fins quelle que soit l'échelle de l'interface. Coordonnées en pixels d'interface.
     */
    public static void round(DrawContext c, float x, float y, float w, float h, float radius, int color) {
        double s = scale();
        MatrixStack m = c.getMatrices();
        m.push();
        m.scale((float) (1 / s), (float) (1 / s), 1);
        int x0 = (int) Math.round(x * s), y0 = (int) Math.round(y * s);
        int x1 = (int) Math.round((x + w) * s), y1 = (int) Math.round((y + h) * s);
        int r = (int) Math.min(Math.round(radius * s), Math.min(x1 - x0, y1 - y0) / 2);
        c.fill(x0, y0 + r, x1, y1 - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
            c.fill(x0 + inset, y0 + i, x1 - inset, y0 + i + 1, color);
            c.fill(x0 + inset, y1 - i - 1, x1 - inset, y1 - i, color);
        }
        m.pop();
    }

    /** Icône pixel dessinée au pixel réel : chaque case fait « cell » pixels d'écran. */
    public static void icon(DrawContext c, String[] icon, float cx, float cy, int color) {
        double s = scale();
        int cell = Math.max(1, (int) Math.round(s * 0.95));
        int w = icon[0].length() * cell, h = icon.length * cell;
        MatrixStack m = c.getMatrices();
        m.push();
        m.scale((float) (1 / s), (float) (1 / s), 1);
        int ox = (int) Math.round(cx * s) - w / 2, oy = (int) Math.round(cy * s) - h / 2;
        for (int row = 0; row < icon.length; row++) {
            for (int col = 0; col < icon[row].length(); col++) {
                if (icon[row].charAt(col) == 'X') c.fill(ox + col * cell, oy + row * cell, ox + (col + 1) * cell, oy + (row + 1) * cell, color);
            }
        }
        m.pop();
    }

    /** Largeur d'icône en pixels d'interface. */
    public static float iconWidth(String[] icon) {
        double s = scale();
        int cell = Math.max(1, (int) Math.round(s * 0.95));
        return (float) (icon[0].length() * cell / s);
    }

    /** Le kitsune Takuma blanc, hauteur h en pixels d'interface. */
    public static void kitsune(DrawContext c, int x, int y, int h, float alpha) {
        int w = Math.round(h * KITSUNE_W / (float) KITSUNE_H);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        c.setShaderColor(1f, 1f, 1f, alpha);
        c.drawTexture(KITSUNE, x, y, w, h, 0, 0, KITSUNE_W, KITSUNE_H, KITSUNE_W, KITSUNE_H);
        c.setShaderColor(1f, 1f, 1f, 1f);
    }
}
