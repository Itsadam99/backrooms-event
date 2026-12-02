package fr.takuma.backrooms.item;

import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterial;
import net.minecraft.recipe.Ingredient;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

/** La combinaison jaune : un peu mieux que le cuir, moins bien que le fer. Rare dans les caisses. */
public class HazmatMaterial implements ArmorMaterial {
    public static final HazmatMaterial INSTANCE = new HazmatMaterial();

    /** Les quatre pièces portées : la combinaison laisse respirer sous l'eau. */
    public static boolean fullSet(net.minecraft.entity.player.PlayerEntity p) {
        return p.getEquippedStack(net.minecraft.entity.EquipmentSlot.HEAD).isOf(ModItems.HAZMAT_HELMET)
                && p.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST).isOf(ModItems.HAZMAT_CHEST)
                && p.getEquippedStack(net.minecraft.entity.EquipmentSlot.LEGS).isOf(ModItems.HAZMAT_LEGS)
                && p.getEquippedStack(net.minecraft.entity.EquipmentSlot.FEET).isOf(ModItems.HAZMAT_BOOTS);
    }

    @Override
    public int getDurability(ArmorItem.Type type) {
        return switch (type) { case HELMET -> 110; case CHESTPLATE -> 160; case LEGGINGS -> 150; case BOOTS -> 130; };
    }

    @Override
    public int getProtection(ArmorItem.Type type) {
        return switch (type) { case HELMET -> 2; case CHESTPLATE -> 4; case LEGGINGS -> 3; case BOOTS -> 1; };
    }

    @Override
    public int getEnchantability() {
        return 0;
    }

    @Override
    public SoundEvent getEquipSound() {
        return SoundEvents.ITEM_ARMOR_EQUIP_LEATHER;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.EMPTY;
    }

    @Override
    public String getName() {
        return "hazmat"; // texture : assets/minecraft/textures/models/armor/hazmat_layer_1.png
    }

    @Override
    public float getToughness() {
        return 0;
    }

    @Override
    public float getKnockbackResistance() {
        return 0;
    }
}
