package nightkosh.gravestone.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.context.ContextKeySet;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.loot.LootParams;
import nightkosh.gravestone.api.grave.GraveLoot;
import nightkosh.gravestone.core.config.GSConfigs;
import nightkosh.gravestone.gui.container.GraveContainerMenu;

import java.util.Optional;
import java.util.UUID;

import static nightkosh.gravestone.gametest.GravePersistenceTests.reload;
import static nightkosh.gravestone.gametest.GraveTestFixture.POS;

final class GraveLootTests {

    private static GraveLoot fixedLoot() {
        // Vanilla diamond block always drops one block without an explosion.
        var table = Identifier.withDefaultNamespace("blocks/diamond_block");
        GraveLoot.register(table, (level, pos, context) -> Optional.of(
                new LootParams.Builder(level).create(new ContextKeySet.Builder().build())));
        var context = new CompoundTag();
        context.putString("variant", "test");
        return new GraveLoot(table, Long.MIN_VALUE + 37, context);
    }

    static void playerGrave(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        var owner = t.player.getUUID().toString();
        t.grave.setOwner(owner);
        var sword = new ItemStack(Items.IRON_SWORD);
        sword.setDamageValue(37);
        t.loot.addInventoryContent(sword.copy());
        var tag = t.grave.saveWithFullMetadata(helper.getLevel().registryAccess());
        helper.assertTrue(tag.contains("Items") && !tag.contains("GraveLoot"), "Player grave format changed");
        // Reuse an inventory with pending loot to catch stale state on loading legacy data.
        t.loot.setLoot(fixedLoot());
        t.grave.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
        var grave = reload(t);
        var original = GSConfigs.ONLY_OWNER_CAN_LOOT_GRAVE.get();
        try {
            GSConfigs.ONLY_OWNER_CAN_LOOT_GRAVE.set(true);
            helper.assertTrue(owner.equals(grave.getOwner()) && grave.canBeLooted(t.player), "Owner lost access");
            grave.setOwner(UUID.randomUUID().toString());
            helper.assertTrue(!grave.canBeLooted(t.player), "Stranger can loot saved grave");
            grave.setOwner(owner);
        } finally {
            GSConfigs.ONLY_OWNER_CAN_LOOT_GRAVE.set(original);
        }
        var menu = grave.createMenu(2, t.inventory, t.player);
        helper.assertTrue(menu.clickMenuButton(t.player, GraveContainerMenu.TAKE_ALL), "Cannot collect saved items");
        t.expectInventory(sword);
        helper.assertTrue(reload(t).isEmpty(), "Collected player items returned");
        helper.succeed();
    }

    static void open(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        var loot = fixedLoot();
        GravePersistenceTests.expectSavedChange(t, () -> t.loot.setLoot(loot));
        var grave = reload(t);
        var inv = grave.getInventory();
        helper.assertTrue(!grave.isEmpty() && inv.getGraveContent().isEmpty(), "Generated before opening");
        var tag = grave.saveWithFullMetadata(helper.getLevel().registryAccess());
        helper.assertTrue(!tag.contains("Items") && loot.equals(GraveLoot.CODEC.parse(NbtOps.INSTANCE,
                tag.getCompound("GraveLoot").orElseThrow()).getOrThrow()), "Pending loot changed");
        GravePersistenceTests.expectSavedChange(t, () -> grave.createMenu(2, t.inventory, t.player));
        helper.assertTrue(inv.getGraveContent().size() == 1, "Menu did not generate loot");
        grave.createMenu(3, t.inventory, t.player);
        var saved = reload(t).getInventory();
        helper.assertTrue(ItemStack.matches(saved.getItem(0), new ItemStack(Items.DIAMOND_BLOCK))
                && saved.getItem(1).isEmpty(), "Loot lost or generated twice");
        helper.succeed();
    }

    static void protectedLoot(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        t.grave.setOwner(UUID.randomUUID().toString());
        t.loot.setLoot(fixedLoot());
        var original = GSConfigs.ONLY_OWNER_CAN_LOOT_GRAVE.get();
        try {
            GSConfigs.ONLY_OWNER_CAN_LOOT_GRAVE.set(true);
            helper.assertTrue(!t.grave.canBeLooted(t.player), "Pending loot counted as an empty grave");
            helper.assertTrue(t.loot.getGraveContent().isEmpty(), "Access check generated loot");
            t.grave.setOwner(t.player.getUUID().toString());
            helper.assertTrue(t.grave.canBeLooted(t.player), "Owner denied pending loot");
            helper.assertTrue(ItemStack.matches(t.loot.removeItem(0, 1), new ItemStack(Items.DIAMOND_BLOCK)),
                    "First slot access did not generate loot");
            helper.assertTrue(t.loot.getItem(0).isEmpty() && reload(t).isEmpty(), "Loot regenerated after removal");
        } finally {
            GSConfigs.ONLY_OWNER_CAN_LOOT_GRAVE.set(original);
        }
        helper.succeed();
    }

