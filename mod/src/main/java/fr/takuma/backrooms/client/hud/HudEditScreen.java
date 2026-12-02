package fr.takuma.backrooms.client.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Éditeur de disposition : on attrape un élément et on le pose où on veut. */
public class HudEditScreen extends Screen {
    private final Screen parent;
    private HudModule dragging;
    private int grabX, grabY;

    public HudEditScreen(Screen parent) {
        super(Text.literal("Disposition du HUD"));
        this.parent = parent;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0x50000000);
        for (int x = 0; x < width; x += 20) context.fill(x, 0, x + 1, height, 0x10FFFFFF);
        for (int y = 0; y < height; y += 20) context.fill(0, y, width, y + 1, 0x10FFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, "Glisse les éléments. Échap pour finir.", width / 2, height / 2 - 4, 0xFFE8DDB0);
        for (HudModule m : Hud.MODULES) {
            if (!m.enabled) continue;
            int x = Modules.clamp(m.x(width), 0, width - m.lastW), y = Modules.clamp(m.y(height), 0, height - m.lastH);
            m.render(context, client, x, y, true);
            boolean hover = mouseX >= x && mouseX <= x + m.lastW && mouseY >= y && mouseY <= y + m.lastH;
            int color = m == dragging ? 0xFFF2D865 : hover ? 0xC0F2D865 : 0x60FFFFFF;
            context.drawBorder(x - 2, y - 2, m.lastW + 4, m.lastH + 4, color);
            if (hover && dragging == null) context.drawText(textRenderer, m.label, x, y - 12, 0xFFF2D865, true);
        }
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (HudModule m : Hud.MODULES) {
            if (!m.enabled) continue;
            int x = Modules.clamp(m.x(width), 0, width - m.lastW), y = Modules.clamp(m.y(height), 0, height - m.lastH);
            if (mouseX >= x - 2 && mouseX <= x + m.lastW + 2 && mouseY >= y - 2 && mouseY <= y + m.lastH + 2) {
                dragging = m;
                grabX = (int) mouseX - x;
                grabY = (int) mouseY - y;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (dragging == null) return false;
        int x = Modules.clamp((int) mouseX - grabX, 0, width - dragging.lastW);
        int y = Modules.clamp((int) mouseY - grabY, 0, height - dragging.lastH);
        // Aimantation douce sur la grille de 4 pixels.
        dragging.fx = (Math.round(x / 4f) * 4) / (float) width;
        dragging.fy = (Math.round(y / 4f) * 4) / (float) height;
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging != null) {
            dragging = null;
            Hud.save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void close() {
        Hud.save();
        client.setScreen(parent);
    }
}
