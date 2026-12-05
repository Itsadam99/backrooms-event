package fr.takuma.backrooms.client.tournage;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.takuma.backrooms.client.screen.Brand;
import fr.takuma.backrooms.client.screen.Gfx;
import fr.takuma.backrooms.entity.FigurantEntity;
import fr.takuma.backrooms.entity.ModEntities;
import fr.takuma.backrooms.tournage.Plateau;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Le tournage, côté joueur : les figurants du plateau (le lobby), et la cinématique d'intro de chaque partie.
 * Tout vient de plateau.json : décor, déplacements des figurants, caméra, sous-titres, sons, effets.
 *
 * Déroulé de l'intro : vue du caméraman (image VHS 4:3), la scène du singe sur le conteneur, « Coupez ! », le
 * réalisateur demande de reculer, le caméraman recule... et passe à travers le sol. Écran noir : pendant ce temps,
 * le serveur pose chacun à sa place au Level 0. Puis la chute à travers le plafond, le choc au sol et le réveil.
 */
public final class Tournage {
    private static final MinecraftClient MC = MinecraftClient.getInstance();
    private static final String LEVEL0 = "spb-revamped:level0";

    private static ClientWorld puppetWorld;
    private static final Map<String, FigurantEntity> PUPPETS = new HashMap<>();
    private static int nextId = -730_000;

    private static long startMs = -1;
    private static boolean test;
    private static FigurantEntity cam;
    private static double landStart = -1;
    private static Vec3d landAt;
    private static float landYaw;
    private static int soundIdx, landSoundIdx;
    private static Perspective perspective;
    private static float lastYaw, lastPitch;

    private Tournage() {}

    // ------------------------------------------------------------------ état

    public static boolean active() {
        return startMs >= 0;
    }

    private static double time() {
        return (Util.getMeasuringTimeMs() - startMs) / 1000.0;
    }

    private static boolean landing() {
        return landStart >= 0;
    }

    private static boolean onSet(ClientWorld w) {
        return w != null && w.getRegistryKey().getValue().toString().equals(Plateau.WORLD);
    }

    /** Le serveur lance l'intro (test : sans passage au Level 0). */
    public static void start(boolean isTest) {
        if (MC.player == null) return;
        test = isTest;
        startMs = Util.getMeasuringTimeMs();
        landStart = -1;
        soundIdx = landSoundIdx = 0;
        perspective = MC.options.getPerspective();
        MC.options.setPerspective(Perspective.FIRST_PERSON);
    }

    private static void stop() {
        if (cam != null && cam.getWorld() instanceof ClientWorld w) w.removeEntity(cam.getId(), Entity.RemovalReason.DISCARDED);
        cam = null;
        startMs = -1;
        landStart = -1;
        if (MC.player != null) {
            MC.setCameraEntity(MC.player);
            MC.player.setYaw(lastYaw);
            MC.player.setPitch(lastPitch);
            MC.player.prevYaw = lastYaw;
            MC.player.prevPitch = lastPitch;
        }
        if (perspective != null) MC.options.setPerspective(perspective);
        perspective = null;
        if (onSet(MC.world)) idle();
    }

    // ------------------------------------------------------------------ chaque tick

