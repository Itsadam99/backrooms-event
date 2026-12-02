package fr.takuma.backrooms.client.fx;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import fr.takuma.backrooms.block.FuseBoxBlock;
import fr.takuma.backrooms.block.HiddenSymbolBlock;
import fr.takuma.backrooms.client.hud.Zoom;
import fr.takuma.backrooms.client.screen.Brand;
import fr.takuma.backrooms.client.screen.Gfx;
import fr.takuma.backrooms.item.ModItems;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Ce que les objets moddés affichent à l'écran.
 * <ul>
 * <li>Caméscope levé : un viseur (REC, compteur, coins, grain, lignes) qui encadre les traces cachées sur les
 *     murs, même derrière une cloison, avec la distance.</li>
 * <li>Multimètre en main : un cadran dont l'aiguille monte vers le boîtier électrique le plus proche, les boîtiers
 *     encadrés (jaune : sans courant, vert : alimenté), et un crépitement qui accélère en approchant.</li>
 * <li>Talkie : l'écran LCD de la transmission, le texte qui s'écrit, et une aiguille vers la source.</li>
 * <li>Casque de combinaison : la visière et la buée de la respiration. Eau d'amande : une chaleur à l'écran.</li>
 * <li>Clé reconstituée : les cinq morceaux qui se rejoignent au centre de l'écran.</li>
 * </ul>
 */
public final class ToolFx {
    private static final Matrix4f PROJ = new Matrix4f(), VIEW = new Matrix4f();
    private static Vec3d cam = Vec3d.ZERO;
    private static final List<BlockPos> SYMBOLS = new ArrayList<>(), BOXES = new ArrayList<>();
    private static long lastScan = -100, camStart = -1, nextTick;
    private static boolean wasCamera;
    private static final SoundEvent BLINK = SoundEvent.of(new Identifier("spb-revamped", "light_blink"));

    private static String radioFrom;
    private static String radioText = "";
    private static BlockPos radioTarget;
    private static long radioAt = -1;
    private static long keyAt = -1, almondAt = -1;
    private static String keyColor = "white";

    private ToolFx() {}

    public static void init() {
        WorldRenderEvents.LAST.register(ctx -> {
            PROJ.set(ctx.projectionMatrix());
            VIEW.set(ctx.matrixStack().peek().getPositionMatrix());
            cam = ctx.camera().getPos();
        });
        HudRenderCallback.EVENT.register(ToolFx::hud);
        ClientTickEvents.END_CLIENT_TICK.register(ToolFx::tick);
        Zoom.extra = () -> camera() ? 1.6 : 1.0;
    }

    // ------------------------------------------------------------------ événements reçus du serveur

    public static void radio(String from, Text message, BlockPos target) {
        radioFrom = from;
        radioText = message.getString();
        radioTarget = target;
        radioAt = Util.getMeasuringTimeMs();
    }

    public static void key(String colorName) {
        keyColor = colorName;
        keyAt = Util.getMeasuringTimeMs();
    }

    public static void almond() {
        almondAt = Util.getMeasuringTimeMs();
    }

    // ------------------------------------------------------------------ état

    private static boolean using(Item item) {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        return p != null && p.isUsingItem() && p.getActiveItem().isOf(item);
    }

    public static boolean camera() {
        return using(ModItems.CAMCORDER);
    }

    /** Le multimètre agit dès qu'il est en main (chez l'électricien). */
    private static boolean meter() {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        return p != null && p.getMainHandStack().isOf(ModItems.TOOLKIT)
                && fr.takuma.backrooms.item.RoleToolItem.clientRole == fr.takuma.backrooms.game.Role.ELECTRICIEN;
    }

