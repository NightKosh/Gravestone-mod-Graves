package nightkosh.gravestone.gametest;

import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import nightkosh.gravestone.block.BlockGraveStone;
import nightkosh.gravestone.block.FlowerType;
import nightkosh.gravestone.block_entity.GraveStoneBlockEntity;
import nightkosh.gravestone.core.config.GSConfigs;

import static nightkosh.gravestone.gametest.GraveTestFixture.POS;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
final class GraveDestructionTests {

    private static void destroy(GraveTestFixture t, boolean dropBlock) {
        var level = t.helper.getLevel();
        var pos = t.grave.getBlockPos();
        boolean original = GSConfigs.DROP_GRAVE_BLOCK_AT_DESTRUCTION.get();
        try {
            GSConfigs.DROP_GRAVE_BLOCK_AT_DESTRUCTION.set(dropBlock);
            t.helper.assertTrue(level.destroyBlock(pos, true, t.player), "Grave could not be broken");
            t.helper.assertTrue(level.isEmptyBlock(pos) && level.getBlockEntity(pos) == null, "Grave still present");
            t.helper.assertTrue(!level.destroyBlock(pos, true, t.player), "Grave broken twice");
        } finally {
            GSConfigs.DROP_GRAVE_BLOCK_AT_DESTRUCTION.set(original);
        }
    }

    static void contents(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        var sword = new ItemStack(Items.IRON_SWORD);
        sword.setDamageValue(37);
        t.loot.addInventoryContent(sword.copy());
        t.loot.addInventoryContent(new ItemStack(Items.DIAMOND, 12));
        t.loot.addInventoryContent(new ItemStack(Items.DIAMOND, 5));
        destroy(t, false);

        t.expectLoot();
        helper.assertItemEntityCountIs(Items.DIAMOND, POS, 2, 17);
        helper.assertItemEntityCountIs(Items.IRON_SWORD, POS, 2, 1);
        helper.assertItemEntityCountIs(t.grave.getBlockState().getBlock().asItem(), POS, 2, 0);
        helper.assertTrue(helper.getEntities(EntityTypes.ITEM, POS, 2).stream()
                .anyMatch(drop -> ItemStack.matches(drop.getItem(), sword)), "Sword damage changed");
        helper.succeed();
    }

    static void graveItem(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        String message = "{\"text\":\"Remember me\"}";
        t.grave.setAge(42);
        t.grave.setDeathMessageJson(message);
        t.loot.addInventoryContent(new ItemStack(Items.EMERALD, 3));
        var item = t.grave.getBlockState().getBlock().asItem();
        destroy(t, true);

        helper.assertItemEntityCountIs(Items.EMERALD, POS, 2, 3);
        helper.assertItemEntityCountIs(item, POS, 2, 1);
        var stack = helper.getEntities(EntityTypes.ITEM, POS, 2).stream()
                .map(drop -> drop.getItem()).filter(s -> s.is(item)).findFirst().orElseThrow();
        var data = stack.get(DataComponents.CUSTOM_DATA);
        helper.assertTrue(data != null, "Missing grave item data");
        var tag = data.copyTag();
        helper.assertTrue(tag.getIntOr(GraveStoneBlockEntity.TAG_AGE, -1) == 42, "Age lost on destruction");
        helper.assertTrue(message.equals(tag.getStringOr(GraveStoneBlockEntity.TAG_DEATH_MESSAGE, "")), "Inscription lost");
        helper.succeed();
    }

    static void flower(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        helper.setBlock(POS, t.grave.getBlockState().setValue(BlockGraveStone.FLOWER, FlowerType.DANDELION));
        destroy(t, false);
        helper.assertItemEntityCountIs(Items.DANDELION, POS, 2, 1);
        helper.assertItemEntityCountIs(Items.POPPY, POS, 2, 0);
        helper.succeed();
    }

    static void explosion(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        t.loot.addInventoryContent(new ItemStack(Items.DIAMOND, 7));
        var pos = t.grave.getBlockPos();
        var center = Vec3.atCenterOf(pos);
        helper.getLevel().explode(null, center.x, center.y, center.z, 2.0F, Level.ExplosionInteraction.TNT);
        helper.assertTrue(helper.getLevel().getBlockEntity(pos) == t.grave, "Explosion destroyed the grave");
        t.expectLoot(new ItemStack(Items.DIAMOND, 7));
        helper.assertItemEntityCountIs(Items.DIAMOND, POS, 2, 0);
        helper.succeed();
    }

    static void autoRemoval(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        var level = helper.getLevel();
        var pos = t.grave.getBlockPos();
        boolean original = GSConfigs.REMOVE_EMPTY_GRAVES.get();
        try {
            GSConfigs.REMOVE_EMPTY_GRAVES.set(false);
            GraveStoneBlockEntity.serverTick(level, pos, t.grave.getBlockState(), t.grave);
            helper.assertTrue(level.getBlockEntity(pos) == t.grave, "Empty grave removed with auto removal disabled");
            GSConfigs.REMOVE_EMPTY_GRAVES.set(true);
            t.loot.addInventoryContent(new ItemStack(Items.DIAMOND, 7));
            GraveStoneBlockEntity.serverTick(level, pos, t.grave.getBlockState(), t.grave);
            helper.assertTrue(level.getBlockEntity(pos) == t.grave, "Non-empty grave removed");
            t.collect();
            GraveStoneBlockEntity.serverTick(level, pos, t.grave.getBlockState(), t.grave);
            helper.assertTrue(level.isEmptyBlock(pos), "Empty grave not removed");
            t.expectInventory(new ItemStack(Items.DIAMOND, 7));
            helper.assertItemEntityCountIs(Items.DIAMOND, POS, 2, 0);
        } finally {
            GSConfigs.REMOVE_EMPTY_GRAVES.set(original);
        }
        helper.succeed();
    }

    static void support(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        t.grave.setOwner(t.player.getUUID().toString());
        t.loot.addInventoryContent(new ItemStack(Items.DIAMOND, 7));
        helper.setBlock(POS.below(), Blocks.AIR);
        helper.assertTrue(helper.getLevel().getBlockEntity(t.grave.getBlockPos()) == t.grave,
                "Removing support destroyed an owned grave with loot");
        t.expectLoot(new ItemStack(Items.DIAMOND, 7));
        helper.assertItemEntityCountIs(Items.DIAMOND, POS, 2, 0);
        helper.succeed();
    }
}
