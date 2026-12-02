package fr.takuma.backrooms.game;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import fr.takuma.backrooms.block.HiddenSymbolBlock;
import fr.takuma.backrooms.item.CassetteItem;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Les énigmes des étages. Chaque étage a son énigme, il faut au moins deux rôles pour la résoudre, et la
 * sortie naturelle de l'étage reste fermée tant qu'elle ne l'est pas.
 */
public final class Puzzles {
    public static final String[] CASSETTE_PARTS = {
            "« …si vous m'entendez, ne restez pas dans les couloirs à tuyaux. Le bruit les attire… »",
            "« …j'ai compté les salles. Celle qui déforme tout, c'est la seule qui mène plus loin… »",
            "« …maintenant vous savez. Laissez la déformation vous prendre. La suite est ouverte pour vous. »"
    };
    private static final Map<UUID, Long> lastPush = new HashMap<>();

    private Puzzles() {}

    private static GameState state(MinecraftServer server) {
        return GameState.get(server);
    }

    private static Trait trait(GameState state, UUID id) {
        return state.traits.get(id);
    }

    /** Message à toute l'escouade d'un joueur. */
    public static void tellSquad(MinecraftServer server, GameState state, String squadKey, Text text) {
        Squad s = state.squads.get(squadKey);
        if (s == null) return;
        for (UUID id : s.members) {
            ServerPlayerEntity p = GameManager.online(server, id);
            if (p != null) p.sendMessage(text, false);
        }
    }

    // ------------------------------------------------------------------ Level 0 · le code de l'interphone

    /** Le caméraman filme un symbole caché : il apprend l'un des symboles numérotés de son escouade. */
    public static void scan(ServerPlayerEntity cam, ServerWorld world, BlockPos pos) {
        GameState state = state(cam.getServer());
        PlayerRecord r = state.players.get(cam.getUuid());
        if (r == null || r.squad == null) return;
        SquadPuzzle p = state.puzzles.get(r.squad);
        if (p == null || p.solved0) return;
        String key = Levels.id(world) + "|" + pos.asLong() + "|" + r.squad;
        if (!state.scanned.add(key)) return;
        Trait t = trait(state, cam.getUuid());
        int reveals = t == Trait.GENIE ? 2 : 1;
        for (int n = 0; n < reveals; n++) {
            int k = -1;
            for (int i = 0; i < 4; i++) if (!p.symbolKnown[i]) { k = i; break; }
            if (k < 0) {
                cam.sendMessage(Text.literal("Vous connaissez déjà les quatre symboles de votre escouade.").formatted(Formatting.GRAY), true);
                break;
            }
            p.symbolKnown[k] = true;
            int shown = p.symbols[k];
            if (t == Trait.POSSEDE) shown = (shown + 3 + world.getRandom().nextInt(10)) % 16; // il voit un faux symbole
            cam.sendMessage(Text.empty().append(GameManager.say("Sur le mur, filmé : symbole n°" + (k + 1) + " = ", Formatting.WHITE))
                    .append(Text.literal(HiddenSymbolBlock.SYMBOLS[shown].toUpperCase()).formatted(Formatting.RED, Formatting.BOLD)), false);
        }
        state.markDirty();
    }

    /** L'opérateur radio, près d'un interphone, entend l'ordre du code de son escouade. */
    public static void hearOrder(ServerPlayerEntity radio) {
        GameState state = state(radio.getServer());
        PlayerRecord r = state.players.get(radio.getUuid());
        if (r == null || r.squad == null) return;
        SquadPuzzle p = state.puzzles.get(r.squad);
        if (p == null) return;
        Trait t = trait(state, radio.getUuid());
        int[] order = p.order.clone();
        if (t == Trait.POSSEDE) {
            int a = order[0]; order[0] = order[2]; order[2] = a; // l'ordre qu'il entend est faux
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 4; i++) sb.append(i == 0 ? "" : ", ").append(order[i] + 1);
        fr.takuma.backrooms.item.RoleToolItem.transmit(radio, "INTERPHONE", "§f« Entrez les symboles dans cet ordre, " + sb + ". »", null);
        if (t == Trait.GENIE) {
            radio.sendMessage(Msg.of("§7[INTERPHONE] « Le premier, c'est " + HiddenSymbolBlock.SYMBOLS[p.symbols[p.order[0]]] + ". »"), false);
        }
        if (t == Trait.BAVARD) {
            for (var e : state.puzzles.entrySet()) {
                if (e.getKey().equals(r.squad)) continue;
                StringBuilder o = new StringBuilder();
                for (int i = 0; i < 4; i++) o.append(i == 0 ? "" : ", ").append(e.getValue().order[i] + 1);
                Squad other = state.squads.get(e.getKey());
                radio.sendMessage(Msg.of("§3[AUTRE FRÉQUENCE] §7L'ordre de l'" + (other == null ? "?" : other.name) + " est " + o + "."), false);
                break;
            }
        }
        p.orderKnown = true;
        state.markDirty();
    }

