package nightkosh.gravestone.gui.container;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import nightkosh.gravestone.block_entity.GraveStoneBlockEntity;
import nightkosh.gravestone.core.GSMenus;

import javax.annotation.Nonnull;

import static nightkosh.gravestone.ModGraveStone.LOGGER;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
public class GraveContainerMenu extends AbstractContainerMenu {

    public static final int PLAYER_INVENTORY_ROWS_COUNT = 3;
    public static final int ROWS_COUNT = 6;
    public static final int COLUMNS_COUNT = 9;
    public static final int SLOT_WIDTH = 18;
    public static final int TAKE_ALL = 0;
    private static final int PLAYER_START = ROWS_COUNT * COLUMNS_COUNT;
    private final Container graveInventory;

    public GraveContainerMenu(int containerId, Inventory inv, FriendlyByteBuf extraData) {
        this(containerId, inv, inv.player.level().getBlockEntity(extraData.readBlockPos()));
    }

    public GraveContainerMenu(int containerId, Inventory playerInventory, BlockEntity blockEntity) {
        super(GSMenus.GRAVE.get(), containerId);
        if (blockEntity instanceof GraveStoneBlockEntity grave && !grave.isRemoved()) {
            this.graveInventory = grave.getInventory();
        } else {
            LOGGER.warn("Ignoring stale grave menu {} in {}: found {}",
                    containerId, playerInventory.player.level().dimension().identifier(), blockEntity);
            this.graveInventory = new SimpleContainer(PLAYER_START);
        }

        graveInventory.startOpen(playerInventory.player);

        int i = 2 * SLOT_WIDTH;

        for (int row = 0; row < ROWS_COUNT; row++) {
            for (int column = 0; column < COLUMNS_COUNT; column++) {
                this.addSlot(new GraveSlot(graveInventory, column + row * COLUMNS_COUNT,
                        8 + column * SLOT_WIDTH, SLOT_WIDTH + row * SLOT_WIDTH, Slot.Section.CONTAINER));
            }
        }

        for (int row = 0; row < PLAYER_INVENTORY_ROWS_COUNT; row++) {
            for (int column = 0; column < COLUMNS_COUNT; column++) {
                this.addSlot(new Slot(playerInventory, column + row * COLUMNS_COUNT + COLUMNS_COUNT,
                        8 + column * SLOT_WIDTH, 103 + row * SLOT_WIDTH + i, Slot.Section.INVENTORY));
            }
        }

        for (int column = 0; column < COLUMNS_COUNT; column++) {
            this.addSlot(new Slot(playerInventory, column,
                    8 + column * SLOT_WIDTH, 161 + i, Slot.Section.INVENTORY));
        }
    }

    @Override
    public boolean stillValid(@Nonnull Player player) {
        return graveInventory instanceof GraveInventory && graveInventory.stillValid(player);
    }

    @Override
    public void removed(@Nonnull Player player) {
        super.removed(player);
        graveInventory.stopOpen(player);
    }

    @Nonnull
    @Override
    public ItemStack quickMoveStack(@Nonnull Player player, int slot) {
        if (slot < 0 || slot >= PLAYER_START || !stillValid(player)) {
            return ItemStack.EMPTY;
        }

        return transferToPlayer(slot);
    }

    @Override
    public boolean clickMenuButton(@Nonnull Player player, int buttonId) {
        if (buttonId != TAKE_ALL || !(graveInventory instanceof GraveInventory grave) || !stillValid(player)) {
            return false;
        }

        var items = grave.getGraveContent();
        for (int slot = 0; slot < items.size();) {
            int size = items.size();
            transferToPlayer(slot);
            // A full transfer shifts the next stack into this slot.
            if (items.size() == size) {
                slot++;
            }
        }
        return true;
    }

    private ItemStack transferToPlayer(int slot) {
        var stack = graveInventory.getItem(slot);
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }

        // Keep the original intact so removeItem can compact the grave after a full transfer.
        var remaining = stack.copy();
        if (!moveItemStackTo(remaining, PLAYER_START, slots.size(), true)) {
            return ItemStack.EMPTY;
        }

        var moved = graveInventory.removeItem(slot, stack.getCount() - remaining.getCount());
        graveInventory.setChanged();
        return moved;
    }

}
