package fr.takuma.backrooms.client.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;

/** Zoom façon Lunar : on maintient la touche (C par défaut), la molette règle la force. */
public final class Zoom {
    public static KeyBinding key;
    private static double target = 4.0;
    private static double current = 1.0;

    private Zoom() {}

    public static boolean active() {
        MinecraftClient client = MinecraftClient.getInstance();
        return Hud.zoomEnabled && key != null && key.isPressed() && client.currentScreen == null;
    }

    /** Zoom imposé par un objet (le caméscope levé). */
    public static java.util.function.DoubleSupplier extra = () -> 1.0;

    /** Appelé chaque image : rapproche le zoom actuel de la cible, en douceur. */
    public static double divisor(float tickDelta) {
        double goal = active() ? target : extra.getAsDouble();
        current += (goal - current) * 0.35;
        if (Math.abs(current - goal) < 0.01) current = goal;
        return current;
    }

    /** La molette pendant le zoom change sa force au lieu de la case de la barre. Renvoie true si consommé. */
    public static boolean scroll(double amount) {
        if (!active()) return false;
        target = Math.max(1.5, Math.min(12.0, target * (amount > 0 ? 1.15 : 1 / 1.15)));
        return true;
    }

    public static boolean zooming() {
        return current > 1.05;
    }
}
