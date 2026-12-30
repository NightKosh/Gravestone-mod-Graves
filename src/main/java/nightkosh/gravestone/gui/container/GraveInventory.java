package nightkosh.gravestone.gui.container;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import nightkosh.gravestone.api.grave.GraveLoot;
import nightkosh.gravestone.block_entity.GraveStoneBlockEntity;
import nightkosh.gravestone.core.config.GSConfigs;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static nightkosh.gravestone.ModGraveStone.LOGGER;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
public class GraveInventory implements Container {

    public static final int DEFAULT_INVENTORY_SIZE = 54;
    private static final String TAG_GRAVE_LOOT = "GraveLoot";
    private final GraveStoneBlockEntity grave;
    protected List<ItemStack> items = new ArrayList<>(DEFAULT_INVENTORY_SIZE);
    private GraveLoot loot;

    public GraveInventory(GraveStoneBlockEntity grave) {
        this.grave = grave;
    }

    public void setLoot(GraveLoot loot) {
        this.loot = loot;
        setChanged();
    }

    public void readItems(@Nonnull ValueInput in) {
        loot = in.read(TAG_GRAVE_LOOT, GraveLoot.CODEC).orElse(null);
        if (loot == null && in.read(TAG_GRAVE_LOOT, Codec.PASSTHROUGH).isPresent()) {
            LOGGER.error("Ignoring malformed grave loot at {}", grave.getBlockPos().toShortString());
        }
        var saved = in.listOrEmpty("Items", ItemStack.CODEC);
        items = new ArrayList<>(DEFAULT_INVENTORY_SIZE);
        for (var stack : saved) {
            addInventoryContent(stack);
        }
        if (loot != null && !saved.isEmpty() && items.isEmpty()) {
            LOGGER.error("Discarding grave loot table {} at {}: existing stacks could not be decoded",
                    loot.table(), grave.getBlockPos().toShortString());
            loot = null;
        }
    }

    public void saveItems(@Nonnull ValueOutput out) {
        if (loot != null) {
            out.store(TAG_GRAVE_LOOT, GraveLoot.CODEC, loot);
            if (items.isEmpty()) {
                return;
            }
        }
        var list = out.list("Items", ItemStack.CODEC);
        for (var s : items) {
            list.add(s);
        }
    }

    @Override
    public boolean isEmpty() {
        return loot == null && items.isEmpty();
    }

    public void addInventoryContent(ItemStack stack) {
        if (stack != null && !stack.isEmpty()) {
            items.add(stack);
        }
    }

    public int getSizeInventoryForGui() {
        return Math.max(items.size(), DEFAULT_INVENTORY_SIZE);
    }

    /**
     * Set items as grave loot
     *
     * @param items Saving items
     */
    public void setItems(List<ItemStack> items) {
        if (items != null) {
            int savedItems;
            //TODO filter items count in event, to avoid manual items drop
            if (GSConfigs.GRAVE_ITEMS_COUNT.get() == 100) {
                savedItems = items.size();
            } else {
                savedItems = items.size() * GSConfigs.GRAVE_ITEMS_COUNT.get() / 100;
            }
            Collections.shuffle(items, new Random());

            for (var item : items) {
                if (item != null && item != ItemStack.EMPTY && savedItems > 0) {
                    addInventoryContent(item);
                    savedItems--;
                } else {
                    dropItem(item);
                }
            }
            setChanged();
        }
    }

    public void setAdditionalItems(ItemStack[] items) {
        if (items != null) {
            for (var item : items) {
                addInventoryContent(item);
            }
        }
    }

    public void setAdditionalItems(List<ItemStack> items) {
        if (items != null) {
            for (var item : items) {
                addInventoryContent(item);
            }
        }
    }

