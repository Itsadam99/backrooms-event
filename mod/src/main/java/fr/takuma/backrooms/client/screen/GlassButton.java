package fr.takuma.backrooms.client.screen;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

/**
 * Bouton du menu : verre sombre aux coins arrondis, ombre douce, texte Poppins.
 * <ul>
 * <li>PRIMARY : l'action principale ; au survol, le jaune balaie le bouton de gauche à droite.</li>
 * <li>SQUARE : un carré à icône, dont l'étiquette glisse au survol.</li>
 * <li>SECONDARY : un bouton à texte discret.</li>
 * </ul>
 */
public class GlassButton extends ClickableWidget {
    public enum Kind { PRIMARY, SQUARE, SECONDARY }

    private static final Identifier PLAY = Brand.icon("play");
    private static final SoundEvent CLICK = SoundEvent.of(new Identifier("spb-revamped", "flashlight_click"));

    private final Kind kind;
    private final String label;
    private final Identifier icon;
    private final String tip;
    private final boolean tipUp, danger;
    private final Runnable action;
    /** Ordre d'apparition (décalage de l'animation d'entrée). */
    public final int order;
    private long appearAt = Long.MIN_VALUE / 2;
    private float hover, press, shown;
    private long last = -1;
    /** Opacité imposée par l'écran (fondu d'ensemble). */
    public float fade = 1f;

    public GlassButton(int x, int y, int w, int h, Kind kind, String label, Identifier icon, String tip, boolean tipUp, boolean danger,
                       int order, Runnable action) {
        super(x, y, w, h, Text.literal(label != null ? label : tip != null ? tip : ""));
        this.kind = kind;
        this.label = label;
        this.icon = icon;
        this.tip = tip;
        this.tipUp = tipUp;
        this.danger = danger;
        this.order = order;
        this.action = action;
    }

    public static GlassButton primary(int x, int y, int w, int h, String label, int order, Runnable action) {
        return new GlassButton(x, y, w, h, Kind.PRIMARY, label, PLAY, null, false, false, order, action);
    }

    /** Action principale sans icône (par exemple « TERMINÉ »). */
    public static GlassButton primaryPlain(int x, int y, int w, int h, String label, int order, Runnable action) {
        return new GlassButton(x, y, w, h, Kind.PRIMARY, label, null, null, false, false, order, action);
    }

    public static GlassButton square(int x, int y, int size, String icon, String tip, boolean tipUp, boolean danger, int order, Runnable action) {
        return new GlassButton(x, y, size, size, Kind.SQUARE, null, Brand.icon(icon), tip, tipUp, danger, order, action);
    }

    public static GlassButton secondary(int x, int y, int w, int h, String label, String icon, int order, Runnable action) {
        return new GlassButton(x, y, w, h, Kind.SECONDARY, label, icon == null ? null : Brand.icon(icon), null, false, false, order, action);
    }

    /** Moment (horloge de Util.getMeasuringTimeMs) où le bouton commence à apparaître. */
    public void appearAt(long t) {
        appearAt = t;
    }

    private float step(float v, float target, float dt, float speed) {
        return v + (target - v) * (1 - (float) Math.exp(-dt * speed));
    }

