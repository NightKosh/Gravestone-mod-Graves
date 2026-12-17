package nightkosh.gravestone.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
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

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
final class GraveTestFixture {

    static final BlockPos POS = new BlockPos(1, 1, 1);

    final GameTestHelper helper;
    final GraveStoneBlockEntity grave;
    final GraveInventory loot;
    final Player player;
    final Inventory inventory;
    final GraveContainerMenu menu;

    GraveTestFixture(GameTestHelper helper) {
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

    Player newPlayer() {
        var viewer = helper.makeMockPlayer(GameType.SURVIVAL);
        var pos = helper.absolutePos(POS);
        viewer.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        return viewer;
    }

    void fillInventory() {
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            inventory.setItem(i, new ItemStack(Items.STONE, 64));
        }
    }

    void collect() {
        helper.assertTrue(menu.clickMenuButton(player, GraveContainerMenu.TAKE_ALL), "Take all rejected");
    }

    void expectLoot(ItemStack... expected) {
        var actual = loot.getGraveContent();
        helper.assertTrue(actual.size() == expected.length, "Unexpected grave contents: " + actual);
        for (int i = 0; i < expected.length; i++) {
            helper.assertTrue(ItemStack.matches(actual.get(i), expected[i]),
                    "Grave slot " + i + ": expected " + expected[i] + ", got " + actual.get(i));
        }
    }

    void expectInventory(ItemStack... expected) {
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
}
