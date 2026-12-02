package fr.takuma.backrooms.game;

import net.minecraft.nbt.NbtCompound;

import java.util.UUID;

/** Ce que la partie retient d'un joueur, pour les règles et les titres de fin. */
public class PlayerRecord {
    public final UUID id;
    public String name;
    public String squad;          // nom de l'escouade (clé en minuscules), ou null
    public Role role;             // ou null
    public boolean dead;
    public boolean exited;
    public boolean lost;
    public boolean killedSomeone;
    public boolean betrayedAlly;
    public boolean hero;
    public long markedUntil;      // tick serveur de fin du marquage
    public int exitRank;          // ordre de sortie (1 = premier), 0 si pas sorti
    public boolean caged;         // pris par le Skinwalker, attend qu'on vienne le chercher
    public long cagedUntil;       // tick serveur où il devient un fantôme
    public boolean rescuedSomeone;
    public int battery = Flashlight.FULL;   // pile de la lampe torche, en ticks de lumière

    public PlayerRecord(UUID id, String name) {
        this.id = id;
        this.name = name;
    }

    public boolean inGame() {
        return !dead && !exited && !lost && !caged;
    }

    NbtCompound write() {
        NbtCompound n = new NbtCompound();
        n.putUuid("Id", id);
        n.putString("Name", name);
        if (squad != null) n.putString("Squad", squad);
        if (role != null) n.putString("Role", role.name());
        n.putBoolean("Dead", dead);
        n.putBoolean("Exited", exited);
        n.putBoolean("Lost", lost);
        n.putBoolean("Killed", killedSomeone);
        n.putBoolean("Betrayed", betrayedAlly);
        n.putBoolean("Hero", hero);
        n.putLong("MarkedUntil", markedUntil);
        n.putInt("ExitRank", exitRank);
        n.putBoolean("Caged", caged);
        n.putLong("CagedUntil", cagedUntil);
        n.putBoolean("Rescued", rescuedSomeone);
        n.putInt("Battery", battery);
        return n;
    }

    static PlayerRecord read(NbtCompound n) {
        PlayerRecord r = new PlayerRecord(n.getUuid("Id"), n.getString("Name"));
        r.squad = n.contains("Squad") ? n.getString("Squad") : null;
        r.role = n.contains("Role") ? Role.parse(n.getString("Role")) : null;
        r.dead = n.getBoolean("Dead");
        r.exited = n.getBoolean("Exited");
        r.lost = n.getBoolean("Lost");
        r.killedSomeone = n.getBoolean("Killed");
        r.betrayedAlly = n.getBoolean("Betrayed");
        r.hero = n.getBoolean("Hero");
        r.markedUntil = n.getLong("MarkedUntil");
        r.exitRank = n.getInt("ExitRank");
        r.caged = n.getBoolean("Caged");
        r.cagedUntil = n.getLong("CagedUntil");
        r.rescuedSomeone = n.getBoolean("Rescued");
        if (n.contains("Battery")) r.battery = n.getInt("Battery");
        return r;
    }
}