    /** Le panneau à symboles : la liste cliquable des 16 symboles. */
    public static void openPanel(ServerPlayerEntity player) {
        GameState state = state(player.getServer());
        SquadPuzzle p = state.puzzleOf(player.getUuid());
        if (p == null) {
            player.sendMessage(Text.literal("Le panneau ne réagit pas.").formatted(Formatting.GRAY), true);
            return;
        }
        if (p.solved0) {
            player.sendMessage(GameManager.say("Le code de votre escouade est déjà bon. Trouvez un trou dans le sol.", Formatting.GREEN), false);
            return;
        }
        if (ServerPlayNetworking.canSend(player, fr.takuma.backrooms.net.Net.PANEL)) {
            fr.takuma.backrooms.net.Net.panel(player, p.entered.size(), fr.takuma.backrooms.net.Net.PANEL_TYPING);
            return;
        }
        // Sans le mod côté joueur : la liste cliquable dans le chat.
        MutableText line = Msg.prefix().append(Text.literal("Panneau, " + p.entered.size() + " symbole" + (p.entered.size() > 1 ? "s" : "") + " sur 4. ").formatted(Formatting.YELLOW));
        for (int i = 0; i < HiddenSymbolBlock.SYMBOLS.length; i++) {
            String name = HiddenSymbolBlock.SYMBOLS[i];
            line.append(Text.literal("[" + name + "]").setStyle(Style.EMPTY.withColor(Formatting.WHITE)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bkcode " + i))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Text.literal("Appuyer sur « " + name + " »")))));
            line.append(Text.literal(" "));
        }
        player.sendMessage(line, false);
    }

    /** Un symbole entré sur le panneau. */
    public static void enter(ServerPlayerEntity player, int symbol) {
        MinecraftServer server = player.getServer();
        GameState state = state(server);
        PlayerRecord r = state.players.get(player.getUuid());
        SquadPuzzle p = state.puzzleOf(player.getUuid());
        if (r == null || p == null || p.solved0) return;
        p.entered.add(symbol);
        player.playSound(SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON, SoundCategory.BLOCKS, 1f, 1f);
        if (p.entered.size() < 4) {
            openPanel(player);
            return;
        }
        boolean screen = ServerPlayNetworking.canSend(player, fr.takuma.backrooms.net.Net.PANEL);
        int[] code = p.code();
        boolean ok = true;
        for (int i = 0; i < 4; i++) ok &= p.entered.get(i) == code[i];
        p.entered.clear();
        if (ok) {
            p.solved0 = true;
            tellSquad(server, state, r.squad, GameManager.say("Le code est bon. Quelque part, le sol s'est ouvert pour votre escouade. Trouvez un trou.", Formatting.GREEN));
            player.playSound(SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 1f, 1.2f);
            if (screen) fr.takuma.backrooms.net.Net.panel(player, 4, fr.takuma.backrooms.net.Net.PANEL_OK);
        } else {
            if (screen) fr.takuma.backrooms.net.Net.panel(player, 0, fr.takuma.backrooms.net.Net.PANEL_WRONG);
            player.sendMessage(GameManager.say("Mauvais code. Les néons grésillent.", Formatting.RED), false);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 60, 0, false, false, false));
            player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), SoundCategory.BLOCKS, 1f, 0.5f);
        }
        state.markDirty();
    }

    // ------------------------------------------------------------------ Level 1 · le tableau électrique

    public static String schema(SquadPuzzle p, boolean lie) {
        int[] o = p.fuseOrder.clone();
        if (lie) { int a = o[0]; o[0] = o[1]; o[1] = a; }
        return "Schéma de câblage : " + SquadPuzzle.roman(o[0]) + " → " + SquadPuzzle.roman(o[1]) + " → " + SquadPuzzle.roman(o[2]);
    }

    /** L'électricien répare le boîtier n°number d'un tableau. Mauvais ordre : coupure de courant. */
    public static void pressFuse(ServerPlayerEntity elec, int number) {
        MinecraftServer server = elec.getServer();
        GameState state = state(server);
        PlayerRecord r = state.players.get(elec.getUuid());
        SquadPuzzle p = state.puzzleOf(elec.getUuid());
        if (r == null || p == null) return;
        if (p.solved1) {
            elec.sendMessage(Text.literal("Votre courant est déjà rétabli. Le passage est ouvert.").formatted(Formatting.GREEN), true);
            return;
        }
        p.fusePressed.add(number);
        int i = p.fusePressed.size() - 1;
        if (p.fuseOrder[i] != number) {
            p.fusePressed.clear();
            elec.getWorld().playSound(null, elec.getBlockPos(), SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.BLOCKS, 1.2f, 0.6f);
            for (ServerPlayerEntity o : ((ServerWorld) elec.getWorld()).getPlayers(pl -> pl.squaredDistanceTo(elec) < 40 * 40)) {
                o.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 30 * 20, 0, false, false, false));
                o.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 6 * 20, 0, false, false, false));
            }
            tellSquad(server, state, r.squad, GameManager.say("Court-circuit ! Mauvais ordre, tout s'éteint. Quelque chose a bougé dans le noir.", Formatting.DARK_RED));
            state.markDirty();
            return;
        }
        elec.getWorld().playSound(null, elec.getBlockPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.BLOCKS, 1f, 1.2f + i * 0.2f);
        elec.sendMessage(Text.literal("Boîtier " + SquadPuzzle.roman(number) + " réparé (" + (i + 1) + "/3).").formatted(Formatting.YELLOW), true);
        if (p.fusePressed.size() == 3) {
            p.solved1 = true;
            p.fusePressed.clear();
            tellSquad(server, state, r.squad, GameManager.say("Le courant revient pour votre escouade. Le chemin vers le niveau suivant est ouvert.", Formatting.GREEN));
        }
        state.markDirty();
    }

    // ------------------------------------------------------------------ Level 2 · le message coupé

    /** Une caisse du Level 2 : la prochaine cassette de l'escouade, s'il en reste. */
    public static ItemStack cassetteFor(GameState state, String squadKey) {
        SquadPuzzle p = state.puzzles.get(squadKey);
        if (p == null || p.found >= 3) return ItemStack.EMPTY;
        int part = p.found++;
        state.markDirty();
        return CassetteItem.createPart(squadKey, part);
    }

    public static void heard(ServerPlayerEntity listener, String squadKey, int part) {
        MinecraftServer server = listener.getServer();
        GameState state = state(server);
        SquadPuzzle p = state.puzzles.get(squadKey);
        if (p == null || part < 0 || part > 2) return;
        p.heard[part] = true;
        if (!p.solved2 && p.heard[0] && p.heard[1] && p.heard[2]) {
            p.solved2 = true;
            tellSquad(server, state, squadKey, GameManager.say("Les trois cassettes sont écoutées. La prochaine déformation vous emmènera plus loin.", Formatting.GREEN));
        }
        state.markDirty();
    }

    // ------------------------------------------------------------------ la clé

    /** Appelé quand un joueur a les 5 morceaux de son escouade sur lui : la clé est reconstituée. */
    public static void keyAssembled(ServerPlayerEntity player, String squadKey) {
        GameState state = state(player.getServer());
        if (!state.unlocked.add(squadKey)) return;
        state.markDirty();
        Squad s = state.squads.get(squadKey);
        tellSquad(player.getServer(), state, squadKey, Msg.of("§6Votre clé est reconstituée. §f" + player.getName().getString()
                + " §fla porte, et la dernière sortie s'ouvrira pour toute l'escouade."));
        if (s != null) {
            for (java.util.UUID id : s.members) {
                ServerPlayerEntity m = GameManager.online(player.getServer(), id);
                if (m != null) fr.takuma.backrooms.net.Net.key(m, s.color.getName());
            }
        }
        GameManager.broadcast(player.getServer(), Msg.of("§6L'" + (s == null ? squadKey : s.name) + " §6a reconstitué sa clé."));
    }

    // ------------------------------------------------------------------ verrous des sorties du mod

    /**
     * Ce joueur peut-il quitter ce niveau par la sortie naturelle du mod ? Renvoie null si oui, sinon la raison.
     * Les joueurs hors partie (régie, tests) passent toujours.
     */
    public static String gate(PlayerEntity player, String levelId) {
        if (player.getServer() == null) return null;
        GameState state = state(player.getServer());
        if (state.phase != GameState.Phase.RUNNING) return null;
        PlayerRecord r = state.players.get(player.getUuid());
        if (r == null || r.squad == null || !r.inGame()) return null;
        SquadPuzzle p = state.puzzles.get(r.squad);
        if (p == null) return null;
        return switch (levelId) {
            case "level0" -> p.solved0 ? null : "Le sol se referme sous vous. Entrez d'abord le code de votre escouade sur un panneau à symboles.";
            case "level1" -> p.solved1 ? null : "Tout est noir, le passage est sans courant. Votre électricien doit réparer un tableau électrique dans le bon ordre.";
            case "level2" -> p.solved2 ? null : "La déformation te recrache. Écoutez d'abord les trois cassettes de votre escouade.";
            case "inf_grass" -> {
                if (!state.unlocked.contains(r.squad)) yield "La sortie ne s'ouvre pas. Il faut la clé complète de votre escouade, en 5 morceaux.";
                if (state.traits.get(player.getUuid()) == Trait.TUEUR && state.ticksLeft > 30L * GameManager.TICKS_PER_MINUTE) yield "Pas encore. Vous ne sortez que dans la dernière demi-heure.";
                yield null;
            }
            default -> null;
        };
    }

    /** Sortie refusée : on remet le joueur sur le sol du niveau, avec le message (au plus une fois toutes les 3 s). */
    public static void pushBack(PlayerEntity player, String reason) {
        if (!(player instanceof ServerPlayerEntity sp)) return;
        long now = sp.getWorld().getTime();
        Long last = lastPush.get(sp.getUuid());
        if (last != null && now - last < 60) return;
        lastPush.put(sp.getUuid(), now);
        ServerWorld world = (ServerWorld) sp.getWorld();
        BlockPos floor = Levels.findFloor(world, sp.getBlockX(), sp.getBlockZ(), 8);
        if (floor != null && Math.abs(floor.getY() - sp.getY()) > 2) {
            sp.teleport(world, floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5, sp.getYaw(), sp.getPitch());
        }
        sp.sendMessage(GameManager.say(reason, Formatting.YELLOW), false);
    }

    /** Les énigmes de toutes les escouades, tirées au hasard au départ. */
    public static void generate(GameState state, Random random) {
        state.puzzles.clear();
        state.scanned.clear();
        state.lootedCrates.clear();
        for (String squad : state.squads.keySet()) state.puzzles.put(squad, SquadPuzzle.generate(random));
    }

    /** Ce que le journal du cartographe sait de l'avancée des énigmes. */
    public static List<Text> journal(GameState state, ServerPlayerEntity reader, String squadKey) {
        List<Text> lines = new ArrayList<>();
        SquadPuzzle p = state.puzzles.get(squadKey);
        if (p == null) return lines;
        boolean lie = state.traits.get(reader.getUuid()) == Trait.POSSEDE;
        int known = 0;
        for (boolean b : p.symbolKnown) if (b) known++;
        lines.add(Text.literal(p.solved0 ? "Level 0, le code est trouvé."
                : "Level 0, " + known + " symbole" + (known > 1 ? "s" : "") + " filmé" + (known > 1 ? "s" : "") + " sur 4, l'ordre est " + (p.orderKnown ? "entendu." : "encore inconnu."))
                .formatted(p.solved0 ? Formatting.GREEN : Formatting.GRAY));
        lines.add(Text.literal(p.solved1 ? "Level 1, le courant est rétabli." : "Level 1, " + schema(p, lie)).formatted(p.solved1 ? Formatting.GREEN : Formatting.GRAY));
        int heard = 0;
        for (boolean b : p.heard) if (b) heard++;
        lines.add(Text.literal(p.solved2 ? "Level 2, le message est complet." : "Level 2, " + heard + " cassette" + (heard > 1 ? "s" : "") + " écoutée" + (heard > 1 ? "s" : "") + " sur 3.")
                .formatted(p.solved2 ? Formatting.GREEN : Formatting.GRAY));
        return lines;
    }
}
