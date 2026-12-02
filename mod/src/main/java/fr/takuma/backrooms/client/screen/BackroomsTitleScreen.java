package fr.takuma.backrooms.client.screen;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import fr.takuma.backrooms.client.hud.ModsScreen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * L'accueil du profil Backrooms, à la place de l'écran titre.
 * <ul>
 * <li>Fond : un couloir du Level 0 filmé en boucle.</li>
 * <li>Au centre : le logo BACKROOMS, le bouton ENTRER, cosmétiques et modules de part et d'autre.</li>
 * <li>Habillage caméscope : coins du viseur, REC, compteur, date.</li>
 * <li>Quitter en haut à gauche, réglages en bas au milieu, ton profil en bas à gauche.</li>
 * </ul>
 * Après la séquence de démarrage, l'écran jaune se dissout dans le mur de la vidéo pendant que le logo
 * remonte à sa place.
 */
public class BackroomsTitleScreen extends Screen {
    /** Posé par la séquence de démarrage quand elle rend la main : l'accueil enchaîne depuis l'écran jaune. */
    public static long bootHandoff = -1;
    private static final String[] MOIS = {"JANV", "FÉVR", "MARS", "AVR", "MAI", "JUIN", "JUIL", "AOÛT", "SEPT", "OCT", "NOV", "DÉC"};
    private static final SoundEvent BLINK = SoundEvent.of(new Identifier("spb-revamped", "light_blink"));

    private long start = -1;        // première image affichée
    private boolean fromBoot;
    private long shown = -1;        // dernier (ré)affichage, pour un fondu au retour d'un sous-menu
    private boolean reopened;
    private long last = -1;
    private float parX, parY;
    private long cutAt = -1;
    private Runnable cutThen;
    private final List<GlassButton> glass = new ArrayList<>();

    public BackroomsTitleScreen() {
        super(Text.literal("Takuma · Backrooms"));
    }

    @Override
    protected void init() {
        // pendant la séquence de démarrage, c'est elle qui lance le bourdonnement (à l'allumage des néons)
        if (client.getOverlay() == null) MenuAmbience.startSound();
        VideoBackdrop.preload();
        reopened = start >= 0;
        shown = -1;
        glass.clear();
        Brand.Box wt = Brand.wordTitle(width, height);
        int cy = Math.round(wt.y() + wt.h() + 30);
        int bw = 150, bh = 24, sq = 24, gap = 6;
        add(GlassButton.primary(width / 2 - bw / 2, cy, bw, bh, "ENTRER", 0, () -> cut(() -> client.setScreen(new MultiplayerScreen(this)))));
        add(GlassButton.square(width / 2 - bw / 2 - gap - sq, cy, sq, "shirt", "COSMÉTIQUES", false, false, 1,
                () -> cut(() -> client.setScreen(new CosmeticsScreen(this)))));
        add(GlassButton.square(width / 2 + bw / 2 + gap, cy, sq, "sliders", "MODULES", false, false, 1,
                () -> cut(() -> client.setScreen(new ModsScreen(this)))));
        add(GlassButton.square(width / 2 - 10, height - 32, 20, "gear", "RÉGLAGES", true, false, 3,
                () -> cut(() -> client.setScreen(new OptionsScreen(this, client.options)))));
        add(GlassButton.square(12, 12, 18, "close", "QUITTER", false, true, 2, () -> client.scheduleStop()));
    }

    private void add(GlassButton b) {
        glass.add(b);
        addDrawableChild(b);
    }

    /** Petite coupure façon cassette avant de changer d'écran. */
    private void cut(Runnable then) {
        if (cutAt >= 0) return;
        cutAt = Util.getMeasuringTimeMs();
        cutThen = then;
        client.getSoundManager().play(PositionedSoundInstance.master(BLINK, 1.0f, .45f));
    }

