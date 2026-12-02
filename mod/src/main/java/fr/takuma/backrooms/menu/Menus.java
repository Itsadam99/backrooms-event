package fr.takuma.backrooms.menu;

import fr.takuma.backrooms.game.GameConfig;
import fr.takuma.backrooms.game.GameStarter;
import fr.takuma.backrooms.game.GameState;
import fr.takuma.backrooms.game.Role;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Les menus du lobby, façon UHC : la configuration de la partie (régie), le choix d'escouade et le choix de rôle
 * (joueurs, si la régie les a mis « au choix »). On les ouvre avec les objets donnés au lobby.
 */
public final class Menus {
    public static final String TAG = "TakumaMenu";
    private static final DyeColor[] COLORS = {DyeColor.RED, DyeColor.BLUE, DyeColor.LIME, DyeColor.YELLOW, DyeColor.PURPLE, DyeColor.ORANGE,
            DyeColor.CYAN, DyeColor.PINK, DyeColor.WHITE, DyeColor.MAGENTA, DyeColor.LIGHT_BLUE, DyeColor.GREEN, DyeColor.BROWN,
            DyeColor.GRAY, DyeColor.LIGHT_GRAY, DyeColor.BLACK};

    private Menus() {}

    // ------------------------------------------------------------------ objets-boutons

    private static ItemStack button(Item item, String name, Formatting color, String... lore) {
        ItemStack s = new ItemStack(item);
        s.setCustomName(Text.literal(name).styled(st -> st.withItalic(false).withColor(color)));
        NbtList l = new NbtList();
        for (String line : lore) l.add(NbtString.of(Text.Serializer.toJson(Text.literal(line).styled(st -> st.withItalic(false).withColor(Formatting.GRAY)))));
        if (!l.isEmpty()) s.getOrCreateSubNbt("display").put("Lore", l);
        s.getOrCreateNbt().putInt("HideFlags", 127);
        return s;
    }

    private static String onOff(boolean b) {
        return b ? "Activé" : "Désactivé";
    }

    /** L'objet qui ouvre un menu, donné au lobby. */
    public static ItemStack lobbyItem(String menu) {
        ItemStack s = switch (menu) {
            case "config" -> button(Items.COMPARATOR, "Configurer la partie", Formatting.GOLD, "Clic droit : réglages et lancement.");
            case "team" -> button(Items.WHITE_BANNER, "Choisir son escouade", Formatting.YELLOW, "Clic droit : rejoindre une escouade.");
            default -> button(Items.NAME_TAG, "Choisir son rôle", Formatting.AQUA, "Clic droit pour choisir votre rôle.");
        };
        s.getOrCreateNbt().putString(TAG, menu);
        return s;
    }

    public static String menuOf(ItemStack stack) {
        NbtCompound n = stack.getNbt();
        return n == null ? null : (n.contains(TAG) ? n.getString(TAG) : null);
    }

    private static void click(ServerPlayerEntity p) {
        p.playSound(SoundEvents.UI_BUTTON_CLICK.value(), SoundCategory.MASTER, 0.6f, 1f);
    }

    // ------------------------------------------------------------------ configuration (régie)

