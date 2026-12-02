package fr.takuma.backrooms.client.screen;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;

/**
 * L'ambiance des menus : le couloir du Level 0 en fond (voir {@link VideoBackdrop}) et le bourdonnement des
 * néons du mod d'origine, tant qu'on est dans les menus.
 */
public final class MenuAmbience {
    private static SoundInstance hum, room;

    private MenuAmbience() {}

    /** Fond des sous-menus : le couloir, assombri pour laisser lire. */
    public static void draw(DrawContext context, int width, int height) {
        VideoBackdrop.draw(context, width, height, 0, 0, 1f);
    }

    public static void startSound() {
        MinecraftClient client = MinecraftClient.getInstance();
        var sounds = client.getSoundManager();
        if (hum == null || !sounds.isPlaying(hum)) {
            hum = new PositionedSoundInstance(new Identifier("spb-revamped", "fluorescent_light"), SoundCategory.MUSIC, 0.6f, 1.0f,
                    Random.create(), true, 0, SoundInstance.AttenuationType.NONE, 0, 0, 0, true);
            sounds.play(hum);
        }
        if (room == null || !sounds.isPlaying(room)) {
            room = new PositionedSoundInstance(new Identifier("spb-revamped", "ambience"), SoundCategory.MUSIC, 0.35f, 1.0f,
                    Random.create(), true, 0, SoundInstance.AttenuationType.NONE, 0, 0, 0, true);
            sounds.play(room);
        }
    }

    public static void stopSound() {
        if (hum == null && room == null) return;
        var sounds = MinecraftClient.getInstance().getSoundManager();
        if (hum != null) sounds.stop(hum);
        if (room != null) sounds.stop(room);
        hum = room = null;
    }
}
