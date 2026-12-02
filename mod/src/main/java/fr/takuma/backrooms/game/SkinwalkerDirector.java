package fr.takuma.backrooms.game;

import fr.takuma.backrooms.TakumaBackrooms;
import fr.takuma.backrooms.item.ModItems;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Le Skinwalker, comme dans le mod d'origine : à un moment quelconque, il prend en silence la place d'un joueur
 * isolé (même endroit, même regard, même peau). La victime se retrouve en prison, muette au vocal, avec un objet
 * pour voir par ses yeux. Déguisé, le Skinwalker n'attaque personne et répète ce que sa victime a dit. Puis il
 * déraille, se transforme, et seulement là il attaque. À la transformation, la victime revient là où elle a été prise.
 */
public final class SkinwalkerDirector {
    private static final Identifier SKINWALKER = new Identifier("spb-revamped", "skin_walker");
    private static final long DISGUISE = Long.getLong("takuma.skin.disguise", 150L) * 20L;   // temps déguisé
    private static final long MONSTER = 3L * GameManager.TICKS_PER_MINUTE;                    // temps transformé

    private static final class Takeover {
        final UUID victim, walker;
        final String world;
        final BlockPos takenAt;
        final long revealAt;
        boolean watching, revealed;
        long endAt;

        Takeover(UUID victim, UUID walker, String world, BlockPos takenAt, long revealAt) {
            this.victim = victim; this.walker = walker; this.world = world; this.takenAt = takenAt; this.revealAt = revealAt;
        }
    }

    private static final Map<UUID, Takeover> TAKEN = new HashMap<>(); // victime → prise de place

    private SkinwalkerDirector() {}

    public static boolean isTaken(UUID player) {
        return TAKEN.containsKey(player);
    }

    // ------------------------------------------------------------------ tick

    public static void tick(MinecraftServer server) {
        GameState state = GameState.get(server);
        if (state.phase != GameState.Phase.RUNNING) {
            if (!TAKEN.isEmpty()) releaseAll(server);
            return;
        }
        long now = server.getOverworld().getTime();
        tickTakeovers(server, now);
        if (now % 20 != 0) return;
        for (Map.Entry<String, Long> e : state.nextSkinwalker.entrySet()) {
            if (now < e.getValue()) continue;
            if (TAKEN.values().stream().anyMatch(t -> squadOf(state, t.victim).equals(e.getKey()))) continue;
            ServerPlayerEntity target = pickTarget(server, state, e.getKey());
            Random r = server.getOverworld().getRandom();
            if (target == null || !takeOver(target)) {
                e.setValue(now + 30 * 20); // personne d'isolé, ou un Skinwalker déjà dans ce niveau : on réessaie
                continue;
            }
            int[] iv = state.config.skinwalkerInterval();
            e.setValue(now + (iv[0] + r.nextInt(Math.max(1, iv[1] - iv[0]))) * (long) GameManager.TICKS_PER_MINUTE);
            state.markDirty();
        }
    }

    private static String squadOf(GameState state, UUID player) {
        PlayerRecord r = state.players.get(player);
        return r == null || r.squad == null ? "" : r.squad;
    }

    /** Un membre de l'escouade, dans les Backrooms, seul (le Bavard est repéré même accompagné de près). */
    private static ServerPlayerEntity pickTarget(MinecraftServer server, GameState state, String squadKey) {
        Squad squad = state.squads.get(squadKey);
        if (squad == null) return null;
        List<ServerPlayerEntity> candidates = new ArrayList<>();
        for (UUID id : squad.members) {
            PlayerRecord r = state.players.get(id);
            ServerPlayerEntity p = GameManager.online(server, id);
            if (r == null || p == null || !r.inGame() || TAKEN.containsKey(id) || !Levels.isBackrooms(p.getWorld())) continue;
            double iso = Traits.isolation(state, id);
            boolean alone = p.getWorld().getPlayers().stream().noneMatch(o -> o != p && o.squaredDistanceTo(p) < iso * iso
                    && state.players.containsKey(o.getUuid()) && state.players.get(o.getUuid()).inGame());
            if (alone) candidates.add(p);
        }
        if (candidates.isEmpty()) return null;
        Collections.shuffle(candidates);
        return candidates.get(0);
    }

