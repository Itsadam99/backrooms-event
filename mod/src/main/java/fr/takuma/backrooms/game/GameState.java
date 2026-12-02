package fr.takuma.backrooms.game;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtLong;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Tout ce que la partie doit retenir, sauvegardé avec le monde (survit à un redémarrage du serveur).
 */
public class GameState extends PersistentState {
    public enum Phase { LOBBY, RUNNING, PAUSED, CLOSED }

    /** Une position dans un monde précis (les niveaux des Backrooms sont des dimensions). */
    public record Spot(String world, BlockPos pos) {
        NbtCompound write() {
            NbtCompound n = new NbtCompound();
            n.putString("W", world);
            n.putLong("P", pos.asLong());
            return n;
        }

        static Spot read(NbtCompound n) {
            return new Spot(n.getString("W"), BlockPos.fromLong(n.getLong("P")));
        }
    }

    public final Map<String, Squad> squads = new LinkedHashMap<>();
    public final Map<UUID, PlayerRecord> players = new HashMap<>();
    /** Textes des cassettes, par identifiant. */
    public final Map<String, String> cassettes = new HashMap<>();
    /** Messages des points d'info : "radio:3" → texte capté au talkie, "plan:1" → plan lu au journal. */
    public final Map<String, String> infos = new HashMap<>();
    /** Portes de sortie posées automatiquement, par monde (identifiant de dimension). */
    public final Map<String, List<BlockPos>> doors = new HashMap<>();
    /** Joueur enfermé → verrou de sa cage. */
    public final Map<UUID, Spot> cages = new HashMap<>();
    /** Réglages d'avant-partie. */
    public GameConfig config = new GameConfig();
    /** Choix faits dans le lobby (si les escouades ou les rôles sont au choix). */
    public final Map<UUID, Integer> chosenTeam = new HashMap<>();
    public final Map<UUID, Role> chosenRole = new HashMap<>();
    /** Énigmes de chaque escouade. */
    public final Map<String, SquadPuzzle> puzzles = new HashMap<>();
    /** Traits secrets. */
    public final Map<UUID, Trait> traits = new HashMap<>();
    /** Caisses déjà fouillées (monde|position). */
    public final Set<String> lootedCrates = new HashSet<>();
    /** Symboles cachés déjà filmés, par escouade (monde|position|escouade). */
    public final Set<String> scanned = new HashSet<>();
    /** Escouade → tick serveur du prochain passage du Skinwalker. */
    public final Map<String, Long> nextSkinwalker = new HashMap<>();

    public Phase phase = Phase.LOBBY;
    /** Faux entre /bk start et l'arrivée au Level 0 : un serveur arrêté pendant la chute repart au lobby. */
    public boolean landed = true;
    public long ticksLeft;
    /** Durée de la partie au départ (pour les délais des traits). */
    public long ticksLeftAtStart;
    public BlockPos exitPos;
    public String exitWorld;
    public int exitCount;
    /** Escouades dont la clé complète a déjà ouvert la porte du Level 0. */
    public final Set<String> unlocked = new HashSet<>();
    /** Ancienne cage fixe (régie), utilisée seulement si on n'arrive pas à construire une cage sur place. */
    public BlockPos cagePos;
    public String cageWorld;
    public Spot lobby;
    /** L'enclos du village (clôture), coins nord-ouest et sud-est, ou null. */
    public BlockPos lobbyMin, lobbyMax;
    /** Tick serveur où la voix de l'interphone doit passer au Level 0, et si c'est fait. */
    public long friendAt;
    public boolean friendDone;
    /** Version du lobby (voir VillageLobby.VERSION) : un lobby plus ancien est remis à niveau au démarrage. */
    public int lobbyVersion;

