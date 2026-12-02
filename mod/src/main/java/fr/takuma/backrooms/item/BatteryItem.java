package fr.takuma.backrooms.item;

import fr.takuma.backrooms.game.Flashlight;
import fr.takuma.backrooms.game.GameState;
import fr.takuma.backrooms.game.Msg;
import fr.takuma.backrooms.game.PlayerRecord;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Une pile neuve pour la lampe torche : clic droit, et la lampe repart pour huit minutes. */
public class BatteryItem extends Item {
    public BatteryItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient || !(user instanceof ServerPlayerEntity p) || p.getServer() == null) return TypedActionResult.success(stack, world.isClient);
        PlayerRecord r = GameState.get(p.getServer()).players.get(p.getUuid());
        if (r != null && r.battery >= Flashlight.FULL * 0.95) {
            Msg.bar(p, "§7La pile de votre lampe est encore pleine.");
            return TypedActionResult.fail(stack);
        }
        Flashlight.refill(p);
        if (!p.isCreative()) stack.decrement(1);
        p.playSound(SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, SoundCategory.PLAYERS, 0.5f, 1.8f);
        Msg.bar(p, "§aPile neuve. La lampe tiendra environ huit minutes.");
        return TypedActionResult.success(stack);
    }

    @Override
    public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.literal("Clic droit pour recharger votre lampe torche.").formatted(Formatting.GRAY));
        tooltip.add(Text.literal("Une pile neuve donne environ huit minutes de lumière.").formatted(Formatting.DARK_GRAY));
    }
}
