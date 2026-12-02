package fr.takuma.backrooms.game;

import com.sp.SPBRevamped;
import com.sp.init.ModSounds;
import fr.takuma.backrooms.TakumaBackrooms;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * La chute dans les Backrooms, comme dans le mod, mais réglée au tick près et pour tout le monde en même temps.
 * <ol>
 * <li>La caméra tremble, on s'enfonce dans le sol du village (le passe-muraille du mod) et ça grésille.</li>
 * <li>Arrivée au centre du Level 0, là où le mod joue sa cinématique : écran noir, la caméra tombe du plafond,
 * puis on se réveille au sol. C'est le jeu de chaque joueur qui la joue, et qui prévient quand elle est finie.</li>
 * <li>Pendant le fondu au noir de la fin, chacun est posé à la place de son escouade.</li>
 * </ol>
 * On ne passe pas par /casttothebackrooms : ses minuteries tournent en temps réel, hors des ticks du serveur, et
 * son arrivée à lui vide l'inventaire. Ici le mod ne fournit que les effets.
 */
public final class Descent {
    /** Temps passé à s'enfoncer dans le sol. Le mod, lui, téléporte au bout de 40 ticks dans un mur : on le retient. */
    public static final int SINK_TICKS = 36;
    /** Garde-fou si un jeu ne prévient jamais la fin de la cinématique (elle dure environ 15 secondes). */
    private static final int CUTSCENE_MAX = 32 * 20;
    /** Le point d'arrivée de la cinématique du mod, au centre du Level 0. */
    private static final Vec3d CUTSCENE_SPOT = new Vec3d(1.5, 22, 1.5);

    private static final Map<UUID, BlockPos> FALLING = new LinkedHashMap<>();
    private static final Set<UUID> WATCHING = new HashSet<>();
    /** Déconnectés pendant la chute : posés à leur place quand ils reviennent. */
    private static final Map<UUID, BlockPos> LATE = new LinkedHashMap<>();
    private static int age = -1;
    private static Runnable then;

    private Descent() {}

    /** Une chute est-elle en cours ? */
    public static boolean running() {
        return age >= 0;
    }

    /** Ce joueur est-il en train de tomber (ou de regarder la cinématique) ? */
    public static boolean holds(UUID id) {
        return age >= 0 && FALLING.containsKey(id);
    }

    /** Lance la chute de ces joueurs vers leur place au Level 0. {@code after} part quand tout le monde est arrivé. */
    public static void begin(MinecraftServer server, Map<UUID, BlockPos> spots, Runnable after) {
        FALLING.clear();
        WATCHING.clear();
        LATE.clear();
        FALLING.putAll(spots);
        then = after;
        age = 0;
        for (UUID id : spots.keySet()) {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
            if (p == null) continue;
            p.stopRiding();
            try {
                SPBRevamped.sendCameraShakePacket(p, 1.5, 2.5);
                SPBRevamped.sendPersonalPlaySoundPacket(p, ModSounds.NO_ESCAPE, 1f, 1f);
            } catch (Throwable t) {
                TakumaBackrooms.LOGGER.warn("Effets de chute du mod indisponibles", t);
            }
            SpbBridge.setNoClip(p, true);
        }
    }

    /** Appelé à chaque tick serveur. */
    public static void tick(MinecraftServer server) {
        if (age < 0) return;
        age++;
        ServerWorld level0 = Levels.world(server, Levels.LEVEL0);
        if (age < SINK_TICKS) {
            for (UUID id : FALLING.keySet()) {
                ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
                if (p != null) SpbBridge.holdSuffocation(p, 20);
            }
            return;
        }
        if (age == SINK_TICKS) {
            // Tout le monde au centre du Level 0, et la cinématique du mod démarre chez chacun.
            for (UUID id : FALLING.keySet()) {
                ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
                if (p == null || level0 == null) continue;
                place(p, level0, CUTSCENE_SPOT);
                SpbBridge.setCutscene(p, true);
                WATCHING.add(id);
            }
            return;
        }
        // La cinématique est finie chez ce joueur (ou il ne l'a jamais reçue) : il rejoint son escouade.
        boolean timeout = age >= SINK_TICKS + CUTSCENE_MAX;
        for (var it = FALLING.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(e.getKey());
            if (p == null) continue;
            boolean watching = WATCHING.contains(e.getKey()) && SpbBridge.isDoingCutscene(p);
            if (watching && !timeout) continue;
            if (watching) SpbBridge.setCutscene(p, false);
            if (level0 != null) arrive(p, level0, e.getValue());
            WATCHING.remove(e.getKey());
            it.remove();
        }
        if (FALLING.isEmpty() || timeout) {
            LATE.putAll(FALLING); // encore déconnectés
            FALLING.clear();
            WATCHING.clear();
            age = -1;
            Runnable r = then;
            then = null;
            if (r != null) r.run();
        }
    }

    /** Un joueur parti pendant la chute revient : sa place au Level 0, ou null. */
    public static BlockPos lateSpot(UUID id) {
        return LATE.remove(id);
    }

    private static void place(ServerPlayerEntity p, ServerWorld world, Vec3d pos) {
        SpbBridge.setNoClip(p, false);
        p.stopRiding();
        p.setVelocity(Vec3d.ZERO);
        p.fallDistance = 0;
        p.teleport(world, pos.x, pos.y, pos.z, p.getYaw(), 0);
        p.fallDistance = 0;
    }

    /** Pose le joueur à sa place au Level 0, passe-muraille coupé. */
    public static void arrive(ServerPlayerEntity p, ServerWorld level0, BlockPos spot) {
        place(p, level0, new Vec3d(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5));
        TakumaBackrooms.LOGGER.info("Arrivée de {} au Level 0 en {}", p.getName().getString(), spot);
    }
}
