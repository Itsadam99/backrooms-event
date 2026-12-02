package fr.takuma.backrooms.item;

import fr.takuma.backrooms.game.GameManager;
import fr.takuma.backrooms.game.GameState;
import fr.takuma.backrooms.game.PlayerRecord;
import fr.takuma.backrooms.game.Squad;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Un des cinq morceaux de la clé d'une escouade. Les morceaux sont donnés à d'autres escouades au départ :
 * il faut négocier, échanger ou les reprendre de force. Rendre un morceau à son escouade rend « Héros ».
 */
public class KeyPieceItem extends Item {
    public static final int PIECES = 5;

    public KeyPieceItem(Settings settings) {
        super(settings);
    }

    public static ItemStack create(Squad squad, int index) {
        ItemStack stack = new ItemStack(ModItems.KEY_PIECE);
        NbtCompound nbt = stack.getOrCreateNbt();
        nbt.putString("Squad", GameState.key(squad.name));
        nbt.putString("SquadName", squad.name);
        nbt.putString("Color", squad.color.getName());
        nbt.putInt("Index", index);
        return stack;
    }

    public static String squad(ItemStack stack) {
        NbtCompound nbt = stack.getNbt();
        return nbt == null ? null : nbt.getString("Squad");
    }

    public static int index(ItemStack stack) {
        NbtCompound nbt = stack.getNbt();
        return nbt == null ? 0 : nbt.getInt("Index");
    }

    public static DyeColor color(ItemStack stack) {
        NbtCompound nbt = stack.getNbt();
        return nbt == null ? DyeColor.WHITE : DyeColor.byName(nbt.getString("Color"), DyeColor.WHITE);
    }

    @Override
    public Text getName(ItemStack stack) {
        NbtCompound nbt = stack.getNbt();
        if (nbt == null || !nbt.contains("Index")) return super.getName(stack);
        return Text.literal("Morceau de clé " + nbt.getInt("Index") + " sur " + PIECES + ", " + nbt.getString("SquadName"));
    }

    @Override
    public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
        NbtCompound nbt = stack.getNbt();
        if (nbt == null || !nbt.contains("Index")) return;
        tooltip.add(Text.literal("Clé de l'escouade " + nbt.getString("SquadName")).formatted(Formatting.GRAY));
        tooltip.add(Text.literal("Avec les quatre autres, elle ouvre la porte de sortie.").formatted(Formatting.DARK_GRAY));
    }

    /** Les 5 morceaux de son escouade sur soi : la clé est reconstituée. */
    private static void checkAssembled(ServerPlayerEntity player, String squad) {
        GameState state = GameState.get(player.getServer());
        PlayerRecord r = state.players.get(player.getUuid());
        if (r == null || !squad.equals(r.squad) || state.unlocked.contains(squad)) return;
        boolean[] has = new boolean[PIECES + 1];
        var inv = player.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack s = inv.getStack(i);
            if (s.isOf(ModItems.KEY_PIECE) && squad.equals(squad(s))) { int k = index(s); if (k >= 1 && k <= PIECES) has[k] = true; }
        }
        for (int k = 1; k <= PIECES; k++) if (!has[k]) return;
        fr.takuma.backrooms.game.Puzzles.keyAssembled(player, squad);
    }

    /** Repère les passages de main en main pour le titre « Héros ». */
    @Override
    public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
        if (world.isClient || !(entity instanceof ServerPlayerEntity player) || player.getServer() == null) return;
        NbtCompound nbt = stack.getNbt();
        if (nbt == null) return;
        UUID holder = nbt.containsUuid("Holder") ? nbt.getUuid("Holder") : null;
        if (world.getTime() % 20 == slot % 20) checkAssembled(player, nbt.getString("Squad"));
        if (player.getUuid().equals(holder)) return;
        nbt.putUuid("Holder", player.getUuid());
        if (holder == null) return;

        GameState state = GameState.get(player.getServer());
        if (state.phase != GameState.Phase.RUNNING) return;
        PlayerRecord giver = state.players.get(holder);
        PlayerRecord receiver = state.players.get(player.getUuid());
        String pieceSquad = nbt.getString("Squad");
        if (giver == null || receiver == null || giver.dead || giver.squad == null) return;
        if (pieceSquad.equals(receiver.squad) && !pieceSquad.equals(giver.squad) && !giver.hero) {
            giver.hero = true;
            state.markDirty();
            ServerPlayerEntity g = GameManager.online(player.getServer(), giver.id);
            if (g != null) g.sendMessage(GameManager.say("Vous avez rendu un morceau de clé à son escouade.", Formatting.GREEN), false);
        }
    }
}
