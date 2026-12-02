package fr.takuma.backrooms.client.screen;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import fr.takuma.backrooms.TakumaBackrooms;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Dessin net du menu, à toute échelle d'interface.
 * <ul>
 * <li>Le texte Poppins est rendu au pixel réel de l'écran, avec approche et lissage, puis mis en cache.</li>
 * <li>Les rectangles arrondis et leurs contours sont lissés.</li>
 * <li>Les images réduites (icônes, logo) ont des mipmaps.</li>
 * </ul>
 * Coordonnées en unités d'interface, sauf mention contraire.
 */
public final class Gfx {
    public static final Identifier SHADOW = TakumaBackrooms.id("textures/gui/shadow.png");
    private static final int MAX_LABELS = 192;

    private Gfx() {}

    public static double scale() {
        return MinecraftClient.getInstance().getWindow().getScaleFactor();
    }

    // ------------------------------------------------------------------ couleurs et courbes

    public static float clamp01(float v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }

    /** Couleur ARGB avec une opacité de 0 à 1. */
    public static int argb(float alpha, int rgb) {
        return (Math.round(clamp01(alpha) * 255) << 24) | (rgb & 0xFFFFFF);
    }

    public static int mixRgb(int a, int b, float t) {
        int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
        int br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
    }

    public static float seg(long t, long a, long b) {
        return clamp01((t - a) / (float) (b - a));
    }

    public static float outExpo(float t) {
        return t >= 1 ? 1 : 1 - (float) Math.pow(2, -10 * t);
    }

    public static float out3(float t) {
        float u = 1 - t;
        return 1 - u * u * u;
    }

    public static float inOut3(float t) {
        return t < .5f ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2;
    }

    private static void tint(DrawContext c, int argb) {
        c.setShaderColor((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
    }

    // ------------------------------------------------------------------ quadrilatères à coordonnées flottantes

    /** Quadrilatère texturé (la couleur vient de setShaderColor). */
    public static void quad(DrawContext c, Identifier tex, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1) {
        RenderSystem.setShaderTexture(0, tex);
        RenderSystem.setShader(GameRenderer::getPositionTexProgram);
        Matrix4f m = c.getMatrices().peek().getPositionMatrix();
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE);
        b.vertex(m, x0, y0, 0).texture(u0, v0).next();
        b.vertex(m, x0, y1, 0).texture(u0, v1).next();
        b.vertex(m, x1, y1, 0).texture(u1, v1).next();
        b.vertex(m, x1, y0, 0).texture(u1, v0).next();
        BufferRenderer.drawWithGlobalProgram(b.end());
    }

    /** Image entière, lissée, teintée. */
    public static void plain(DrawContext c, Identifier tex, float x, float y, float w, float h, int argb) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        tint(c, argb);
        quad(c, tex, x, y, x + w, y + h, 0, 0, 1, 1);
        c.setShaderColor(1, 1, 1, 1);
    }

    /** Image entière avec mipmaps : reste nette même très réduite (icônes, logo). */
    public static void image(DrawContext c, Identifier tex, float x, float y, float w, float h, int argb) {
        mip(tex);
        plain(c, tex, x, y, w, h, argb);
    }

    // ------------------------------------------------------------------ mipmaps des textures du mod

    private static final Map<Identifier, Integer> MIPPED = new HashMap<>();

    /** Oublie les mipmaps (après un rechargement des ressources, les textures sont renvoyées sans). */
    public static void onResourceReload() {
        MIPPED.clear();
    }

