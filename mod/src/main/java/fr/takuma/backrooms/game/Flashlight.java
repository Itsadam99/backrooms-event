package fr.takuma.backrooms.game;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * La lampe torche du mod (touche à bascule) a maintenant une pile : environ huit minutes de lumière. Une pile
 * neuve la recharge. Pile vide : la lampe s'éteint et ne se rallume plus.
 */
public final class Flashlight {
    public static final int FULL = 8 * 60 * 20;
    private static final Map<UUID, Boolean> WAS_ON = new HashMap<>();

    private Flashlight() {}

    public static int percent(int battery) {
        return Math.round(100f * battery / FULL);
    }

    public static void refill(ServerPlayerEntity p) {
        if (p.getServer() == null) return;
        GameState state = GameState.get(p.getServer());
        state.record(p.getUuid(), p.getName().getString()).battery = FULL;
        state.markDirty();
    }

    private static boolean crossed(int before, int after, int mark) {
        return before > mark && after <= mark;
    }

    /** Chaque seconde, pendant la partie. */
    public static void tick(MinecraftServer server, GameState state) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            PlayerRecord r = state.players.get(p.getUuid());
            if (r == null || r.squad == null || !r.inGame() || p.getWorld().getRegistryKey() == World.OVERWORLD) continue;
            boolean on = SpbBridge.isFlashLightOn(p);
            boolean was = WAS_ON.getOrDefault(p.getUuid(), false);
            WAS_ON.put(p.getUuid(), on);
            if (!on) continue;
            if (r.battery <= 0) {
                SpbBridge.setFlashLight(p, false);
                Msg.bar(p, "§cLa pile est vide. Il faut une pile neuve pour rallumer la lampe.");
                continue;
            }
            int before = r.battery;
            r.battery = Math.max(0, r.battery - 20);
            if (!was) Msg.bar(p, "§fLampe allumée, pile à §e" + percent(r.battery) + " %");
            else if (crossed(before, r.battery, FULL / 4)) Msg.bar(p, "§eLa lampe faiblit, il reste un quart de la pile.");
            else if (crossed(before, r.battery, FULL / 10)) Msg.bar(p, "§6La lampe va bientôt s'éteindre.");
            if (r.battery == 0) {
                SpbBridge.setFlashLight(p, false);
                p.playSound(SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.PLAYERS, 0.6f, 0.6f);
                Msg.chat(p, "Votre lampe s'est éteinte. Il faut une pile neuve pour la rallumer.", Msg.ORANGE);
            }
        }
    }
}
