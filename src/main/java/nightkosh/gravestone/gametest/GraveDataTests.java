package nightkosh.gravestone.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import nightkosh.gravestone.capability.Backups;
import nightkosh.gravestone.core.config.GSConfigs;
import nightkosh.gravestone.helper.BackupsHelper;

import java.util.List;

import static nightkosh.gravestone.gametest.GravePersistenceTests.load;
import static nightkosh.gravestone.gametest.GravePersistenceTests.reload;

final class GraveDataTests {
    static void malformed(GameTestHelper helper, String kind) {
        var t = new GraveTestFixture(helper);
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setDamageValue(37);
        t.loot.setAdditionalItems(List.of(sword, new ItemStack(Items.APPLE, 3),
                new ItemStack(Items.SHIELD), new ItemStack(Items.BOOK, 2)));
        var tag = t.grave.saveWithFullMetadata(helper.getLevel().registryAccess());
        var items = tag.getList("Items").orElseThrow();
        var expected = items.copy();
        var pending = new CompoundTag();
        pending.putString("LootTable", "minecraft:blocks/diamond_block");
        pending.putLong("LootTableSeed", 7);
        pending.put("Context", new CompoundTag());
        switch (kind) {
            case "unknown_with_table" -> {
                items.compoundStream().forEach(item -> item.putString("id", "missing:removed"));
                // Register a functioning factory so a missing factory cannot mask an unintended roll.
                GraveLootTests.fixedLoot();
            }
            case "no_seed" -> pending.remove("LootTableSeed");
            case "no_context" -> pending.remove("Context");
            case "bad_table_id" -> pending.putString("LootTable", "not a valid id");
            default -> throw new IllegalArgumentException(kind);
        }
        tag.put("GraveLoot", pending);
        var grave = load(t, tag);
        grave.createMenu(2, t.inventory, t.player);
        var saved = reload(t).saveWithFullMetadata(helper.getLevel().registryAccess());
        helper.assertTrue(!saved.contains("GraveLoot"), "Broken loot survived");
        var actual = saved.getList("Items").orElseThrow();
        if (kind.equals("unknown_with_table")) {
            helper.assertTrue(actual.isEmpty(), "Unexpected replacement loot: " + actual);
        } else {
            helper.assertTrue(expected.equals(actual), "Malformed loot changed valid items");
        }
        helper.succeed();
    }

    static void backups(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        var level = helper.getLevel();
        var before = GSConfigs.CREATE_BACKUPS.get();
        try {
            GSConfigs.CREATE_BACKUPS.set(true);
            for (int i = 1; i <= 6; i++) {
                var stack = new ItemStack(Items.IRON_SWORD);
                stack.setDamageValue(i);
                BackupsHelper.addBackup(t.player, level, t.grave.getBlockPos(), List.of(stack));
                stack.setDamageValue(99);
            }
            var respawn = t.newPlayer();
            BackupsHelper.clonePlayer(t.player, respawn);
            BackupsHelper.getBackup(t.player, 0).getItems().clear();
            var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            BackupsHelper.getBackups(respawn).write(out);
            var restored = new Backups();
            restored.read(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
            helper.assertTrue(restored.getBackups().size() == 5, "Incorrect backup rotation");
            for (int i = 0; i < 5; i++) {
                var backup = restored.getBackup(i);
                var expected = new ItemStack(Items.IRON_SWORD);
                expected.setDamageValue(6 - i);
                helper.assertTrue(backup.getPos().equals(t.grave.getBlockPos()) && backup.getDimension() == level.dimension()
                        && backup.getItems().size() == 1 && ItemStack.matches(backup.getItems().getFirst(), expected),
                        "Backup changed at index " + i);
            }
        } finally {
            GSConfigs.CREATE_BACKUPS.set(before);
        }
        helper.succeed();
    }
}
