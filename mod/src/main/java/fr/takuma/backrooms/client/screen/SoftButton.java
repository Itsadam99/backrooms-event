package fr.takuma.backrooms.client.screen;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/**
 * Petit bouton sobre façon Lunar : fond sombre translucide aux coins arrondis, police Inter, icône à gauche.
 * L'action principale est jaune Backrooms. Sans texte, c'est un bouton carré à icône.
 */
public class SoftButton extends ButtonWidget {
    private final String[] icon;
    private final boolean primary;
    private float hover;

    public SoftButton(int x, int y, int w, int h, String label, String[] icon, boolean primary, PressAction onPress) {
        super(x, y, w, h, label.isEmpty() ? Text.empty() : Ui.text(label), onPress, DEFAULT_NARRATION_SUPPLIER);
        this.icon = icon;
        this.primary = primary;
    }

    private static int mix(int a, int b, float t) {
        int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
        int br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
    }

    @Override
    protected void renderButton(DrawContext c, int mouseX, int mouseY, float delta) {
        hover += ((isSelected() ? 1f : 0f) - hover) * 0.3f;
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        float a = alpha;
        int bg, fg;
        if (primary) {
            bg = (MathHelper.ceil(a * 255) << 24) | mix(0xEFC54A, 0xF8D86C, hover);
            fg = (MathHelper.ceil(a * 255) << 24) | 0x1B1505;
        } else {
            bg = (MathHelper.ceil(a * (0xC8 + 0x20 * hover)) << 24) | mix(0x111114, 0x24242A, hover);
            fg = (MathHelper.ceil(a * 255) << 24) | mix(0xE9E9EC, 0xFFFFFF, hover);
        }
        Ui.round(c, x, y, w, h, 2.5f, bg);
        var font = MinecraftClient.getInstance().textRenderer;
        Text label = getMessage();
        if (label.getString().isEmpty()) {
            if (icon != null) Ui.icon(c, icon, x + w / 2f, y + h / 2f, fg);
            return;
        }
        float iw = icon == null ? 0 : Ui.iconWidth(icon) + 5;
        int tw = font.getWidth(label);
        float start = x + (w - (iw + tw)) / 2f;
        if (icon != null) Ui.icon(c, icon, start + Ui.iconWidth(icon) / 2f, y + h / 2f, fg);
        c.drawText(font, label, Math.round(start + iw), y + (h - 8) / 2, fg, false);
    }
}
