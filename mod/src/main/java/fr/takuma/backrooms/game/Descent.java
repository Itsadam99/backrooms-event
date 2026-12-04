package fr.takuma.backrooms.game;

import fr.takuma.backrooms.TakumaBackrooms;
import fr.takuma.backrooms.net.Net;
import fr.takuma.backrooms.tournage.Plateau;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Le départ d'une partie, côté serveur. Chaque joueur reçoit la cinématique du tournage (vue du caméraman, qui
 * recule et passe à travers le sol). Pendant son écran noir, le serveur pose chacun à la place de son escouade au
 * Level 0 ; la cinématique enchaîne alors sur la chute à travers le plafond et le réveil. À la fin, la partie
 * démarre ({@code after}). Les temps viennent de plateau.json, comme la cinématique.
 */
public final class Descent {
    private static final Map<UUID, BlockPos> FALLING = new LinkedHashMap<>();
    /** Déconnectés pendant le départ : posés à leur place quand ils reviennent. */
    private static final Map<UUID, BlockPos> LATE = new LinkedHashMap<>();
    private static int age = -1, teleportAt, landAt;
    private static Runnable then;

    private Descent() {}

    /** Un départ est-il en cours ? */
    public static boolean running() {
        return age >= 0;
    }

    /** Ce joueur fait-il partie du départ en cours ? */
    public static boolean holds(UUID id) {
        return age >= 0 && FALLING.containsKey(id);
    }

    /** Lance la cinématique pour tout le monde, puis le passage au Level 0 de ces joueurs. */
    public static void begin(MinecraftServer server, Map<UUID, BlockPos> spots, Runnable after) {
        Plateau p = Plateau.get();
        FALLING.clear();
        LATE.clear();
        FALLING.putAll(spots);
        then = after;
        age = 0;
        teleportAt = (int) Math.round(p.teleportAt * 20);
        landAt = (int) Math.round(p.total() * 20) + 6;
        for (ServerPlayerEntity pl : server.getPlayerManager().getPlayerList()) {
            SpbBridge.setNoClip(pl, false);
            Net.intro(pl, false);
        }
    }

    /** Appelé à chaque tick serveur. */
    public static void tick(MinecraftServer server) {
        if (age < 0) return;
        age++;
        if (age == teleportAt) {
            ServerWorld level0 = Levels.world(server, Levels.LEVEL0);
            for (var e : FALLING.entrySet()) {
                ServerPlayerEntity pl = server.getPlayerManager().getPlayer(e.getKey());
                if (pl == null) LATE.put(e.getKey(), e.getValue());
                else if (level0 != null) arrive(pl, level0, e.getValue());
            }
        }
        if (age >= landAt) {
            FALLING.clear();
            age = -1;
            Runnable r = then;
            then = null;
            if (r != null) r.run();
        }
    }

    /** Un joueur parti pendant le départ revient : sa place au Level 0, ou null. */
    public static BlockPos lateSpot(UUID id) {
        return LATE.remove(id);
    }

    /** Pose le joueur à sa place au Level 0. */
    public static void arrive(ServerPlayerEntity p, ServerWorld level0, BlockPos spot) {
        SpbBridge.setNoClip(p, false);
        p.stopRiding();
        p.setVelocity(Vec3d.ZERO);
        p.fallDistance = 0;
        p.teleport(level0, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, p.getYaw(), 0);
        p.fallDistance = 0;
        TakumaBackrooms.LOGGER.info("Arrivée de {} au Level 0 en {}", p.getName().getString(), spot);
    }
}