    public static GameState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(GameState::read, GameState::new, "takuma_backrooms");
    }

    public static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public PlayerRecord record(UUID id, String name) {
        PlayerRecord r = players.computeIfAbsent(id, i -> new PlayerRecord(i, name));
        r.name = name;
        return r;
    }

    public SquadPuzzle puzzleOf(UUID player) {
        PlayerRecord r = players.get(player);
        return r == null || r.squad == null ? null : puzzles.get(r.squad);
    }

    public Squad squadOf(UUID player) {
        PlayerRecord r = players.get(player);
        return r == null || r.squad == null ? null : squads.get(r.squad);
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        NbtList s = new NbtList();
        squads.values().forEach(q -> s.add(q.write()));
        nbt.put("Squads", s);
        NbtList p = new NbtList();
        players.values().forEach(r -> p.add(r.write()));
        nbt.put("Players", p);
        NbtCompound c = new NbtCompound();
        cassettes.forEach(c::putString);
        nbt.put("Cassettes", c);
        NbtCompound i = new NbtCompound();
        infos.forEach(i::putString);
        nbt.put("Infos", i);
        NbtCompound d = new NbtCompound();
        doors.forEach((world, list) -> {
            NbtList l = new NbtList();
            list.forEach(pos -> l.add(NbtLong.of(pos.asLong())));
            d.put(world, l);
        });
        nbt.put("Doors", d);
        NbtCompound cg = new NbtCompound();
        cages.forEach((id, spot) -> cg.put(id.toString(), spot.write()));
        nbt.put("Cages", cg);
        NbtCompound sk = new NbtCompound();
        nextSkinwalker.forEach(sk::putLong);
        nbt.put("NextSkinwalker", sk);
        nbt.put("Config", config.write());
        NbtCompound ct = new NbtCompound();
        chosenTeam.forEach((k, v) -> ct.putInt(k.toString(), v));
        nbt.put("ChosenTeam", ct);
        NbtCompound cr = new NbtCompound();
        chosenRole.forEach((k, v) -> cr.putString(k.toString(), v.name()));
        nbt.put("ChosenRole", cr);
        NbtCompound pz = new NbtCompound();
        puzzles.forEach((k, v) -> pz.put(k, v.write()));
        nbt.put("Puzzles", pz);
        NbtCompound tr = new NbtCompound();
        traits.forEach((k, v) -> tr.putString(k.toString(), v.name()));
        nbt.put("Traits", tr);
        NbtList lc = new NbtList();
        lootedCrates.forEach(x -> lc.add(net.minecraft.nbt.NbtString.of(x)));
        nbt.put("Looted", lc);
        NbtList sc = new NbtList();
        scanned.forEach(x -> sc.add(net.minecraft.nbt.NbtString.of(x)));
        nbt.put("Scanned", sc);
        nbt.putString("Phase", phase.name());
        nbt.putBoolean("Landed", landed);
        nbt.putLong("TicksLeft", ticksLeft);
        nbt.putLong("TicksAtStart", ticksLeftAtStart);
        if (exitPos != null) {
            nbt.putLong("ExitPos", exitPos.asLong());
            nbt.putString("ExitWorld", exitWorld);
        }
        nbt.putInt("ExitCount", exitCount);
        NbtCompound u = new NbtCompound();
        unlocked.forEach(k -> u.putBoolean(k, true));
        nbt.put("Unlocked", u);
        if (cagePos != null) {
            nbt.putLong("CagePos", cagePos.asLong());
            nbt.putString("CageWorld", cageWorld);
        }
        if (lobby != null) nbt.put("Lobby", lobby.write());
        if (lobbyMin != null && lobbyMax != null) {
            nbt.putLong("LobbyMin", lobbyMin.asLong());
            nbt.putLong("LobbyMax", lobbyMax.asLong());
        }
        nbt.putLong("FriendAt", friendAt);
        nbt.putBoolean("FriendDone", friendDone);
        nbt.putInt("LobbyVersion", lobbyVersion);
        return nbt;
    }

    private static GameState read(NbtCompound nbt) {
        GameState state = new GameState();
        NbtList s = nbt.getList("Squads", NbtElement.COMPOUND_TYPE);
        for (int k = 0; k < s.size(); k++) {
            Squad q = Squad.read(s.getCompound(k));
            state.squads.put(key(q.name), q);
        }
        NbtList p = nbt.getList("Players", NbtElement.COMPOUND_TYPE);
        for (int k = 0; k < p.size(); k++) {
            PlayerRecord r = PlayerRecord.read(p.getCompound(k));
            state.players.put(r.id, r);
        }
        NbtCompound c = nbt.getCompound("Cassettes");
        c.getKeys().forEach(id -> state.cassettes.put(id, c.getString(id)));
        NbtCompound i = nbt.getCompound("Infos");
        i.getKeys().forEach(id -> state.infos.put(id, i.getString(id)));
        NbtCompound d = nbt.getCompound("Doors");
        for (String world : d.getKeys()) {
            NbtList l = d.getList(world, NbtElement.LONG_TYPE);
            List<BlockPos> list = new ArrayList<>();
            for (int k = 0; k < l.size(); k++) list.add(BlockPos.fromLong(((NbtLong) l.get(k)).longValue()));
            state.doors.put(world, list);
        }
        NbtCompound cg = nbt.getCompound("Cages");
        cg.getKeys().forEach(id -> state.cages.put(UUID.fromString(id), Spot.read(cg.getCompound(id))));
        NbtCompound sk = nbt.getCompound("NextSkinwalker");
        sk.getKeys().forEach(k -> state.nextSkinwalker.put(k, sk.getLong(k)));
        state.config = GameConfig.read(nbt.getCompound("Config"));
        NbtCompound ct = nbt.getCompound("ChosenTeam");
        ct.getKeys().forEach(k -> state.chosenTeam.put(UUID.fromString(k), ct.getInt(k)));
        NbtCompound cr = nbt.getCompound("ChosenRole");
        cr.getKeys().forEach(k -> { Role r = Role.parse(cr.getString(k)); if (r != null) state.chosenRole.put(UUID.fromString(k), r); });
        NbtCompound pz = nbt.getCompound("Puzzles");
        pz.getKeys().forEach(k -> state.puzzles.put(k, SquadPuzzle.read(pz.getCompound(k))));
        NbtCompound tr = nbt.getCompound("Traits");
        tr.getKeys().forEach(k -> { Trait t = Trait.parse(tr.getString(k)); if (t != null) state.traits.put(UUID.fromString(k), t); });
        NbtList lc = nbt.getList("Looted", NbtElement.STRING_TYPE);
        for (int k = 0; k < lc.size(); k++) state.lootedCrates.add(lc.getString(k));
        NbtList sc = nbt.getList("Scanned", NbtElement.STRING_TYPE);
        for (int k = 0; k < sc.size(); k++) state.scanned.add(sc.getString(k));
        try { state.phase = Phase.valueOf(nbt.getString("Phase")); } catch (IllegalArgumentException e) { state.phase = Phase.LOBBY; }
        state.landed = nbt.getBoolean("Landed"); // absent (ancienne version) : faux, un départ en pause n'est pas repris
        state.ticksLeft = nbt.getLong("TicksLeft");
        state.ticksLeftAtStart = nbt.getLong("TicksAtStart");
        if (nbt.contains("ExitPos")) {
            state.exitPos = BlockPos.fromLong(nbt.getLong("ExitPos"));
            state.exitWorld = nbt.getString("ExitWorld");
        }
        state.exitCount = nbt.getInt("ExitCount");
        state.unlocked.addAll(nbt.getCompound("Unlocked").getKeys());
        if (nbt.contains("CagePos")) {
            state.cagePos = BlockPos.fromLong(nbt.getLong("CagePos"));
            state.cageWorld = nbt.getString("CageWorld");
        }
        if (nbt.contains("Lobby")) state.lobby = Spot.read(nbt.getCompound("Lobby"));
        if (nbt.contains("LobbyMin")) {
            state.lobbyMin = BlockPos.fromLong(nbt.getLong("LobbyMin"));
            state.lobbyMax = BlockPos.fromLong(nbt.getLong("LobbyMax"));
        }
        state.friendAt = nbt.getLong("FriendAt");
        state.friendDone = nbt.getBoolean("FriendDone");
        state.lobbyVersion = nbt.getInt("LobbyVersion");
        return state;
    }
}