    public static void tick(MinecraftClient mc) {
        ClientWorld w = mc.world;
        if (w == null || mc.player == null) {
            PUPPETS.clear();
            puppetWorld = null;
            if (active()) { startMs = -1; cam = null; }
            return;
        }
        if (onSet(w) && puppetWorld != w) spawnPuppets(w);
        if (!onSet(w) && puppetWorld != null) { PUPPETS.clear(); puppetWorld = null; }
        if (!active()) {
            if (puppetWorld != null) lobbyLife(w, mc);
            return;
        }

        Plateau p = Plateau.get();
        double t = time();
        // Les sons, au moment prévu.
        while (soundIdx < p.sounds.size() && p.sounds.get(soundIdx).t() <= t) play(p.sounds.get(soundIdx++));

        if (!landing()) {
            if (onSet(w) && t < p.cutAt + 0.05) {
                Plateau.Key c = Plateau.sample(p.camera, t + 0.05);
                double[] sh = Plateau.shake(t);
                for (Plateau.Figurant f : p.figurants) {
                    FigurantEntity e = PUPPETS.get(f.id());
                    if (e == null) continue;
                    Plateau.Key k = Plateau.sample(f.track(), t + 0.05);
                    e.setPose(k.pose());
                    double nx = p.origin[0] + k.x(), nz = p.origin[2] + k.z();
                    e.moveTo(nx, p.origin[1] + k.y(), nz, steer(e, nx, nz, k.yaw(), k.pose()), 0);
                    look(e, k.look(), p, p.origin[0] + c.x(), p.origin[1] + c.y(), p.origin[2] + c.z());
                }
                aim(w, p.origin[0] + c.x() + sh[0], p.origin[1] + c.y() + sh[1], p.origin[2] + c.z(), c.yaw() + (float) sh[2], c.pitch() + (float) sh[3]);
            }
            boolean inLevel0 = w.getRegistryKey().getValue().toString().equals(LEVEL0);
            if (test && t >= p.cutAt + 0.6) { stop(); return; }
            if (!test && inLevel0 && t >= p.landingStart) {
                landStart = t;
                landAt = mc.player.getPos();
                landYaw = mc.player.getYaw();
                landSoundIdx = 0;
            } else if (!test && !inLevel0 && t >= p.teleportAt + 4) {
                stop(); // pas envoyé dans les Backrooms (régie en spectateur) : fin de l'intro
                return;
            }
        }
        if (landing()) {
            double tl = t - landStart;
            while (landSoundIdx < p.landingSounds.size() && p.landingSounds.get(landSoundIdx).t() <= tl) play(p.landingSounds.get(landSoundIdx++));
            Plateau.Key c = Plateau.sample(p.landingCamera, tl + 0.05);
            double[] sh = Plateau.shake(t);
            float yaw = landYaw + c.yaw();
            aim(w, landAt.x + c.x() + sh[0] * 0.5, landAt.y + c.y() + sh[1] * 0.5, landAt.z + c.z(), yaw + (float) sh[2] * 0.5f, c.pitch() + (float) sh[3] * 0.5f);
            if (tl >= p.landingLength) stop();
        }
    }

    /** Place la caméra (l'oeil) et la regarde là où il faut. */
    private static void aim(ClientWorld w, double x, double y, double z, float yaw, float pitch) {
        if (cam == null || cam.getWorld() != w || cam.isRemoved()) {
            cam = new FigurantEntity(ModEntities.FIGURANT, w);
            cam.hidden = true;
            cam.setId(nextId--);
            cam.snap(x, y - cam.getStandingEyeHeight(), z, yaw);
            cam.setPitch(pitch);
            w.addEntity(cam.getId(), cam);
        }
        cam.moveTo(x, y - cam.getStandingEyeHeight(), z, yaw, pitch);
        lastYaw = yaw;
        lastPitch = Math.max(-60, Math.min(60, pitch));
        if (MC.getCameraEntity() != cam) MC.setCameraEntity(cam);
    }

    private static void play(Plateau.Sound s) {
        Identifier id = new Identifier(s.id());
        SoundEvent ev = Registries.SOUND_EVENT.containsId(id) ? Registries.SOUND_EVENT.get(id) : SoundEvent.of(id);
        MC.getSoundManager().play(PositionedSoundInstance.master(ev, s.pitch(), s.vol()));
    }

    // ------------------------------------------------------------------ les figurants du plateau

    private static void spawnPuppets(ClientWorld w) {
        PUPPETS.clear();
        puppetWorld = w;
        Plateau p = Plateau.get();
        for (Plateau.Figurant f : p.figurants) {
            FigurantEntity e = new FigurantEntity(ModEntities.FIGURANT, w);
            e.setId(nextId--);
            e.skin = f.skin();
            if (f.item() != null) e.hold(new ItemStack(Registries.ITEM.get(new Identifier(f.item()))));
            Plateau.Key k = f.idle();
            e.pose = e.prevPose = k.pose();
            e.snap(p.origin[0] + k.x(), p.origin[1] + k.y(), p.origin[2] + k.z(), k.yaw());
            w.addEntity(e.getId(), e);
            PUPPETS.put(f.id(), e);
        }
    }

