package fr.takuma.backrooms.game;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * Les messages de l'event, dans le style Takuma : le préfixe « Backrooms » puis une phrase claire, au
 * vouvoiement, sans deux-points. Le préfixe et les teintes utilisent la palette complète (couleurs hexadécimales),
 * les codes § restent utilisables dans le texte (couleurs figées : Force §c, Vitesse §b, coeurs §c❤, Résistance §6).
 * Pas de « œ » (invisible en jeu) : écrire « coeur ».
 */
public final class Msg {
    /** Jaune papier peint du Level 0. */
    public static final int YELLOW = 0xF2D16B;
    public static final int TEXT = 0xEEE8DA;
    public static final int MUTED = 0x9C968A;
    public static final int GREEN = 0x8EE09A;
    public static final int RED = 0xFF6F61;
    public static final int ORANGE = 0xFFB25C;
    public static final int CYAN = 0x7FD8EA;
    public static final int VIOLET = 0xC79BFF;
    private static final int ARROW = 0x5C584F;

    /** Ancien préfixe en codes §, pour les rares textes construits à la main. */
    public static final String P = "§e§lBackrooms §8» §f";

    private Msg() {}

    /** « Backrooms » en jaune, puis la flèche. */
    public static MutableText prefix() {
        return Text.literal("Backrooms").styled(s -> s.withColor(YELLOW).withBold(true))
                .append(Text.literal(" » ").styled(s -> s.withColor(ARROW).withBold(false)));
    }

    /** Message préfixé (les codes § du texte restent valables). */
    public static MutableText of(String legacy) {
        return prefix().append(Text.literal(legacy).styled(s -> s.withColor(TEXT)));
    }

    /** Message préfixé, dans une teinte de la palette. */
    public static MutableText of(String message, int color) {
        return prefix().append(Text.literal(message).styled(s -> s.withColor(color)));
    }

    /** Les anciennes couleurs Minecraft, traduites dans la palette de l'event. */
    public static int tint(Formatting f) {
        return switch (f) {
            case GREEN, DARK_GREEN -> GREEN;
            case RED -> RED;
            case DARK_RED -> 0xE0473C;
            case GOLD -> ORANGE;
            case YELLOW -> YELLOW;
            case AQUA, DARK_AQUA, BLUE -> CYAN;
            case LIGHT_PURPLE, DARK_PURPLE -> VIOLET;
            case GRAY, DARK_GRAY -> MUTED;
            default -> TEXT;
        };
    }

    /** Message sans préfixe (action bar, suite d'un message). */
    public static MutableText raw(String legacy) {
        return Text.literal(legacy);
    }

    public static void chat(ServerPlayerEntity p, String legacy) {
        p.sendMessage(of(legacy), false);
    }

    public static void chat(ServerPlayerEntity p, String message, int color) {
        p.sendMessage(of(message, color), false);
    }

    /** Dans la barre d'action, au-dessus de la barre d'objets. */
    public static void bar(ServerPlayerEntity p, String legacy) {
        p.sendMessage(raw(legacy), true);
    }
}
