package fr.takuma.backrooms.item;

import fr.takuma.backrooms.TakumaBackrooms;
import fr.takuma.backrooms.block.ModBlocks;
import fr.takuma.backrooms.game.Role;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Rarity;

public final class ModItems {
    public static final Item CAMCORDER = register("camescope", new RoleToolItem(Role.CAMERAMAN, new Item.Settings()));
    public static final Item WALKIE_TALKIE = register("talkie", new RoleToolItem(Role.RADIO, new Item.Settings()));
    public static final Item JOURNAL = register("journal", new RoleToolItem(Role.CARTOGRAPHE, new Item.Settings()));
    public static final Item TOOLKIT = register("trousse", new RoleToolItem(Role.ELECTRICIEN, new Item.Settings()));
    public static final Item KEY_PIECE = register("morceau_cle", new KeyPieceItem(new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON)));
    public static final Item CASSETTE = register("cassette", new CassetteItem(new Item.Settings().maxCount(1)));
    public static final Item FUSE = register("fusible", new FuseItem(new Item.Settings().maxCount(16)));
    public static final Item BATTERY = register("pile", new BatteryItem(new Item.Settings().maxCount(16)));
    /** Accessoires du plateau de tournage (tenus par les figurants). */
    public static final Item CLAP = register("clap", new Item(new Item.Settings().maxCount(1)));
    public static final Item PERCHE = register("perche", new Item(new Item.Settings().maxCount(1)));

    public static final Item SKINWALKER_EYES = register("ses_yeux", new SkinwalkerEyesItem(new Item.Settings().rarity(Rarity.EPIC)));
    public static final Item PHONE = register("telephone", new PhoneItem(new Item.Settings()));
    public static final Item ALMOND_WATER = register("lait_amande", new AlmondWaterItem(new Item.Settings().maxCount(4).rarity(Rarity.RARE)));
    public static final Item KNIFE = register("couteau", new KnifeItem(net.minecraft.item.ToolMaterials.IRON, 2, -1.8f, new Item.Settings()));
    public static final Item HAZMAT_HELMET = register("combinaison_casque", new net.minecraft.item.ArmorItem(HazmatMaterial.INSTANCE, net.minecraft.item.ArmorItem.Type.HELMET, new Item.Settings()));
    public static final Item HAZMAT_CHEST = register("combinaison_veste", new net.minecraft.item.ArmorItem(HazmatMaterial.INSTANCE, net.minecraft.item.ArmorItem.Type.CHESTPLATE, new Item.Settings()));
    public static final Item HAZMAT_LEGS = register("combinaison_pantalon", new net.minecraft.item.ArmorItem(HazmatMaterial.INSTANCE, net.minecraft.item.ArmorItem.Type.LEGGINGS, new Item.Settings()));
    public static final Item HAZMAT_BOOTS = register("combinaison_bottes", new net.minecraft.item.ArmorItem(HazmatMaterial.INSTANCE, net.minecraft.item.ArmorItem.Type.BOOTS, new Item.Settings()));

    public static final Item EXIT_DOOR = register("porte_sortie", new BlockItem(ModBlocks.EXIT_DOOR, new Item.Settings()));
    public static final Item FUSE_BOX = register("boitier", new BlockItem(ModBlocks.FUSE_BOX, new Item.Settings()));
    public static final Item CAGE_LOCK = register("verrou_cage", new BlockItem(ModBlocks.CAGE_LOCK, new Item.Settings()));
    public static final Item HIDDEN_SYMBOL = register("symbole", new BlockItem(ModBlocks.HIDDEN_SYMBOL, new Item.Settings()));
    public static final Item INFO_POINT = register("point_info", new BlockItem(ModBlocks.INFO_POINT, new Item.Settings()));
    public static final Item SYMBOL_PANEL = register("panneau_symboles", new BlockItem(ModBlocks.SYMBOL_PANEL, new Item.Settings()));
    public static final Item INTERCOM = register("interphone", new BlockItem(ModBlocks.INTERCOM, new Item.Settings()));
    public static final Item LOOT_CRATE = register("caisse", new BlockItem(ModBlocks.LOOT_CRATE, new Item.Settings()));

    public static final ItemGroup GROUP = Registry.register(Registries.ITEM_GROUP, TakumaBackrooms.id("event"), FabricItemGroup.builder()
            .icon(() -> new ItemStack(CAMCORDER))
            .displayName(Text.literal("Takuma Backrooms"))
            .entries((context, entries) -> {
                for (Item item : new Item[]{CAMCORDER, WALKIE_TALKIE, JOURNAL, TOOLKIT, KEY_PIECE, CASSETTE, FUSE, PHONE, ALMOND_WATER, KNIFE, HAZMAT_HELMET, HAZMAT_CHEST, HAZMAT_LEGS, HAZMAT_BOOTS, EXIT_DOOR, FUSE_BOX, CAGE_LOCK, HIDDEN_SYMBOL, INFO_POINT, SYMBOL_PANEL, INTERCOM, LOOT_CRATE}) entries.add(item);
            })
            .build());

    private ModItems() {}

    private static Item register(String name, Item item) {
        return Registry.register(Registries.ITEM, TakumaBackrooms.id(name), item);
    }

    public static Item toolFor(Role role) {
        return switch (role) {
            case CAMERAMAN -> CAMCORDER;
            case RADIO -> WALKIE_TALKIE;
            case CARTOGRAPHE -> JOURNAL;
            case ELECTRICIEN -> TOOLKIT;
        };
    }

    public static void init() {
        // Le chargement de la classe enregistre tout.
    }
}