    static void unavailable(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        t.loot.setLoot(new GraveLoot(GameTests.id("missing_factory"), 7, new CompoundTag()));
        var inv = reload(t).getInventory();
        GravePersistenceTests.expectSavedChange(t, () -> inv.getItem(0));
        var restored = reload(t);
        helper.assertTrue(!restored.saveWithFullMetadata(helper.getLevel().registryAccess()).contains("GraveLoot"),
                "Missing factory left pending loot");
        helper.assertTrue(restored.isEmpty(), "Missing factory left grave occupied");

        var missing = GameTests.id("missing_table");
        GraveLoot.register(missing, (level, pos, context) -> {
            throw new AssertionError("Missing table invoked factory");
        });
        restored.getInventory().setLoot(new GraveLoot(missing, 8, new CompoundTag()));
        restored.createMenu(2, t.inventory, t.player);
        helper.assertTrue(restored.isEmpty() && reload(t).isEmpty(), "Missing table left grave occupied");
        helper.succeed();
    }

    static void broken(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        var table = Identifier.withDefaultNamespace("blocks/gold_block");
        var attempts = new java.util.concurrent.atomic.AtomicInteger();
        GraveLoot.register(table, (level, pos, context) -> {
            attempts.incrementAndGet();
            throw new IllegalArgumentException("GameTest invalid grave loot context");
        });
        t.loot.setLoot(new GraveLoot(table, 9, new CompoundTag()));
        GravePersistenceTests.expectSavedChange(t, () -> t.grave.createMenu(2, t.inventory, t.player));
        t.loot.getItem(0);
        var restored = reload(t);
        helper.assertTrue(attempts.get() == 1 && restored.isEmpty(), "Broken loot retried or still pending");
        helper.succeed();
    }

    static void conflict(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        var sword = new ItemStack(Items.IRON_SWORD);
        sword.setDamageValue(37);
        var apples = new ItemStack(Items.APPLE, 3);
        t.loot.addInventoryContent(sword.copy());
        t.loot.addInventoryContent(apples.copy());
        var table = Identifier.withDefaultNamespace("blocks/emerald_block");
        GraveLoot.register(table, (level, pos, context) -> {
            throw new AssertionError("Existing items must prevent loot generation");
        });
        t.loot.setLoot(new GraveLoot(table, 11, new CompoundTag()));
        var grave = reload(t);
        GravePersistenceTests.expectSavedChange(t, () -> grave.createMenu(2, t.inventory, t.player));
        helper.assertTrue(!grave.saveWithFullMetadata(helper.getLevel().registryAccess()).contains("GraveLoot"),
                "Conflicting table still present after opening");
        var saved = reload(t).getInventory().getGraveContent();
        helper.assertTrue(saved.size() == 2 && ItemStack.matches(saved.get(0), sword)
                && ItemStack.matches(saved.get(1), apples), "Existing grave contents changed");
        helper.succeed();
    }

    static void destroy(GameTestHelper helper) {
        checkDrops(helper, 0, 1);
    }

    static void conflictDestroy(GameTestHelper helper) {
        checkDrops(helper, 3, 0);
    }

    private static void checkDrops(GameTestHelper helper, int apples, int diamondBlocks) {
        var t = new GraveTestFixture(helper);
        t.loot.setLoot(fixedLoot());
        if (apples > 0) {
            t.loot.addInventoryContent(new ItemStack(Items.APPLE, apples));
        }
        var grave = reload(t);
        // Let the test chunks start ticking before spawning item entities.
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(helper.getLevel().destroyBlock(grave.getBlockPos(), true, t.player), "Cannot break grave");
            helper.assertItemEntityCountIs(Items.APPLE, POS, 2, apples);
            helper.assertItemEntityCountIs(Items.DIAMOND_BLOCK, POS, 2, diamondBlocks);
            helper.succeed();
        });
    }
}
