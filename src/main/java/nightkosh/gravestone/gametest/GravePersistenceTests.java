package nightkosh.gravestone.gametest;

import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import nightkosh.gravestone.block_entity.GraveStoneBlockEntity;
import nightkosh.gravestone.gui.container.GraveContainerMenu;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
final class GravePersistenceTests {

    static void metadata(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        String owner = t.player.getUUID().toString();
        String message = "{\"text\":\"Последние слова 🌹\",\"color\":\"gold\"}";
        t.grave.setOwner(owner);
        t.grave.setAge(1234);
        t.grave.setDeathMessageJson(message);
        t.grave.setSpawner(true);

        var restored = reload(t);
        helper.assertTrue(owner.equals(restored.getOwner()), "Owner changed after reload");
        helper.assertTrue(restored.getAge() == 1234, "Age changed after reload");
        helper.assertTrue(message.equals(restored.getDeathMessageJson()), "Death message changed after reload");
        helper.assertTrue(restored.isSpawner(), "Spawner flag lost after reload");
        helper.assertTrue(restored.isEmpty(), "Empty grave gained items");
        helper.succeed();
    }

    static void items(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        var sword = new ItemStack(Items.IRON_SWORD);
        sword.setDamageValue(37);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Память"));
        t.loot.addInventoryContent(sword.copy());
        for (int i = 1; i <= 55; i++) {
            t.loot.addInventoryContent(new ItemStack(Items.APPLE, i));
        }
        var restored = reload(t);
        var items = restored.getInventory().getGraveContent();
        helper.assertTrue(items.size() == 56, "Grave contents truncated or duplicated");
        helper.assertTrue(ItemStack.matches(items.getFirst(), sword), "Sword components lost");
        for (int i = 1; i <= 55; i++) {
            helper.assertTrue(ItemStack.matches(items.get(i), new ItemStack(Items.APPLE, i)), "Wrong stack at " + i);
        }
        helper.succeed();
    }

    static void pickup(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        t.loot.addInventoryContent(new ItemStack(Items.APPLE, 5));
        expectSavedChange(t, () -> t.menu.clicked(0, 1, ContainerInput.PICKUP, t.player));
        t.menu.clicked(54, 0, ContainerInput.PICKUP, t.player);
        expectRemaining(t, new ItemStack(Items.APPLE, 2));
        t.expectInventory(new ItemStack(Items.APPLE, 3));
        helper.succeed();
    }

    static void shiftClick(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        t.loot.setAdditionalItems(List.of(new ItemStack(Items.DIAMOND, 7), new ItemStack(Items.COAL, 11)));
        expectSavedChange(t, () -> t.menu.clicked(0, 0, ContainerInput.QUICK_MOVE, t.player));
        expectRemaining(t, new ItemStack(Items.COAL, 11));
        t.expectInventory(new ItemStack(Items.DIAMOND, 7));
        helper.succeed();
    }

    static void takeAll(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        t.loot.setAdditionalItems(List.of(new ItemStack(Items.DIAMOND, 7), new ItemStack(Items.COAL, 11)));
        expectSavedChange(t, t::collect);
        var restored = reload(t);
        helper.assertTrue(restored.isEmpty(), "Loot returned after take all");
        var reopened = new GraveContainerMenu(2, t.inventory, restored);
        helper.assertTrue(reopened.clickMenuButton(t.player, GraveContainerMenu.TAKE_ALL), "Cannot reopen saved grave");
        t.expectInventory(new ItemStack(Items.DIAMOND, 7), new ItemStack(Items.COAL, 11));
        helper.succeed();
    }

    static void partialTransfer(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        t.fillInventory();
        t.inventory.setItem(0, new ItemStack(Items.APPLE, 63));
        t.loot.addInventoryContent(new ItemStack(Items.APPLE, 64));
        expectSavedChange(t, t::collect);
        expectRemaining(t, new ItemStack(Items.APPLE, 63));
        helper.assertTrue(t.inventory.countItem(Items.APPLE) == 64, "Incorrect partial transfer");
        helper.succeed();
    }

    private static void expectRemaining(GraveTestFixture t, ItemStack expected) {
        var items = reload(t).getInventory().getGraveContent();
        t.helper.assertTrue(items.size() == 1 && ItemStack.matches(items.getFirst(), expected),
                "Expected only " + expected + " after reload, got " + items);
    }

    static void expectSavedChange(GraveTestFixture t, Runnable transfer) {
        var chunk = t.helper.getLevel().getChunkAt(t.grave.getBlockPos());
        // Simulate a clean chunk immediately after autosave. Never leave shared test chunks marked clean.
        chunk.tryMarkSaved();
        try {
            transfer.run();
            t.helper.assertTrue(chunk.isUnsaved(), "Loot changed without marking the chunk for saving");
        } finally {
            chunk.markUnsaved();
        }
    }

    static GraveStoneBlockEntity reload(GraveTestFixture t) {
        var level = t.helper.getLevel();
        var pos = t.grave.getBlockPos();
        var registries = level.registryAccess();
        var tag = level.getChunkAt(pos).getBlockEntityNbtForSaving(pos, registries);
        t.helper.assertTrue(tag != null, "Chunk failed to serialize grave");
        return load(t, tag);
    }

    static GraveStoneBlockEntity load(GraveTestFixture t, CompoundTag tag) {
        var level = t.helper.getLevel();
        var pos = t.grave.getBlockPos();
        var registries = level.registryAccess();
        try {
            var bytes = new ByteArrayOutputStream();
            NbtIo.writeCompressed(tag, bytes);
            var saved = NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.create(2_097_152));
            var restored = BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, registries);
            t.helper.assertTrue(restored instanceof GraveStoneBlockEntity, "Failed to load grave block entity");
            level.removeBlockEntity(pos);
            level.setBlockEntity(restored);
            return t.helper.getBlockEntity(GraveTestFixture.POS, GraveStoneBlockEntity.class);
        } catch (IOException e) {
            throw new UncheckedIOException("Grave NBT round trip failed", e);
        }
    }
}