    public static void mip(Identifier id) {
        AbstractTexture t = MinecraftClient.getInstance().getTextureManager().getTexture(id);
        int gl = t.getGlId();
        Integer done = MIPPED.get(id);
        if (done != null && done == gl) return;
        GlStateManager._bindTexture(gl);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 10);
        GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MIN_LOD, 0f);
        GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LOD, 10f);
        GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        MIPPED.put(id, gl);
    }

    // ------------------------------------------------------------------ images AWT -> textures

    private static void hints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    private static Identifier upload(String prefix, BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        int[] px = img.getRGB(0, 0, w, h, null, 0, w);
        NativeImage n = new NativeImage(NativeImage.Format.RGBA, w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = px[y * w + x];
                n.setColor(x, y, (p & 0xFF00FF00) | (p & 0xFF) << 16 | (p >> 16 & 0xFF)); // ARGB -> ABGR
            }
        }
        NativeImageBackedTexture tex = new NativeImageBackedTexture(n);
        Identifier id = MinecraftClient.getInstance().getTextureManager().registerDynamicTexture("takuma_" + prefix, tex);
        tex.setFilter(true, false);
        return id;
    }

    // ------------------------------------------------------------------ texte Poppins au pixel réel

    /** Un libellé rendu : tailles en pixels réels. */
    public record Label(Identifier id, int w, int h, int pad, float ascent, float cap, float advance, double scale) {}

    private static final LinkedHashMap<String, Label> LABELS = new LinkedHashMap<>(64, .75f, true);
    private static volatile Font poppins;
    private static double labelScale = -1;

    private static Font poppins() {
        Font f = poppins;
        if (f == null) {
            try (InputStream in = MinecraftClient.getInstance().getResourceManager()
                    .getResource(TakumaBackrooms.id("font/poppins_semibold.ttf")).orElseThrow().getInputStream()) {
                f = Font.createFont(Font.TRUETYPE_FONT, in);
            } catch (Exception e) {
                TakumaBackrooms.LOGGER.warn("Police Poppins introuvable, police système à la place", e);
                f = new Font(Font.SANS_SERIF, Font.BOLD, 12);
            }
            poppins = f;
        }
        return f;
    }

    /** Charge la police et le moteur de texte en tâche de fond, pour ne pas saccader au premier affichage. */
    public static void warmUp() {
        CompletableFuture.runAsync(() -> {
            try {
                Font f = poppins().deriveFont(14f);
                BufferedImage img = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = img.createGraphics();
                hints(g);
                g.setFont(f);
                g.drawString("ENTRER", 0, 6);
                g.dispose();
            } catch (Throwable ignored) {
                // simple préchauffage
            }
        });
    }

    public static Label label(String s, float size, float tracking) {
        double sc = scale();
        if (sc != labelScale) {
            clearLabels();
            labelScale = sc;
        }
        String key = size + "|" + tracking + "|" + s;
        Label l = LABELS.get(key);
        if (l != null) return l;
        float px = (float) (size * sc);
        Map<TextAttribute, Object> at = new HashMap<>();
        at.put(TextAttribute.SIZE, px);
        at.put(TextAttribute.TRACKING, tracking);
        at.put(TextAttribute.KERNING, TextAttribute.KERNING_ON);
        Font f = poppins().deriveFont(at);
        FontRenderContext frc = new FontRenderContext(null, RenderingHints.VALUE_TEXT_ANTIALIAS_ON, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        float cap = (float) f.createGlyphVector(frc, "H").getVisualBounds().getHeight();
        TextLayout layout = s.isEmpty() ? null : new TextLayout(s, f, frc);
        float ascent = layout == null ? cap : layout.getAscent();
        float descent = layout == null ? 0 : layout.getDescent();
        float full = layout == null ? 0 : layout.getAdvance();
        float advance = Math.max(0, full - tracking * px);   // l'approche suit aussi la dernière lettre
        int pad = 2;
        int w = Math.max(1, (int) Math.ceil(full) + pad * 2), h = Math.max(1, (int) Math.ceil(ascent + descent) + pad * 2);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        if (layout != null) {
            Graphics2D g = img.createGraphics();
            hints(g);
            g.setColor(Color.WHITE);
            layout.draw(g, pad, pad + ascent);
            g.dispose();
        }
        l = new Label(upload("txt", img), w, h, pad, ascent, cap, advance, sc);
        LABELS.put(key, l);
        if (LABELS.size() > MAX_LABELS) {
            Iterator<Map.Entry<String, Label>> it = LABELS.entrySet().iterator();
            Label old = it.next().getValue();
            it.remove();
            MinecraftClient.getInstance().getTextureManager().destroyTexture(old.id());
        }
        return l;
    }

    private static void clearLabels() {
        var tm = MinecraftClient.getInstance().getTextureManager();
        for (Label l : LABELS.values()) tm.destroyTexture(l.id());
        LABELS.clear();
        for (Identifier id : DISCS.values()) tm.destroyTexture(id);
        for (Identifier id : RINGS.values()) tm.destroyTexture(id);
        DISCS.clear();
        RINGS.clear();
    }

    private static final Map<String, float[]> MEASURE = new HashMap<>();
    private static double measureScale = -1;

    /** Mesure sans rendu : { avance, hauteur des capitales } en pixels réels. */
    private static float[] measure(String s, float size, float tracking) {
        double sc = scale();
        if (sc != measureScale || MEASURE.size() > 4096) {
            MEASURE.clear();
            measureScale = sc;
        }
        String key = size + "|" + tracking + "|" + s;
        float[] m = MEASURE.get(key);
        if (m != null) return m;
        float px = (float) (size * sc);
        Map<TextAttribute, Object> at = new HashMap<>();
        at.put(TextAttribute.SIZE, px);
        at.put(TextAttribute.TRACKING, tracking);
        at.put(TextAttribute.KERNING, TextAttribute.KERNING_ON);
        Font f = poppins().deriveFont(at);
        FontRenderContext frc = new FontRenderContext(null, RenderingHints.VALUE_TEXT_ANTIALIAS_ON, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        float cap = (float) f.createGlyphVector(frc, "H").getVisualBounds().getHeight();
        float adv = s.isEmpty() ? 0 : Math.max(0, new TextLayout(s, f, frc).getAdvance() - tracking * px);
        m = new float[]{adv, cap};
        MEASURE.put(key, m);
        return m;
    }

    /** Largeur du texte, en unités d'interface. */
    public static float width(String s, float size, float tracking) {
        return (float) (measure(s, size, tracking)[0] / scale());
    }

    /** Hauteur des capitales, en unités d'interface. */
    public static float cap(float size) {
        return (float) (measure("H", size, 0)[1] / scale());
    }

    /** Texte dont le haut des capitales est en (x, capTop). */
    public static void text(DrawContext c, String s, float x, float capTop, float size, float tracking, int argb) {
        if ((argb >>> 24) == 0 || s.isEmpty()) return;
        Label l = label(s, size, tracking);
        float sc = (float) l.scale();
        MatrixStack m = c.getMatrices();
        m.push();
        m.scale(1 / sc, 1 / sc, 1);
        int px = Math.round(x * sc) - l.pad();
        int py = Math.round(capTop * sc - (l.pad() + l.ascent() - l.cap()));
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        tint(c, argb);
        c.drawTexture(l.id(), px, py, 0, 0, l.w(), l.h(), l.w(), l.h());
        c.setShaderColor(1, 1, 1, 1);
        m.pop();
    }

    /** Coupe un texte en lignes qui tiennent dans maxW. */
    public static List<String> wrap(String s, float size, float tracking, float maxW) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : s.split(" ")) {
            String probe = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && width(probe, size, tracking) > maxW) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(probe);
            }
        }
        if (!line.isEmpty()) lines.add(line.toString());
        return lines;
    }

    // ------------------------------------------------------------------ rectangles arrondis lissés

    private static final Map<Integer, Identifier> DISCS = new HashMap<>(), RINGS = new HashMap<>();

    private static Identifier disc(int r, boolean ring) {
        Map<Integer, Identifier> cache = ring ? RINGS : DISCS;
        Identifier id = cache.get(r);
        if (id != null) return id;
        BufferedImage img = new BufferedImage(2 * r, 2 * r, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        hints(g);
        g.setColor(Color.WHITE);
        if (ring) {
            g.setStroke(new BasicStroke(1f));
            g.draw(new Ellipse2D.Float(.5f, .5f, 2 * r - 1, 2 * r - 1));
        } else {
            g.fill(new Ellipse2D.Float(0, 0, 2 * r, 2 * r));
        }
        g.dispose();
        id = upload(ring ? "ring" : "disc", img);
        cache.put(r, id);
        return id;
    }

    private static void corners(DrawContext c, Identifier d, int x0, int y0, int x1, int y1, int r, int argb) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        tint(c, argb);
        c.drawTexture(d, x0, y0, 0, 0, r, r, 2 * r, 2 * r);
        c.drawTexture(d, x1 - r, y0, r, 0, r, r, 2 * r, 2 * r);
        c.drawTexture(d, x0, y1 - r, 0, r, r, r, 2 * r, 2 * r);
        c.drawTexture(d, x1 - r, y1 - r, r, r, r, r, 2 * r, 2 * r);
        c.setShaderColor(1, 1, 1, 1);
    }

    /** Rectangle plein aux coins arrondis, lissé, calé sur les pixels réels. */
    public static void round(DrawContext c, float x, float y, float w, float h, float radius, int argb) {
        if ((argb >>> 24) == 0 || w <= 0 || h <= 0) return;
        float sc = (float) scale();
        int x0 = Math.round(x * sc), y0 = Math.round(y * sc), x1 = Math.round((x + w) * sc), y1 = Math.round((y + h) * sc);
        int r = Math.max(0, Math.min(Math.round(radius * sc), Math.min(x1 - x0, y1 - y0) / 2));
        MatrixStack m = c.getMatrices();
        m.push();
        m.scale(1 / sc, 1 / sc, 1);
        if (r == 0) {
            c.fill(x0, y0, x1, y1, argb);
        } else {
            c.fill(x0 + r, y0, x1 - r, y0 + r, argb);
            c.fill(x0, y0 + r, x1, y1 - r, argb);
            c.fill(x0 + r, y1 - r, x1 - r, y1, argb);
            corners(c, disc(r, false), x0, y0, x1, y1, r, argb);
        }
        m.pop();
    }

    /** Contour d'un pixel réel, aux coins arrondis. */
    public static void stroke(DrawContext c, float x, float y, float w, float h, float radius, int argb) {
        if ((argb >>> 24) == 0 || w <= 0 || h <= 0) return;
        float sc = (float) scale();
        int x0 = Math.round(x * sc), y0 = Math.round(y * sc), x1 = Math.round((x + w) * sc), y1 = Math.round((y + h) * sc);
        int r = Math.max(1, Math.min(Math.round(radius * sc), Math.min(x1 - x0, y1 - y0) / 2));
        MatrixStack m = c.getMatrices();
        m.push();
        m.scale(1 / sc, 1 / sc, 1);
        c.fill(x0 + r, y0, x1 - r, y0 + 1, argb);
        c.fill(x0 + r, y1 - 1, x1 - r, y1, argb);
        c.fill(x0, y0 + r, x0 + 1, y1 - r, argb);
        c.fill(x1 - 1, y0 + r, x1, y1 - r, argb);
        corners(c, disc(r, true), x0, y0, x1, y1, r, argb);
        m.pop();
    }

    /** Ombre douce sous un rectangle (texture en 9 tranches, marges de 32 px pour spread unités). */
    public static void shadow(DrawContext c, float x, float y, float w, float h, float spread, float alpha) {
        if (alpha <= 0.003f) return;
        float m = spread;
        float[] xs = {x - m, x, x + w, x + w + m}, ys = {y - m, y, y + h, y + h + m};
        float[] us = {0, 32 / 96f, 64 / 96f, 1}, vs = us;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        c.setShaderColor(1, 1, 1, alpha);
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                quad(c, SHADOW, xs[i], ys[j], xs[i + 1], ys[j + 1], us[i], vs[j], us[i + 1], vs[j + 1]);
            }
        }
        c.setShaderColor(1, 1, 1, 1);
    }
}
