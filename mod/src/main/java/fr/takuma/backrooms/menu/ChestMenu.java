package fr.takuma.backrooms.menu;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Un menu en coffre, comme ceux des plugins UHC : des objets-boutons qu'on ne peut pas prendre, chaque clic
 * appelle une action puis le menu se redessine.
 */
public class ChestMenu extends GenericContainerScreenHandler {
    private final Consumer<SimpleInventory> draw;
    private final BiConsumer<Integer, Boolean> click; // (case, clic droit ?)
    private final SimpleInventory inv;

    private ChestMenu(int syncId, PlayerInventory playerInv, SimpleInventory inv, int rows, Consumer<SimpleInventory> draw, BiConsumer<Integer, Boolean> click) {
        super(rows == 6 ? ScreenHandlerType.GENERIC_9X6 : rows == 4 ? ScreenHandlerType.GENERIC_9X4 : ScreenHandlerType.GENERIC_9X3, syncId, playerInv, inv, rows);
        this.inv = inv;
        this.draw = draw;
        this.click = click;
        draw.accept(inv);
    }

    public static void open(ServerPlayerEntity player, String title, int rows, Consumer<SimpleInventory> draw, BiConsumer<Integer, Boolean> click) {
        player.openHandledScreen(new SimpleNamedScreenHandlerFactory(
                (syncId, playerInv, p) -> new ChestMenu(syncId, playerInv, new SimpleInventory(rows * 9), rows, draw, click),
                Text.literal(title)));
    }

    @Override
    public void onSlotClick(int slot, int button, SlotActionType action, PlayerEntity player) {
        // Rien ne se prend ni ne se dépose : un clic est un bouton.
        if (slot >= 0 && slot < inv.size() && (action == SlotActionType.PICKUP || action == SlotActionType.QUICK_MOVE)) {
            click.accept(slot, button == 1);
            inv.clear();
            draw.accept(inv);
            sendContentUpdates();
        }
        syncState();
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        return true;
    }
}
