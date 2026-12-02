package fr.takuma.backrooms.game;

import fr.takuma.backrooms.item.KeyPieceItem;
import fr.takuma.backrooms.item.ModItems;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Ce qu'on donne aux joueurs : outils de rôle, fusibles, morceaux de clé. */
public final class Kits {
    private Kits() {}

    public static void giveRole(GameState state, ServerPlayerEntity p, Role role) {
        PlayerRecord r = state.record(p.getUuid(), p.getName().getString());
        r.role = role;
        p.getInventory().offerOrDrop(new ItemStack(ModItems.toolFor(role)));
        if (role == Role.ELECTRICIEN) p.getInventory().offerOrDrop(new ItemStack(ModItems.FUSE, 2));
        Announce.role(p, role);
        fr.takuma.backrooms.net.Net.role(p, role);
    }

    /** Ce que tout le monde reçoit en arrivant : de quoi manger, des piles pour la lampe. La régie garde son comparateur. */
    public static void common(ServerPlayerEntity p) {
        p.getInventory().offerOrDrop(new ItemStack(net.minecraft.item.Items.COOKED_BEEF, 32));
        p.getInventory().offerOrDrop(new ItemStack(ModItems.BATTERY, 2));
        Flashlight.refill(p);
        if (p.hasPermissionLevel(2)) fr.takuma.backrooms.menu.Menus.giveConfigItem(p);
    }

    /** Les quatre rôles répartis au hasard dans chaque escouade. */
    public static int autoRoles(MinecraftServer server, GameState state) {
        int count = 0;
        for (Squad squad : state.squads.values()) {
            List<ServerPlayerEntity> online = new ArrayList<>();
            for (UUID id : squad.members) {
                ServerPlayerEntity p = GameManager.online(server, id);
                if (p != null) online.add(p);
            }
            Collections.shuffle(online);
            List<Role> left = new ArrayList<>();
            while (left.size() < online.size()) left.addAll(List.of(Role.values()));
            Collections.shuffle(left);
            List<ServerPlayerEntity> rest = new ArrayList<>();
            if (state.config.rolesByChoice) {
                for (ServerPlayerEntity p : online) {
                    Role wish = state.chosenRole.get(p.getUuid());
                    if (wish != null && left.remove(wish)) { giveRole(state, p, wish); count++; }
                    else rest.add(p);
                }
            } else {
                rest.addAll(online);
            }
            for (ServerPlayerEntity p : rest) {
                giveRole(state, p, left.remove(0));
                count++;
            }
        }
        return count;
    }

    /** Les cinq morceaux de chaque escouade partent chez les autres escouades : personne ne commence avec sa clé. */
    public static int distributeKeys(MinecraftServer server, GameState state) {
        int given = 0;
        boolean solo = state.squads.size() < 2;
        for (Squad squad : state.squads.values()) {
            List<ServerPlayerEntity> holders = new ArrayList<>();
            for (Squad other : state.squads.values()) {
                if (other == squad && !solo) continue;
                for (UUID id : other.members) {
                    ServerPlayerEntity p = GameManager.online(server, id);
                    if (p != null) holders.add(p);
                }
            }
            if (holders.isEmpty()) continue;
            Collections.shuffle(holders);
            for (int i = 1; i <= KeyPieceItem.PIECES; i++) {
                holders.get((i - 1) % holders.size()).getInventory().offerOrDrop(KeyPieceItem.create(squad, i));
                given++;
            }
        }
        return given;
    }
}
