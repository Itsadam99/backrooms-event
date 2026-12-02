package fr.takuma.backrooms.game;

import net.minecraft.util.Formatting;

/**
 * Les traits secrets, donnés à quelques joueurs seulement. Chacun a un vrai bonus et un vrai défaut, et
 * personne d'autre ne le connaît.
 */
public enum Trait {
    TUEUR("Tueur", Formatting.DARK_RED,
            "Vous avez §cForce I §fen permanence, et tuer ne vous marque pas.",
            "Vous ne pouvez pas sortir avant la dernière demi-heure."),
    POSSEDE("Possédé", Formatting.DARK_PURPLE,
            "Vous entendez quand un Skinwalker rôde à moins de 30 blocs.",
            "Les infos de votre outil sont fausses. À vous de mentir, ou de vous faire démasquer."),
    GENIE("Génie", Formatting.AQUA,
            "Votre caméscope ou votre talkie vous en dit plus que celui des autres.",
            "Tuez deux fois avant la fin de la première heure, sinon vous gardez Lenteur I en permanence."),
    PEUREUX("Peureux", Formatting.YELLOW,
            "Quand une entité est à moins de 12 blocs, vous avez §bVitesse II§f.",
            "Votre écran tremble parfois et vous entendez des bruits qui n'existent pas."),
    BLESSE("Blessé", Formatting.RED,
            "Vous commencez avec une potion de soin en plus.",
            "Vous avez 2 §c❤ §fen moins pour toute la partie."),
    BAVARD("Bavard", Formatting.GREEN,
            "Votre talkie capte aussi les messages des autres escouades.",
            "Le Skinwalker vous repère plus facilement.");

    public final String label;
    public final Formatting color;
    public final String bonus;
    public final String malus;

    Trait(String label, Formatting color, String bonus, String malus) {
        this.label = label;
        this.color = color;
        this.bonus = bonus;
        this.malus = malus;
    }

    public static Trait parse(String s) {
        for (Trait t : values()) if (t.name().equalsIgnoreCase(s) || t.label.equalsIgnoreCase(s)) return t;
        return null;
    }
}
