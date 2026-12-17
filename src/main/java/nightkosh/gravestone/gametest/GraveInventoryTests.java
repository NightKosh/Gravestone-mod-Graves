package nightkosh.gravestone.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import nightkosh.gravestone.api.grave.EnumGraveMaterial;
import nightkosh.gravestone.block_entity.GraveStoneBlockEntity;
import nightkosh.gravestone.core.GSBlocks;
import nightkosh.gravestone.gui.container.GraveContainerMenu;
import nightkosh.gravestone.gui.container.GraveInventory;

import java.util.ArrayList;
import java.util.List;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
final class GraveInventoryTests {

    private static final BlockPos POS = new BlockPos(1, 1, 1);

    private final GameTestHelper helper;
    private final GraveStoneBlockEntity grave;
    private final GraveInventory loot;
    private final Player player;
    private final Inventory inventory;
    private final GraveContainerMenu menu;

    private GraveInventoryTests(GameTestHelper helper) {
        this.helper = helper;
        helper.setBlock(POS.below(), Blocks.STONE);
        helper.setBlock(POS, GSBlocks.getGraveStone(EnumGraveMaterial.STONE));
        grave = helper.getBlockEntity(POS, GraveStoneBlockEntity.class);
        loot = grave.getInventory();
        player = newPlayer();
        inventory = player.getInventory();
        menu = new GraveContainerMenu(1, inventory, grave);
        helper.assertTrue(menu.stillValid(player), "Player cannot access test grave");
    }

    private Player newPlayer() {
        var viewer = helper.makeMockPlayer(GameType.SURVIVAL);
        var pos = helper.absolutePos(POS);
        viewer.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        return viewer;
    }

