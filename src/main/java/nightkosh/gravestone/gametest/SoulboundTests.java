package nightkosh.gravestone.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import nightkosh.gravestone.block_entity.GraveStoneBlockEntity;
import nightkosh.gravestone.core.GSEnchantments;
import nightkosh.gravestone.core.config.GSConfigs;

import static nightkosh.gravestone.helper.GSEnchantmentHelper.getEnchantmentHolder;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
final class SoulboundTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    private static ItemStack bound(GameTestHelper helper, Item item) {
        var stack = new ItemStack(item);
        stack.enchant(getEnchantmentHolder(helper.getLevel(), GSEnchantments.SOULBOUND), 1);
        return stack;
    }

    private static ServerPlayer player(GameTestHelper helper) {
        helper.setBlock(POS.below(), Blocks.DIRT);
        helper.setBlock(POS, Blocks.AIR);
        helper.setBlock(POS.above(), Blocks.AIR);
        var player = GraveGenerationTests.serverPlayer(helper);
        var pos = helper.absolutePos(POS);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        return player;
    }

    private static void die(Player player) {
        boolean original = GSConfigs.GENERATE_EMPTY_PLAYER_GRAVES.get();
        try {
            GSConfigs.GENERATE_EMPTY_PLAYER_GRAVES.set(false);
            player.die(player.damageSources().generic());
        } finally {
            GSConfigs.GENERATE_EMPTY_PLAYER_GRAVES.set(original);
        }
    }

    private static void expectOne(GameTestHelper helper, Player player, ItemStack expected) {
        var inventory = player.getInventory();
        helper.assertTrue(inventory.countItem(expected.getItem()) == 1
                && inventory.getNonEquipmentItems().stream().anyMatch(stack -> ItemStack.matches(stack, expected)),
                "Expected one intact " + expected + " in player inventory");
    }

    static void compatibility(GameTestHelper helper) {
        var level = helper.getLevel();
        var soulbound = getEnchantmentHolder(level, GSEnchantments.SOULBOUND);
        helper.assertTrue(soulbound.value().getMaxLevel() == 1, "Soulbound must have one level");
        helper.assertTrue(soulbound.value().isSupportedItem(new ItemStack(Items.IRON_SWORD)), "Sword not supported");
        helper.assertTrue(!soulbound.value().isSupportedItem(new ItemStack(Items.DIRT)), "Dirt accepted Soulbound");
        helper.assertTrue(!Enchantment.areCompatible(soulbound, getEnchantmentHolder(level, Enchantments.VANISHING_CURSE)),
                "Soulbound compatible with Curse of Vanishing");
        helper.assertTrue(Enchantment.areCompatible(soulbound, getEnchantmentHolder(level, Enchantments.UNBREAKING)),
                "Soulbound incompatible with Unbreaking");
        helper.succeed();
    }

    static void mixedLoot(GameTestHelper helper) {
        var player = player(helper);
        var sword = bound(helper, Items.IRON_SWORD);
        sword.setDamageValue(37);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Keepsake"));
        sword.enchant(getEnchantmentHolder(helper.getLevel(), Enchantments.UNBREAKING), 3);
        player.getInventory().setItem(0, sword.copy());
        player.getInventory().setItem(1, new ItemStack(Items.IRON_SWORD));
        die(player);

        expectOne(helper, player, sword);
        var loot = helper.getBlockEntity(POS, GraveStoneBlockEntity.class).getInventory().getGraveContent();
        helper.assertTrue(loot.size() == 1 && ItemStack.matches(loot.getFirst(), new ItemStack(Items.IRON_SWORD)),
                "Only the unenchanted sword should be in the grave");
        helper.assertTrue(helper.getEntities(EntityTypes.ITEM, POS, 2).isEmpty(), "Duplicate sword in world");
        helper.succeed();
    }

    static void equipment(GameTestHelper helper) {
        var player = player(helper);
        var helmet = bound(helper, Items.IRON_HELMET);
        var shield = bound(helper, Items.SHIELD);
        player.setItemSlot(EquipmentSlot.HEAD, helmet.copy());
        player.setItemSlot(EquipmentSlot.OFFHAND, shield.copy());
        die(player);

        var next = GraveGenerationTests.serverPlayer(helper);
        next.restoreFrom(player, false);
        helper.assertTrue(ItemStack.matches(next.getItemBySlot(EquipmentSlot.HEAD), helmet), "Helmet not equipped");
        helper.assertTrue(ItemStack.matches(next.getItemBySlot(EquipmentSlot.OFFHAND), shield), "Shield not in offhand");
        helper.assertTrue(next.getInventory().getNonEquipmentItems().stream().allMatch(ItemStack::isEmpty),
                "Equipment duplicated in inventory");
        helper.assertTrue(helper.getLevel().isEmptyBlock(helper.absolutePos(POS)), "Soulbound-only loot created a grave");
        helper.assertTrue(helper.getEntities(EntityTypes.ITEM, POS, 2).isEmpty(), "Equipment dropped in world");
        helper.succeed();
    }

    static void sameSlots(GameTestHelper helper) {
        var old = player(helper);
        var sword = bound(helper, Items.DIAMOND_SWORD);
        sword.setDamageValue(37);
        old.getInventory().setItem(7, sword.copy());
        old.getInventory().setItem(31, sword.copy());
        old.getInventory().setItem(0, new ItemStack(Items.APPLE));
        die(old);

        var next = GraveGenerationTests.serverPlayer(helper);
        next.restoreFrom(old, false);
        var inventory = next.getInventory();
        helper.assertTrue(ItemStack.matches(inventory.getItem(7), sword) && ItemStack.matches(inventory.getItem(31), sword)
                && inventory.countItem(Items.DIAMOND_SWORD) == 2, "Identical swords changed slots or duplicated");
        helper.assertTrue(old.getInventory().isEmpty() && inventory.getItem(0).isEmpty(), "Unexpected retained items");
        var loot = helper.getBlockEntity(POS, GraveStoneBlockEntity.class).getInventory().getGraveContent();
        helper.assertTrue(loot.size() == 1 && loot.getFirst().is(Items.APPLE), "Incorrect grave contents");
        helper.succeed();
    }

    static void fullInventory(GameTestHelper helper) {
        var old = player(helper);
        var inventory = old.getInventory();
        int size = inventory.getNonEquipmentItems().size();
        for (int slot = 0; slot < size; slot++) {
            var sword = bound(helper, Items.IRON_SWORD);
            sword.setDamageValue(slot + 1);
            inventory.setItem(slot, sword);
        }
        var boots = bound(helper, Items.IRON_BOOTS);
        old.setItemSlot(EquipmentSlot.FEET, boots.copy());
        die(old);
        var next = GraveGenerationTests.serverPlayer(helper);
        next.restoreFrom(old, false);
        for (int slot = 0; slot < size; slot++) {
            var stack = next.getInventory().getItem(slot);
            helper.assertTrue(stack.is(Items.IRON_SWORD) && stack.getDamageValue() == slot + 1,
                    "Wrong sword in slot " + slot);
        }
        helper.assertTrue(ItemStack.matches(next.getItemBySlot(EquipmentSlot.FEET), boots), "Boots lost on overflow");
        helper.assertTrue(helper.getLevel().isEmptyBlock(helper.absolutePos(POS)), "Unexpected grave");
        helper.assertTrue(helper.getEntities(EntityTypes.ITEM, POS, 2).isEmpty(), "Unexpected drops");
        helper.succeed();
    }

    static void gravesDisabled(GameTestHelper helper) {
        var player = player(helper);
        var pickaxe = bound(helper, Items.DIAMOND_PICKAXE);
        player.getInventory().setItem(0, pickaxe.copy());
        player.getInventory().setItem(1, new ItemStack(Items.COAL, 7));
        boolean original = GSConfigs.GENERATE_PLAYER_GRAVES.get();
        try {
            GSConfigs.GENERATE_PLAYER_GRAVES.set(false);
            die(player);
        } finally {
            GSConfigs.GENERATE_PLAYER_GRAVES.set(original);
        }
        expectOne(helper, player, pickaxe);
        helper.assertItemEntityCountIs(Items.COAL, POS, 2, 7);
        helper.assertTrue(helper.getEntities(EntityTypes.ITEM, POS, 2).size() == 1, "Unexpected extra drops");
        helper.assertTrue(helper.getLevel().isEmptyBlock(helper.absolutePos(POS)), "Disabled grave generated");
        helper.succeed();
    }

    static void logoutBeforeRespawn(GameTestHelper helper) {
        var old = player(helper);
        var profile = old.getGameProfile();
        var sword = bound(helper, Items.DIAMOND_SWORD);
        sword.setDamageValue(42);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Наследие"));
        var bow = bound(helper, Items.BOW);
        var helmet = bound(helper, Items.IRON_HELMET);
        var shield = bound(helper, Items.SHIELD);
        old.getInventory().setItem(6, sword.copy());
        old.getInventory().setItem(28, bow.copy());
        old.setItemSlot(EquipmentSlot.HEAD, helmet.copy());
        old.setItemSlot(EquipmentSlot.OFFHAND, shield.copy());
        old.getInventory().setItem(0, new ItemStack(Items.APPLE));
        old.setHealth(0);
        die(old);

        // Round-trip the dead player's save data before the server creates the respawned player.
        var registries = helper.getLevel().registryAccess();
        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        old.saveWithoutId(out);
        var rejoined = GraveGenerationTests.serverPlayer(helper, profile);
        rejoined.load(TagValueInput.create(ProblemReporter.DISCARDING, registries, out.buildResult()));
        helper.assertTrue(rejoined.isDeadOrDying(), "Rejoined player must still be dead");
        var next = GraveGenerationTests.serverPlayer(helper, profile);
        next.restoreFrom(rejoined, false);

        var inventory = next.getInventory();
        helper.assertTrue(ItemStack.matches(inventory.getItem(6), sword), "Hotbar sword changed after rejoin");
        helper.assertTrue(ItemStack.matches(inventory.getItem(28), bow), "Bow changed after rejoin");
        helper.assertTrue(ItemStack.matches(next.getItemBySlot(EquipmentSlot.HEAD), helmet), "Helmet lost after rejoin");
        helper.assertTrue(ItemStack.matches(next.getItemBySlot(EquipmentSlot.OFFHAND), shield), "Shield lost after rejoin");
        helper.assertTrue(inventory.getNonEquipmentItems().stream().filter(stack -> !stack.isEmpty()).count() == 2
                && rejoined.getInventory().isEmpty(), "Unexpected items after respawn");
        var loot = helper.getBlockEntity(POS, GraveStoneBlockEntity.class).getInventory().getGraveContent();
        helper.assertTrue(loot.size() == 1 && loot.getFirst().is(Items.APPLE), "Incorrect grave contents after rejoin");
        helper.assertTrue(helper.getEntities(EntityTypes.ITEM, POS, 2).isEmpty(), "Unexpected drops after rejoin");
        helper.succeed();
    }

    static void respawn(GameTestHelper helper) {
        var old = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        var next = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        var sword = bound(helper, Items.DIAMOND_SWORD);
        sword.setDamageValue(42);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Наследие"));
        var bow = bound(helper, Items.BOW);
        old.getInventory().setItem(2, sword.copy());
        old.getInventory().setItem(12, bow.copy());
        old.getInventory().setItem(13, new ItemStack(Items.APPLE));

        NeoForge.EVENT_BUS.post(new PlayerEvent.Clone(next, old, true));
        expectOne(helper, next, sword);
        expectOne(helper, next, bow);
        helper.assertTrue(old.getInventory().getItem(2).isEmpty() && old.getInventory().getItem(12).isEmpty(),
                "Soulbound items remained on original player");
        helper.assertTrue(next.getInventory().countItem(Items.APPLE) == 0 && old.getInventory().countItem(Items.APPLE) == 1,
                "Clone moved an ordinary item");
        helper.succeed();
    }

    static void nonDeathClone(GameTestHelper helper) {
        var old = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        var next = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        var bow = bound(helper, Items.BOW);
        old.getInventory().setItem(1, bow.copy());
        NeoForge.EVENT_BUS.post(new PlayerEvent.Clone(next, old, false));
        expectOne(helper, old, bow);
        helper.assertTrue(next.getInventory().isEmpty(), "Non-death clone duplicated Soulbound items");
        helper.succeed();
    }
}
