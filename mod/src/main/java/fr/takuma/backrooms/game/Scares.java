package fr.takuma.backrooms.game;

import com.sp.init.BackroomsLevels;
import com.sp.world.events.level0.Level0IntercomBasic;
import com.sp.world.levels.custom.Level0BackroomsLevel;
import fr.takuma.backrooms.TakumaBackrooms;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

/**
 * Les frissons du Level 0. Le mod y lance un événement au hasard toutes les 50 à 75 secondes (coupure, grésillement,
 * interphone, musique). Pendant une partie : un peu plus souvent, la musique plutôt que le simple grésillement
 * (voir Level0ScaresMixin), et la voix de l'interphone « Would you like to be my friend? » au moins une fois,
 * entre 5 et 9 minutes après l'arrivée.
 */
public final class Scares {
    private static boolean active;

    private Scares() {}

    /** Une partie tourne : les événements du Level 0 sont réglés pour faire peur. */
    public static boolean active() {
        return active;
    }

    static void setActive(boolean on) {
        active = on;
    }

    private static Level0BackroomsLevel level0() {
        return BackroomsLevels.LEVEL0_BACKROOMS_LEVEL instanceof Level0BackroomsLevel l ? l : null;
    }

    /** À l'arrivée au Level 0 : les interphones reprennent leur cycle depuis le début, et la voix est programmée. */
    public static void reset(MinecraftServer server, GameState state) {
        state.friendAt = server.getOverworld().getTime() + (5 + server.getOverworld().getRandom().nextInt(5)) * (long) GameManager.TICKS_PER_MINUTE;
        state.friendDone = false;
        state.markDirty();
        Level0BackroomsLevel l0 = level0();
        if (l0 != null) l0.setIntercomCount(0);
    }

    /** Chaque seconde. */
    public static void tick(MinecraftServer server, GameState state) {
        if (state.phase != GameState.Phase.RUNNING || state.friendDone || server.getOverworld().getTime() < state.friendAt) return;
        ServerWorld world = Levels.world(server, Levels.LEVEL0);
        Level0BackroomsLevel l0 = level0();
        if (world == null || l0 == null) { state.friendDone = true; return; }
        if (world.getPlayers().isEmpty()) { state.friendDone = true; return; } // plus personne au Level 0
        if (SpbBridge.activeEvent(world) != null) return; // on laisse finir l'événement en cours
        // Le mod ne joue cette voix qu'après trois annonces d'interphone : on le lui fait croire, le temps de la lancer.
        l0.setIntercomCount(3);
        Level0IntercomBasic event = new Level0IntercomBasic();
        event.init(world);
        l0.setIntercomCount(0);
        if (SpbBridge.startEvent(world, event)) {
            state.friendDone = true;
            state.markDirty();
            TakumaBackrooms.LOGGER.info("Interphone du Level 0 : la voix « friend » est lancée");
        }
    }
}
