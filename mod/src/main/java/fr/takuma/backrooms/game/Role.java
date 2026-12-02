package fr.takuma.backrooms.game;

import net.minecraft.util.Formatting;

/** Les quatre rôles d'une escouade. Chaque rôle a un outil que lui seul peut utiliser. */
public enum Role {
    CAMERAMAN("caméraman", "Levé, le caméscope repère et filme les traces cachées sur les murs.", Formatting.RED),
    RADIO("opérateur radio", "Le talkie capte les fréquences cachées du niveau.", Formatting.AQUA),
    CARTOGRAPHE("cartographe", "Le carnet recopie les plans et suit l'état de l'escouade.", Formatting.GOLD),
    ELECTRICIEN("électricien", "En main, le multimètre trouve les boîtiers électriques.", Formatting.YELLOW);

    public final String label;
    public final String help;
    public final Formatting color;

    Role(String label, String help, Formatting color) {
        this.label = label;
        this.help = help;
        this.color = color;
    }

    public static Role parse(String name) {
        for (Role role : values()) if (role.name().equalsIgnoreCase(name) || role.label.equalsIgnoreCase(name)) return role;
        return null;
    }
}
