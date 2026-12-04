package fr.takuma.backrooms.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import fr.takuma.backrooms.game.GameManager;
import fr.takuma.backrooms.game.GameState;
import fr.takuma.backrooms.game.Msg;
import fr.takuma.backrooms.game.PlayerRecord;
import fr.takuma.backrooms.game.Role;
import fr.takuma.backrooms.game.Squad;
import fr.takuma.backrooms.item.CassetteItem;
import fr.takuma.backrooms.item.KeyPieceItem;
import fr.takuma.backrooms.item.ModItems;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/** /bk (alias /backroom, /br) : la régie de l'event, opérateurs uniquement. Presque tout est automatique. */
public final class BkCommand {
    private BkCommand() {}

    private static final SuggestionProvider<ServerCommandSource> SQUADS = (ctx, b) ->
            CommandSource.suggestMatching(GameState.get(ctx.getSource().getServer()).squads.values().stream().map(s -> s.name), b);
    private static final SuggestionProvider<ServerCommandSource> COLORS = (ctx, b) ->
            CommandSource.suggestMatching(Arrays.stream(DyeColor.values()).map(DyeColor::getName), b);
    private static final SuggestionProvider<ServerCommandSource> ROLES = (ctx, b) ->
            CommandSource.suggestMatching(Arrays.stream(Role.values()).map(r -> r.name().toLowerCase()), b);
    private static final SuggestionProvider<ServerCommandSource> CASSETTES = (ctx, b) ->
            CommandSource.suggestMatching(GameState.get(ctx.getSource().getServer()).cassettes.keySet(), b);

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        var regie = literal("regie")
                .then(literal("escouade")
                        .then(literal("creer").then(argument("nom", StringArgumentType.word()).then(argument("couleur", StringArgumentType.word()).suggests(COLORS)
                                .executes(BkCommand::createSquad))))
                        .then(literal("supprimer").then(argument("nom", StringArgumentType.word()).suggests(SQUADS).executes(BkCommand::deleteSquad)))
                        .then(literal("ajouter").then(argument("nom", StringArgumentType.word()).suggests(SQUADS).then(argument("joueurs", EntityArgumentType.players())
                                .executes(BkCommand::addMembers))))
                        .then(literal("retirer").then(argument("joueurs", EntityArgumentType.players()).executes(BkCommand::removeMembers))))
                .then(literal("role")
                        .then(literal("auto").executes(BkCommand::autoRoles))
                        .then(argument("joueur", EntityArgumentType.player()).then(argument("role", StringArgumentType.word()).suggests(ROLES)
                                .executes(BkCommand::setRole))))
                .then(literal("cles").executes(BkCommand::distributeKeys))
                .then(literal("cassette").then(argument("id", StringArgumentType.word()).then(argument("texte", StringArgumentType.greedyString())
                        .executes(BkCommand::createCassette))))
                .then(literal("info")
                        .then(literal("radio").then(argument("canal", IntegerArgumentType.integer(0, 15)).then(argument("texte", StringArgumentType.greedyString())
                                .executes(ctx -> setInfo(ctx, "radio")))))
                        .then(literal("plan").then(argument("canal", IntegerArgumentType.integer(0, 15)).then(argument("texte", StringArgumentType.greedyString())
                                .executes(ctx -> setInfo(ctx, "plan"))))))
                .then(literal("sortie").executes(BkCommand::setExit))
                .then(literal("cage").executes(BkCommand::setCage));

        var give = literal("give").then(argument("joueurs", EntityArgumentType.players())
                .then(literal("outil").then(argument("role", StringArgumentType.word()).suggests(ROLES).executes(BkCommand::giveTool)))
                .then(literal("fusible").executes(ctx -> giveFuses(ctx, 1))
                        .then(argument("nombre", IntegerArgumentType.integer(1, 16)).executes(ctx -> giveFuses(ctx, IntegerArgumentType.getInteger(ctx, "nombre")))))
                .then(literal("cle").then(argument("escouade", StringArgumentType.word()).suggests(SQUADS)
                        .then(argument("morceau", IntegerArgumentType.integer(1, KeyPieceItem.PIECES)).executes(BkCommand::giveKey))))
                .then(literal("cassette").then(argument("id", StringArgumentType.word()).suggests(CASSETTES).executes(BkCommand::giveCassette)))
                .then(literal("kit").executes(BkCommand::giveKit))
                .then(literal("combinaison").executes(ctx -> giveItems(ctx, "la combinaison complète",
                        ModItems.HAZMAT_HELMET, ModItems.HAZMAT_CHEST, ModItems.HAZMAT_LEGS, ModItems.HAZMAT_BOOTS)))
                .then(literal("pile").executes(ctx -> giveItems(ctx, "une pile", ModItems.BATTERY))));

