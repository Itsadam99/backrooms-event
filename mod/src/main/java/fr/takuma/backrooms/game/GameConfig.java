package fr.takuma.backrooms.game;

import net.minecraft.nbt.NbtCompound;

/** Les réglages d'avant-partie, choisis par la régie dans le menu de configuration du lobby. */
public class GameConfig {
    public static final int[] DURATIONS = {60, 90, 120, 150, 180};

    public int minutes = 120;
    public boolean teamsByChoice = false;   // false : escouades tirées au sort
    public int teamSize = 4;
    public boolean rolesByChoice = false;   // false : rôles tirés au sort dans chaque escouade
    public int traits = 1;                  // 0 aucun, 1 un joueur sur cinq, 2 un joueur sur trois
    public int skinwalker = 1;              // 0 rare, 1 normal, 2 fréquent
    public int weapons = 1;                 // 0 aucune, 1 très rares, 2 rares
    public boolean pvp = true;
    public boolean markKillers = true;

    public String label(int value, String... names) {
        return names[Math.max(0, Math.min(names.length - 1, value))];
    }

    /** Délai (en minutes) entre deux passages du Skinwalker pour une escouade : [min, max]. */
    public int[] skinwalkerInterval() {
        return switch (skinwalker) { case 0 -> new int[]{25, 40}; case 2 -> new int[]{8, 15}; default -> new int[]{15, 28}; };
    }

    public float traitRatio() {
        return switch (traits) { case 0 -> 0f; case 2 -> 1 / 3f; default -> 1 / 5f; };
    }

    NbtCompound write() {
        NbtCompound n = new NbtCompound();
        n.putInt("Minutes", minutes);
        n.putBoolean("TeamsByChoice", teamsByChoice);
        n.putInt("TeamSize", teamSize);
        n.putBoolean("RolesByChoice", rolesByChoice);
        n.putInt("Traits", traits);
        n.putInt("Skinwalker", skinwalker);
        n.putInt("Weapons", weapons);
        n.putBoolean("Pvp", pvp);
        n.putBoolean("Mark", markKillers);
        return n;
    }

    static GameConfig read(NbtCompound n) {
        GameConfig c = new GameConfig();
        if (n.isEmpty()) return c;
        c.minutes = n.getInt("Minutes");
        c.teamsByChoice = n.getBoolean("TeamsByChoice");
        c.teamSize = Math.max(2, Math.min(6, n.getInt("TeamSize")));
        c.rolesByChoice = n.getBoolean("RolesByChoice");
        c.traits = n.getInt("Traits");
        c.skinwalker = n.getInt("Skinwalker");
        c.weapons = n.getInt("Weapons");
        c.pvp = n.getBoolean("Pvp");
        c.markKillers = n.getBoolean("Mark");
        if (c.minutes <= 0) c.minutes = 120;
        return c;
    }
}