    private static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null) return;
        boolean c = camera();
        if (c && !wasCamera) camStart = Util.getMeasuringTimeMs();
        wasCamera = c;
        if (!c && !meter()) return;
        long time = client.world.getTime();
        if (time - lastScan >= 10) {
            lastScan = time;
            SYMBOLS.clear();
            BOXES.clear();
            for (BlockPos pos : BlockPos.iterateOutwards(client.player.getBlockPos(), 20, 8, 20)) {
                BlockState s = client.world.getBlockState(pos);
                if (s.getBlock() instanceof HiddenSymbolBlock) SYMBOLS.add(pos.toImmutable());
                else if (s.getBlock() instanceof FuseBoxBlock) BOXES.add(pos.toImmutable());
            }
        }
        if (meter()) {   // crépitement : plus on approche d'un boîtier sans courant, plus il accélère
            double d = nearestDead(client);
            if (d < 24 && time >= nextTick) {
                client.getSoundManager().play(PositionedSoundInstance.master(BLINK, 1.6f + (float) ((24 - d) / 24 * .6), .18f));
                nextTick = time + Math.max(2, (long) (d / 1.6));
            }
        }
    }

    private static double nearestDead(MinecraftClient client) {
        double best = 99;
        for (BlockPos b : BOXES) {
            BlockState s = client.world.getBlockState(b);
            if (s.getBlock() instanceof FuseBoxBlock && !s.get(FuseBoxBlock.POWERED)) {
                best = Math.min(best, Math.sqrt(b.getSquaredDistance(client.player.getPos())));
            }
        }
        return best;
    }

    /** Position à l'écran (unités d'interface) d'un point du monde, ou null s'il est derrière la caméra. */
    private static float[] project(Vec3d p, int w, int h) {
        Vector4f v = new Vector4f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z), 1f);
        VIEW.transform(v);
        PROJ.transform(v);
        if (v.w <= 0.05f) return null;
        float x = v.x / v.w, y = v.y / v.w;
        return new float[]{(x * .5f + .5f) * w, (1 - (y * .5f + .5f)) * h};
    }

    // ------------------------------------------------------------------ dessin

    private static void hud(DrawContext c, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        int w = c.getScaledWindowWidth(), h = c.getScaledWindowHeight();
        long now = Util.getMeasuringTimeMs();
        ItemStack head = mc.player.getEquippedStack(EquipmentSlot.HEAD);
        if (head.isOf(ModItems.HAZMAT_HELMET) && !camera()) visor(c, w, h, now);
        if (camera()) viewfinder(c, w, h, now);
        if (meter()) meterPanel(c, mc, w, h);
        if (radioAt >= 0 && now - radioAt < 12000) radioPanel(c, mc, w, h, now);
        if (almondAt >= 0 && now - almondAt < 1600) {
            float k = (now - almondAt) / 1600f;
            c.fill(0, 0, w, h, Gfx.argb(.35f * (1 - k) * (1 - k), 0xFFF4DC));
        }
        if (keyAt >= 0 && now - keyAt < 3800) keyAnimation(c, w, h, now - keyAt);
    }

    private static void grainAndLines(DrawContext c, int w, int h) {
        float sc = (float) Gfx.scale();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        float gu = r.nextInt(256), gv = r.nextInt(256);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.DST_COLOR, GlStateManager.DstFactor.SRC_COLOR);
        Gfx.quad(c, Brand.GRAIN, 0, 0, w, h, gu / 256f, gv / 256f, (gu + w * sc) / 256f, (gv + h * sc) / 256f);
        RenderSystem.defaultBlendFunc();
        Gfx.quad(c, Brand.SCANLINES, 0, 0, w, h, 0, 0, w * sc / 2f, h * sc / 3f);
    }

    private static void corners(DrawContext c, float x0, float y0, float x1, float y1, float len, int argb) {
        Gfx.round(c, x0, y0, len, 1, 0, argb);
        Gfx.round(c, x0, y0, 1, len, 0, argb);
        Gfx.round(c, x1 - len, y0, len, 1, 0, argb);
        Gfx.round(c, x1 - 1, y0, 1, len, 0, argb);
        Gfx.round(c, x0, y1 - 1, len, 1, 0, argb);
        Gfx.round(c, x0, y1 - len, 1, len, 0, argb);
        Gfx.round(c, x1 - len, y1 - 1, len, 1, 0, argb);
        Gfx.round(c, x1 - 1, y1 - len, 1, len, 0, argb);
    }

    /** Le viseur du caméscope et les traces repérées. */
    private static void viewfinder(DrawContext c, int w, int h, long now) {
        MinecraftClient mc = MinecraftClient.getInstance();
        c.fill(0, 0, w, h, 0x14100C00);
        Gfx.plain(c, Brand.VIGNETTE, 0, 0, w, h, 0xFFFFFFFF);
        grainAndLines(c, w, h);
        corners(c, 14, 14, w - 14, h - 14, 16, Gfx.argb(.8f, Brand.PAPER));
        Gfx.round(c, w / 2f - 6, h / 2f, 12, 1, 0, Gfx.argb(.5f, Brand.PAPER));
        Gfx.round(c, w / 2f, h / 2f - 6, 1, 12, 0, Gfx.argb(.5f, Brand.PAPER));
        long t = camStart < 0 ? 0 : now - camStart;
        float cap = Gfx.cap(Brand.OSD);
        if ((now / 500) % 2 == 0) Gfx.image(c, Brand.icon("rec"), 24, 24 + cap / 2 - 3, 6, 6, Gfx.argb(1, Brand.REC));
        long s = t / 1000;
        Gfx.text(c, String.format("REC   %02d:%02d:%02d", s / 60 % 60, s % 60, t % 1000 * 25 / 1000), 34, 24, Brand.OSD, Brand.TRACK, Gfx.argb(.95f, Brand.PAPER));
        String zoom = "x1.6   AUTO";
        Gfx.text(c, zoom, w - 24 - Gfx.width(zoom, Brand.OSD, Brand.TRACK), 24, Brand.OSD, Brand.TRACK, Gfx.argb(.85f, Brand.PAPER));
        String clock = LocalTime.now().withNano(0).toString();
        Gfx.text(c, clock, w - 24 - Gfx.width(clock, Brand.OSD, Brand.TRACK), h - 24 - cap, Brand.OSD, Brand.TRACK, Gfx.argb(.85f, Brand.PAPER));

        Vec3d eye = mc.player.getEyePos(), look = mc.player.getRotationVec(1f);
        int found = 0;
        for (BlockPos b : SYMBOLS) {
            Vec3d center = Vec3d.ofCenter(b);
            float[] p = project(center, w, h);
            if (p == null) continue;
            double d = center.distanceTo(eye);
            float size = MathHelper.clamp((float) (220 / d), 12, 64);
            boolean rec = d <= 12 && center.subtract(eye).normalize().dotProduct(look) >= .82;
            int col = rec ? Brand.YELLOW : Brand.REC;
            corners(c, p[0] - size / 2, p[1] - size / 2, p[0] + size / 2, p[1] + size / 2, size / 4, Gfx.argb(.95f, col));
            String label = rec ? ((now / 300) % 2 == 0 ? "ENREGISTREMENT" : "") : "TRACE";
            Gfx.text(c, label, p[0] - size / 2, p[1] + size / 2 + 3, 6, Brand.TRACK, Gfx.argb(.95f, col));
            Gfx.text(c, String.format("%.0f M", d), p[0] - size / 2, p[1] - size / 2 - 3 - Gfx.cap(6), 6, Brand.TRACK, Gfx.argb(.8f, col));
            found++;
        }
        String hint = found == 0 ? "AUCUNE TRACE DANS LE CHAMP" : found + (found > 1 ? " TRACES REPÉRÉES" : " TRACE REPÉRÉE");
        Gfx.text(c, hint, 24, h - 24 - cap, Brand.OSD, Brand.TRACK, Gfx.argb(.85f, found == 0 ? Brand.PAPER : Brand.YELLOW));
    }

    /** Le cadran du multimètre et les boîtiers proches. */
    private static void meterPanel(DrawContext c, MinecraftClient mc, int w, int h) {
        BlockPos best = null;
        double bd = 99;
        for (BlockPos b : BOXES) {
            BlockState s = mc.world.getBlockState(b);
            if (!(s.getBlock() instanceof FuseBoxBlock)) continue;
            boolean on = s.get(FuseBoxBlock.POWERED);
            Vec3d center = Vec3d.ofCenter(b);
            double d = center.distanceTo(mc.player.getEyePos());
            if (!on && d < bd) {
                bd = d;
                best = b;
            }
            float[] p = project(center, w, h);
            if (p == null) continue;
            float size = MathHelper.clamp((float) (200 / d), 12, 56);
            int col = on ? 0x6BD66B : Brand.YELLOW;
            corners(c, p[0] - size / 2, p[1] - size / 2, p[0] + size / 2, p[1] + size / 2, size / 4, Gfx.argb(.9f, col));
            Gfx.text(c, on ? "ALIMENTÉ" : String.format("%.0f M", d), p[0] - size / 2, p[1] + size / 2 + 3, 6, Brand.TRACK, Gfx.argb(.9f, col));
        }
        float value = best == null ? 0 : (float) MathHelper.clamp(1 - bd / 24, 0, 1);
        float pw = 132, ph = 52, px = w / 2f - pw / 2, py = h - 40 - ph - 8;
        Gfx.shadow(c, px, py + 2, pw, ph, 8, .5f);
        Gfx.round(c, px, py, pw, ph, 4, Gfx.argb(.9f, 0x1A1608));
        Gfx.stroke(c, px, py, pw, ph, 4, Gfx.argb(.5f, Brand.YELLOW));
        // cadran : arc gradué et aiguille
        float cx = px + 30, cy = py + 40, r = 22;
        for (int i = 0; i <= 10; i++) {
            double a = Math.PI * (1 - i / 10.0);
            float x = cx + (float) Math.cos(a) * r, y = cy - (float) Math.sin(a) * r;
            Gfx.round(c, x - .5f, y - .5f, 1.5f, 1.5f, 0, Gfx.argb(.8f, i >= 8 ? Brand.REC : Brand.PAPER));
        }
        double needle = Math.PI * (1 - value) + Math.sin(Util.getMeasuringTimeMs() / 70.0) * .03 * value;
        for (int k = 2; k < 19; k++) {
            float x = cx + (float) Math.cos(needle) * k, y = cy - (float) Math.sin(needle) * k;
            Gfx.round(c, x - .6f, y - .6f, 1.4f, 1.4f, 0, Gfx.argb(1, Brand.YELLOW));
        }
        String volts = String.format("%03d V", Math.round(value * 230));
        Gfx.text(c, volts, px + 62, py + 10, 9, .06f, Gfx.argb(1, Brand.YELLOW));
        String sub = best == null ? "AUCUN BOÎTIER" : String.format("BOÎTIER À %.0f M", bd);
        Gfx.text(c, sub, px + 62, py + 26, 6, Brand.TRACK, Gfx.argb(.85f, Brand.PAPER));
        if (best != null) arrow(c, mc, px + pw - 14, py + 40, Vec3d.ofCenter(best), Brand.YELLOW);
    }

    /** Une flèche qui pointe vers une position, selon où regarde le joueur. */
    private static void arrow(DrawContext c, MinecraftClient mc, float x, float y, Vec3d target, int rgb) {
        Vec3d d = target.subtract(mc.player.getPos());
        double yaw = Math.toDegrees(Math.atan2(-d.x, d.z));
        float rel = (float) MathHelper.wrapDegrees(yaw - mc.player.getYaw());
        c.getMatrices().push();
        c.getMatrices().translate(x, y, 0);
        c.getMatrices().multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(rel - 90));
        Gfx.image(c, Brand.icon("arrow"), -5, -5, 10, 10, Gfx.argb(1, rgb));
        c.getMatrices().pop();
    }

    /** L'écran LCD du talkie : la transmission s'écrit lettre par lettre, l'aiguille pointe vers la source. */
    private static void radioPanel(DrawContext c, MinecraftClient mc, int w, int h, long now) {
        long t = now - radioAt;
        float a = t > 11400 ? (12000 - t) / 600f : Math.min(1, t / 150f);
        float pw = Math.min(260, w - 40), ph = 50, px = w / 2f - pw / 2, py = h - 40 - ph - (meter() ? 70 : 8);
        Gfx.shadow(c, px, py + 2, pw, ph, 8, .5f * a);
        Gfx.round(c, px, py, pw, ph, 4, Gfx.argb(.92f * a, 0x10140C));
        Gfx.round(c, px + 3, py + 3, pw - 6, ph - 6, 3, Gfx.argb(.95f * a, 0x8CA56A));
        int ink = 0x18220E;
        boolean on = (now / 400) % 2 == 0;
        if (on) Gfx.round(c, px + 9, py + 9, 4, 4, 2, Gfx.argb(a, ink));
        Gfx.text(c, radioFrom, px + 17, py + 8, 6.5f, Brand.TRACK, Gfx.argb(a, ink));
        int bars = (int) (3 + Math.sin(now / 230.0) * 1.5);
        for (int i = 0; i < 5; i++) {
            float bh = 2 + i * 1.5f;
            Gfx.round(c, px + pw - 40 + i * 4, py + 14 - bh, 3, bh, 0, Gfx.argb((i < bars ? 1 : .25f) * a, ink));
        }
        // le texte s'écrit à 45 caractères par seconde ; on ne coupe jamais un code de couleur en deux
        String full = radioText.replaceAll("§.", "");
        int n = (int) Math.min(full.length(), t * 45 / 1000);
        String shown = full.substring(0, n);
        var lines = mc.textRenderer.wrapLines(Text.literal(shown), (int) (pw - (radioTarget != null ? 44 : 18)));
        int y = (int) (py + 20);
        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            c.drawText(mc.textRenderer, lines.get(i), (int) (px + 9), y, Gfx.argb(a, ink), false);
            y += 9;
        }
        if (radioTarget != null) {
            Vec3d tgt = Vec3d.ofCenter(radioTarget);
            arrow(c, mc, px + pw - 18, py + 32, tgt, ink);
            String dist = String.format("%.0f M", tgt.distanceTo(mc.player.getPos()));
            Gfx.text(c, dist, px + pw - 18 - Gfx.width(dist, 6, Brand.TRACK) / 2, py + ph - 10, 6, Brand.TRACK, Gfx.argb(a, ink));
        }
    }

    /** La visière du casque de combinaison : bords sombres et buée qui suit la respiration. */
    private static void visor(DrawContext c, int w, int h, long now) {
        Gfx.plain(c, Brand.VIGNETTE, 0, 0, w, h, 0xFFFFFFFF);
        Gfx.plain(c, Brand.VIGNETTE, 0, 0, w, h, 0xC0FFFFFF);
        float breath = (float) (.5 + .5 * Math.sin(now / 1700.0 * Math.PI * 2));
        c.fillGradient(0, (int) (h * .72f), w, h, 0x00FFFFFF, Gfx.argb(.10f + .08f * breath, 0xF0F4F4));
        c.fill(0, 0, w, 2, 0x50000000);
    }

    /** Les cinq morceaux qui se rejoignent au centre, puis le titre. */
    private static void keyAnimation(DrawContext c, int w, int h, long t) {
        float fade = t > 3300 ? (3800 - t) / 500f : Math.min(1, t / 200f);
        c.fill(0, 0, w, h, Gfx.argb(.5f * fade, 0x000000));
        float k = Gfx.inOut3(Gfx.seg(t, 150, 1250));
        for (int i = 1; i <= 5; i++) {
            ItemStack st = new ItemStack(ModItems.KEY_PIECE);
            NbtCompound nbt = st.getOrCreateNbt();
            nbt.putInt("Index", i);
            nbt.putString("Color", keyColor);
            double ang = (i - 1) / 5.0 * Math.PI * 2 - Math.PI / 2;
            float sx = w / 2f + (float) Math.cos(ang) * w * .32f, sy = h / 2f - 10 + (float) Math.sin(ang) * h * .3f;
            float x = sx + (w / 2f - sx) * k, y = sy + (h / 2f - 10 - sy) * k;
            float scale = 3 - k;
            c.getMatrices().push();
            c.getMatrices().translate(x, y, 200);
            c.getMatrices().scale(scale, scale, 1);
            c.getMatrices().multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees((1 - k) * 90 * (i % 2 == 0 ? 1 : -1)));
            c.drawItem(st, -8, -8);
            c.getMatrices().pop();
        }
        if (t > 1250) {
            float f = Gfx.seg(t, 1250, 1500);
            if (f < 1) c.fill(0, 0, w, h, Gfx.argb(.5f * (1 - f) * fade, 0xFFF4DC));
            String title = "CLÉ RECONSTITUÉE";
            Gfx.text(c, title, w / 2f - Gfx.width(title, 14, Brand.TRACK) / 2, h / 2f + 22, 14, Brand.TRACK, Gfx.argb(fade, Brand.YELLOW));
            String sub = "Toute votre escouade peut passer une porte.";
            Gfx.text(c, sub, w / 2f - Gfx.width(sub, 7, 0) / 2, h / 2f + 44, 7, 0, Gfx.argb(.85f * fade, Brand.PAPER));
        }
    }
}