        var root = dispatcher.register(literal("bk").requires(s -> s.hasPermissionLevel(2))
                .then(literal("start").executes(ctx -> start(ctx, 120))
                        .then(argument("minutes", IntegerArgumentType.integer(1, 600)).executes(ctx -> start(ctx, IntegerArgumentType.getInteger(ctx, "minutes")))))
                .then(literal("pause").executes(ctx -> { GameManager.pause(ctx.getSource().getServer(), true); return 1; }))
                .then(literal("reprendre").executes(ctx -> { GameManager.pause(ctx.getSource().getServer(), false); return 1; }))
                .then(literal("fin").executes(ctx -> { GameManager.close(ctx.getSource().getServer()); return 1; }))
                .then(literal("etat").executes(BkCommand::status))
                .then(literal("titres").executes(BkCommand::previewTitles))
                .then(literal("intro").executes(ctx -> playIntro(ctx, ctx.getSource().getServer().getPlayerManager().getPlayerList()))
                        .then(argument("joueurs", EntityArgumentType.players()).executes(ctx -> playIntro(ctx, EntityArgumentType.getPlayers(ctx, "joueurs")))))
                .then(literal("skinwalker").then(argument("joueur", EntityArgumentType.player()).executes(BkCommand::forceSkinwalker)))
                .then(literal("lobby").executes(BkCommand::setLobby)
                        .then(literal("construire").executes(BkCommand::buildLobby))
                        .then(literal("tous").executes(BkCommand::allToLobby)))
                .then(give)
                .then(regie));
        dispatcher.register(literal("backroom").requires(s -> s.hasPermissionLevel(2)).redirect(root));
        dispatcher.register(literal("br").requires(s -> s.hasPermissionLevel(2)).redirect(root));
    }

    // ------------------------------------------------------------------ utilitaires

    private static GameState state(CommandContext<ServerCommandSource> ctx) {
        return GameState.get(ctx.getSource().getServer());
    }

    private static void ok(CommandContext<ServerCommandSource> ctx, String message) {
        ctx.getSource().sendFeedback(() -> Msg.of(message, Msg.GREEN), true);
    }

    private static int fail(CommandContext<ServerCommandSource> ctx, String message) {
        ctx.getSource().sendError(Msg.of(message, Msg.RED));
        return 0;
    }

    private static Squad squad(CommandContext<ServerCommandSource> ctx, String arg) {
        return state(ctx).squads.get(GameState.key(StringArgumentType.getString(ctx, arg)));
    }

    // ------------------------------------------------------------------ escouades

    private static int createSquad(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "nom");
        DyeColor color = DyeColor.byName(StringArgumentType.getString(ctx, "couleur"), null);
        if (color == null) return fail(ctx, "Couleur inconnue.");
        GameState state = state(ctx);
        if (state.squads.containsKey(GameState.key(name))) return fail(ctx, "Cette escouade existe déjà.");
        for (Squad s : state.squads.values()) if (s.color == color) return fail(ctx, "L'escouade " + s.name + " a déjà cette couleur.");
        state.squads.put(GameState.key(name), new Squad(name, color));
        state.markDirty();
        ok(ctx, "Escouade " + name + " créée (" + color.getName() + ").");
        return 1;
    }

    private static int deleteSquad(CommandContext<ServerCommandSource> ctx) {
        GameState state = state(ctx);
        Squad squad = squad(ctx, "nom");
        if (squad == null) return fail(ctx, "Escouade inconnue.");
        String key = GameState.key(squad.name);
        for (PlayerRecord r : state.players.values()) if (key.equals(r.squad)) r.squad = null;
        state.squads.remove(key);
        state.markDirty();
        ok(ctx, "Escouade " + squad.name + " supprimée.");
        return 1;
    }

    private static int addMembers(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        GameState state = state(ctx);
        Squad squad = squad(ctx, "nom");
        if (squad == null) return fail(ctx, "Escouade inconnue.");
        Collection<ServerPlayerEntity> players = EntityArgumentType.getPlayers(ctx, "joueurs");
        for (ServerPlayerEntity p : players) {
            leaveSquad(state, p.getUuid());
            PlayerRecord r = state.record(p.getUuid(), p.getName().getString());
            r.squad = GameState.key(squad.name);
            squad.members.add(p.getUuid());
            p.sendMessage(GameManager.say("Vous rejoignez l'escouade " + squad.name + ".", Formatting.YELLOW), false);
        }
        state.markDirty();
        ok(ctx, players.size() + " joueur(s) ajouté(s) à " + squad.name + ".");
        return players.size();
    }

    private static int removeMembers(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        GameState state = state(ctx);
        Collection<ServerPlayerEntity> players = EntityArgumentType.getPlayers(ctx, "joueurs");
        players.forEach(p -> leaveSquad(state, p.getUuid()));
        state.markDirty();
        ok(ctx, players.size() + " joueur(s) retiré(s) de leur escouade.");
        return players.size();
    }

    private static void leaveSquad(GameState state, UUID id) {
        PlayerRecord r = state.players.get(id);
        if (r == null || r.squad == null) return;
        Squad old = state.squads.get(r.squad);
        if (old != null) old.members.remove(id);
        r.squad = null;
    }

    // ------------------------------------------------------------------ rôles

    private static int setRole(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        Role role = Role.parse(StringArgumentType.getString(ctx, "role"));
        if (role == null) return fail(ctx, "Rôle inconnu : cameraman, radio, cartographe ou electricien.");
        ServerPlayerEntity p = EntityArgumentType.getPlayer(ctx, "joueur");
        GameState state = state(ctx);
        fr.takuma.backrooms.game.Kits.giveRole(state, p, role);
        state.markDirty();
        ok(ctx, p.getName().getString() + " est " + role.label + ".");
        return 1;
    }

    private static int autoRoles(CommandContext<ServerCommandSource> ctx) {
        GameState state = state(ctx);
        int count = fr.takuma.backrooms.game.Kits.autoRoles(ctx.getSource().getServer(), state);
        state.markDirty();
        ok(ctx, "Rôles distribués à " + count + " joueur(s).");
        return count;
    }

    private static int distributeKeys(CommandContext<ServerCommandSource> ctx) {
        int given = fr.takuma.backrooms.game.Kits.distributeKeys(ctx.getSource().getServer(), state(ctx));
        ok(ctx, given + " morceaux de clé distribués.");
        return given;
    }

    private static int giveKey(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        Squad squad = squad(ctx, "escouade");
        if (squad == null) return fail(ctx, "Escouade inconnue.");
        int index = IntegerArgumentType.getInteger(ctx, "morceau");
        Collection<ServerPlayerEntity> players = EntityArgumentType.getPlayers(ctx, "joueurs");
        players.forEach(p -> p.getInventory().offerOrDrop(KeyPieceItem.create(squad, index)));
        ok(ctx, "Morceau " + index + " de " + squad.name + " donné à " + players.size() + " joueur(s).");
        return players.size();
    }

    // ------------------------------------------------------------------ cassettes, infos, objets

    private static int createCassette(CommandContext<ServerCommandSource> ctx) {
        String id = StringArgumentType.getString(ctx, "id");
        GameState state = state(ctx);
        state.cassettes.put(id, StringArgumentType.getString(ctx, "texte"));
        state.markDirty();
        ok(ctx, "Cassette « " + id + " » enregistrée.");
        return 1;
    }

    private static int giveCassette(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        String id = StringArgumentType.getString(ctx, "id");
        Collection<ServerPlayerEntity> players = EntityArgumentType.getPlayers(ctx, "joueurs");
        players.forEach(p -> p.getInventory().offerOrDrop(CassetteItem.create(id)));
        ok(ctx, "Cassette « " + id + " » donnée à " + players.size() + " joueur(s).");
        return players.size();
    }

    private static int setInfo(CommandContext<ServerCommandSource> ctx, String kind) {
        int channel = IntegerArgumentType.getInteger(ctx, "canal");
        GameState state = state(ctx);
        state.infos.put(kind + ":" + channel, StringArgumentType.getString(ctx, "texte"));
        state.markDirty();
        ok(ctx, "Message " + kind + " du canal " + channel + " enregistré.");
        return 1;
    }

    private static int giveFuses(CommandContext<ServerCommandSource> ctx, int count) throws CommandSyntaxException {
        Collection<ServerPlayerEntity> players = EntityArgumentType.getPlayers(ctx, "joueurs");
        players.forEach(p -> p.getInventory().offerOrDrop(new ItemStack(ModItems.FUSE, count)));
        ok(ctx, count + " fusible(s) donné(s) à " + players.size() + " joueur(s).");
        return players.size();
    }

    // ------------------------------------------------------------------ lieux et partie

    private static int setExit(CommandContext<ServerCommandSource> ctx) {
        GameState state = state(ctx);
        state.exitPos = BlockPos.ofFloored(ctx.getSource().getPosition());
        state.exitWorld = ctx.getSource().getWorld().getRegistryKey().getValue().toString();
        state.markDirty();
        ok(ctx, "Les joueurs sortis arriveront ici.");
        return 1;
    }

    private static int setCage(CommandContext<ServerCommandSource> ctx) {
        GameState state = state(ctx);
        state.cagePos = BlockPos.ofFloored(ctx.getSource().getPosition());
        state.cageWorld = ctx.getSource().getWorld().getRegistryKey().getValue().toString();
        state.markDirty();
        ok(ctx, "Les joueurs pris par le Skinwalker seront enfermés ici. Pose un verrou de cage à l'extérieur.");
        return 1;
    }

    private static int start(CommandContext<ServerCommandSource> ctx, int minutes) {
        String error = fr.takuma.backrooms.game.GameStarter.start(ctx.getSource().getServer(), minutes);
        if (error != null) return fail(ctx, error);
        boolean solo = state(ctx).squads.size() < 2;
        ok(ctx, "C'est parti : escouades, rôles, clés et portes en place. Chute dans 6 secondes, partie de " + minutes + " minutes."
                + (solo ? " Une seule escouade : pas de clé à reconstituer, la dernière sortie est déjà ouverte." : ""));
        return 1;
    }

    private static int giveItems(CommandContext<ServerCommandSource> ctx, String what, net.minecraft.item.Item... items) throws CommandSyntaxException {
        Collection<ServerPlayerEntity> players = EntityArgumentType.getPlayers(ctx, "joueurs");
        for (ServerPlayerEntity p : players) for (net.minecraft.item.Item it : items) p.getInventory().offerOrDrop(new ItemStack(it));
        ok(ctx, "Vous avez donné " + what + " à " + players.size() + " joueur" + (players.size() > 1 ? "s." : "."));
        return players.size();
    }

    private static int giveTool(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        Role role = Role.parse(StringArgumentType.getString(ctx, "role"));
        if (role == null) return fail(ctx, "Rôle inconnu : cameraman, radio, cartographe ou electricien.");
        Collection<ServerPlayerEntity> players = EntityArgumentType.getPlayers(ctx, "joueurs");
        players.forEach(p -> p.getInventory().offerOrDrop(new ItemStack(ModItems.toolFor(role))));
        ok(ctx, "Outil du " + role.label + " donné à " + players.size() + " joueur(s).");
        return players.size();
    }

    /** Redonne à chacun l'outil de son rôle (et les fusibles pour l'électricien). */
    private static int giveKit(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        GameState state = state(ctx);
        int n = 0;
        for (ServerPlayerEntity p : EntityArgumentType.getPlayers(ctx, "joueurs")) {
            PlayerRecord r = state.players.get(p.getUuid());
            if (r == null || r.role == null) continue;
            p.getInventory().offerOrDrop(new ItemStack(ModItems.toolFor(r.role)));
            if (r.role == Role.ELECTRICIEN) p.getInventory().offerOrDrop(new ItemStack(ModItems.FUSE, 2));
            n++;
        }
        int count = n;
        ok(ctx, "Kit de rôle redonné à " + count + " joueur(s).");
        return n;
    }

    private static int forceSkinwalker(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        ServerPlayerEntity p = EntityArgumentType.getPlayer(ctx, "joueur");
        if (!fr.takuma.backrooms.game.SkinwalkerDirector.spawnFor(p)) return fail(ctx, "Impossible de lancer un Skinwalker ici (pas de place autour).");
        ok(ctx, "Un Skinwalker traque " + p.getName().getString() + ".");
        return 1;
    }

    private static int buildLobby(CommandContext<ServerCommandSource> ctx) {
        GameState state = state(ctx);
        var server = ctx.getSource().getServer();
        var plateau = fr.takuma.backrooms.game.Levels.world(server, fr.takuma.backrooms.tournage.Plateau.WORLD);
        if (plateau != null) {
            fr.takuma.backrooms.tournage.PlateauBuilder.install(state, plateau);
            ok(ctx, "Le plateau de tournage est reconstruit, c'est le lobby. Tapez /bk lobby tous pour y envoyer tout le monde.");
            return 1;
        }
        var world = server.getOverworld();
        var placed = fr.takuma.backrooms.game.VillageLobby.setUp(world);
        boolean village = placed != null;
        BlockPos spawn = village ? placed.spot() : fr.takuma.backrooms.game.LobbyBuilder.build(world);
        state.lobby = new GameState.Spot("minecraft:overworld", spawn);
        state.lobbyMin = village ? new BlockPos(placed.box().getMinX(), placed.box().getMinY(), placed.box().getMinZ()) : null;
        state.lobbyMax = village ? new BlockPos(placed.box().getMaxX(), placed.box().getMaxY(), placed.box().getMaxZ()) : null;
        state.lobbyVersion = fr.takuma.backrooms.game.VillageLobby.VERSION;
        state.markDirty();
        ok(ctx, village ? "Le lobby est maintenant dans un village de plaine près du spawn, en " + spawn.toShortString() + "."
                : "Aucun village près du spawn : le lobby de secours est construit dans le ciel, en " + spawn.toShortString() + ".");
        return 1;
    }

    /** Rejoue la cinématique du tournage, sans partie (pour la régler ou la montrer). */
    private static int playIntro(CommandContext<ServerCommandSource> ctx, java.util.Collection<ServerPlayerEntity> players) {
        players.forEach(p -> fr.takuma.backrooms.net.Net.intro(p, true));
        ok(ctx, "Cinématique lancée pour " + players.size() + " joueur" + (players.size() > 1 ? "s." : "."));
        return players.size();
    }

    private static int allToLobby(CommandContext<ServerCommandSource> ctx) {
        int n = 0;
        for (ServerPlayerEntity p : ctx.getSource().getServer().getPlayerManager().getPlayerList()) { GameManager.sendToLobby(p); n++; }
        int count = n;
        ok(ctx, count + " joueur(s) renvoyé(s) au lobby.");
        return n;
    }

    private static int setLobby(CommandContext<ServerCommandSource> ctx) {
        GameState state = state(ctx);
        state.lobby = new GameState.Spot(ctx.getSource().getWorld().getRegistryKey().getValue().toString(), BlockPos.ofFloored(ctx.getSource().getPosition()));
        state.markDirty();
        ok(ctx, "Le lobby est ici : les joueurs y apparaissent avant la partie.");
        return 1;
    }

    private static int previewTitles(CommandContext<ServerCommandSource> ctx) {
        GameState state = state(ctx);
        for (PlayerRecord r : state.players.values()) {
            if (r.squad == null) continue;
            List<String> t = GameManager.titles(state, r);
            ctx.getSource().sendFeedback(() -> Text.literal(r.name + " : " + (t.isEmpty() ? "—" : String.join(", ", t))).formatted(Formatting.YELLOW), false);
        }
        return 1;
    }

    private static int status(CommandContext<ServerCommandSource> ctx) {
        GameState state = state(ctx);
        long seconds = state.ticksLeft / 20;
        String phase = switch (state.phase) {
            case LOBBY -> "Aucune partie en cours";
            case RUNNING -> "Partie en cours";
            case PAUSED -> state.landed ? "Partie en pause" : "Départ en cours";
            default -> "Partie terminée";
        };
        ctx.getSource().sendFeedback(() -> Msg.of(phase
                + (state.phase == GameState.Phase.RUNNING || state.phase == GameState.Phase.PAUSED ? ", il reste " + (seconds / 60) + " min " + (seconds % 60) + " s" : "")
                + ". Sortie " + (state.exitPos == null ? "non posée" : "posée") + ", cage " + (state.cagePos == null ? "non posée" : "posée") + ".", Msg.ORANGE), false);
        for (Squad squad : state.squads.values()) {
            MutableText line = Msg.prefix().append(Text.literal(squad.name + (state.unlocked.contains(GameState.key(squad.name)) ? ", clé reconstituée" : "") + ", ").formatted(Formatting.WHITE));
            List<String> names = new ArrayList<>();
            for (UUID id : squad.members) {
                PlayerRecord r = state.players.get(id);
                if (r == null) continue;
                String s = r.exited ? "sorti" : r.dead ? "mort" : r.caged ? "cage" : r.lost ? "perdu" : "en vie";
                names.add(r.name + " [" + (r.role == null ? "sans rôle" : r.role.label) + ", " + s + "]");
            }
            line.append(Text.literal(names.isEmpty() ? "personne" : String.join(", ", names)).formatted(Formatting.GRAY));
            ctx.getSource().sendFeedback(() -> line, false);
        }
        return 1;
    }
}
