package fr.takuma.backrooms.game;

import com.sp.init.BackroomsLevels;
import fr.takuma.backrooms.TakumaBackrooms;
import fr.takuma.backrooms.block.FuseBoxBlock;
import fr.takuma.backrooms.block.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * /bk start : tout se met en place tout seul. Escouades de 4 au hasard, rôles, clés, règles du jeu, portes
 * de sortie loin du centre, puis la chute dans les Backrooms (l'animation du mod) et chaque escouade posée à
 * un endroit différent du Level 0.
 */
public final class GameStarter {
    private static final DyeColor[] COLORS = {DyeColor.RED, DyeColor.BLUE, DyeColor.LIME, DyeColor.YELLOW, DyeColor.PURPLE, DyeColor.ORANGE,
            DyeColor.CYAN, DyeColor.PINK, DyeColor.WHITE, DyeColor.MAGENTA, DyeColor.LIGHT_BLUE, DyeColor.GREEN, DyeColor.BROWN,
            DyeColor.GRAY, DyeColor.LIGHT_GRAY, DyeColor.BLACK};
    private static final Map<DyeColor, String> NAMES = Map.ofEntries(
            Map.entry(DyeColor.RED, "Rouge"), Map.entry(DyeColor.BLUE, "Bleue"), Map.entry(DyeColor.LIME, "Verte"), Map.entry(DyeColor.YELLOW, "Jaune"),
            Map.entry(DyeColor.PURPLE, "Violette"), Map.entry(DyeColor.ORANGE, "Orange"), Map.entry(DyeColor.CYAN, "Cyan"), Map.entry(DyeColor.PINK, "Rose"),
            Map.entry(DyeColor.WHITE, "Blanche"), Map.entry(DyeColor.MAGENTA, "Magenta"), Map.entry(DyeColor.LIGHT_BLUE, "Ciel"), Map.entry(DyeColor.GREEN, "Kaki"),
            Map.entry(DyeColor.BROWN, "Marron"), Map.entry(DyeColor.GRAY, "Grise"), Map.entry(DyeColor.LIGHT_GRAY, "Argent"), Map.entry(DyeColor.BLACK, "Noire"));
    public static final int TEAM_SIZE = 4;

    private GameStarter() {}

    public static String colorName(DyeColor c) {
        return NAMES.getOrDefault(c, c.getName());
    }

    /** Lance une partie. Renvoie un message d'erreur, ou null si tout est parti. */
    public static String start(MinecraftServer server, int minutes) {
        GameState state = GameState.get(server);
        if (state.phase == GameState.Phase.RUNNING || state.phase == GameState.Phase.PAUSED) return "Une partie est déjà en cours. /bk fin pour l'arrêter.";
        ServerWorld level0 = Levels.world(server, Levels.LEVEL0);
        ServerWorld level1 = Levels.world(server, Levels.LEVEL1);
        if (level0 == null || level1 == null) return "Les niveaux du mod Backrooms sont introuvables.";

        List<ServerPlayerEntity> players = new ArrayList<>();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            // Seule la régie (opérateur en spectateur) ne joue pas ; les autres jouent même s'ils regardaient la partie d'avant.
            if (p.interactionManager.getGameMode() != GameMode.SPECTATOR || !p.hasPermissionLevel(2)) players.add(p);
        }
        if (players.isEmpty()) return "Personne à envoyer : seuls les joueurs non opérateurs, ou les opérateurs hors spectateur, jouent.";

        // On repart de zéro, en gardant les textes de la régie.
        state.squads.clear();
        state.players.values().forEach(r -> { r.squad = null; r.role = null; });
        state.unlocked.clear();
        state.doors.clear();
        state.cages.clear();
        state.nextSkinwalker.clear();
        state.exitCount = 0;

        // Escouades : au choix (ce que chacun a choisi au lobby, les autres complètent) ou tirées au sort.
        GameConfig config = state.config;
        int size = Math.max(2, config.teamSize);
        Collections.shuffle(players);
        Map<Integer, List<ServerPlayerEntity>> groups = new java.util.TreeMap<>();
        List<ServerPlayerEntity> free = new ArrayList<>();
        for (ServerPlayerEntity p : players) {
            Integer choice = config.teamsByChoice ? state.chosenTeam.get(p.getUuid()) : null;
            if (choice != null) groups.computeIfAbsent(choice, k -> new ArrayList<>()).add(p);
            else free.add(p);
        }
        int wanted = Math.max(1, Math.min(COLORS.length, (players.size() + size - 1) / size));
        for (int c = 0; groups.size() < wanted && c < COLORS.length; c++) groups.putIfAbsent(c, new ArrayList<>());
        for (ServerPlayerEntity p : free) {
            // Le joueur sans choix rejoint l'escouade la moins remplie.
            List<ServerPlayerEntity> smallest = groups.values().stream().min(java.util.Comparator.comparingInt(List::size)).orElseThrow();
            smallest.add(p);
        }
        List<Squad> squads = new ArrayList<>();
        for (var g : groups.entrySet()) {
            if (g.getValue().isEmpty()) continue;
            DyeColor color = fr.takuma.backrooms.menu.Menus.color(g.getKey());
            Squad s = new Squad("Escouade " + colorName(color), color);
            squads.add(s);
            state.squads.put(GameState.key(s.name), s);
        }
        int teams = squads.size();
        int gi = 0;
        for (var g : groups.entrySet()) {
            if (g.getValue().isEmpty()) continue;
            Squad s = squads.get(gi++);
            for (ServerPlayerEntity p : g.getValue()) s.members.add(p.getUuid());
        }
        for (ServerPlayerEntity p : players) {
            Squad s = state.squads.values().stream().filter(q -> q.members.contains(p.getUuid())).findFirst().orElseThrow();
            PlayerRecord r = state.record(p.getUuid(), p.getName().getString());
            r.squad = GameState.key(s.name);
            p.getInventory().clear();
            p.clearStatusEffects();
        }
        // Les rôles, les outils et les clés se donnent à l'arrivée au Level 0, après le compte à rebours et la chute.

        GameRules rules = server.getGameRules();
        rules.get(GameRules.REDUCED_DEBUG_INFO).set(true, server);
        rules.get(GameRules.KEEP_INVENTORY).set(false, server);
        rules.get(GameRules.DO_IMMEDIATE_RESPAWN).set(true, server);
        rules.get(GameRules.SHOW_DEATH_MESSAGES).set(false, server);
        rules.get(GameRules.ANNOUNCE_ADVANCEMENTS).set(false, server);

        Random random = level0.getRandom();
        Vec3d s0 = BackroomsLevels.LEVEL0_BACKROOMS_LEVEL.getSpawnPos();
        Vec3d s1 = BackroomsLevels.LEVEL1_BACKROOMS_LEVEL.getSpawnPos();
        BlockPos center0 = BlockPos.ofFloored(s0), center1 = BlockPos.ofFloored(s1);
        // Énigmes de chaque escouade, traits secrets, et tout ce qu'il faut poser dans les niveaux.
        Puzzles.generate(state, random);
        Traits.assign(server, state, players, random);
        ServerWorld level2 = Levels.world(server, Levels.LEVEL2);
        BlockPos center2 = BlockPos.ofFloored(BackroomsLevels.LEVEL2_BACKROOMS_LEVEL.getSpawnPos());
        Furnisher.furnish(state, level0, center0, level1, center1, level2, center2, random);
        List<BlockPos> doors0 = new ArrayList<>();

        // Un point de chute par escouade : loin des portes et loin des autres escouades.
        Map<String, BlockPos> drops = new HashMap<>();
        List<BlockPos> used = new ArrayList<>();
        for (Squad s : squads) {
            BlockPos best = null;
            for (int attempt = 0; attempt < 40 && best == null; attempt++) {
                BlockPos p = Levels.ring(level0, center0, 60, 230, random);
                if (p == null) continue;
                boolean ok = used.stream().allMatch(u -> u.getSquaredDistance(p) > 100 * 100); // escouades bien séparées
                if (ok || attempt == 39) best = p;
            }
            if (best == null) best = Levels.findFloor(level0, center0.getX(), center0.getZ(), 20);
            if (best == null) best = center0;
            drops.put(GameState.key(s.name), best);
            used.add(best);
        }
        // La place de chacun, à deux blocs de ses coéquipiers. Gardée dans l'escouade pour qui revient après une déconnexion.
        Map<UUID, BlockPos> spots = new java.util.LinkedHashMap<>();
        for (Squad s : squads) {
            BlockPos drop = drops.get(GameState.key(s.name));
            s.drop = drop;
            int k = 0;
            for (UUID id : s.members) {
                BlockPos spot = Levels.findFloor(level0, drop.getX() + (k % 2) * 2, drop.getZ() + (k / 2) * 2, 4);
                spots.put(id, spot != null ? spot : drop);
                k++;
            }
        }

        state.phase = GameState.Phase.PAUSED; // la partie commence vraiment à l'atterrissage (et bloque un retour au lobby en attente)
        state.landed = false;
        state.markDirty();

        // Annonce et compte à rebours, puis la chute.
        for (ServerPlayerEntity p : players) title(p, "Les Backrooms s'ouvrent", "Tenez-vous à votre escouade.", 10, 50, 10);
        for (int i = 3; i >= 1; i--) {
            int n = i;
            Scheduler.later((4 - i) * 20 + 40, srv -> {
                for (ServerPlayerEntity p : srv.getPlayerManager().getPlayerList()) {
                    title(p, String.valueOf(n), "", 0, 22, 0);
                    p.playSound(SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(), SoundCategory.MASTER, 1f, 0.5f + n * 0.1f);
                }
            });
        }
        // La chute : la caméra tremble, on s'enfonce dans le sol, et chacun arrive à sa place au Level 0.
        Scheduler.later(120, srv -> Descent.begin(srv, spots, () -> land(srv, minutes)));
        TakumaBackrooms.LOGGER.info("Partie lancée : {} joueurs, {} escouades", players.size(), teams);
        return null;
    }

    /** Fin de la chute : tout le monde est posé avec son escouade, le chrono démarre. */
    private static void land(MinecraftServer server, int minutes) {
        GameState state = GameState.get(server);
        if (state.phase != GameState.Phase.PAUSED || state.landed) return; // départ annulé pendant la chute (/bk fin)
        GameManager.start(server, minutes);
        // Rôles et outils (avec leur annonce), puis le kit commun et les morceaux de clé.
        Kits.autoRoles(server, state);
        for (UUID id : state.players.keySet()) {
            PlayerRecord r = state.players.get(id);
            ServerPlayerEntity p = GameManager.online(server, id);
            if (p != null && r.squad != null) Kits.common(p);
        }
        if (state.squads.size() >= 2) Kits.distributeKeys(server, state);
        // Une seule escouade (partie de test) : personne pour garder ses morceaux, la dernière sortie est déjà ouverte.
        else state.unlocked.addAll(state.squads.keySet());
        Scares.reset(server, state);
        long now = server.getOverworld().getTime();
        Random random = server.getOverworld().getRandom();
        for (String squad : state.squads.keySet()) {
            // Premier passage du Skinwalker entre 8 et 18 minutes, décalé d'une escouade à l'autre.
            int[] iv = state.config.skinwalkerInterval();
            state.nextSkinwalker.put(squad, now + (iv[0] / 2 + random.nextInt(Math.max(1, iv[0]))) * (long) GameManager.TICKS_PER_MINUTE);
        }
        state.markDirty();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            PlayerRecord r = state.players.get(p.getUuid());
            if (r == null || r.squad == null) continue;
            Squad s = state.squads.get(r.squad);
            title(p, s.name, "Trouvez le code de l'interphone, puis un trou dans le sol.", 10, 80, 20);
            Trait t = state.traits.get(p.getUuid());
            if (t != null) Scheduler.later(100, srv -> Traits.announce(p, t));
            p.getInventory().offerOrDrop(fr.takuma.backrooms.item.PhoneItem.create(s.name, r.role, t));
        }
    }

    /** Pose des portes de sortie sur un anneau autour du centre. Au Level 1, chaque porte a son boîtier. */
    private static List<BlockPos> placeDoors(ServerWorld world, BlockPos center, int count, int minR, int maxR, boolean withFuseBox, Random random) {
        List<BlockPos> doors = new ArrayList<>();
        double offset = random.nextDouble() * Math.PI * 2;
        BlockState emergency = Registries.BLOCK.get(new Identifier("spb-revamped", "emergency_light")).getDefaultState();
        for (int i = 0; i < count; i++) {
            double a = offset + i * (Math.PI * 2 / count) + (random.nextDouble() - 0.5) * 0.5;
            int r = minR + random.nextInt(Math.max(1, maxR - minR));
            BlockPos spot = Levels.findFloor(world, center.getX() + (int) (Math.cos(a) * r), center.getZ() + (int) (Math.sin(a) * r), 14);
            if (spot == null) continue;
            world.setBlockState(spot, ModBlocks.EXIT_DOOR.getDefaultState(), Block.NOTIFY_ALL);
            world.setBlockState(spot.up(), ModBlocks.EXIT_DOOR.getDefaultState(), Block.NOTIFY_ALL);
            if (world.getBlockState(spot.up(2)).isAir() && !emergency.isAir()) world.setBlockState(spot.up(2), emergency, Block.NOTIFY_ALL);
            if (withFuseBox) {
                for (Direction d : Direction.Type.HORIZONTAL) {
                    BlockPos side = spot.offset(d);
                    if (world.getBlockState(side).isAir()) {
                        world.setBlockState(side, ModBlocks.FUSE_BOX.getDefaultState().with(FuseBoxBlock.FACING, d), Block.NOTIFY_ALL);
                        break;
                    }
                }
            }
            doors.add(spot);
        }
        return doors;
    }

    public static void title(ServerPlayerEntity p, String title, String subtitle, int in, int stay, int out) {
        p.networkHandler.sendPacket(new TitleFadeS2CPacket(in, stay, out));
        p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal(subtitle).formatted(Formatting.GRAY)));
        p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal(title).formatted(Formatting.YELLOW)));
    }
}
