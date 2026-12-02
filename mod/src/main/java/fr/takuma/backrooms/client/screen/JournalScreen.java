package fr.takuma.backrooms.client.screen;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;

/**
 * Le carnet du cartographe, ouvert à l'écran : deux pages de papier ligné dans une couverture en cuir, la marge
 * rouge, le titre de l'escouade en haut à gauche. Les flèches du clavier (ou un clic sur les bords) tournent
 * les pages quand il y en a plus de deux.
 */
public class JournalScreen extends Screen {
    private static final int PW = 150, PH = 190, LINE = 10;
    private final String title;
    private final List<Text> lines;
    private final List<List<OrderedText>> pages = new ArrayList<>();
    private int spread;
    private long opened = -1;

    public JournalScreen(String title, List<Text> lines) {
        super(Text.literal("Carnet"));
        this.title = title;
        this.lines = lines;
    }

    @Override
    protected void init() {
        pages.clear();
        List<OrderedText> page = new ArrayList<>();
        int max = (PH - 44) / LINE;
        boolean first = true;
        for (Text t : lines) {
            List<OrderedText> wrapped = t.getString().isEmpty() ? List.of(OrderedText.EMPTY) : textRenderer.wrapLines(t, PW - 30);
            for (OrderedText o : wrapped) {
                if (page.size() >= (first ? max - 2 : max)) {
                    pages.add(page);
                    page = new ArrayList<>();
                    first = false;
                }
                page.add(o);
            }
        }
        pages.add(page);
        spread = 0;
    }

    @Override
    public void renderBackground(DrawContext c) {
        // dessiné dans render()
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        long now = Util.getMeasuringTimeMs();
        if (opened < 0) opened = now;
        float in = Gfx.out3(Gfx.seg(now, opened, opened + 220));
        c.fill(0, 0, width, height, Gfx.argb(.55f * in, 0x000000));
        float x0 = width / 2f - PW, y0 = height / 2f - PH / 2f + (1 - in) * 10;
        Gfx.shadow(c, x0 - 6, y0 - 6 + 3, PW * 2 + 12, PH + 12, 14, .6f * in);
        Gfx.round(c, x0 - 6, y0 - 6, PW * 2 + 12, PH + 12, 5, Gfx.argb(in, 0x5A3820));          // cuir
        Gfx.stroke(c, x0 - 6, y0 - 6, PW * 2 + 12, PH + 12, 5, Gfx.argb(.5f * in, 0x2E1C10));
        for (int side = 0; side < 2; side++) {
            float px = x0 + side * PW;
            Gfx.round(c, px, y0, PW, PH, 2, Gfx.argb(in, side == 0 ? 0xEFE6CF : 0xF2EAD4));        // papier
            for (float ly = y0 + 30; ly < y0 + PH - 8; ly += LINE) Gfx.round(c, px + 8, ly + 9, PW - 16, .5f, 0, Gfx.argb(.35f * in, 0x7A9CC0));
            Gfx.round(c, px + 18, y0 + 6, .5f, PH - 12, 0, Gfx.argb(.5f * in, 0xC0504A));            // marge
        }
        Gfx.round(c, x0 + PW - 2, y0, 4, PH, 0, Gfx.argb(.25f * in, 0x000000));                      // pli
        if (in < .3f) return;
        int a = (int) (in * 255) << 24;
        c.drawText(textRenderer, Text.literal("§l" + title), (int) x0 + 24, (int) y0 + 12, a | 0x5A3820, false);
        for (int side = 0; side < 2; side++) {
            int idx = spread * 2 + side;
            if (idx >= pages.size()) break;
            float px = x0 + side * PW;
            int y = (int) y0 + (idx == 0 ? 32 : 14);
            for (OrderedText o : pages.get(idx)) {
                c.drawText(textRenderer, o, (int) px + 22, y, a | 0x1E1A14, false);
                y += LINE;
            }
            String num = String.valueOf(idx + 1);
            c.drawText(textRenderer, num, (int) (px + PW / 2f - textRenderer.getWidth(num) / 2f), (int) (y0 + PH - 12), a | 0x8A7A60, false);
        }
        if (pages.size() > 2) {
            String nav = (spread > 0 ? "◀  " : "   ") + "pages" + ((spread + 1) * 2 < pages.size() ? "  ▶" : "   ");
            c.drawText(textRenderer, nav, (int) (width / 2f - textRenderer.getWidth(nav) / 2f), (int) (y0 + PH + 12), 0xFFE8DCC0, false);
        }
    }

    private void turn(int dir) {
        int next = spread + dir;
        if (next < 0 || next * 2 >= pages.size()) return;
        spread = next;
        client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ITEM_BOOK_PAGE_TURN, 1.0f));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 262) { turn(1); return true; }      // flèche droite
        if (keyCode == 263) { turn(-1); return true; }     // flèche gauche
        if (client.options.inventoryKey.matchesKey(keyCode, scanCode)) { close(); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        turn(mouseX > width / 2f ? 1 : -1);
        return true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
