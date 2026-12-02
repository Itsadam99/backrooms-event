package fr.takuma.backrooms.client.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import fr.takuma.backrooms.TakumaBackrooms;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Les modules HUD et leurs réglages (config/takuma-hud.json), plus le zoom. */
public final class Hud {
    public static final List<HudModule> MODULES = Modules.all();
    public static boolean zoomEnabled = true;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("takuma-hud.json");

    private Hud() {}

    public static void render(DrawContext context, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.options.hudHidden || client.player == null || client.currentScreen instanceof HudEditScreen) return;
        if (client.options.debugEnabled) return;
        int w = context.getScaledWindowWidth(), h = context.getScaledWindowHeight();
        for (HudModule m : MODULES) {
            if (!m.enabled || !m.available(client)) continue;
            m.render(context, client, Modules.clamp(m.x(w), 0, w - m.lastW), Modules.clamp(m.y(h), 0, h - m.lastH), false);
        }
    }

    public static void load() {
        try {
            if (!Files.exists(FILE)) return;
            JsonObject root = GSON.fromJson(Files.readString(FILE), JsonObject.class);
            if (root.has("zoom")) zoomEnabled = root.get("zoom").getAsBoolean();
            JsonObject mods = root.getAsJsonObject("modules");
            if (mods == null) return;
            for (HudModule m : MODULES) {
                JsonObject o = mods.getAsJsonObject(m.id);
                if (o == null) continue;
                m.enabled = o.get("on").getAsBoolean();
                m.fx = o.get("x").getAsFloat();
                m.fy = o.get("y").getAsFloat();
            }
        } catch (Exception e) {
            TakumaBackrooms.LOGGER.warn("Réglages HUD illisibles, valeurs par défaut", e);
        }
    }

    public static void save() {
        JsonObject root = new JsonObject();
        root.addProperty("zoom", zoomEnabled);
        JsonObject mods = new JsonObject();
        for (HudModule m : MODULES) {
            JsonObject o = new JsonObject();
            o.addProperty("on", m.enabled);
            o.addProperty("x", m.fx);
            o.addProperty("y", m.fy);
            mods.add(m.id, o);
        }
        root.add("modules", mods);
        try {
            Files.writeString(FILE, GSON.toJson(root));
        } catch (Exception e) {
            TakumaBackrooms.LOGGER.warn("Impossible d'enregistrer les réglages HUD", e);
        }
    }
}
