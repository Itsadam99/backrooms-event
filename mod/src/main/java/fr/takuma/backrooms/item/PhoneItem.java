package fr.takuma.backrooms.item;

import fr.takuma.backrooms.game.Role;
import fr.takuma.backrooms.game.Trait;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Le téléphone, donné à l'atterrissage : un clic droit ouvre son écran (côté joueur), qui dit où on est, quoi
 * faire à cet étage, son rôle et son trait secret. Les infos du joueur sont gravées dans l'objet.
 */
public class PhoneItem extends Item {
    /** Renseigné par le côté client pour ouvrir l'écran (le serveur ne connaît pas les écrans). */
    public static Consumer<ItemStack> opener = stack -> { };

    public PhoneItem(Settings settings) {
        super(settings.maxCount(1));
    }

    public static ItemStack create(String squadName, Role role, @Nullable Trait trait) {
        ItemStack stack = new ItemStack(ModItems.PHONE);
        NbtCompound n = stack.getOrCreateNbt();
        n.putString("Squad", squadName);
        if (role != null) n.putString("Role", role.name());
        if (trait != null) n.putString("Trait", trait.name());
        return stack;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient) opener.accept(stack);
        return TypedActionResult.success(stack, world.isClient);
    }

    @Override
    public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.literal("Clic droit : ce qu'il faut faire ici.").formatted(Formatting.GRAY));
    }
}
