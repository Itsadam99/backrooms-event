package fr.takuma.backrooms.game;

import net.minecraft.entity.player.HungerManager;
import net.minecraft.network.packet.s2c.play.PlayerListHeaderS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Le lobby et tout ce qui se passe hors des Backrooms. On y est invincible, rassasié, sans lampe torche, et on
 * reste dans le village (une clôture l'entoure, et qui passe quand même est ramené à la cloche).
 */
public final class Lobby {
    private Lobby() {}

    /**
     * Ce joueur est-il à l'abri des dégâts ? Oui partout tant qu'aucune partie ne tourne (lobby, compte à rebours,
     * chute, pause, fin), et à la surface pendant une partie (sortis, spectateurs du lobby).
     */
    public static boolean isProtected(ServerPlayerEntity p) {
        MinecraftServer server = p.getServer();
        if (server == null) return false;
        GameState st = GameState.get(server);
        if (st.phase != GameState.Phase.RUNNING) return true;
        return surface(p.getWorld());
    }

    /** Hors des Backrooms : le monde normal ou le plateau de tournage. */
    public static boolean surface(World w) {
        return w.getRegistryKey() == World.OVERWORLD || w.getRegistryKey().getValue().toString().equals(fr.takuma.backrooms.tournage.Plateau.WORLD);
    }

    /** Attend-on au village (pas de partie, ou le départ n'a pas encore atterri) ? */
    private static boolean waiting(GameState st) {
        return st.phase == GameState.Phase.LOBBY || st.phase == GameState.Phase.CLOSED
                || (st.phase == GameState.Phase.PAUSED && !st.landed);
    }

    /** Toutes les demi-secondes. */
    public static void tick(MinecraftServer server) {
        if (server.getTicks() % 10 != 0) return;
        GameState st = GameState.get(server);
        Scares.setActive(st.phase == GameState.Phase.RUNNING);
        boolean waiting = waiting(st);
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!isProtected(p)) continue;
            HungerManager h = p.getHungerManager();
            if (h.getFoodLevel() < 20) h.setFoodLevel(20);
            if (h.getSaturationLevel() < 5f) h.setSaturationLevel(5f);
            boolean surface = surface(p.getWorld());
            if (surface && SpbBridge.isFlashLightOn(p)) SpbBridge.setFlashLight(p, false);
            if (waiting && surface && st.lobbyMin != null && !p.isCreative() && !p.isSpectator() && !Descent.holds(p.getUuid())) {
                double x = p.getX(), z = p.getZ();
                if (x < st.lobbyMin.getX() || x > st.lobbyMax.getX() + 1 || z < st.lobbyMin.getZ() || z > st.lobbyMax.getZ() + 1) {
                    BlockPos spawn = st.lobby != null ? st.lobby.pos() : server.getOverworld().getSpawnPos();
                    ServerWorld world = st.lobby != null && Levels.world(server, st.lobby.world()) != null ? Levels.world(server, st.lobby.world()) : server.getOverworld();
                    if (p.getWorld() != world) continue;
                    p.teleport(world, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, p.getYaw(), p.getPitch());
                    Msg.bar(p, "§eRestez dans le village, la partie part d'ici.");
                }
            }
        }
    }

    /** L'en-tête et le pied de la liste des joueurs (Tab). La liste elle-même reste vide : personne n'y apparaît. */
    public static void sendTab(ServerPlayerEntity p) {
        MutableText header = Text.literal("\n")
                .append(Text.literal("BACKROOMS").styled(s -> s.withColor(Msg.YELLOW).withBold(true)))
                .append(Text.literal("\n"))
                .append(Text.literal("un event Takuma").styled(s -> s.withColor(Msg.MUTED)))
                .append(Text.literal("\n"));
        MutableText footer = Text.literal("\n")
                .append(Text.literal("Sortez vivants, et ensemble.").styled(s -> s.withColor(Msg.TEXT)))
                .append(Text.literal("\n"))
                .append(Text.literal("Ici, personne ne sait qui est encore là.").styled(s -> s.withColor(Msg.MUTED).withItalic(true)))
                .append(Text.literal("\n"));
        p.networkHandler.sendPacket(new PlayerListHeaderS2CPacket(header, footer));
    }
}