    /** Retour aux places du lobby, entre deux prises. */
    private static void idle() {
        Plateau p = Plateau.get();
        for (Plateau.Figurant f : p.figurants) {
            FigurantEntity e = PUPPETS.get(f.id());
            if (e == null) continue;
            Plateau.Key k = f.loop().isEmpty() ? f.idle() : Plateau.sample(f.loop(), loopTime(f));
            e.setPose(k.pose());
            e.snap(p.origin[0] + k.x(), p.origin[1] + k.y(), p.origin[2] + k.z(), k.yaw());
        }
    }

    private static double loopTime(Plateau.Figurant f) {
        return f.period() <= 0 ? 0 : (Util.getMeasuringTimeMs() / 1000.0) % f.period();
    }

    /**
     * Au lobby, entre deux prises : chacun fait sa petite vie (sa boucle, s'il en a une), et tourne la tête vers le
     * joueur le plus proche qui passe à côté de lui.
     */
    private static void lobbyLife(ClientWorld w, MinecraftClient mc) {
        Plateau p = Plateau.get();
        for (Plateau.Figurant f : p.figurants) {
            FigurantEntity e = PUPPETS.get(f.id());
            if (e == null) continue;
            Plateau.Key k = f.idle();
            if (!f.loop().isEmpty()) {
                k = Plateau.sample(f.loop(), loopTime(f));
                e.setPose(k.pose());
                double nx = p.origin[0] + k.x(), nz = p.origin[2] + k.z();
                e.moveTo(nx, p.origin[1] + k.y(), nz, steer(e, nx, nz, k.yaw(), k.pose()), 0);
            }
            net.minecraft.entity.player.PlayerEntity near = w.getClosestPlayer(e, 7);
            if (near != null && !"singe".equals(f.id())) e.lookAt(near.getX(), near.getEyeY(), near.getZ());
            else look(e, k.look(), p, 0, 0, 0);
        }
    }

    /**
     * Le lacet du figurant ce tick-ci : en marchant, il regarde où il va ; arrêté, il se tourne vers le lacet de la
     * clé. Dans les deux cas il tourne en douceur (14 degrés par tick au plus), jamais d'un coup.
     */
    private static float steer(FigurantEntity e, double nx, double nz, float keyYaw, String pose) {
        double dx = nx - e.getX(), dz = nz - e.getZ();
        float target = keyYaw;
        if (Math.hypot(dx, dz) > 0.025 && FigurantRenderer.grounded(pose) && !"recoil".equals(pose)) {
            target = (float) (Math.atan2(dz, dx) * 180 / Math.PI) - 90;
        }
        float cur = e.getYaw();
        return cur + net.minecraft.util.math.MathHelper.clamp(net.minecraft.util.math.MathHelper.wrapDegrees(target - cur), -14, 14);
    }

    /** Fait regarder au figurant la caméra, un autre figurant ou un point du plateau. */
    private static void look(FigurantEntity e, String what, Plateau p, double camX, double camY, double camZ) {
        if (what == null) {
            e.lookAway();
        } else if (what.equals("cam")) {
            if (camX == 0 && camY == 0 && camZ == 0) e.lookAway();
            else e.lookAt(camX, camY, camZ);
        } else if (PUPPETS.containsKey(what)) {
            FigurantEntity o = PUPPETS.get(what);
            e.lookAt(o.getX(), o.getY() + 1.5, o.getZ());
        } else {
            String[] v = what.split(",");
            if (v.length == 3) e.lookAt(p.origin[0] + Double.parseDouble(v[0]), p.origin[1] + Double.parseDouble(v[1]), p.origin[2] + Double.parseDouble(v[2]));
            else e.lookAway();
        }
    }

    // ------------------------------------------------------------------ pour les mixins

    private static Plateau.Key now() {
        Plateau p = Plateau.get();
        double t = time();
        return landing() ? Plateau.sample(p.landingCamera, t - landStart) : Plateau.sample(p.camera, t);
    }

    public static double fov() {
        return now().fov();
    }

    public static float roll() {
        return now().roll();
    }

    public static boolean hidesPlayers() {
        return active();
    }

    // ------------------------------------------------------------------ l'image : caméscope VHS

    private static boolean fx(List<Plateau.Effect> list, double t, String name) {
        for (Plateau.Effect e : list) if (e.fx().equals(name) && t >= e.t() && t < e.end()) return true;
        return false;
    }

