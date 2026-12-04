package fr.takuma.backrooms.client;

import fr.takuma.backrooms.TakumaBackrooms;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.World;

import java.lang.reflect.Field;

/**
 * Au village, Minecraft classique ; dans les Backrooms, le rendu du mod. Les réglages du mod (effet VHS, caméra
 * qui penche, mains cachées, son interface à lui) valent partout : dans le monde normal on les met en mode
 * « classique », et on remet ceux du joueur dès qu'il tombe dans les Backrooms. Si le joueur ouvre les réglages
 * du mod pendant ce temps, il voit et enregistre bien les siens.
 */
public final class LobbyLook {
    private static final String CONFIG = "com.sp.compat.modmenu.ConfigStuff";
    private static final String[] NAMES = {"enableVhsEffect", "enableRealCamera", "enableSmoothCamera", "showHands", "useDefaultGUI"};
    private static final boolean[] CLASSIC = {false, false, false, true, true};

    private static Field[] fields;
    private static boolean[] saved;
    private static boolean broken, overridden, editing;

    private LobbyLook() {}

    private static boolean init() {
        if (fields != null) return true;
        if (broken) return false;
        try {
            Class<?> c = Class.forName(CONFIG);
            Field[] f = new Field[NAMES.length];
            for (int i = 0; i < NAMES.length; i++) f[i] = c.getField(NAMES[i]);
            fields = f;
            saved = read();
            return true;
        } catch (Throwable t) {
            broken = true;
            TakumaBackrooms.LOGGER.warn("Réglages du mod Backrooms introuvables : rendu du lobby inchangé", t);
            return false;
        }
    }

    private static boolean[] read() throws IllegalAccessException {
        boolean[] v = new boolean[fields.length];
        for (int i = 0; i < fields.length; i++) v[i] = fields[i].getBoolean(null);
        return v;
    }

    private static void write(boolean[] v) {
        try {
            for (int i = 0; i < fields.length; i++) fields[i].setBoolean(null, v[i]);
        } catch (Throwable t) {
            broken = true;
        }
    }

    public static void tick(MinecraftClient mc) {
        if (!init()) return;
        boolean configOpen = mc.currentScreen != null && mc.currentScreen.getClass().getName().startsWith("eu.midnightdust");
        if (configOpen) {
            if (overridden) { write(saved); overridden = false; }
            editing = true;
            return;
        }
        try {
            if (editing) { saved = read(); editing = false; } // le joueur a peut-être changé ses réglages
        } catch (Throwable t) {
            broken = true;
            return;
        }
        boolean village = mc.world != null && (mc.world.getRegistryKey() == World.OVERWORLD
                || mc.world.getRegistryKey().getValue().toString().equals(fr.takuma.backrooms.tournage.Plateau.WORLD));
        if (village && !overridden) { write(CLASSIC); overridden = true; }
        else if (!village && overridden) { write(saved); overridden = false; }
    }
}
