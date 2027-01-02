package nightkosh.gravestone.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import nightkosh.gravestone.api.grave.EnumGraveType;
import nightkosh.gravestone.block_entity.GraveStoneBlockEntity;
import nightkosh.gravestone.core.config.ConfigsHelper;
import nightkosh.gravestone.core.config.GSConfigs;

import java.util.ArrayList;
import java.util.List;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
final class GraveConfigTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    private static String dimension(GameTestHelper helper) {
        return helper.getLevel().dimension().identifier().toString();
    }

    static void blacklistedDimension(GameTestHelper helper) {
        checkDrops(helper, List.of("other:world", dimension(helper)), "", 100, 0);
    }

    static void otherDimension(GameTestHelper helper) {
        checkDrops(helper, List.of("other:world"), "other:world," + bounds(helper), 100, 5);
    }

    static void restrictedArea(GameTestHelper helper) {
        checkDrops(helper, List.of(), dimension(helper) + "," + bounds(helper), 100, 0);
    }

    private static String bounds(GameTestHelper helper) {
        var pos = helper.absolutePos(POS);
        var point = pos.getX() + "," + pos.getY() + "," + pos.getZ();
        return point + "," + point;
    }

    static void areaBounds(GameTestHelper helper) {
        String id = dimension(helper);
        String config = id + ", 5, 6, 7, -1, -2, -3; " + id + ",10,20,30,11,21,31;";
        withAreas(config, () -> {
            checkArea(helper, new BlockPos(-1, -2, -3), true);
            checkArea(helper, new BlockPos(5, 6, 7), true);
            checkArea(helper, BlockPos.ZERO, true);
            checkArea(helper, new BlockPos(10, 21, 30), true);
            checkArea(helper, new BlockPos(-2, 0, 0), false);
            checkArea(helper, new BlockPos(6, 0, 0), false);
            checkArea(helper, new BlockPos(0, -3, 0), false);
            checkArea(helper, new BlockPos(0, 7, 0), false);
            checkArea(helper, new BlockPos(0, 0, -4), false);
            checkArea(helper, new BlockPos(0, 0, 8), false);
        });
        helper.succeed();
    }

    static void invalidAreas(GameTestHelper helper) {
        String id = dimension(helper);
        String config = String.join(";",
                id + ",10,10,10,11,11,11",
                "0,0,0,1,1,1",
                ",0,0,0,1,1,1",
                "0,0,0,0,1,1,1",
                "overworld,0,0,0,1,1,1",
                id + ",0,0,0,1,1,",
                id + ",0,0,0,1,x,1",
                id + ",0,0,0,2147483648,1,1",
                id + ",20,20,20,21,21,21");
        withAreas(config, () -> {
            checkArea(helper, BlockPos.ZERO, false);
            checkArea(helper, new BlockPos(10, 10, 10), true);
            checkArea(helper, new BlockPos(21, 21, 21), true);
        });
        helper.succeed();
    }

    static void areaReload(GameTestHelper helper) {
        String id = dimension(helper);
        withAreas(id + ",0,0,0,1,1,1", () -> {
            checkArea(helper, BlockPos.ZERO, true);
            GSConfigs.RESTRICT_GRAVE_GENERATION_IN_AREA.set(id + ",2,2,2,3,3,3");
            checkArea(helper, BlockPos.ZERO, false);
            checkArea(helper, new BlockPos(2, 2, 2), true);
            GSConfigs.RESTRICT_GRAVE_GENERATION_IN_AREA.set("");
            checkArea(helper, new BlockPos(2, 2, 2), false);
        });
        helper.succeed();
    }

    private static void withAreas(String config, Runnable test) {
        String original = GSConfigs.RESTRICT_GRAVE_GENERATION_IN_AREA.get();
        try {
            GSConfigs.RESTRICT_GRAVE_GENERATION_IN_AREA.set(config);
            test.run();
        } finally {
            GSConfigs.RESTRICT_GRAVE_GENERATION_IN_AREA.set(original);
        }
    }

    private static void checkArea(GameTestHelper helper, BlockPos pos, boolean expected) {
        helper.assertTrue(ConfigsHelper.isInRestrictedArea(helper.getLevel(), pos) == expected,
                "Expected restricted=" + expected + " at " + pos);
    }

    static void saveNone(GameTestHelper helper) {
        checkDrops(helper, List.of(), "", 0, 0);
    }

    static void saveHalf(GameTestHelper helper) {
        checkDrops(helper, List.of(), "", 50, 2);
    }

    static void playerGraveTypes(GameTestHelper helper) {
        var original = GSConfigs.PLAYER_GRAVE_TYPES.get();
        try {
            GSConfigs.PLAYER_GRAVE_TYPES.set(List.of("unknown"));
            helper.assertTrue(GSConfigs.getPlayerGraveTypes().equals(GSConfigs.DEFAULT_PLAYER_TYPES), "Missing fallback");
            GSConfigs.PLAYER_GRAVE_TYPES.set(List.of("OBELISK", "obelisk", "unknown"));
            helper.assertTrue(GSConfigs.getPlayerGraveTypes().equals(List.of(EnumGraveType.OBELISK)), "Invalid selection");
            checkDrops(helper, List.of(), "", 100, 5);
        } finally {
            GSConfigs.PLAYER_GRAVE_TYPES.set(original);
        }
    }

    static void emptyPlayerGraveTypes(GameTestHelper helper) {
        checkPlayerGraveTypes(helper, List.of(), GSConfigs.DEFAULT_PLAYER_TYPES);
    }

    static void multiplePlayerGraveTypes(GameTestHelper helper) {
        checkPlayerGraveTypes(helper, List.of("obelisk", "cross"), List.of(EnumGraveType.OBELISK, EnumGraveType.CROSS));
    }

    private static void checkPlayerGraveTypes(GameTestHelper helper, List<String> configured, List<EnumGraveType> expected) {
        var original = GSConfigs.PLAYER_GRAVE_TYPES.get();
        try {
            GSConfigs.PLAYER_GRAVE_TYPES.set(configured);
            var actual = GSConfigs.getPlayerGraveTypes();
            helper.assertTrue(actual.size() == expected.size() && actual.containsAll(expected),
                    "Expected player grave types " + expected + ", got " + actual);
            checkDrops(helper, List.of(), "", 100, 5);
        } finally {
            GSConfigs.PLAYER_GRAVE_TYPES.set(original);
        }
    }

    static void saveAll(GameTestHelper helper) {
        checkDrops(helper, List.of(), "", 100, 5);
    }

    private static void checkDrops(GameTestHelper helper, List<String> blacklist, String areas, int percent, int saved) {
        helper.setBlock(POS.below(), Blocks.DIRT);
        helper.setBlock(POS, Blocks.AIR);
        helper.setBlock(POS.above(), Blocks.AIR);
        var pos = helper.absolutePos(POS);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        var expected = List.of(new ItemStack(Items.DIAMOND, 3), new ItemStack(Items.COAL, 64),
                new ItemStack(Items.APPLE, 7), new ItemStack(Items.IRON_SWORD), new ItemStack(Items.EMERALD, 12));
        for (int i = 0; i < expected.size(); i++) {
            player.getInventory().setItem(i, expected.get(i).copy());
        }

        var originalBlacklist = GSConfigs.PLAYER_GRAVES_DIMENSIONAL_BLACKLIST.get();
        int originalPercent = GSConfigs.GRAVE_ITEMS_COUNT.get();
        boolean originalEmpty = GSConfigs.GENERATE_EMPTY_PLAYER_GRAVES.get();
        try {
            GSConfigs.PLAYER_GRAVES_DIMENSIONAL_BLACKLIST.set(blacklist);
            GSConfigs.GRAVE_ITEMS_COUNT.set(percent);
            GSConfigs.GENERATE_EMPTY_PLAYER_GRAVES.set(false);
            withAreas(areas, () -> player.die(player.damageSources().generic()));
        } finally {
            GSConfigs.PLAYER_GRAVES_DIMENSIONAL_BLACKLIST.set(originalBlacklist);
            GSConfigs.GRAVE_ITEMS_COUNT.set(originalPercent);
            GSConfigs.GENERATE_EMPTY_PLAYER_GRAVES.set(originalEmpty);
        }

        var actual = new ArrayList<ItemStack>();
        if (saved == 0) {
            helper.assertTrue(helper.getLevel().isEmptyBlock(pos), "Unexpected grave at " + pos);
        } else {
            var grave = helper.getBlockEntity(POS, GraveStoneBlockEntity.class);
            helper.assertTrue(GSConfigs.getPlayerGraveTypes().contains(grave.getGraveType()), "Unexpected player grave type");
            actual.addAll(grave.getInventory().getGraveContent());
            helper.assertTrue(actual.size() == saved, "Expected " + saved + " saved stacks, got " + actual);
        }
        // The grave shuffles stacks. Check the combined contents regardless of which stacks were saved.
        for (var drop : helper.getEntities(EntityTypes.ITEM, POS, 2)) {
            actual.add(drop.getItem());
        }
        helper.assertTrue(player.getInventory().isEmpty(), "Player kept death drops");
        helper.assertTrue(actual.size() == expected.size(), "Unexpected stack count: " + actual);
        for (var stack : expected) {
            helper.assertTrue(actual.stream().anyMatch(item -> ItemStack.matches(item, stack)), "Missing stack " + stack);
        }
        helper.succeed();
    }
}