    public static void openConfig(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        GameState now = GameState.get(server);
        if (now.phase == GameState.Phase.RUNNING || now.phase == GameState.Phase.PAUSED) {
            openControls(player);
            return;
        }
        ChestMenu.open(player, "Configuration de la partie", 4, inv -> {
            GameConfig c = GameState.get(server).config;
            inv.setStack(10, button(Items.CLOCK, "Durée : " + c.minutes + " min", Formatting.WHITE, "Clic : changer."));
            inv.setStack(11, button(c.teamsByChoice ? Items.WHITE_BANNER : Items.ENDER_PEARL, "Escouades : " + (c.teamsByChoice ? "au choix" : "aléatoires"), Formatting.WHITE,
                    "Aléatoires : tirées au sort au départ.", "Au choix : chaque joueur choisit la sienne au lobby."));
            inv.setStack(12, button(Items.PLAYER_HEAD, "Taille des escouades : " + c.teamSize, Formatting.WHITE, "Clic gauche : +1   Clic droit : −1"));
            inv.setStack(13, button(Items.NAME_TAG, "Rôles : " + (c.rolesByChoice ? "au choix" : "aléatoires"), Formatting.WHITE,
                    "Aléatoires : vraiment au hasard dans chaque escouade.", "Au choix : chaque joueur choisit le sien au lobby."));
            inv.setStack(14, button(Items.ENDER_EYE, "Traits secrets : " + c.label(c.traits, "aucun", "un joueur sur cinq", "un joueur sur trois"), Formatting.WHITE,
                    "Tueur, Possédé, Génie, Peureux, Blessé, Bavard.", "Tirés au hasard, annoncés en privé."));
            inv.setStack(15, button(Items.SKELETON_SKULL, "Skinwalker : " + c.label(c.skinwalker, "rare", "normal", "fréquent"), Formatting.WHITE,
                    "Rare : toutes les 25 à 40 min par escouade.", "Normal : 15 à 28 min.   Fréquent : 8 à 15 min."));
            inv.setStack(16, button(Items.CROSSBOW, "Armes à feu : " + c.label(c.weapons, "aucune", "très rares", "rares"), Formatting.WHITE,
                    "Pistolets et revolver seulement,", "le Desert Eagle au maximum."));
            inv.setStack(20, button(Items.IRON_SWORD, "PvP : " + onOff(c.pvp), c.pvp ? Formatting.GREEN : Formatting.RED, "Clic : changer."));
            inv.setStack(21, button(Items.GLOWSTONE_DUST, "Marquage du tueur : " + onOff(c.markKillers), c.markKillers ? Formatting.GREEN : Formatting.RED,
                    "Le tueur brille dix minutes."));
            inv.setStack(24, button(Items.LIME_CONCRETE, "Lancer la partie", Formatting.GREEN, "Escouades, rôles, énigmes, chute dans les Backrooms."));
            inv.setStack(25, button(Items.BARRIER, "Fermer", Formatting.RED));
        }, (slot, right) -> {
            GameState state = GameState.get(server);
            GameConfig c = state.config;
            click(player);
            switch (slot) {
                case 10 -> {
                    int i = 0;
                    for (int k = 0; k < GameConfig.DURATIONS.length; k++) if (GameConfig.DURATIONS[k] == c.minutes) i = k;
                    c.minutes = GameConfig.DURATIONS[(i + (right ? GameConfig.DURATIONS.length - 1 : 1)) % GameConfig.DURATIONS.length];
                }
                case 11 -> { c.teamsByChoice = !c.teamsByChoice; giveLobbyItemsToAll(server); }
                case 12 -> c.teamSize = Math.max(2, Math.min(6, c.teamSize + (right ? -1 : 1)));
                case 13 -> { c.rolesByChoice = !c.rolesByChoice; giveLobbyItemsToAll(server); }
                case 14 -> c.traits = (c.traits + 1) % 3;
                case 15 -> c.skinwalker = (c.skinwalker + 1) % 3;
                case 16 -> c.weapons = (c.weapons + 1) % 3;
                case 20 -> c.pvp = !c.pvp;
                case 21 -> c.markKillers = !c.markKillers;
                case 24 -> {
                    player.closeHandledScreen();
                    String error = GameStarter.start(server, c.minutes);
                    if (error != null) player.sendMessage(fr.takuma.backrooms.game.Msg.of(error, fr.takuma.backrooms.game.Msg.RED), false);
                }
                case 25 -> player.closeHandledScreen();
                default -> { }
            }
            state.markDirty();
        });
    }

    /** Pendant la partie, le comparateur de la régie ouvre les commandes de la partie. */
    private static long confirmEndUntil;

