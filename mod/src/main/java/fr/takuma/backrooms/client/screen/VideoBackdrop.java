package fr.takuma.backrooms.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.takuma.backrooms.TakumaBackrooms;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Le fond des menus : une boucle de 16 s dans le Level 0 (320 images JPEG en 1280x720, 20 images par seconde).
 * Les fichiers sont lus une fois, décodés quelques images à l'avance sur un fil à part, puis envoyés un par un
 * à la carte graphique. Deux textures se relaient, avec un fondu entre deux images voisines pour un mouvement
 * fluide à toute fréquence d'affichage.
 */
public final class VideoBackdrop {
    public static final int W = 1280, H = 720, FPS = 20, COUNT = 320;
    private static final int WALL = 0xE3CB72;
    private static final Identifier ID_A = TakumaBackrooms.id("menu_video_a"), ID_B = TakumaBackrooms.id("menu_video_b");
    private static final ExecutorService DECODER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Takuma menu video");
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1);
        return t;
    });
    private static final Map<Integer, NativeImage> READY = new ConcurrentHashMap<>();
    private static final Set<Integer> PENDING = ConcurrentHashMap.newKeySet();
    private static volatile byte[][] files;
    private static volatile boolean requested;
    private static ByteBuffer scratch;                     // réservé au fil de décodage
    private static NativeImageBackedTexture texA, texB;
    private static int heldA = -1, heldB = -1;
    private static long t0 = -1;
    // géométrie du dernier dessin, pour les effets de coupure
    private static float lastX, lastY, lastW, lastH;
    private static Identifier lastCur;

    private VideoBackdrop() {}

    /** Lit les fichiers de la vidéo en tâche de fond (appelé dès la fin du chargement du jeu). */
    public static void preload() {
        if (requested) return;
        requested = true;
        DECODER.execute(() -> {
            try {
                var rm = MinecraftClient.getInstance().getResourceManager();
                byte[][] out = new byte[COUNT][];
                for (int i = 0; i < COUNT; i++) {
                    Identifier id = TakumaBackrooms.id(String.format("video/menu/v%03d.jpg", i));
                    try (InputStream in = rm.getResource(id).orElseThrow().getInputStream()) {
                        out[i] = in.readAllBytes();
                    }
                }
                files = out;
            } catch (Exception e) {
                TakumaBackrooms.LOGGER.warn("Vidéo du menu illisible, fond uni à la place", e);
            }
        });
    }

    private static NativeImage decode(byte[] data) throws IOException {
        if (scratch == null || scratch.capacity() < data.length) {
            if (scratch != null) MemoryUtil.memFree(scratch);
            scratch = MemoryUtil.memAlloc(data.length + 64 * 1024);
        }
        scratch.clear();
        scratch.put(data).flip();
        return NativeImage.read(NativeImage.Format.RGBA, scratch);
    }

    private static void request(int f) {
        byte[][] fl = files;
        if (fl == null || READY.containsKey(f) || f == heldA || f == heldB || !PENDING.add(f)) return;
        DECODER.execute(() -> {
            try {
                READY.put(f, decode(fl[f]));
            } catch (Exception e) {
                TakumaBackrooms.LOGGER.debug("Image {} du menu illisible", f, e);
            } finally {
                PENDING.remove(f);
            }
        });
    }

    /** Libère les images décodées qui ne serviront plus. */
    private static void trim(int f0) {
        for (Iterator<Map.Entry<Integer, NativeImage>> it = READY.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, NativeImage> e = it.next();
            if (Math.floorMod(e.getKey() - f0, COUNT) > 8) {
                e.getValue().close();
                it.remove();
            }
        }
    }

    private static void upload(NativeImageBackedTexture t) {
        NativeImage img = t.getImage();
        if (img == null) return;
        t.bindTexture();
        img.upload(0, 0, 0, 0, 0, img.getWidth(), img.getHeight(), true, true, false, false);
    }

    private static void hold(int frame, boolean intoA) {
        NativeImage img = READY.remove(frame);
        if (img == null) return;
        var tm = MinecraftClient.getInstance().getTextureManager();
        if (intoA) {
            if (texA == null) {
                texA = new NativeImageBackedTexture(img);
                tm.registerTexture(ID_A, texA);
            } else {
                texA.setImage(img);
            }
            upload(texA);
            heldA = frame;
        } else {
            if (texB == null) {
                texB = new NativeImageBackedTexture(img);
                tm.registerTexture(ID_B, texB);
            } else {
                texB.setImage(img);
            }
            upload(texB);
            heldB = frame;
        }
    }

    /** Met l'image f0 dans une texture et f1 dans l'autre (une seule copie vers la carte par changement d'image). */
    private static void sync(int f0, int f1) {
        if (heldA != f0 && heldB != f0) hold(f0, heldA != f1);
        if (heldA != f1 && heldB != f1) hold(f1, heldA != f0);
    }

    /** Position de lecture, en images (la vidéo continue d'un écran à l'autre). */
    public static float position() {
        long now = Util.getMeasuringTimeMs();
        if (t0 < 0) t0 = now;
        return ((now - t0) * FPS / 1000f) % COUNT;
    }

    /** Dessine le fond pour couvrir l'écran, légèrement agrandi pour la parallaxe (par = décalage de -0,5 à 0,5). */
    public static void draw(DrawContext c, int width, int height, float parX, float parY, float alpha) {
        preload();
        float pos = position();
        int f0 = (int) pos, f1 = (f0 + 1) % COUNT;
        float k = pos - f0;
        if (files != null) {
            trim(f0);
            for (int i = 0; i < 5; i++) request((f0 + i) % COUNT);
            sync(f0, f1);
        }
        Identifier cur = heldA == f0 ? ID_A : heldB == f0 ? ID_B : null;
        Identifier next = heldA == f1 ? ID_A : heldB == f1 ? ID_B : null;
        if (cur == null) {
            // le décodage a pris du retard : on garde l'image la plus récente déjà montrée
            int da = heldA < 0 ? Integer.MAX_VALUE : Math.floorMod(f0 - heldA, COUNT);
            int db = heldB < 0 ? Integer.MAX_VALUE : Math.floorMod(f0 - heldB, COUNT);
            cur = da == Integer.MAX_VALUE && db == Integer.MAX_VALUE ? null : (da <= db ? ID_A : ID_B);
            next = null;
        }
        if (cur == null) {
            c.fill(0, 0, width, height, Gfx.argb(alpha, WALL));
            lastCur = null;
            return;
        }
        float s = Math.max(width / (float) W, height / (float) H) * 1.07f;
        float vw = W * s, vh = H * s;
        float x = (width - vw) / 2 - parX * 7, y = (height - vh) / 2 - parY * 5;
        lastX = x;
        lastY = y;
        lastW = vw;
        lastH = vh;
        lastCur = cur;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        c.setShaderColor(1, 1, 1, alpha);
        Gfx.quad(c, cur, x, y, x + vw, y + vh, 0, 0, 1, 1);
        if (next != null && k > 0.004f) {
            c.setShaderColor(1, 1, 1, alpha * k);
            Gfx.quad(c, next, x, y, x + vw, y + vh, 0, 0, 1, 1);
        }
        c.setShaderColor(1, 1, 1, 1);
    }

    /** Redessine une bande horizontale de l'image courante, décalée de dx (effet de coupure de cassette). */
    public static void slice(DrawContext c, float y0, float y1, float dx, float alpha) {
        if (lastCur == null || lastH <= 0) return;
        float v0 = (y0 - lastY) / lastH, v1 = (y1 - lastY) / lastH;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        c.setShaderColor(1, 1, 1, alpha);
        Gfx.quad(c, lastCur, lastX + dx, y0, lastX + dx + lastW, y1, 0, v0, 1, v1);
        c.setShaderColor(1, 1, 1, 1);
    }

    /** En partie : on rend la mémoire (la vidéo sera relue au retour dans les menus). */
    public static void release() {
        if (texA == null && texB == null && files == null && READY.isEmpty()) return;
        var tm = MinecraftClient.getInstance().getTextureManager();
        if (texA != null) tm.destroyTexture(ID_A);
        if (texB != null) tm.destroyTexture(ID_B);
        texA = texB = null;
        heldA = heldB = -1;
        lastCur = null;
        files = null;
        requested = false;
        for (Iterator<Map.Entry<Integer, NativeImage>> it = READY.entrySet().iterator(); it.hasNext(); ) {
            it.next().getValue().close();
            it.remove();
        }
    }
}