    @Override
    protected void renderButton(DrawContext c, int mouseX, int mouseY, float delta) {
        long now = Util.getMeasuringTimeMs();
        float dt = last < 0 ? 0 : Math.min(.1f, (now - last) / 1000f);
        last = now;
        shown = Gfx.outExpo(Gfx.seg(now, appearAt, appearAt + 600));
        active = shown > .6f;
        boolean over = isHovered() && active;
        hover = step(hover, over ? 1 : 0, dt, over ? 16 : 11);
        boolean down = over && MinecraftClient.getInstance().mouse.wasLeftButtonClicked();
        press = step(press, down ? 1 : 0, dt, 30);
        float a = shown * fade;
        if (a <= .003f) return;

        float sc = 1 - press * .04f, oy = (1 - shown) * 10;
        float cx = getX() + width / 2f, cy = getY() + height / 2f + oy;
        float bw = width * sc, bh = height * sc, x = cx - bw / 2, y = cy - bh / 2;
        switch (kind) {
            case PRIMARY -> {
                Gfx.shadow(c, x, y + 2, bw, bh, 8, .45f * a);
                Gfx.round(c, x, y, bw, bh, 3, Gfx.argb(.84f * a, Brand.GLASS));
                float fill = bw * Gfx.out3(hover);
                if (fill > .5f) {
                    c.enableScissor((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + fill), (int) Math.ceil(y + bh));
                    Gfx.round(c, x, y, bw, bh, 3, Gfx.argb(a, Brand.YELLOW));
                    c.disableScissor();
                }
                Gfx.stroke(c, x, y, bw, bh, 3, Gfx.argb((.35f + .65f * hover) * a, Brand.YELLOW));
                boolean dark = hover > .5f;
                float iw = icon == null ? 0 : 12;
                float lw = Gfx.width(label, Brand.BTN, Brand.TRACK) + iw, lx = cx - lw / 2 + (icon == null ? 0 : hover * 2), cap = Gfx.cap(Brand.BTN);
                if (icon != null) Gfx.image(c, icon, lx - hover * 2, cy - 3.5f, 7, 7, Gfx.argb(a, dark ? Brand.INK : Brand.YELLOW));
                Gfx.text(c, label, lx + iw, cy - cap / 2, Brand.BTN, Brand.TRACK, Gfx.argb(a, dark ? Brand.INK : Brand.PAPER));
            }
            case SQUARE -> {
                Gfx.shadow(c, x, y + 1, bw, bh, 6, .4f * a);
                Gfx.round(c, x, y, bw, bh, 3, Gfx.argb(.8f * a, danger && hover > .3f ? 0x3A0E0C : Brand.GLASS));
                int border = hover > .01f ? Gfx.argb((.3f + .7f * hover) * a, danger ? Brand.REC : Brand.YELLOW) : Gfx.argb(.16f * a, Brand.PAPER);
                Gfx.stroke(c, x, y, bw, bh, 3, border);
                float is = Math.round(bw * .5f);
                int col = hover > .4f ? (danger ? 0xFF6B5E : Brand.YELLOW) : Brand.PAPER;
                Gfx.image(c, icon, cx - is / 2, cy - is / 2, is, is, Gfx.argb(a, col));
            }
            case SECONDARY -> {
                Gfx.shadow(c, x, y + 1, bw, bh, 6, .35f * a);
                Gfx.round(c, x, y, bw, bh, 3, Gfx.argb((.78f + .1f * hover) * a, Brand.GLASS));
                Gfx.stroke(c, x, y, bw, bh, 3, hover > .01f ? Gfx.argb((.25f + .6f * hover) * a, Brand.YELLOW) : Gfx.argb(.16f * a, Brand.PAPER));
                int col = Gfx.mixRgb(Brand.PAPER, Brand.YELLOW, hover);
                float iw = icon == null ? 0 : 12, lw = Gfx.width(label, Brand.BTN, Brand.TRACK) + iw, lx = cx - lw / 2, cap = Gfx.cap(Brand.BTN);
                if (icon != null) Gfx.image(c, icon, lx, cy - 4, 8, 8, Gfx.argb(a, col));
                Gfx.text(c, label, lx + iw, cy - cap / 2, Brand.BTN, Brand.TRACK, Gfx.argb(a, col));
            }
        }
    }

    /** L'étiquette des boutons carrés, dessinée par l'écran au-dessus de tout le reste. */
    public void renderTip(DrawContext c, int screenW) {
        if (tip == null || hover <= .02f) return;
        float a = shown * fade * hover;
        float sc = 1 - press * .04f, oy = (1 - shown) * 10;
        float cx = getX() + width / 2f, cy = getY() + height / 2f + oy, bh = height * sc, y = cy - bh / 2;
        float ts = Brand.TIP, tw = Gfx.width(tip, ts, Brand.TRACK) + 12, th = Math.round(Gfx.cap(ts) + 9);
        float tx = Math.max(4, Math.min(screenW - tw - 4, cx - tw / 2));
        float ty = tipUp ? y - th - 4 - (1 - hover) * 4 : y + bh + 4 + (1 - hover) * 4;
        Gfx.round(c, tx, ty, tw, th, 2, Gfx.argb(.9f * a, Brand.GLASS));
        Gfx.text(c, tip, tx + 6, ty + (th - Gfx.cap(ts)) / 2, ts, Brand.TRACK, Gfx.argb(a, Brand.PAPER));
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        action.run();
    }

    @Override
    public void playDownSound(SoundManager soundManager) {
        soundManager.play(PositionedSoundInstance.master(CLICK, 1.0f, .5f));
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder builder) {
        appendDefaultNarrations(builder);
    }
}