    public static void openControls(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        ChestMenu.open(player, "Partie en cours", 3, inv -> {
            GameState state = GameState.get(server);
            boolean paused = state.phase == GameState.Phase.PAUSED;
            long seconds = state.ticksLeft / 20;
            inv.setStack(10, button(paused ? Items.LIME_DYE : Items.GRAY_DYE, paused ? "Reprendre la partie" : "Mettre en pause", paused ? Formatting.GREEN : Formatting.YELLOW,
                    paused ? "Le chrono et les Skinwalkers repartent." : "Tout est gelé, personne ne prend de dégâts."));
            inv.setStack(12, button(Items.CLOCK, "Il reste " + (seconds / 60) + " min", Formatting.WHITE, "Clic pour voir où en est chaque escouade."));
            inv.setStack(14, button(Items.SKELETON_SKULL, "Lancer un Skinwalker", Formatting.DARK_RED, "Sur le joueur le plus isolé d'une escouade au hasard."));
            boolean armed = System.currentTimeMillis() < confirmEndUntil;
            inv.setStack(16, button(Items.RED_CONCRETE, armed ? "Cliquez encore pour confirmer" : "Terminer la partie", Formatting.RED,
                    "Ferme les Backrooms, donne les titres", "et renvoie tout le monde au village."));
            inv.setStack(22, button(Items.BARRIER, "Fermer", Formatting.RED));
        }, (slot, right) -> {
            GameState state = GameState.get(server);
            click(player);
            switch (slot) {
                case 10 -> fr.takuma.backrooms.game.GameManager.pause(server, state.phase != GameState.Phase.PAUSED);
                case 12 -> { player.closeHandledScreen(); server.getCommandManager().executeWithPrefix(player.getCommandSource(), "bk etat"); }
                case 14 -> {
                    player.closeHandledScreen();
                    String who = fr.takuma.backrooms.game.SkinwalkerDirector.huntRandom(server);
                    player.sendMessage(who == null ? fr.takuma.backrooms.game.Msg.of("Personne à traquer pour l'instant, tout le monde est accompagné.", fr.takuma.backrooms.game.Msg.MUTED)
                            : fr.takuma.backrooms.game.Msg.of("Un Skinwalker traque " + who + ".", fr.takuma.backrooms.game.Msg.RED), false);
                }
                case 16 -> {
                    if (System.currentTimeMillis() < confirmEndUntil) {
                        confirmEndUntil = 0;
                        player.closeHandledScreen();
                        fr.takuma.backrooms.game.GameManager.close(server);
                    } else {
                        confirmEndUntil = System.currentTimeMillis() + 5000;
                    }
                }
                case 22 -> player.closeHandledScreen();
                default -> { }
            }
        });
    }