    @Override
    public void renderBackground(DrawContext c) {
        // tout est dessiné dans render()
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        long now = Util.getMeasuringTimeMs();
        if (start < 0) {
            start = now;
            fromBoot = bootHandoff > 0 && now - bootHandoff < 1500;
            bootHandoff = -1;
            MenuAmbience.startSound();
        }
        if (shown < 0) shown = now;
        float dt = last < 0 ? 0 : Math.min(.1f, (now - last) / 1000f);
        last = now;
        long t = now - start;
        float ui = reopened ? Gfx.out3(Gfx.seg(now, shown, shown + 260)) : 1f;

        float k = 1 - (float) Math.exp(-dt * 3.7f);
        parX += ((mouseX - width / 2f) / width - parX) * k;
        parY += ((mouseY - height / 2f) / height - parY) * k;

        // 1. le couloir, puis la lisibilité : voile léger, vignettage, dégradé en bas
        VideoBackdrop.draw(c, width, height, parX, parY, 1f);
        c.fill(0, 0, width, height, 0x1A140F06);
        Gfx.plain(c, Brand.VIGNETTE, 0, 0, width, height, 0xFFFFFFFF);
        c.fillGradient(0, Math.round(height * .72f), width, height, 0x000A0803, 0x730A0803);

        // 2. après le démarrage : la première image est la dernière de la séquence (jaune plein et lueur des
        //    néons), qui se dissout ensuite dans le mur de la vidéo
        float dissolve = fromBoot ? Gfx.inOut3(Gfx.seg(t, 0, 900)) : 1f;
        if (dissolve < 1) {
            c.fill(0, 0, width, height, Gfx.argb(1 - dissolve, Brand.WALL));
            Gfx.plain(c, Brand.GLOW, width / 2f - height * 1.4f, -height * .2f - height * 1.4f, height * 2.8f, height * 2.8f,
                    Gfx.argb(.55f * (1 - dissolve), 0xFFFAE1));
        }

        // 3. le logo
        Brand.Box title = Brand.wordTitle(width, height), box;
        float wa, glowK;
        if (fromBoot) {
            float g = Gfx.inOut3(Gfx.seg(t, 150, 1150));
            box = Brand.Box.lerp(Brand.wordBoot(width, height), title, g);
            wa = 1;
            glowK = g;
        } else {
            float g = Gfx.outExpo(Gfx.seg(t, 100, 800));
            box = title.offset(0, (1 - g) * 8);
            wa = g;
            glowK = g;
        }
        box = box.offset(-parX * 3, -parY * 2);
        Brand.wordGlow(c, box, Gfx.argb(.55f * glowK * wa * ui, 0xFFF6D8));
        if (((now + 3000) / 80) % 131 == 0) {
            Brand.word(c, box.offset(-2, 0), Gfx.argb(.6f * ui, Brand.REC));
            Brand.word(c, box.offset(2, 0), Gfx.argb(.6f * ui, Brand.CYAN));
        }
        Brand.word(c, box, Gfx.argb(.94f * wa * ui, Brand.INK));

        // 4. les boutons
        long base = start + (fromBoot ? 900 : 350);
        int step = fromBoot ? 90 : 70;
        for (GlassButton b : glass) {
            b.appearAt(base + (long) b.order * step);
            b.fade = ui;
        }
        super.render(c, mouseX, mouseY, delta);
        for (GlassButton b : glass) b.renderTip(c, width);

        // 5. habillage caméscope
        osd(c, now, t, ui);

        // 6. grain et lignes de balayage (ils arrivent avec la vidéo)
        grain(c, dissolve);

        // 7. ouverture au noir (hors démarrage) et coupure avant de changer d'écran
        if (!fromBoot && !reopened) {
            float o = Gfx.seg(t, 0, 500);
            if (o < 1) c.fill(0, 0, width, height, Gfx.argb(1 - Gfx.out3(o), 0x000000));
        }
        if (cutAt >= 0) {
            float q = Gfx.seg(now, cutAt, cutAt + 190);
            ThreadLocalRandom r = ThreadLocalRandom.current();
            for (int i = 0; i < 7; i++) {
                float y0 = r.nextFloat() * height, h = 2 + r.nextFloat() * 12 * (1 - q);
                VideoBackdrop.slice(c, y0, y0 + h, (r.nextFloat() - .5f) * 40 * (1 - q), 1f);
            }
            c.fill(0, 0, width, height, Gfx.argb(.35f * (1 - q), 0xFFFAE6));
            if (q >= 1) {
                Runnable then = cutThen;
                cutAt = -1;
                cutThen = null;
                if (then != null) then.run();
            }
        }
    }

