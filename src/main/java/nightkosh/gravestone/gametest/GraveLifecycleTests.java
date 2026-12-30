package nightkosh.gravestone.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import nightkosh.gravestone.api.grave.GraveLoot;
import nightkosh.gravestone.block_entity.GraveStoneBlockEntity;
import nightkosh.gravestone.core.config.GSConfigs;
import nightkosh.gravestone.gui.container.GraveContainerMenu;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static nightkosh.gravestone.gametest.GraveLootTests.fixedLoot;
import static nightkosh.gravestone.gametest.GravePersistenceTests.reload;
import static nightkosh.gravestone.gametest.GraveTestFixture.POS;

final class GraveLifecycleTests {
    static void idle(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        t.loot.setLoot(fixedLoot());
        var level = helper.getLevel();
        var pos = t.grave.getBlockPos();
        boolean before = GSConfigs.REMOVE_EMPTY_GRAVES.get();
        try {
            GSConfigs.REMOVE_EMPTY_GRAVES.set(true);
            for (int i = 0; i < 500; i++) {
                GraveStoneBlockEntity.serverTick(level, pos, t.grave.getBlockState(), t.grave);
            }
            helper.assertTrue(level.getBlockEntity(pos) == t.grave && !t.grave.isEmpty()
                    && t.loot.getGraveContent().isEmpty(), "Idle grave removed or rolled early");
            GravePersistenceTests.expectSavedChange(t, t.loot::clearContent);
            helper.assertTrue(reload(t).getInventory().getItem(0).isEmpty(), "Cleared table generated loot");
        } finally {
            GSConfigs.REMOVE_EMPTY_GRAVES.set(before);
        }
        helper.succeed();
    }

    static void factory(GameTestHelper helper, boolean reenter) {
        var t = new GraveTestFixture(helper);
        var table = Identifier.withDefaultNamespace(reenter ? "blocks/iron_block" : "blocks/coal_block");
        var calls = new AtomicInteger();
        GraveLoot.register(table, (level, pos, context) -> {
            if (calls.incrementAndGet() != 1) throw new AssertionError("Factory called twice");
            if (!reenter) return Optional.empty();
            var grave = (GraveStoneBlockEntity) level.getBlockEntity(pos);
            grave.getInventory().getItem(0);
            return Optional.of(new LootParams.Builder(level).create(LootContextParamSets.EMPTY));
        });
        t.loot.setLoot(new GraveLoot(table, 17, new CompoundTag()));
        GravePersistenceTests.expectSavedChange(t, () -> t.loot.getItem(0));
        var inv = reload(t).getInventory();
        var expected = reenter ? new ItemStack(Items.IRON_BLOCK) : ItemStack.EMPTY;
        helper.assertTrue(ItemStack.matches(inv.getItem(0), expected) && inv.getItem(1).isEmpty()
                && calls.get() == 1 && inv.isEmpty() != reenter, "Wrong result on re-entry or empty factory");
        helper.succeed();
    }

    // Vanilla glass drops nothing without Silk Touch. A bookshelf drops exactly three books.
    private static GraveLoot blockLoot(boolean glass) {
        var table = Identifier.withDefaultNamespace(glass ? "blocks/glass" : "blocks/bookshelf");
        GraveLoot.register(table, (level, pos, context) -> Optional.of(new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.BLOCK_STATE, (glass ? Blocks.GLASS : Blocks.BOOKSHELF).defaultBlockState())
                .withParameter(LootContextParams.TOOL, new ItemStack(Items.IRON_AXE))
                .create(LootContextParamSets.BLOCK)));
        return new GraveLoot(table, 42, new CompoundTag());
    }

    static void transfer(GameTestHelper helper, int space) {
        var t = new GraveTestFixture(helper);
        var loot = blockLoot(space < 0);
        var reference = loot.generate(helper.getLevel(), t.grave.getBlockPos()).orElseThrow();
        helper.assertTrue(space < 0 ? reference.isEmpty() : reference.size() == 1
                && ItemStack.matches(reference.getFirst(), new ItemStack(Items.BOOK, 3)), "Unexpected vanilla loot");
        t.loot.setLoot(loot);
        t.fillInventory();
        if (space > 0) t.inventory.setItem(0, new ItemStack(Items.BOOK, 64 - space));
        var menu = t.grave.createMenu(2, t.inventory, t.player);
        helper.assertTrue(menu.clickMenuButton(t.player, GraveContainerMenu.TAKE_ALL), "Take all rejected");
        var restored = reload(t);
        helper.assertTrue(!restored.saveWithFullMetadata(helper.getLevel().registryAccess()).contains("GraveLoot"),
                "Unconsumed table after opening");
        restored.createMenu(3, t.inventory, t.player);
        var expected = space < 0 ? ItemStack.EMPTY : new ItemStack(Items.BOOK, 3 - space);
        var inv = restored.getInventory();
        helper.assertTrue(ItemStack.matches(inv.getItem(0), expected) && inv.getItem(1).isEmpty()
                && t.inventory.countItem(Items.BOOK) == (space > 0 ? 64 : 0)
                && t.inventory.countItem(Items.STONE) == (space > 0 ? 35 : 36) * 64, "Wrong transfer after reload");
        helper.succeed();
    }

    static void viewers(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        var other = t.newPlayer();
        t.loot.setLoot(fixedLoot());
        var first = t.grave.createMenu(2, t.inventory, t.player);
        var second = t.grave.createMenu(3, other.getInventory(), other);
        helper.assertTrue(first.clickMenuButton(t.player, GraveContainerMenu.TAKE_ALL)
                && second.clickMenuButton(other, GraveContainerMenu.TAKE_ALL), "Menu rejected");
        t.expectInventory(new ItemStack(Items.DIAMOND_BLOCK));
        helper.assertTrue(other.getInventory().countItem(Items.DIAMOND_BLOCK) == 0 && reload(t).isEmpty(),
                "Concurrent viewers duplicated loot");
        helper.succeed();
    }

    static void destroy(GameTestHelper helper, boolean broken) {
        var t = new GraveTestFixture(helper);
        t.loot.setLoot(broken ? new GraveLoot(GameTests.id("missing"), 7, new CompoundTag()) : fixedLoot());
        helper.runAfterDelay(2, () -> {
            var menu = broken ? t.menu : t.grave.createMenu(2, t.inventory, t.player);
            helper.assertTrue(helper.getLevel().destroyBlock(t.grave.getBlockPos(), true, t.player), "Cannot destroy");
            helper.assertTrue(!menu.stillValid(t.player) && !menu.clickMenuButton(t.player, GraveContainerMenu.TAKE_ALL)
                    && t.loot.isEmpty(), "Stale menu accepted transfer");
            t.expectInventory();
            helper.assertItemEntityCountIs(Items.DIAMOND_BLOCK, POS, 2, broken ? 0 : 1);
            helper.succeed();
        });
    }
}
