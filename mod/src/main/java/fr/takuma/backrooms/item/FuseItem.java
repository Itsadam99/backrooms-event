package fr.takuma.backrooms.item;

import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Un fusible : l'électricien, multimètre en main, en consomme un à chaque boîtier électrique réparé. */
public class FuseItem extends Item {
    public FuseItem(Settings settings) {
        super(settings);
    }

    @Override
    public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.literal("Pour l'électricien. Multimètre en main, clic droit").formatted(Formatting.GRAY));
        tooltip.add(Text.literal("sur un boîtier électrique en panne pour le réparer.").formatted(Formatting.GRAY));
        tooltip.add(Text.literal("Chaque réparation consomme un fusible.").formatted(Formatting.DARK_GRAY));
    }
}
