package fr.takuma.backrooms.block;

import fr.takuma.backrooms.game.GameState;
import fr.takuma.backrooms.game.Levels;
import fr.takuma.backrooms.game.Msg;
import fr.takuma.backrooms.game.PlayerRecord;
import fr.takuma.backrooms.game.Puzzles;
import fr.takuma.backrooms.item.ModItems;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.potion.PotionUtil;
import net.minecraft.potion.Potions;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Une caisse à fouiller, une seule fois : le premier qui l'ouvre prend tout. Butin selon l'étage (fusibles,
 * soins, munitions, parfois une arme), et au Level 2 les cassettes de votre escouade.
 */
public class LootCrateBlock extends Block {
    public static final BooleanProperty OPEN = BooleanProperty.of("ouverte");

    public LootCrateBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(OPEN, false));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(OPEN);
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        if (hand != Hand.MAIN_HAND || !(player instanceof ServerPlayerEntity sp) || sp.getServer() == null) return ActionResult.PASS;
        GameState game = GameState.get(sp.getServer());
        String key = Levels.id(world) + "|" + pos.asLong();
        if (state.get(OPEN) || !game.lootedCrates.add(key)) {
            sp.sendMessage(Text.literal("Vide. Quelqu'un est passé avant vous.").styled(st -> st.withColor(Msg.MUTED)), true);
            return ActionResult.SUCCESS;
        }
        world.setBlockState(pos, state.with(OPEN, true));
        world.playSound(null, pos, SoundEvents.BLOCK_BARREL_OPEN, SoundCategory.BLOCKS, 1f, 0.8f);
        List<ItemStack> loot = new ArrayList<>();
        PlayerRecord r = game.players.get(sp.getUuid());
        if (Levels.id(world).equals(Levels.LEVEL2) && r != null && r.squad != null) {
            ItemStack cassette = Puzzles.cassetteFor(game, r.squad);
            if (!cassette.isEmpty()) loot.add(cassette);
        }
        int weapons = game.config.weapons;
        roll(loot, Levels.id(world), world.getRandom());
        if (weapons == 0) loot.removeIf(s -> Registries.ITEM.getId(s.getItem()).getNamespace().equals("tacz"));
        else if (weapons == 2 && world.getRandom().nextFloat() < 0.06f) roll(loot, Levels.id(world), world.getRandom());
        // La phrase d'abord : ranger un objet dans l'inventaire le vide (il devenait « de l'air » dans le message).
        List<String> found = new ArrayList<>();
        for (ItemStack s : loot) found.add(describe(s));
        for (ItemStack s : loot) sp.getInventory().offerOrDrop(s.copy());
        game.markDirty();
        sp.sendMessage(found.isEmpty() ? Msg.of("Vous n'avez rien trouvé dans cette caisse.", Msg.MUTED)
                : Msg.prefix().append(Text.literal("Vous avez trouvé ").styled(st -> st.withColor(Msg.TEXT)))
                    .append(Text.literal(join(found)).styled(st -> st.withColor(Msg.YELLOW)))
                    .append(Text.literal(".").styled(st -> st.withColor(Msg.TEXT))), false);
        return ActionResult.SUCCESS;
    }

    /** « 2 fusibles, 4 steaks et une pile » */
    private static String join(List<String> parts) {
        if (parts.size() == 1) return parts.get(0);
        return String.join(", ", parts.subList(0, parts.size() - 1)) + " et " + parts.get(parts.size() - 1);
    }

    private static String count(int n, String one, String many) {
        return n <= 1 ? one : n + " " + many;
    }

    /** Ce qu'on a trouvé, en français : « une pile », « 12 balles de 9 mm », « un Glock 17 ». */
    private static String describe(ItemStack s) {
        int n = s.getCount();
        if (s.isOf(ModItems.FUSE)) return count(n, "un fusible", "fusibles");
        if (s.isOf(ModItems.BATTERY)) return count(n, "une pile", "piles");
        if (s.isOf(Items.COOKED_BEEF)) return count(n, "un steak", "steaks");
        if (s.isOf(Items.BREAD)) return count(n, "un pain", "pains");
        if (s.isOf(Items.TORCH)) return count(n, "une torche", "torches");
        if (s.isOf(ModItems.ALMOND_WATER)) return count(n, "une eau d'amande", "eaux d'amande");
        if (s.isOf(ModItems.KNIFE)) return "un couteau";
        if (s.isOf(ModItems.HAZMAT_HELMET)) return "un casque de combinaison";
        if (s.isOf(ModItems.HAZMAT_CHEST)) return "une veste de combinaison";
        if (s.isOf(ModItems.HAZMAT_LEGS)) return "un pantalon de combinaison";
        if (s.isOf(ModItems.HAZMAT_BOOTS)) return "des bottes de combinaison";
        if (s.isOf(ModItems.CASSETTE)) return "une cassette de votre escouade";
        NbtCompound nbt = s.getNbt();
        if (nbt != null && nbt.contains("AmmoId")) {
            String caliber = switch (nbt.getString("AmmoId")) {
                case "tacz:9mm" -> "9 mm";
                case "tacz:357mag" -> ".357 Magnum";
                case "tacz:45acp" -> ".45 ACP";
                case "tacz:50ae" -> ".50 AE";
                default -> "pistolet";
            };
            return count(n, "une balle de " + caliber, "balles de " + caliber);
        }
        if (nbt != null && nbt.contains("GunId")) {
            return switch (nbt.getString("GunId")) {
                case "tacz:glock_17" -> "un Glock 17";
                case "tacz:m1911" -> "un M1911";
                case "tacz:rhino357" -> "un revolver Rhino";
                case "tacz:deagle" -> "un Desert Eagle";
                default -> "une arme";
            };
        }
        return n > 1 ? n + " " + s.getName().getString() : s.getName().getString();
    }

    private static ItemStack potion(net.minecraft.potion.Potion p) {
        return PotionUtil.setPotion(new ItemStack(Items.POTION), p);
    }

    /** Une arme TaCZ (si le mod est là), avec son chargeur plein. */
    private static ItemStack gun(String gunId, int ammo) {
        var item = Registries.ITEM.get(new Identifier("tacz", "modern_kinetic_gun"));
        if (item == Items.AIR) return ItemStack.EMPTY;
        ItemStack s = new ItemStack(item);
        NbtCompound nbt = s.getOrCreateNbt();
        nbt.putString("GunId", gunId);
        nbt.putInt("GunCurrentAmmoCount", ammo);
        nbt.putBoolean("HasBulletInBarrel", true);
        return s;
    }

    private static ItemStack ammo(String ammoId, int count) {
        var item = Registries.ITEM.get(new Identifier("tacz", "ammo"));
        if (item == Items.AIR) return ItemStack.EMPTY;
        ItemStack s = new ItemStack(item, count);
        s.getOrCreateNbt().putString("AmmoId", ammoId);
        return s;
    }

    private static void add(List<ItemStack> loot, ItemStack s) {
        if (!s.isEmpty()) loot.add(s);
    }

    /**
     * Butin d'une caisse. Les armes à feu sont très rares (pistolets et revolver seulement, le Desert Eagle au
     * plus), le lait d'amande et la combinaison jaune sont rares, le reste est commun.
     */
    private static void roll(List<ItemStack> loot, String level, Random random) {
        float x = random.nextFloat();
        boolean deep = !level.equals(Levels.LEVEL0);
        if (x < 0.17f) add(loot, new ItemStack(ModItems.FUSE, 1 + random.nextInt(2)));
        else if (x < 0.30f) add(loot, new ItemStack(Items.COOKED_BEEF, 3 + random.nextInt(4)));
        else if (x < 0.40f) add(loot, new ItemStack(Items.BREAD, 2 + random.nextInt(3)));
        else if (x < 0.52f) add(loot, new ItemStack(ModItems.BATTERY, 1 + random.nextInt(2)));
        else if (x < 0.59f) add(loot, new ItemStack(Items.TORCH, 3 + random.nextInt(4)));
        else if (x < 0.68f) add(loot, ammo(random.nextBoolean() ? "tacz:9mm" : "tacz:357mag", 6 + random.nextInt(7)));
        else if (x < 0.77f) add(loot, new ItemStack(ModItems.ALMOND_WATER));
        else if (x < 0.84f) add(loot, new ItemStack(ModItems.KNIFE));
        else if (x < 0.91f) {
            Item[] suit = {ModItems.HAZMAT_HELMET, ModItems.HAZMAT_CHEST, ModItems.HAZMAT_LEGS, ModItems.HAZMAT_BOOTS};
            add(loot, new ItemStack(suit[random.nextInt(suit.length)]));
        } else if (x < (deep ? 0.97f : 0.955f)) {
            add(loot, gun("tacz:glock_17", 17));
            add(loot, ammo("tacz:9mm", 8));
        } else if (x < (deep ? 0.985f : 0.97f)) {
            add(loot, gun("tacz:m1911", 7));
            add(loot, ammo("tacz:45acp", 7));
        } else if (x < (deep ? 0.995f : 0.98f)) {
            add(loot, gun("tacz:rhino357", 6));
            add(loot, ammo("tacz:357mag", 6));
        } else if (deep) {
            add(loot, gun("tacz:deagle", 7));
            add(loot, ammo("tacz:50ae", 7));
        } else {
            add(loot, new ItemStack(Items.BREAD, 2));
        }
    }
}
