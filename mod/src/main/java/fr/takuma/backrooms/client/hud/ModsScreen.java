package fr.takuma.backrooms.client.hud;

import fr.takuma.backrooms.client.screen.Brand;
import fr.takuma.backrooms.client.screen.GlassButton;
import fr.takuma.backrooms.client.screen.Gfx;
import fr.takuma.backrooms.client.screen.VideoBackdrop;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Le menu des modules (Maj droite), dans la charte de l'accueil : un panneau de verre, une carte par module
 * avec son icône, un interrupteur animé ; « BLOQUÉ » quand le serveur l'interdit.
 */
public class ModsScreen extends Screen {
    private static final int CARD_W = 116, CARD_H = 66, GAP = 8, PAD = 16, HEAD = 34, FOOT = 34;
    private static final int ORANGE = 0xE0884A;
    private static final Map<String, String> ICONS = Map.of("fps", "fps", "ping", "ping", "coords", "compass", "armor", "armor",
            "effects", "potion", "itemcount", "stack");
    private static final SoundEvent CLICK = SoundEvent.of(new Identifier("spb-revamped", "flashlight_click"));

    private final Screen parent;
    private final List<Card> cards = new ArrayList<>();
    private final List<GlassButton> glass = new ArrayList<>();
    private final float[] hover, on;
    private long opened = -1, last = -1;

    private record Card(String label, String description, String icon, BooleanSupplier on, Runnable toggle, BooleanSupplier available) {}

    public ModsScreen(Screen parent) {
        super(Text.literal("Modules"));
        this.parent = parent;
        for (HudModule m : Hud.MODULES) {
            cards.add(new Card(m.label, m.description, ICONS.getOrDefault(m.id, "layout"), () -> m.enabled, () -> m.enabled = !m.enabled,
                    () -> client == null || m.available(client)));
        }
        cards.add(new Card("Zoom", "Maintiens C pour zoomer, la molette règle la force.", "zoom", () -> Hud.zoomEnabled,
                () -> Hud.zoomEnabled = !Hud.zoomEnabled, () -> true));
        hover = new float[cards.size()];
        on = new float[cards.size()];
        for (int i = 0; i < cards.size(); i++) on[i] = cards.get(i).on().getAsBoolean() ? 1 : 0;
    }

    private int cols() {
        return Math.max(1, Math.min(4, (width - 40 - 2 * PAD + GAP) / (CARD_W + GAP)));
    }

    private int rows() {
        return (cards.size() + cols() - 1) / cols();
    }

    private int panelW() {
        return cols() * (CARD_W + GAP) - GAP + 2 * PAD;
    }

    private int panelH() {
        return HEAD + rows() * (CARD_H + GAP) - GAP + FOOT + PAD;
    }

    private int panelX() {
        return (width - panelW()) / 2;
    }

    private int panelY() {
        return Math.max(8, (height - panelH()) / 2);
    }

    private int cardX(int i) {
        return panelX() + PAD + (i % cols()) * (CARD_W + GAP);
    }

    private int cardY(int i) {
        return panelY() + HEAD + (i / cols()) * (CARD_H + GAP);
    }

    @Override
    protected void init() {
        glass.clear();
        int y = panelY() + panelH() - PAD - 20;
        GlassButton layout = GlassButton.secondary(width / 2 - 104, y, 100, 20, "DISPOSITION", "layout", 0,
                () -> client.setScreen(new HudEditScreen(this)));
        GlassButton done = GlassButton.primaryPlain(width / 2 + 4, y, 100, 20, "TERMINÉ", 0, this::close);
        glass.add(layout);
        glass.add(done);
        addDrawableChild(layout);
        addDrawableChild(done);
    }

