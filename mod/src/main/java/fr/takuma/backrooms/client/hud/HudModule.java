package fr.takuma.backrooms.client.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * Un élément d'interface façon Lunar. Sa position est gardée en fraction de l'écran, pour rester au même
 * endroit quelle que soit la taille de la fenêtre.
 */
public abstract class HudModule {
    public final String id;
    public final String label;
    public final String description;
    public boolean enabled;
    public float fx, fy;
    /** Taille du dernier rendu, pour l'éditeur de disposition. */
    public int lastW, lastH;

    protected HudModule(String id, String label, String description, boolean enabled, float fx, float fy) {
        this.id = id;
        this.label = label;
        this.description = description;
        this.enabled = enabled;
        this.fx = fx;
        this.fy = fy;
    }

    public int x(int screenW) {
        return Math.round(fx * screenW);
    }

    public int y(int screenH) {
        return Math.round(fy * screenH);
    }

    /** Peut-on l'afficher maintenant (par exemple, les coordonnées bloquées par le serveur) ? */
    public boolean available(MinecraftClient client) {
        return true;
    }

    /**
     * Dessine l'élément en (x, y) et met à jour lastW / lastH. En aperçu (éditeur), il montre des valeurs
     * d'exemple même si le joueur n'a rien d'équipé.
     */
    public abstract void render(DrawContext context, MinecraftClient client, int x, int y, boolean preview);

    /** Fond sombre arrondi façon Lunar derrière un texte. */
    protected static void box(DrawContext context, int x, int y, int w, int h) {
        context.fill(x + 1, y, x + w - 1, y + h, 0x70000000);
        context.fill(x, y + 1, x + 1, y + h - 1, 0x70000000);
        context.fill(x + w - 1, y + 1, x + w, y + h - 1, 0x70000000);
    }

    /** Une ligne de texte dans sa boîte, renvoie la largeur. */
    protected int textBox(DrawContext context, MinecraftClient client, int x, int y, String text, int color) {
        int w = client.textRenderer.getWidth(text) + 8;
        box(context, x, y, w, 13);
        context.drawText(client.textRenderer, text, x + 4, y + 3, color, true);
        lastW = w;
        lastH = 13;
        return w;
    }
}
