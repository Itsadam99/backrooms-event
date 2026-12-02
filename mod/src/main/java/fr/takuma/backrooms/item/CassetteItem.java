package fr.takuma.backrooms.item;

import fr.takuma.backrooms.game.GameState;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Une cassette trouvée dans les niveaux. N'importe qui peut l'écouter : elle donne un indice écrit par la régie. */
public class CassetteItem extends Item {
    private static final net.minecraft.sound.SoundEvent TAPE = net.minecraft.sound.SoundEvent.of(new net.minecraft.util.Identifier("spb-revamped", "intercom_reversed"));

    public CassetteItem(Settings settings) {
        super(settings);
    }

    public static ItemStack create(String id) {
        ItemStack stack = new ItemStack(ModItems.CASSETTE);
        stack.getOrCreateNbt().putString("Cassette", id);
        return stack;
    }

    /** Une des trois cassettes du Level 2 d'une escouade. */
    public static ItemStack createPart(String squadKey, int part) {
        ItemStack stack = new ItemStack(ModItems.CASSETTE);
        NbtCompound nbt = stack.getOrCreateNbt();
        nbt.putString("Squad", squadKey);
        nbt.putInt("Part", part);
        return stack;
    }

    private static String id(ItemStack stack) {
        NbtCompound nbt = stack.getNbt();
        return nbt == null ? "" : nbt.getString("Cassette");
    }

    @Override
    public Text getName(ItemStack stack) {
        NbtCompound n = stack.getNbt();
        if (n != null && n.contains("Part")) return Text.literal("Cassette " + (n.getInt("Part") + 1) + "/3");
        String id = id(stack);
        return id.isEmpty() ? super.getName(stack) : Text.literal("Cassette « " + id + " »");
    }

    @Override
    public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.literal("Clic droit pour l'écouter.").formatted(Formatting.DARK_GRAY));
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient || user.getServer() == null) return TypedActionResult.success(stack, true);
        NbtCompound part = stack.getNbt();
        if (part != null && part.contains("Part") && user instanceof net.minecraft.server.network.ServerPlayerEntity sp) {
            int i = part.getInt("Part");
            String squad = part.getString("Squad");
            world.playSound(null, user.getBlockPos(), TAPE, SoundCategory.PLAYERS, 0.5f, 1.0f);
            RoleToolItem.transmit(sp, "CASSETTE " + (i + 1) + "/3", "§7" + fr.takuma.backrooms.game.Puzzles.CASSETTE_PARTS[Math.max(0, Math.min(2, i))], null);
            var rec = GameState.get(user.getServer()).players.get(user.getUuid());
            if (rec != null && squad.equals(rec.squad)) fr.takuma.backrooms.game.Puzzles.heard(sp, squad, i);
            else fr.takuma.backrooms.game.Msg.bar(sp, "§8Ce message ne vous est pas destiné, mais une autre escouade en a besoin.");
            user.getItemCooldownManager().set(this, 40);
            return TypedActionResult.success(stack, false);
        }
        String text = GameState.get(user.getServer()).cassettes.get(id(stack));
        world.playSound(null, user.getBlockPos(), TAPE, SoundCategory.PLAYERS, 0.5f, 1.0f);
        if (user instanceof net.minecraft.server.network.ServerPlayerEntity sp) {
            RoleToolItem.transmit(sp, "CASSETTE", text == null || text.isBlank() ? "§7La bande est abîmée. On n'entend que du souffle." : "§7" + text, null);
        }
        user.getItemCooldownManager().set(this, 40);
        return TypedActionResult.success(stack, false);
    }
}