    /**
     * Drop item
     *
     * @param stack Dropping item
     */
    public static void dropItem(ItemStack stack, Level level, BlockPos pos) {
        if (stack != null && !stack.isEmpty()) {
            if (GSConfigs.DEBUG_MODE.get()) {
                LOGGER.info("Grave drop: {} x {}, at {}", stack.getHoverName().getString(), stack.getCount(), pos.toShortString());
            }

            var entityItem = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack.copy());
            entityItem.setDeltaMovement(
                    0, level.getRandom().nextGaussian() * 0.1, 0);
            if (!level.addFreshEntity(entityItem)) {
                LOGGER.warn("Grave drop rejected at {} in {}: {}", pos.toShortString(),
                        level.dimension().identifier(), stack);
            }
        }
    }

    public void dropItem(ItemStack stack) {
        dropItem(stack, grave.getLevel(), grave.getBlockPos());
    }

    /*
     * Drop all holding items
     */
    public void dropAllItems() {
        unpackLootTable();
        items.forEach(this::dropItem);
        items.clear();
        setChanged();
    }

    public List<ItemStack> getGraveContent() {
        return items;
    }

    @Nonnull
    @Override
    public ItemStack getItem(int slot) {
        unpackLootTable();
        if (slot < 0 || slot >= items.size()) {
            return ItemStack.EMPTY;
        }
        return items.get(slot);
    }

    @Override
    public void setItem(int slot, @Nonnull ItemStack stack) {
        if (slot < 0) {
            return;
        }
        boolean client = grave != null &&
                grave.getLevel() != null &&
                grave.getLevel().isClientSide();
        if (client && !stack.isEmpty()) {
            while (items.size() <= slot) {
                items.add(ItemStack.EMPTY);
            }
        }
        if (slot < items.size()) {
            if (!client && stack.isEmpty()) {
                items.remove(slot);
            } else {
                items.set(slot, stack);
            }
            setChanged();
        }
    }

    @Nonnull
    @Override
    public ItemStack removeItem(int slot, int amount) {
        var stack = getItem(slot);
        if (!stack.isEmpty()) {
            if (stack.getCount() <= amount) {
                items.remove(slot);
            } else {
                stack = stack.split(amount);
                if (stack.getCount() == 0) {
                    items.remove(slot);
                }
            }
        }
        return stack;
    }

    @Nonnull
    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        var stack = getItem(slot);
        if (!stack.isEmpty()) {
            items.remove(slot);
        }
        return stack;
    }

    @Override
    public void setChanged() {
        if (grave != null) {
            grave.setChanged();
        }
    }

    @Override
    public int getContainerSize() {
        return getSizeInventoryForGui();
    }

    @Override
    public void clearContent() {
        loot = null;
        items.clear();
        setChanged();
    }

    @Override
    public boolean stillValid(@Nonnull Player player) {
        return player.level().getBlockEntity(this.grave.getBlockPos()) == this.grave &&
                player.distanceToSqr(
                        this.grave.getBlockPos().getX() + 0.5,
                        this.grave.getBlockPos().getY() + 0.5,
                        this.grave.getBlockPos().getZ() + 0.5) < 64;
    }

    public void unpackLootTable() {
        if (loot != null && grave.getLevel() instanceof ServerLevel level) {
            var pending = loot;
            loot = null;
            var pos = grave.getBlockPos();
            if (items.isEmpty()) {
                try {
                    pending.generate(level, pos)
                            .ifPresentOrElse(this::setAdditionalItems,
                                    () -> LOGGER.error("Discarding grave loot {} at {} in {}: missing loot table, factory or loot parameters",
                                            pending.table(), pos.toShortString(), level.dimension().identifier()));
                } catch (RuntimeException e) {
                    LOGGER.error("Discarding grave loot {} at {} in {}: generation failed",
                            pending.table(), pos.toShortString(), level.dimension().identifier(), e);
                }
            } else {
                LOGGER.error("Discarding conflicting grave loot table {} at {} in {}: preserving {} existing stacks",
                        pending.table(), pos.toShortString(), level.dimension().identifier(), items.size());
            }
            setChanged();
        }
    }

}