    @Override
    public void renderBackground(DrawContext c) {
        // dessiné dans render()
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        long now = Util.getMeasuringTimeMs();
        if (opened < 0) opened = now;
        float dt = last < 0 ? 0 : Math.min(.1f, (now - last) / 1000f);
        last = now;
        float in = Gfx.out3(Gfx.seg(now, opened, opened + 260));

        if (client.world == null) {
            VideoBackdrop.draw(c, width, height, 0, 0, 1f);
            c.fill(0, 0, width, height, Gfx.argb(.62f * in, 0x0A0803));
        } else {
            c.fill(0, 0, width, height, Gfx.argb(.55f * in, 0x000000));
        }

        int px = panelX(), py = panelY(), pw = panelW(), ph = panelH();
        Gfx.shadow(c, px, py + 3, pw, ph, 14, .55f * in);
        Gfx.round(c, px, py, pw, ph, 6, Gfx.argb(.88f * in, Brand.GLASS));
        Gfx.stroke(c, px, py, pw, ph, 6, Gfx.argb(.10f * in, Brand.PAPER));

        // en-tête
        float cap = Gfx.cap(10);
        Gfx.image(c, Brand.icon("sliders"), px + PAD, py + PAD - 1, 11, 11, Gfx.argb(in, Brand.YELLOW));
        Gfx.text(c, "MODULES", px + PAD + 16, py + PAD + 4.5f - cap / 2, 10, Brand.TRACK, Gfx.argb(in, Brand.PAPER));
        String hint = "CLIQUE POUR ACTIVER OU COUPER";
        float hcap = Gfx.cap(6);
        Gfx.text(c, hint, px + pw - PAD - Gfx.width(hint, 6, Brand.TRACK), py + PAD + 4.5f - hcap / 2, 6, Brand.TRACK, Gfx.argb(.7f * in, Brand.GREY));
        c.fill(px + PAD, py + HEAD - 8, px + pw - PAD, py + HEAD - 7, Gfx.argb(.08f * in, Brand.PAPER));

        // cartes
        for (int i = 0; i < cards.size(); i++) {
            Card card = cards.get(i);
            int x = cardX(i), y = cardY(i);
            boolean over = mouseX >= x && mouseX < x + CARD_W && mouseY >= y && mouseY < y + CARD_H;
            hover[i] += ((over ? 1 : 0) - hover[i]) * (1 - (float) Math.exp(-dt * 14));
            boolean isOn = card.on().getAsBoolean();
            on[i] += ((isOn ? 1 : 0) - on[i]) * (1 - (float) Math.exp(-dt * 16));
            boolean blocked = isOn && !card.available().getAsBoolean();
            float a = in * Gfx.out3(Gfx.seg(now, opened + 60 + i * 30L, opened + 360 + i * 30L));
            float yy = y + (1 - a) * 6;
            Gfx.round(c, x, yy, CARD_W, CARD_H, 4, Gfx.argb((.05f + .05f * hover[i]) * a, Brand.PAPER));
            int border;
            if (blocked) border = Gfx.argb(.6f * a, ORANGE);
            else if (on[i] > .5f) border = Gfx.argb((.35f + .25f * hover[i]) * a * on[i], Brand.YELLOW);
            else border = Gfx.argb((.08f + .1f * hover[i]) * a, Brand.PAPER);
            Gfx.stroke(c, x, yy, CARD_W, CARD_H, 4, border);
            Gfx.image(c, Brand.icon(card.icon()), x + 10, yy + 10, 12, 12, Gfx.argb(a, Gfx.mixRgb(Brand.GREY, Brand.YELLOW, on[i])));
            Gfx.text(c, card.label().toUpperCase(Locale.ROOT), x + 10, yy + 30, 7.5f, .06f, Gfx.argb(a, Brand.PAPER));
            List<String> lines = Gfx.wrap(card.description(), 6, 0, CARD_W - 20);
            for (int l = 0; l < Math.min(2, lines.size()); l++) {
                String line = lines.get(l);
                if (l == 1 && lines.size() > 2) line = line + "…";
                Gfx.text(c, line, x + 10, yy + 43 + l * 8.5f, 6, 0, Gfx.argb(.85f * a, Brand.GREY));
            }
            if (blocked) {
                String b = "BLOQUÉ";
                Gfx.text(c, b, x + CARD_W - 10 - Gfx.width(b, 6, Brand.TRACK), yy + 12, 6, Brand.TRACK, Gfx.argb(a, ORANGE));
            } else {
                float tx = x + CARD_W - 10 - 20, ty = yy + 11;
                Gfx.round(c, tx, ty, 20, 10, 5, Gfx.argb(a, Gfx.mixRgb(0x3A362C, Brand.YELLOW, on[i])));
                Gfx.round(c, tx + 1 + 10 * on[i], ty + 1, 8, 8, 4, Gfx.argb(a, Gfx.mixRgb(Brand.PAPER, Brand.INK, on[i])));
            }
        }
        for (GlassButton g : glass) {
            g.appearAt(opened + 120);
            g.fade = in;
        }
        super.render(c, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = 0; i < cards.size(); i++) {
            int x = cardX(i), y = cardY(i);
            if (mouseX >= x && mouseX < x + CARD_W && mouseY >= y && mouseY < y + CARD_H) {
                cards.get(i).toggle().run();
                Hud.save();
                client.getSoundManager().play(PositionedSoundInstance.master(CLICK, 1.0f, .5f));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void close() {
        Hud.save();
        client.setScreen(parent);
    }
}