    private void fillInventory() {
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            inventory.setItem(i, new ItemStack(Items.STONE, 64));
        }
    }

    private void collect() {
        helper.assertTrue(menu.clickMenuButton(player, GraveContainerMenu.TAKE_ALL), "Take all rejected");
    }

    private void expectLoot(ItemStack... expected) {
        var actual = loot.getGraveContent();
        helper.assertTrue(actual.size() == expected.length, "Unexpected grave contents: " + actual);
        for (int i = 0; i < expected.length; i++) {
            helper.assertTrue(ItemStack.matches(actual.get(i), expected[i]),
                    "Grave slot " + i + ": expected " + expected[i] + ", got " + actual.get(i));
        }
    }

    private void expectInventory(ItemStack... expected) {
        var unmatched = new ArrayList<>(inventory.getNonEquipmentItems());
        unmatched.removeIf(ItemStack::isEmpty);
        for (var stack : expected) {
            int index = 0;
            while (index < unmatched.size() && !ItemStack.matches(stack, unmatched.get(index))) {
                index++;
            }
            helper.assertTrue(index < unmatched.size(), "Missing " + stack + " in " + unmatched);
            unmatched.remove(index);
        }
        helper.assertTrue(unmatched.isEmpty(), "Unexpected items: " + unmatched);
    }

    static void pickup(GameTestHelper helper) {
        var t = new GraveInventoryTests(helper);
        t.loot.setAdditionalItems(List.of(new ItemStack(Items.COAL), new ItemStack(Items.APPLE, 5),
                new ItemStack(Items.DIAMOND)));
        t.menu.clicked(1, 1, ContainerInput.PICKUP, t.player);
        helper.assertTrue(t.menu.getCarried().getCount() == 3, "Right click must pick up the larger half");
        t.menu.clicked(54, 0, ContainerInput.PICKUP, t.player);
        t.expectLoot(new ItemStack(Items.COAL), new ItemStack(Items.APPLE, 2), new ItemStack(Items.DIAMOND));
        t.menu.clicked(1, 0, ContainerInput.PICKUP, t.player);
        t.menu.clicked(54, 0, ContainerInput.PICKUP, t.player);
        t.expectLoot(new ItemStack(Items.COAL), new ItemStack(Items.DIAMOND));
        t.expectInventory(new ItemStack(Items.APPLE, 5));
        helper.assertTrue(t.menu.getCarried().isEmpty(), "Items left on cursor");
        helper.succeed();
    }

    static void shiftClick(GameTestHelper helper) {
        var t = new GraveInventoryTests(helper);
        t.loot.setAdditionalItems(List.of(new ItemStack(Items.COAL), new ItemStack(Items.APPLE, 4),
                new ItemStack(Items.DIAMOND)));
        t.menu.clicked(1, 0, ContainerInput.QUICK_MOVE, t.player);
        t.expectLoot(new ItemStack(Items.COAL), new ItemStack(Items.DIAMOND));
        t.expectInventory(new ItemStack(Items.APPLE, 4));
        for (int i = 54; i < t.menu.slots.size(); i++) {
            if (t.menu.getSlot(i).hasItem()) {
                t.menu.clicked(i, 0, ContainerInput.QUICK_MOVE, t.player);
            }
        }
        t.expectLoot(new ItemStack(Items.COAL), new ItemStack(Items.DIAMOND));
        t.expectInventory(new ItemStack(Items.APPLE, 4));
        helper.succeed();
    }

    static void partialTransfer(GameTestHelper helper) {
        var t = new GraveInventoryTests(helper);
        t.fillInventory();
        t.inventory.setItem(0, new ItemStack(Items.APPLE, 63));
        t.loot.setAdditionalItems(List.of(new ItemStack(Items.DIAMOND), new ItemStack(Items.APPLE, 64)));
        t.menu.clicked(1, 0, ContainerInput.QUICK_MOVE, t.player);
        t.expectLoot(new ItemStack(Items.DIAMOND), new ItemStack(Items.APPLE, 63));
        helper.assertTrue(t.inventory.countItem(Items.APPLE) == 64, "Shift click did not fill stack");
        t.collect();
        t.expectLoot(new ItemStack(Items.DIAMOND), new ItemStack(Items.APPLE, 63));
        t.inventory.setItem(0, new ItemStack(Items.APPLE, 62));
        t.collect();
        t.expectLoot(new ItemStack(Items.DIAMOND), new ItemStack(Items.APPLE, 61));
        helper.assertTrue(t.inventory.countItem(Items.APPLE) == 64, "Take all skipped a later matching stack");
        helper.assertTrue(t.inventory.countItem(Items.STONE) == 35 * 64, "Occupied slots changed");
        helper.succeed();
    }

    static void takeAll(GameTestHelper helper) {
        var t = new GraveInventoryTests(helper);
        t.collect();
        t.fillInventory();
        t.inventory.setItem(9, ItemStack.EMPTY);
        t.loot.setAdditionalItems(List.of(new ItemStack(Items.IRON_HELMET), new ItemStack(Items.SHIELD)));
        t.collect();
        t.collect();
        t.expectLoot(new ItemStack(Items.SHIELD));
        helper.assertTrue(t.inventory.getItem(9).is(Items.IRON_HELMET), "Helmet not in free inventory slot");
        helper.assertTrue(t.player.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "Helmet auto-equipped");
        helper.assertTrue(t.player.getOffhandItem().isEmpty(), "Shield moved to offhand");
        t.inventory.setItem(0, ItemStack.EMPTY);
        t.collect();
        t.collect();
        t.expectLoot();
        helper.assertTrue(t.inventory.getItem(0).is(Items.SHIELD), "Shield not in free hotbar slot");
        helper.assertTrue(t.inventory.countItem(Items.SHIELD) == 1 && t.inventory.countItem(Items.IRON_HELMET) == 1,
                "Repeated take all duplicated equipment");
        helper.succeed();
    }

    static void components(GameTestHelper helper) {
        var t = new GraveInventoryTests(helper);
        var apple = new ItemStack(Items.APPLE, 4);
        apple.set(DataComponents.CUSTOM_NAME, Component.literal("Keepsake"));
        var sword = new ItemStack(Items.IRON_SWORD);
        sword.setDamageValue(17);
        t.inventory.setItem(0, new ItemStack(Items.APPLE, 2));
        t.loot.setAdditionalItems(List.of(apple.copy(), sword.copy(), new ItemStack(Items.IRON_SWORD)));
        t.collect();
        t.expectLoot();
        t.expectInventory(new ItemStack(Items.APPLE, 2), apple, sword, new ItemStack(Items.IRON_SWORD));
        helper.succeed();
    }

    static void capacity(GameTestHelper helper) {
        var t = new GraveInventoryTests(helper);
        for (int size : List.of(1, 53, 54, 55, 100)) {
            t.inventory.clearContent();
            t.loot.clearContent();
            for (int i = 0; i < size; i++) {
                t.loot.addInventoryContent(new ItemStack(Items.APPLE, 64));
            }
            t.collect();
            t.collect();
            int moved = Math.min(size, Inventory.INVENTORY_SIZE);
            helper.assertTrue(t.inventory.countItem(Items.APPLE) == moved * 64, "Wrong transfer for " + size + " stacks");
            helper.assertTrue(t.loot.getGraveContent().size() == size - moved &&
                    t.loot.getGraveContent().stream().allMatch(s -> s.is(Items.APPLE) && s.getCount() == 64),
                    "Lost or duplicated leftovers for " + size + " stacks");
        }
        helper.succeed();
    }

    static void sharedGrave(GameTestHelper helper) {
        var t = new GraveInventoryTests(helper);
        var other = t.newPlayer();
        var second = new GraveContainerMenu(2, other.getInventory(), t.grave);
        t.loot.addInventoryContent(new ItemStack(Items.DIAMOND, 7));
        t.collect();
        helper.assertTrue(second.clickMenuButton(other, GraveContainerMenu.TAKE_ALL), "Second viewer rejected");
        t.expectInventory(new ItemStack(Items.DIAMOND, 7));
        helper.assertTrue(other.getInventory().isEmpty(), "Second viewer duplicated loot");
        t.expectLoot();
        t.loot.addInventoryContent(new ItemStack(Items.COAL));
        helper.setBlock(POS, Blocks.AIR);
        helper.assertTrue(!t.menu.clickMenuButton(t.player, GraveContainerMenu.TAKE_ALL), "Removed grave still accessible");
        t.expectInventory(new ItemStack(Items.DIAMOND, 7));
        helper.succeed();
    }

}
