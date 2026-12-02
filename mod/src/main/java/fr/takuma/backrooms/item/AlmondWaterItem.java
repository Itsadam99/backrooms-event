package fr.takuma.backrooms.item;

import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Le lait d'amande des Backrooms : rare, et l'une des seules choses qui rendent de la vie (comme une pomme d'or). */
public class AlmondWaterItem extends Item {
    /** Effet à l'écran quand on boit (posé par le client). */
    public static Runnable onDrink = () -> {};

    public AlmondWaterItem(Settings settings) {
        super(settings);
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.DRINK;
    }

    @Override
    public int getMaxUseTime(ItemStack stack) {
        return 32;
    }

    @Override
    public SoundEvent getDrinkSound() {
        return SoundEvents.ENTITY_GENERIC_DRINK;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        return ItemUsage.consumeHeldItem(world, user, hand);
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        if (!world.isClient) {
            user.heal(4f);
            user.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 5 * 20, 1));
            user.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 60 * 20, 0));
        } else if (user instanceof PlayerEntity) {
            onDrink.run();
        }
        if (!(user instanceof PlayerEntity p) || !p.getAbilities().creativeMode) stack.decrement(1);
        return stack;
    }

    @Override
    public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.literal("Rare. Rend 2 coeurs, puis Régénération II").formatted(Formatting.GRAY));
        tooltip.add(Text.literal("pendant 5 secondes et Absorption I pendant 1 minute.").formatted(Formatting.GRAY));
    }
}