    private void osd(DrawContext c, long now, long t, float ui) {
        long hudA = fromBoot ? 500 : 300, osdA = fromBoot ? 650 : 400, profA = fromBoot ? 1200 : 600;
        // coins du viseur
        float hud = Gfx.outExpo(Gfx.seg(t, hudA, hudA + 700)) * ui;
        if (hud > 0) {
            int lc = Gfx.argb(.6f * hud, Brand.PAPER);
            float L = 10 * hud, m = 6;
            for (int sx = 0; sx < 2; sx++) {
                for (int sy = 0; sy < 2; sy++) {
                    float x0 = sx == 1 ? width - m : m, y0 = sy == 1 ? height - m : m;
                    fillF(c, sx == 1 ? x0 - L : x0, sy == 1 ? y0 - 1 : y0, L, 1, lc);
                    fillF(c, sx == 1 ? x0 - 1 : x0, sy == 1 ? y0 - L : y0, 1, L, lc);
                }
            }
        }
        // REC, compteur et date, qui s'écrivent comme sur un caméscope
        float osd = Gfx.seg(t, osdA, osdA + 600);
        if (osd > 0) {
            float os = Brand.OSD, cap = Gfx.cap(os);
            long secs = t / 1000;
            String tc = String.format("%02d:%02d:%02d", (secs / 60) % 60, secs % 60, (t % 1000) * 25 / 1000);
            float digit = Gfx.width("0", os, Brand.TRACK), colon = Gfx.width(":", os, Brand.TRACK), sp = os * Brand.TRACK;
            float tcW = 0;
            for (char ch : tc.toCharArray()) tcW += (ch == ':' ? colon : digit) + sp;
            tcW -= sp;
            float recW = Gfx.width("REC", os, Brand.TRACK) + 10;
            float rx = width - 16 - tcW - 8 - recW;
            if ((now / 500) % 2 == 0 && osd > .3f) Gfx.image(c, Brand.icon("rec"), rx, 14 + cap / 2 - 3, 6, 6, Gfx.argb(ui, Brand.REC));
            Gfx.text(c, reveal("REC", osd), rx + 10, 14, os, Brand.TRACK, Gfx.argb(.95f * ui, Brand.PAPER));
            float x = width - 16 - tcW;
            String shownTc = reveal(tc, osd);
            for (char ch : shownTc.toCharArray()) {
                float cw = ch == ':' ? colon : digit;
                String s = String.valueOf(ch);
                Gfx.text(c, s, x + (cw - Gfx.width(s, os, Brand.TRACK)) / 2, 14, os, Brand.TRACK, Gfx.argb(.8f * ui, Brand.PAPER));
                x += cw + sp;
            }
            LocalDateTime d = LocalDateTime.now();
            String date = String.format("%d %s %d   %02d:%02d", d.getDayOfMonth(), MOIS[d.getMonthValue() - 1], d.getYear(), d.getHour(), d.getMinute());
            Gfx.text(c, reveal(date, osd), width - 16 - Gfx.width(date, os, Brand.TRACK), height - 22 - cap, os, Brand.TRACK, Gfx.argb(.85f * ui, Brand.PAPER));
        }
        // ton profil
        float pa = Gfx.outExpo(Gfx.seg(t, profA, profA + 500)) * ui;
        if (pa > 0) {
            GameProfile profile = client.getSession().getProfile();
            String name = profile.getName();
            float ox = (1 - pa) * 6, nw = Gfx.width(name, Brand.TIP, .04f);
            Gfx.round(c, 14 - ox, height - 32, 4 + 12 + 6 + nw + 8, 20, 3, Gfx.argb(.72f * pa, Brand.GLASS));
            RenderSystem.enableBlend();
            c.setShaderColor(1, 1, 1, pa);
            c.getMatrices().push();
            c.getMatrices().translate(18 - ox, height - 28, 0);
            PlayerSkinDrawer.draw(c, client.getSkinProvider().loadSkin(profile), 0, 0, 12);
            c.getMatrices().pop();
            c.setShaderColor(1, 1, 1, 1);
            Gfx.text(c, name, 18 + 12 + 6 - ox, height - 22 - Gfx.cap(Brand.TIP), Brand.TIP, .04f, Gfx.argb(.95f * pa, Brand.PAPER));
        }
    }

    private static String reveal(String s, float k) {
        return s.substring(0, Math.min(s.length(), (int) Math.floor(s.length() * k)));
    }

    private static void fillF(DrawContext c, float x, float y, float w, float h, int argb) {
        float sc = (float) Gfx.scale();
        c.getMatrices().push();
        c.getMatrices().scale(1 / sc, 1 / sc, 1);
        c.fill(Math.round(x * sc), Math.round(y * sc), Math.round((x + w) * sc), Math.round((y + h) * sc), argb);
        c.getMatrices().pop();
    }

    /** Grain doux (multiplication autour de la valeur neutre) et une ligne sombre tous les 3 pixels réels. */
    private void grain(DrawContext c, float amount) {
        if (amount <= 0) return;
        float sc = (float) Gfx.scale();
        if (amount > .5f) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            float gu = r.nextInt(256), gv = r.nextInt(256);
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SrcFactor.DST_COLOR, GlStateManager.DstFactor.SRC_COLOR);
            Gfx.quad(c, Brand.GRAIN, 0, 0, width, height, gu / 256f, gv / 256f, (gu + width * sc) / 256f, (gv + height * sc) / 256f);
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        c.setShaderColor(1, 1, 1, amount);
        Gfx.quad(c, Brand.SCANLINES, 0, 0, width, height, 0, 0, width * sc / 2f, height * sc / 3f);
        c.setShaderColor(1, 1, 1, 1);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