    private static double fxProgress(List<Plateau.Effect> list, double t, String name) {
        for (Plateau.Effect e : list) if (e.fx().equals(name) && t >= e.t() && t < e.end()) return (t - e.t()) / (e.end() - e.t());
        return -1;
    }

    public static void renderOverlay(DrawContext c, float tickDelta) {
        Plateau p = Plateau.get();
        double t = time();
        int w = c.getScaledWindowWidth(), h = c.getScaledWindowHeight();
        int fw = Math.min(w, h * 4 / 3), x0 = (w - fw) / 2, x1 = x0 + fw;
        List<Plateau.Effect> list = landing() ? p.landingEffects : p.effects;
        double ft = landing() ? t - landStart : t;
        boolean black = fx(list, ft, "black");
        boolean stat = !black && (fx(list, ft, "static") || (!landing() && t >= p.cutAt));
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (stat) { // plus de signal : la neige de la cassette, le temps de passer au Level 0
            staticNoise(c, x0, x1, h, r);
            c.fill(0, 0, x0, h, 0xFF000000);
            c.fill(x1, 0, w, h, 0xFF000000);
            return;
        }

        if (!black) {
            float sc = (float) Gfx.scale();
            // Grain et lignes de balayage de la cassette, vignettage de l'objectif.
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SrcFactor.DST_COLOR, com.mojang.blaze3d.platform.GlStateManager.DstFactor.SRC_COLOR);
            float gu = r.nextInt(256), gv = r.nextInt(256);
            Gfx.quad(c, Brand.GRAIN, x0, 0, x1, h, gu / 256f, gv / 256f, (gu + fw * sc) / 256f, (gv + h * sc) / 256f);
            RenderSystem.defaultBlendFunc();
            Gfx.quad(c, Brand.SCANLINES, x0, 0, x1, h, 0, 0, fw * sc / 2f, h * sc / 3f);
            Gfx.plain(c, Brand.VIGNETTE, x0, 0, fw, h, 0xFFFFFFFF);
            c.fill(x0, 0, x1, h, 0x10201000);
            if (fx(list, ft, "snow")) {
                RenderSystem.enableBlend();
                c.setShaderColor(1, 1, 1, 0.85f);
                Gfx.quad(c, Brand.GRAIN, x0, 0, x1, h, gu / 256f, gv / 256f, (gu + fw * sc * 3) / 256f, (gv + h * sc * 3) / 256f);
                c.setShaderColor(1, 1, 1, 1);
            }
            if (fx(list, ft, "tear")) {
                for (int k = 0; k < 9; k++) {
                    int y = r.nextInt(h), bh = 2 + r.nextInt(10), off = r.nextInt(30) - 15;
                    c.fill(x0 + Math.max(0, off), y, x1 + Math.min(0, off), y + bh, r.nextBoolean() ? 0x70FFFFFF : 0x90101010);
                    c.fill(x0, y + bh, x1, y + bh + 1, 0x60FF2020);
                }
            }
            double fl = fxProgress(list, ft, "flash");
            if (fl >= 0) c.fill(x0, 0, x1, h, Gfx.argb((float) (1 - fl) * 0.9f, 0xFFFFFF));
            if (fx(list, ft, "blur")) {
                Gfx.plain(c, Brand.VIGNETTE, x0, 0, fw, h, 0xFFFFFFFF);
                Gfx.plain(c, Brand.VIGNETTE, x0, 0, fw, h, 0xFFFFFFFF);
                c.fill(x0, 0, x1, h, 0x40302A20);
            }
        } else {
            c.fill(x0, 0, x1, h, 0xFF000000);
        }
        // Bandes noires : l'image du caméscope est en 4:3.
        c.fill(0, 0, x0, h, 0xFF000000);
        c.fill(x1, 0, w, h, 0xFF000000);

