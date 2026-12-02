package fr.takuma.backrooms.item;

import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterial;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Le couteau : léger et rapide. Un coup porté dans le dos fait double dégâts (voir KnifeBackstabMixin). */
public class KnifeItem extends SwordItem {
    public KnifeItem(ToolMaterial material, int damage, float speed, Settings settings) {
        super(material, damage, speed, settings);
    }

    @Override
    public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.literal("Un coup porté dans le dos fait double dégâts.").formatted(Formatting.GRAY));
    }
}