    /** La régie garde toujours son comparateur, dans la dernière case de la barre. */
    public static void giveConfigItem(ServerPlayerEntity p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) if ("config".equals(menuOf(inv.getStack(i)))) return;
        if (inv.getStack(8).isEmpty()) inv.setStack(8, lobbyItem("config"));
        else inv.offerOrDrop(lobbyItem("config"));
    }

    // ------------------------------------------------------------------ choix d'escouade (joueurs)

    public static void openTeams(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        ChestMenu.open(player, "Choisissez votre escouade", 3, inv -> {
            GameState state = GameState.get(server);
            int players = server.getPlayerManager().getPlayerList().size();
            int teams = Math.max(2, Math.min(COLORS.length, (players + state.config.teamSize - 1) / state.config.teamSize + 1));
            for (int i = 0; i < teams; i++) {
                List<String> names = new ArrayList<>();
                for (var e : state.chosenTeam.entrySet()) {
                    if (e.getValue() != i) continue;
                    ServerPlayerEntity p = server.getPlayerManager().getPlayer(e.getKey());
                    names.add(p == null ? "?" : p.getName().getString());
                }
                List<String> lore = new ArrayList<>();
                lore.add(names.size() + " / " + state.config.teamSize);
                names.forEach(n -> lore.add("• " + n));
                Item wool = Registries.ITEM.get(new Identifier("minecraft", COLORS[i].getName() + "_wool"));
                inv.setStack(i, button(wool, "Escouade " + GameStarter.colorName(COLORS[i]), Formatting.WHITE, lore.toArray(String[]::new)));
            }
            inv.setStack(22, button(Items.BARRIER, "Quitter mon escouade", Formatting.RED));
        }, (slot, right) -> {
            GameState state = GameState.get(server);
            click(player);
            if (slot == 22) {
                state.chosenTeam.remove(player.getUuid());
            } else if (slot < COLORS.length) {
                long count = state.chosenTeam.values().stream().filter(v -> v == slot).count();
                if (count >= state.config.teamSize && !Integer.valueOf(slot).equals(state.chosenTeam.get(player.getUuid()))) {
                    player.sendMessage(Text.literal("Cette escouade est complète.").formatted(Formatting.RED), true);
                } else {
                    state.chosenTeam.put(player.getUuid(), slot);
                    player.sendMessage(Text.literal("Vous rejoignez l'escouade " + GameStarter.colorName(COLORS[slot]) + ".").formatted(Formatting.YELLOW), true);
                }
            }
            state.markDirty();
        });
    }

    // ------------------------------------------------------------------ choix de rôle (joueurs)

    public static void openRoles(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        ChestMenu.open(player, "Choisissez votre rôle", 3, inv -> {
            GameState state = GameState.get(server);
            Item[] icons = {Items.SPYGLASS, Items.NOTE_BLOCK, Items.MAP, Items.REDSTONE};
            Role[] roles = Role.values();
            for (int i = 0; i < roles.length; i++) {
                Role r = roles[i];
                boolean mine = r == state.chosenRole.get(player.getUuid());
                inv.setStack(10 + i * 2, button(icons[i], (mine ? "✔ " : "") + r.label.substring(0, 1).toUpperCase() + r.label.substring(1),
                        mine ? Formatting.GREEN : Formatting.WHITE, r.help));
            }
        }, (slot, right) -> {
            int i = (slot - 10) / 2;
            if ((slot - 10) % 2 != 0 || i < 0 || i >= Role.values().length) return;
            GameState state = GameState.get(server);
            click(player);
            state.chosenRole.put(player.getUuid(), Role.values()[i]);
            state.markDirty();
        });
    }

    // ------------------------------------------------------------------ objets du lobby

    /** Donne à un joueur les objets du lobby selon la configuration actuelle. */
    public static void giveLobbyItems(ServerPlayerEntity p) {
        GameState state = GameState.get(p.getServer());
        var inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) if (menuOf(inv.getStack(i)) != null) inv.setStack(i, ItemStack.EMPTY);
        if (p.hasPermissionLevel(2)) inv.setStack(4, lobbyItem("config"));
        if (state.config.teamsByChoice) inv.setStack(0, lobbyItem("team"));
        if (state.config.rolesByChoice) inv.setStack(1, lobbyItem("role"));
    }

    public static void giveLobbyItemsToAll(MinecraftServer server) {
        GameState state = GameState.get(server);
        if (state.phase == GameState.Phase.RUNNING || state.phase == GameState.Phase.PAUSED) return;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) giveLobbyItems(p);
    }

    public static void removeLobbyItems(ServerPlayerEntity p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) if (menuOf(inv.getStack(i)) != null) inv.setStack(i, ItemStack.EMPTY);
    }

    public static boolean use(ServerPlayerEntity p, ItemStack stack) {
        String menu = menuOf(stack);
        if (menu == null) return false;
        switch (menu) {
            case "config" -> { if (p.hasPermissionLevel(2)) openConfig(p); }
            case "team" -> openTeams(p);
            case "role" -> openRoles(p);
            default -> { }
        }
        return true;
    }

    /** Index d'escouade choisi (0..15) → couleur. */
    public static DyeColor color(int index) {
        return COLORS[Math.max(0, Math.min(COLORS.length - 1, index))];
    }

    public static int colorCount() {
        return COLORS.length;
    }

    public static List<UUID> empty() {
        return List.of();
    }
}