        if (!black) {
            var m = c.getMatrices();
            m.push();
            m.translate(x0 + 14, 12, 0);
            m.scale(2, 2, 1);
            if (t < p.recAt) c.drawText(MC.textRenderer, Text.literal("▶ PLAY"), 0, 0, 0xFFF0F0F0, true);
            else {
                if ((Util.getMeasuringTimeMs() / 500) % 2 == 0) c.drawText(MC.textRenderer, Text.literal("●"), 0, 0, 0xFFE02020, true);
                c.drawText(MC.textRenderer, Text.literal("REC"), 9, 0, 0xFFF0F0F0, true);
            }
            m.pop();
            m.push();
            m.translate(x0 + 14, h - 30, 0);
            m.scale(2, 2, 1);
            // Au Level 0, la date et l'heure de la cassette ne veulent plus rien dire.
            boolean lost = landing() && ft < 6.5 && (Util.getMeasuringTimeMs() / 90) % 7 != 0;
            c.drawText(MC.textRenderer, Text.literal(lost ? scramble(p.stamp, r) : p.stamp), 0, 0, 0xFFF0F0F0, true);
            int s = 7 * 3600 + 14 * 60 + 47 + (int) t;
            String clock = lost ? "PM --:--:--" : String.format("PM %d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
            m.pop();
            m.push();
            m.translate(x1 - 14 - MC.textRenderer.getWidth(clock) * 2, h - 30, 0);
            m.scale(2, 2, 1);
            c.drawText(MC.textRenderer, Text.literal(clock), 0, 0, 0xFFF0F0F0, true);
            m.pop();
        }
        // Sous-titres : celui qui parle en jaune, sa réplique en dessous ; plusieurs à la fois s'empilent.
        int bottom = h - 56;
        for (Plateau.Line l : landing() ? p.landingLines : p.subtitles) {
            if (ft < l.t() || ft >= l.end()) continue;
            List<OrderedText> lines = MC.textRenderer.wrapLines(Text.literal(l.text()), fw - 60);
            int y = bottom - lines.size() * 11;
            int ww = MC.textRenderer.getWidth(l.who());
            for (OrderedText o : lines) ww = Math.max(ww, MC.textRenderer.getWidth(o));
            int cx = w / 2;
            c.fill(cx - ww / 2 - 6, y - 12, cx + ww / 2 + 6, y + lines.size() * 11 + 3, 0x8C000000);
            c.drawText(MC.textRenderer, Text.literal(l.who()), cx - ww / 2, y - 10, 0xFFF2D16B, false);
            for (int i = 0; i < lines.size(); i++) {
                c.drawText(MC.textRenderer, lines.get(i), cx - MC.textRenderer.getWidth(lines.get(i)) / 2, y + i * 11, 0xFFFFFFFF, false);
            }
            bottom = y - 16;
        }
    }

    /** La neige pleine d'une cassette sans signal, avec les bandes qui défilent. */
    private static void staticNoise(DrawContext c, int x0, int x1, int h, ThreadLocalRandom r) {
        c.fill(x0, 0, x1, h, 0xFF2A2A2A);
        float sc = (float) Gfx.scale();
        int fw = x1 - x0;
        float gu = r.nextInt(256), gv = r.nextInt(256);
        RenderSystem.enableBlend();
        for (int k = 0; k < 2; k++) {
            c.setShaderColor(1, 1, 1, 0.95f);
            Gfx.quad(c, Brand.GRAIN, x0, 0, x1, h, gu / 256f, gv / 256f, (gu + fw * sc * 2) / 256f, (gv + h * sc * 2) / 256f);
            gu = r.nextInt(256);
            gv = r.nextInt(256);
        }
        c.setShaderColor(1, 1, 1, 1);
        int roll = (int) ((Util.getMeasuringTimeMs() / 6) % Math.max(1, h));
        c.fill(x0, roll, x1, Math.min(h, roll + h / 9), 0x55FFFFFF);
        c.fill(x0, (roll + h / 2) % h, x1, Math.min(h, (roll + h / 2) % h + 3), 0x80000000);
        for (int k = 0; k < 6; k++) {
            int y = r.nextInt(h);
            c.fill(x0, y, x1, y + 1 + r.nextInt(3), r.nextBoolean() ? 0x90FFFFFF : 0x90000000);
        }
    }

    private static String scramble(String s, ThreadLocalRandom r) {
        String glyphs = "0123456789?#-:/";
        StringBuilder b = new StringBuilder();
        for (char ch : s.toCharArray()) b.append(ch == ' ' || r.nextInt(3) == 0 ? ch : glyphs.charAt(r.nextInt(glyphs.length())));
        return b.toString();
    }
}