    /** La régie lance un Skinwalker tout de suite : sur un joueur isolé d'une escouade au hasard, sinon sur n'importe qui dans les Backrooms. */
    public static String huntRandom(MinecraftServer server) {
        GameState state = GameState.get(server);
        List<String> squads = new ArrayList<>(state.squads.keySet());
        Collections.shuffle(squads);
        for (String key : squads) {
            ServerPlayerEntity t = pickTarget(server, state, key);
            if (t != null && takeOver(t)) return t.getName().getString();
        }
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            PlayerRecord r = state.players.get(p.getUuid());
            if (r != null && r.inGame() && Levels.isBackrooms(p.getWorld()) && spawnFor(p)) return p.getName().getString();
        }
        return null;
    }

    // ------------------------------------------------------------------ prise de place

    /** Le Skinwalker prend la place du joueur. Renvoie false si ce niveau a déjà son Skinwalker. */
    public static boolean takeOver(ServerPlayerEntity victim) {
        ServerWorld world = (ServerWorld) victim.getWorld();
        if (SpbBridge.hasActive(world)) return false;
        EntityType<?> type = Registries.ENTITY_TYPE.get(SKINWALKER);
        if (!Registries.ENTITY_TYPE.getId(type).equals(SKINWALKER)) return false;
        Entity e = type.create(world);
        if (!(e instanceof MobEntity walker)) return false;
        walker.refreshPositionAndAngles(victim.getX(), victim.getY(), victim.getZ(), victim.getYaw(), victim.getPitch());
        walker.setVelocity(victim.getVelocity());
        walker.setPersistent();
        prime(walker, victim.getUuid(), victim.getBlockPos());
        world.spawnEntity(walker);
        SpbBridge.setActive(world, walker, victim.getUuid());
        // Muet au vocal dès maintenant (le mod coupe son micro), sans encore la caméra.
        SpbBridge.setCaptured(victim, false, false, true, null);

        long now = victim.getServer().getOverworld().getTime();
        BlockPos takenAt = victim.getBlockPos();
        TAKEN.put(victim.getUuid(), new Takeover(victim.getUuid(), walker.getUuid(), Levels.id(world), takenAt, now + DISGUISE));
        TakumaBackrooms.LOGGER.info("Le Skinwalker a pris la place de {} en {}", victim.getName().getString(), takenAt);
        sendToPrison(victim, world, takenAt);
        return true;
    }

    /**
     * La prison est construite dans le même niveau (le Skinwalker du mod disparaît si sa victime change de
     * dimension), au-dessus du plafond, à la verticale de l'endroit où elle a été prise.
     */
    private static void sendToPrison(ServerPlayerEntity victim, ServerWorld world, BlockPos takenAt) {
        BlockPos cell = new BlockPos(takenAt.getX(), Levels.floorY(world) + 40, takenAt.getZ());
        LobbyBuilder.ensurePrison(world, cell);
        victim.changeGameMode(GameMode.ADVENTURE);
        victim.teleport(world, cell.getX() + 0.5, cell.getY(), cell.getZ() + 0.5, 0f, 0f);
        victim.getInventory().offerOrDrop(new ItemStack(ModItems.SKINWALKER_EYES));
        victim.playSound(SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.MASTER, 0.6f, 0.5f);
        victim.sendMessage(Msg.of("Un Skinwalker a pris votre place.", 0xE0473C), false);
        victim.sendMessage(Msg.of("Il marche avec votre visage et parle avec votre voix. Vous êtes muet au vocal.", Msg.MUTED), false);
        victim.sendMessage(Msg.of("Vous reviendrez dans la partie dans environ " + (DISGUISE / 20) + " secondes.", Msg.MUTED), false);
        victim.sendMessage(Msg.of("Clic droit avec « Ses yeux » pour voir la scène par ses yeux. Vous ne pourrez plus bouger.", Msg.YELLOW), false);
    }

    /** L'objet « Ses yeux » : la caméra de la victime suit le Skinwalker, verrouillée, jusqu'à son retour. */
    public static void watch(ServerPlayerEntity victim) {
        Takeover t = TAKEN.get(victim.getUuid());
        if (t == null || t.revealed) {
            victim.sendMessage(Text.literal("Rien à voir.").formatted(Formatting.GRAY), true);
            return;
        }
        ServerWorld world = Levels.world(victim.getServer(), t.world);
        Entity walker = world == null ? null : world.getEntity(t.walker);
        if (walker == null) return;
        t.watching = true;
        SpbBridge.setCaptured(victim, true, true, true, GameMode.ADVENTURE);
        victim.changeGameMode(GameMode.SPECTATOR);
        victim.teleport(world, walker.getX(), walker.getY(), walker.getZ(), walker.getYaw(), walker.getPitch());
        victim.setCameraEntity(walker);
        victim.sendMessage(Text.literal("Vous voyez par ses yeux.").formatted(Formatting.DARK_RED), true);
    }

    private static void tickTakeovers(MinecraftServer server, long now) {
        for (Iterator<Takeover> it = TAKEN.values().iterator(); it.hasNext(); ) {
            Takeover t = it.next();
            ServerWorld world = Levels.world(server, t.world);
            Entity walker = world == null ? null : world.getEntity(t.walker);
            ServerPlayerEntity victim = GameManager.online(server, t.victim);
            boolean walkerGone = walker == null || !walker.isAlive();

            if (!t.revealed && (walkerGone || now >= t.revealAt)) {
                // Fin du déguisement : il se transforme (ou il est mort), la victime revient.
                t.revealed = true;
                t.endAt = now + MONSTER;
                if (!walkerGone) SpbBridge.beginReveal(walker);
                // On coupe le lien côté mod : sinon sa séquence de libération reprendrait la victime.
                if (world != null) SpbBridge.clearTarget(world);
                if (victim != null) release(victim, t, world, walkerGone);
                TakumaBackrooms.LOGGER.info("Skinwalker de {} : {}", t.victim, walkerGone ? "abattu" : "transformation");
            }
            if (t.revealed && (walkerGone || now >= t.endAt)) {
                if (!walkerGone) walker.discard();
                if (world != null) SpbBridge.setActive(world, null, SpbBridge.NULL_UUID);
                it.remove();
                continue;
            }
            // Caméra verrouillée tant qu'elle regarde.
            if (!t.revealed && t.watching && victim != null && !walkerGone && now % 10 == 0) {
                if (victim.getWorld() != world) victim.teleport(world, walker.getX(), walker.getY(), walker.getZ(), walker.getYaw(), walker.getPitch());
                if (victim.getCameraEntity() != walker) victim.setCameraEntity(walker);
                if (victim.interactionManager.getGameMode() != GameMode.SPECTATOR) victim.changeGameMode(GameMode.SPECTATOR);
            }
            if (!t.revealed && victim != null && now % 20 == 0) {
                long left = Math.max(0, (t.revealAt - now) / 20);
                victim.sendMessage(Text.literal("Retour dans " + left + " s").formatted(Formatting.DARK_RED), true);
            }
        }
    }

    /** La victime revient là où elle a été prise, en aventure, avec sa voix. */
    private static void release(ServerPlayerEntity victim, Takeover t, ServerWorld world, boolean walkerKilled) {
        SpbBridge.setCaptured(victim, false, false, false, null);
        victim.setCameraEntity(victim);
        victim.changeGameMode(GameMode.ADVENTURE);
        var inv = victim.getInventory();
        for (int i = 0; i < inv.size(); i++) if (inv.getStack(i).isOf(ModItems.SKINWALKER_EYES)) inv.setStack(i, ItemStack.EMPTY);
        if (world != null) {
            BlockPos at = Levels.findFloor(world, t.takenAt.getX(), t.takenAt.getZ(), 6);
            if (at == null) at = t.takenAt;
            victim.teleport(world, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, victim.getYaw(), victim.getPitch());
        }
        victim.playSound(SoundEvents.AMBIENT_CAVE.value(), SoundCategory.MASTER, 1f, 0.6f);
        victim.sendMessage(Msg.of(walkerKilled
                ? "Quelqu'un a abattu le Skinwalker. Vous revenez."
                : "Il a perdu son masque. Vous revenez, et lui chasse maintenant.", Msg.RED), false);
    }

    private static void releaseAll(MinecraftServer server) {
        for (Takeover t : TAKEN.values()) {
            ServerWorld world = Levels.world(server, t.world);
            Entity walker = world == null ? null : world.getEntity(t.walker);
            if (walker != null) walker.discard();
            if (world != null) SpbBridge.setActive(world, null, SpbBridge.NULL_UUID);
            ServerPlayerEntity victim = GameManager.online(server, t.victim);
            if (victim != null) {
                SpbBridge.setCaptured(victim, false, false, false, null);
                victim.setCameraEntity(victim);
            }
        }
        TAKEN.clear();
    }

    /** Commande de test /bk skinwalker : il prend la place du joueur maintenant. */
    public static boolean spawnFor(ServerPlayerEntity target) {
        return takeOver(target);
    }

    /**
     * Le composant du Skinwalker s'attend à connaître sa cible (il la sauvegarde sans vérifier) : on la renseigne
     * avant de le faire apparaître. MethodHandles plutôt que la réflexion classique, qui chargerait tous les
     * champs de l'entité, dont un son réservé au client.
     */
    public static void prime(MobEntity mob, UUID target, BlockPos lastSeen) {
        try {
            var lookup = java.lang.invoke.MethodHandles.publicLookup();
            Class<?> compClass = Class.forName("com.sp.cca_stuff.SkinWalkerComponent");
            Object component = lookup.findGetter(mob.getClass(), "component", compClass).invoke(mob);
            if (component == null) return;
            lookup.findVirtual(compClass, "setTargetPlayerUUID", java.lang.invoke.MethodType.methodType(void.class, UUID.class)).invoke(component, target);
            lookup.findVirtual(compClass, "setLastKnownTargetLocation", java.lang.invoke.MethodType.methodType(void.class, BlockPos.class)).invoke(component, lastSeen);
        } catch (Throwable e) {
            TakumaBackrooms.LOGGER.warn("Impossible de renseigner la cible du Skinwalker", e);
        }
    }

    public static boolean isHunter(UUID entity) {
        return TAKEN.values().stream().anyMatch(t -> t.walker.equals(entity));
    }
}
