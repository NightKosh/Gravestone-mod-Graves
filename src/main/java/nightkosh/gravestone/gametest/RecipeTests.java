package nightkosh.gravestone.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;
import nightkosh.gravestone.api.grave.EnumGraveMaterial;
import nightkosh.gravestone.api.grave.EnumGraveType;
import nightkosh.gravestone.core.GSBlocks;
import nightkosh.gravestone.core.GSItems;

import java.util.ArrayList;
import java.util.Collections;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
final class RecipeTests {

    static void run(GameTestHelper helper) {
        var chisel = GSItems.CHISEL.get();
        check(helper, "chisel", grid(0, Items.STICK, 4, Items.IRON_INGOT), chisel, 1);
        for (var type : EnumGraveType.values()) {
            for (var material : EnumGraveMaterial.values()) {
                var block = material.getBlock();
                var input = switch (type) {
                    case GRAVE_STONE -> grid(0, block, 6, chisel);
                    case CROSS -> grid(1, block, 6, chisel);
                    case GRAVE_PLATE -> grid(2, block, 6, chisel);
                    case CELTIC_CROSS -> grid(3, block, 6, chisel);
                    case OBELISK -> grid(4, block, 6, chisel);
                    case DOG_GRAVE_STONE -> grid(0, block, 1, chisel, Items.BONE);
                    case CAT_GRAVE_STONE -> grid(0, block, 1, chisel, Items.COD);
                    case HORSE_GRAVE_STONE -> grid(0, block, 1, chisel, Items.APPLE);
                    case VILLAGER_GRAVE_STONE -> grid(0, block, 1, chisel, Items.EMERALD);
                };
                check(helper, type.getSerializedName() + "/" + material.getSerializedName(),
                        input, GSBlocks.getGraveBlock(type, material), 3);
            }
        }
        helper.succeed();
    }

    private static CraftingInput grid(int a, ItemLike first, int b, ItemLike second, ItemLike... extra) {
        var slots = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
        slots.set(a, new ItemStack(first));
        slots.set(b, new ItemStack(second));
        for (int i = 0; i < extra.length; i++) {
            slots.set(2 + i, new ItemStack(extra[i]));
        }
        return CraftingInput.of(3, 3, slots);
    }

    private static void check(GameTestHelper helper, String path, CraftingInput input, ItemLike expected, int count) {
        var level = helper.getLevel();
        var recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        helper.assertTrue(recipe.isPresent(), "No crafting match for " + path);
        var holder = recipe.orElseThrow();
        helper.assertTrue(holder.id().identifier().equals(GameTests.id(path)), path + " matched " + holder.id());
        var result = holder.value().assemble(input);
        helper.assertTrue(result.is(expected.asItem()) && result.getCount() == count, path + " produced " + result);
    }

}
