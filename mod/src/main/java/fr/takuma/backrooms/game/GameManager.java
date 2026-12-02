package fr.takuma.backrooms.game;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.takuma.backrooms.TakumaBackrooms;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Les règles de l'event : une seule vie, cage du Skinwalker, marquage du tueur, sortie, fermeture et titres. */
public final class GameManager {
    public static final int TICKS_PER_MINUTE = 20 * 60;
    public static final int MARK_TICKS = 10 * TICKS_PER_MINUTE;
    public static final int CAGE_TICKS = 5 * TICKS_PER_MINUTE;
    private static final int[] WARNINGS_MIN = {30, 10, 5, 1};

    private static ServerBossBar closingBar;

    private GameManager() {}

    // ------------------------------------------------------------------ messages

    public static void broadcast(MinecraftServer server, Text text) {
        server.getPlayerManager().broadcast(text, false);
    }

    public static Text say(String message, Formatting color) {
        return Msg.of(message, Msg.tint(color));
    }

    public static ServerPlayerEntity online(MinecraftServer server, UUID id) {
        return server.getPlayerManager().getPlayer(id);
    }

    // ------------------------------------------------------------------ phases

    public static void start(MinecraftServer server, int minutes) {
        GameState state = GameState.get(server);
        state.phase = GameState.Phase.RUNNING;
        state.landed = true;
        state.ticksLeft = (long) minutes * TICKS_PER_MINUTE;
        state.ticksLeftAtStart = state.ticksLeft;
        state.exitCount = 0;
        state.unlocked.clear();
        for (PlayerRecord r : state.players.values()) {
            r.dead = r.exited = r.lost = r.killedSomeone = r.betrayedAlly = r.hero = r.caged = r.rescuedSomeone = false;
            r.markedUntil = r.cagedUntil = 0;
            r.exitRank = 0;
            ServerPlayerEntity p = online(server, r.id);
            if (p != null && r.squad != null) {
                // Mode aventure : on ne casse pas les murs des Backrooms.
                p.changeGameMode(GameMode.ADVENTURE);
                p.setHealth(p.getMaxHealth());
                p.getHungerManager().setFoodLevel(20);
                p.clearStatusEffects();
            }
        }
        state.markDirty();
        broadcast(server, say("Les Backrooms sont ouvertes. Sortez vivants.", Formatting.YELLOW));
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            p.playSound(SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.MASTER, 1f, 0.6f);
        }
    }

    public static void pause(MinecraftServer server, boolean paused) {
        GameState state = GameState.get(server);
        if (state.phase != GameState.Phase.RUNNING && state.phase != GameState.Phase.PAUSED) return;
        state.phase = paused ? GameState.Phase.PAUSED : GameState.Phase.RUNNING;
        state.markDirty();
        broadcast(server, say(paused ? "Pause. Tout est gelé." : "Fin de la pause.", Formatting.GRAY));
    }

    /** Les Backrooms se referment : ceux encore dedans sont perdus, puis on annonce les titres. */
    public static void close(MinecraftServer server) {
        GameState state = GameState.get(server);
        state.phase = GameState.Phase.CLOSED;
        state.ticksLeft = 0;
        for (PlayerRecord r : state.players.values()) {
            if (r.squad == null || r.dead || r.exited) continue;
            if (r.caged) { r.caged = false; r.dead = true; } else r.lost = true;
            ServerPlayerEntity p = online(server, r.id);
            if (p != null) p.changeGameMode(GameMode.SPECTATOR);
        }
        state.markDirty();
        if (closingBar != null) closingBar.clearPlayers();
        broadcast(server, say("Les Backrooms se sont refermées.", Formatting.DARK_RED));
        announceTitles(server, state);
        exportResults(server, state);
        Traits.reset(server);
        // Après les titres, tout le monde revient au lobby pour la prochaine partie.
        Scheduler.later(15 * 20, srv -> {
            // Seulement si aucune nouvelle partie n'a été lancée entre-temps.
            if (GameState.get(srv).phase != GameState.Phase.CLOSED) return;
            for (ServerPlayerEntity p : srv.getPlayerManager().getPlayerList()) sendToLobby(p);
        });
    }

    // ------------------------------------------------------------------ tick

    public static void tick(MinecraftServer server) {
        GameState state = GameState.get(server);
        if (state.phase != GameState.Phase.RUNNING) return;
        state.ticksLeft--;
        if (state.ticksLeft % 20 == 0) state.markDirty();
        for (int minutes : WARNINGS_MIN) {
            if (state.ticksLeft == (long) minutes * TICKS_PER_MINUTE) {
                broadcast(server, say("Les Backrooms se referment dans " + minutes + (minutes > 1 ? " minutes." : " minute."), Formatting.GOLD));
            }
        }
        // Barre de fermeture seulement dans les dix dernières minutes : pas de chrono permanent.
        if (state.ticksLeft <= 10L * TICKS_PER_MINUTE) {
            if (closingBar == null) closingBar = new ServerBossBar(Text.literal("Les Backrooms se referment").formatted(Formatting.YELLOW), BossBar.Color.YELLOW, BossBar.Style.NOTCHED_10);
            closingBar.setPercent(Math.max(0f, state.ticksLeft / (10f * TICKS_PER_MINUTE)));
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) closingBar.addPlayer(p);
        }
        long now = server.getOverworld().getTime();
        if (now % 20 == 0) {
            Traits.tick(server, state);
            Flashlight.tick(server, state);
            Scares.tick(server, state);
        }
        if (now % 20 == 0) {
            for (PlayerRecord r : state.players.values()) {
                ServerPlayerEntity p = online(server, r.id);
                if (r.markedUntil != 0 && now >= r.markedUntil) {
                    r.markedUntil = 0;
                    if (p != null) p.sendMessage(say("Vous n'êtes plus marqué.", Formatting.GRAY), false);
                }
                if (r.caged) {
                    long left = r.cagedUntil - now;
                    if (left <= 0) {
                        r.caged = false;
                        r.dead = true;
                        GameState.Spot spot = state.cages.remove(r.id);
                        if (spot != null) {
                            ServerWorld cw = Levels.world(server, spot.world());
                            if (cw != null) Cages.clear(cw, spot.pos());
                        }
                        if (p != null) p.changeGameMode(GameMode.SPECTATOR);
                        broadcast(server, say("Personne n'est venu chercher " + r.name + ". Il reste dans les Backrooms pour toujours.", Formatting.DARK_GRAY));
                    } else if (p != null) {
                        p.sendMessage(Text.literal("Dans la cage. Encore " + (left / 20) + " s pour qu'on vienne vous chercher").formatted(Formatting.RED), true);
                    }
                }
            }
        }
        if (state.ticksLeft <= 0) close(server);
    }

    // ------------------------------------------------------------------ morts, cage et marquage

    private static boolean isSkinwalker(Entity entity) {
        if (entity == null) return false;
        Identifier id = Registries.ENTITY_TYPE.getId(entity.getType());
        return id.getNamespace().equals("spb-revamped") && id.getPath().replace("_", "").contains("skinwalker");
    }

    /**
     * Appelé avant la mort. Renvoie false pour l'annuler : un joueur pris par le Skinwalker part dans la cage
     * au lieu de mourir, si la régie a posé une cage.
     */
    public static boolean allowDeath(ServerPlayerEntity player, DamageSource source) {
        MinecraftServer server = player.getServer();
        if (server == null) return true;
        GameState state = GameState.get(server);
        if (state.phase != GameState.Phase.RUNNING) return true;
        PlayerRecord r = state.players.get(player.getUuid());
        if (r == null || r.squad == null || !r.inGame()) return true;
        Entity attacker = source.getAttacker();
        if (!isSkinwalker(attacker)) return true;
        // Le Skinwalker croit avoir eu sa proie et repart, comme dans le mod d'origine.
        if (attacker.getWorld() instanceof ServerWorld world) attacker.onKilledOther(world, player);
        return !capture(player, "Le Skinwalker");
    }

    /**
     * Le joueur est pris : on construit une cage plus loin dans le même niveau et on l'y enferme. Les autres ont
     * cinq minutes pour venir ouvrir le verrou. Renvoie false si aucune cage n'a pu être construite.
     */
    public static boolean capture(ServerPlayerEntity player, String by) {
        MinecraftServer server = player.getServer();
        if (server == null) return false;
        GameState state = GameState.get(server);
        PlayerRecord r = state.record(player.getUuid(), player.getName().getString());
        ServerWorld world = (ServerWorld) player.getWorld();
        BlockPos cell;
        GameState.Spot lock;
        BlockPos[] built = Cages.build(world, player.getBlockPos(), world.getRandom());
        if (built != null) {
            cell = built[0];
            lock = new GameState.Spot(Levels.id(world), built[1]);
        } else if (state.cagePos != null) {
            world = server.getWorld(RegistryKey.of(RegistryKeys.WORLD, new Identifier(state.cageWorld)));
            if (world == null) return false;
            cell = state.cagePos;
            lock = null;
        } else {
            return false;
        }
        player.setHealth(player.getMaxHealth());
        player.clearStatusEffects();
        player.extinguish();
        r.caged = true;
        r.cagedUntil = server.getOverworld().getTime() + CAGE_TICKS;
        if (lock != null) state.cages.put(player.getUuid(), lock);
        state.markDirty();
        player.teleport(world, cell.getX() + 0.5, cell.getY(), cell.getZ() + 0.5, player.getYaw(), player.getPitch());
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 200, 0, false, false, false));
        player.sendMessage(say(by + " vous a pris. Votre escouade a cinq minutes pour venir ouvrir votre cage.", Formatting.RED), false);
        broadcast(server, say(by + " a pris " + player.getName().getString() + ". Sa cage s'ouvre de l'extérieur, le talkie entend ses appels.", Formatting.DARK_RED));
        return true;
    }

    /** Passage au Level 1 par une porte du Level 0. */
    public static void toLevel1(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        ServerWorld level1 = Levels.world(server, Levels.LEVEL1);
        if (level1 == null) return;
        BlockPos center = BlockPos.ofFloored(com.sp.init.BackroomsLevels.LEVEL1_BACKROOMS_LEVEL.getSpawnPos());
        BlockPos spot = Levels.ring(level1, center, 4, 30, level1.getRandom());
        if (spot == null) spot = Levels.findFloor(level1, center.getX(), center.getZ(), 20);
        if (spot == null) spot = center;
        player.teleport(level1, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, player.getYaw(), player.getPitch());
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 60, 0, false, false, false));
        player.sendMessage(say("Level 1. Rallumez un boîtier électrique pour ouvrir une porte de sortie.", Formatting.YELLOW), false);
        broadcast(server, say(player.getName().getString() + " est passé au Level 1.", Formatting.GOLD));
    }

    /** Un joueur ouvre le verrou d'une cage : ceux qui y sont enfermés sont libérés à côté de lui. */
    public static int openCage(ServerPlayerEntity rescuer, BlockPos lockPos) {
        MinecraftServer server = rescuer.getServer();
        if (server == null) return 0;
        GameState state = GameState.get(server);
        PlayerRecord me = state.players.get(rescuer.getUuid());
        if (me != null && me.caged) return 0;
        String world = Levels.id(rescuer.getWorld());
        int freed = 0;
        for (PlayerRecord r : state.players.values()) {
            if (!r.caged) continue;
            GameState.Spot spot = state.cages.get(r.id);
            // Une cage construite sur place ne s'ouvre qu'à son propre verrou ; l'ancienne cage fixe, à n'importe quel verrou.
            if (spot != null && (!spot.world().equals(world) || !spot.pos().equals(lockPos))) continue;
            r.caged = false;
            r.cagedUntil = 0;
            if (spot != null) {
                Cages.clear((ServerWorld) rescuer.getWorld(), spot.pos());
                state.cages.remove(r.id);
            }
            freed++;
            ServerPlayerEntity p = online(server, r.id);
            if (p != null) {
                p.teleport((ServerWorld) rescuer.getWorld(), rescuer.getX(), rescuer.getY(), rescuer.getZ(), p.getYaw(), p.getPitch());
                p.sendMessage(say(rescuer.getName().getString() + " est venu te chercher.", Formatting.GREEN), false);
            }
        }
        if (freed > 0) {
            PlayerRecord rec = state.record(rescuer.getUuid(), rescuer.getName().getString());
            rec.rescuedSomeone = true;
            rec.hero = true;
            state.markDirty();
            broadcast(server, say(rescuer.getName().getString() + " a ouvert la cage du Skinwalker.", Formatting.GREEN));
        }
        return freed;
    }

    public static void onDeath(ServerPlayerEntity player, DamageSource source) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        GameState state = GameState.get(server);
        if (state.phase == GameState.Phase.LOBBY) return;
        PlayerRecord r = state.players.get(player.getUuid());
        if (r == null || r.squad == null || !r.inGame()) return;
        r.dead = true;
        if (source.getAttacker() instanceof ServerPlayerEntity killer && killer != player) {
            PlayerRecord k = state.record(killer.getUuid(), killer.getName().getString());
            k.killedSomeone = true;
            if (k.squad != null && k.squad.equals(r.squad)) k.betrayedAlly = true;
            Traits.onKill(killer);
            if (state.traits.get(killer.getUuid()) == Trait.TUEUR || !state.config.markKillers) {
                broadcast(server, say("Quelqu'un vient d'être tué. Personne n'a rien vu.", Formatting.RED));
            } else {
                k.markedUntil = server.getOverworld().getTime() + MARK_TICKS;
                killer.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, MARK_TICKS, 0, false, false, true));
                killer.sendMessage(say("Vous êtes marqué pendant dix minutes. Tout le monde vous voit à travers les murs.", Formatting.RED), false);
                broadcast(server, say("Quelqu'un vient d'être tué. Le tueur est marqué.", Formatting.RED));
            }
        } else {
            broadcast(server, say(player.getName().getString() + " n'a pas survécu.", Formatting.DARK_GRAY));
        }
        state.markDirty();
    }

    /** Une seule vie : un joueur mort revient en spectateur. */
    public static void onRespawn(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        PlayerRecord r = GameState.get(server).players.get(player.getUuid());
        if (r != null && (r.dead || r.lost)) {
            player.changeGameMode(GameMode.SPECTATOR);
            player.sendMessage(say("Vous êtes un fantôme. Vous suivez la fin de la partie sans pouvoir agir.", Formatting.GRAY), false);
        }
    }

    /** À la reconnexion : un fantôme reste fantôme, un tueur marqué reste marqué. */
    public static void onJoin(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        GameState state = GameState.get(server);
        PlayerRecord r = state.players.get(player.getUuid());
        boolean running = state.phase == GameState.Phase.RUNNING || state.phase == GameState.Phase.PAUSED;
        Lobby.sendTab(player);
        if (!running) {
            sendToLobby(player);
            if (r == null) return;
        }
        if (r == null) {
            // Arrivé en pleine partie sans escouade : il regarde.
            player.changeGameMode(GameMode.SPECTATOR);
            return;
        }
        r.name = player.getName().getString();
        fr.takuma.backrooms.net.Net.role(player, running ? r.role : null);
        if (state.phase != GameState.Phase.LOBBY && (r.dead || r.lost)) player.changeGameMode(GameMode.SPECTATOR);
        // Parti pendant la chute, avant d'arriver au Level 0 : il rejoint directement son escouade.
        BlockPos late = Descent.lateSpot(player.getUuid());
        ServerWorld lateWorld = Levels.world(server, Levels.LEVEL0);
        if (late != null && lateWorld != null && r.inGame()) {
            SpbBridge.setCutscene(player, false);
            Descent.arrive(player, lateWorld, late);
        } else if (running && r.squad != null && r.inGame() && !Descent.running()
                && player.getWorld().getRegistryKey() == net.minecraft.world.World.OVERWORLD) {
            Squad squad = state.squads.get(r.squad);
            ServerWorld level0 = Levels.world(server, Levels.LEVEL0);
            if (squad != null && squad.drop != null && level0 != null) {
                BlockPos spot = Levels.findFloor(level0, squad.drop.getX(), squad.drop.getZ(), 6);
                Descent.arrive(player, level0, spot != null ? spot : squad.drop);
            }
        }
        long left = r.markedUntil - server.getOverworld().getTime();
        if (left > 0) player.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, (int) left, 0, false, false, true));
    }

    /** Le lobby, en attendant la partie : aventure, soigné, rassasié. */
    public static void sendToLobby(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        GameState.Spot lobby = GameState.get(server).lobby;
        if (lobby == null) return;
        ServerWorld world = Levels.world(server, lobby.world());
        if (world == null) return;
        if (!player.hasPermissionLevel(2)) player.changeGameMode(GameMode.ADVENTURE);
        SpbBridge.setNoClip(player, false); // une chute interrompue (serveur arrêté, déconnexion) ne doit pas continuer au lobby
        SpbBridge.setFlashLight(player, false);
        player.fallDistance = 0;
        // Au lobby, on n'a que les objets du lobby : rien de la partie d'avant.
        player.getInventory().clear();
        player.clearStatusEffects();
        player.setHealth(player.getMaxHealth());
        player.getHungerManager().setFoodLevel(20);
        player.teleport(world, lobby.pos().getX() + 0.5, lobby.pos().getY(), lobby.pos().getZ() + 0.5, 180f, 0f);
        fr.takuma.backrooms.menu.Menus.giveLobbyItems(player);
        fr.takuma.backrooms.net.Net.role(player, null);
    }

    // ------------------------------------------------------------------ sortie

    public static void markExited(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        GameState state = GameState.get(server);
        PlayerRecord r = state.record(player.getUuid(), player.getName().getString());
        if (r.exited) return;
        r.exited = true;
        r.exitRank = ++state.exitCount;
        state.markDirty();
        ServerWorld world = server.getOverworld();
        BlockPos pos = world.getSpawnPos();
        if (state.exitPos != null && state.exitWorld != null) {
            ServerWorld target = server.getWorld(RegistryKey.of(RegistryKeys.WORLD, new Identifier(state.exitWorld)));
            if (target != null) { world = target; pos = state.exitPos; }
        }
        player.teleport(world, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYaw(), player.getPitch());
        player.changeGameMode(GameMode.ADVENTURE);
        player.removeStatusEffect(StatusEffects.GLOWING);
        broadcast(server, say(player.getName().getString() + " est sorti des Backrooms.", Formatting.GREEN));
        player.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.MASTER, 1f, 1f);
    }

    // ------------------------------------------------------------------ titres

    public static List<String> titles(GameState state, PlayerRecord r) {
        List<String> t = new ArrayList<>();
        if (r.exited) {
            t.add("Survivant");
            Squad squad = r.squad == null ? null : state.squads.get(r.squad);
            if (squad != null && squad.members.size() >= 2 && squad.members.stream().allMatch(id -> state.players.containsKey(id) && state.players.get(id).exited)) t.add("Escouade complète");
            if (r.exitRank == state.exitCount && state.exitCount > 0) t.add("Dernier debout");
        }
        if (r.betrayedAlly) t.add("Traître");
        if (r.hero) t.add("Héros");
        if (r.dead) t.add("Fantôme");
        if (r.lost) t.add("Perdu");
        return t;
    }

    private static void announceTitles(MinecraftServer server, GameState state) {
        broadcast(server, Text.literal("§f§m-------------§r §6Titres de la partie §r§f§m-------------"));
        for (PlayerRecord r : state.players.values()) {
            if (r.squad == null) continue;
            List<String> t = titles(state, r);
            broadcast(server, Text.literal(r.name + " : ").formatted(Formatting.WHITE).append(Text.literal(t.isEmpty() ? "—" : String.join(", ", t)).formatted(Formatting.YELLOW)));
        }
    }

    /** Résultats en JSON dans le dossier du monde, pour le Hall of fame du portail Takuma. */
    private static void exportResults(MinecraftServer server, GameState state) {
        JsonObject root = new JsonObject();
        root.addProperty("event", "Backrooms");
        root.addProperty("date", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        JsonArray players = new JsonArray();
        for (PlayerRecord r : state.players.values()) {
            if (r.squad == null) continue;
            JsonObject p = new JsonObject();
            p.addProperty("pseudo", r.name);
            p.addProperty("escouade", state.squads.containsKey(r.squad) ? state.squads.get(r.squad).name : r.squad);
            p.addProperty("role", r.role == null ? null : r.role.label);
            p.addProperty("ordreSortie", r.exitRank);
            JsonArray t = new JsonArray();
            titles(state, r).forEach(t::add);
            p.add("titres", t);
            players.add(p);
        }
        root.add("joueurs", players);
        try {
            Path dir = server.getSavePath(WorldSavePath.ROOT).resolve("takuma-backrooms");
            Files.createDirectories(dir);
            Path file = dir.resolve("resultats-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm")) + ".json");
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(root));
            TakumaBackrooms.LOGGER.info("Résultats de la partie enregistrés dans {}", file);
        } catch (IOException e) {
            TakumaBackrooms.LOGGER.error("Impossible d'enregistrer les résultats", e);
        }
    }
}
