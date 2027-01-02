package nightkosh.gravestone.gametest;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import nightkosh.gravestone.api.grave.EnumGraveMaterial;
import nightkosh.gravestone.block.BlockGraveStone;
import nightkosh.gravestone.block_entity.GraveStoneBlockEntity;
import nightkosh.gravestone.core.config.GSConfigs;

import java.util.ArrayList;
import java.util.UUID;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
final class GraveGenerationTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    static ServerPlayer serverPlayer(GameTestHelper helper) {
        return serverPlayer(helper, new GameProfile(UUID.randomUUID(), "grave-test"));
    }

    static ServerPlayer serverPlayer(GameTestHelper helper, GameProfile profile) {
        var level = helper.getLevel();
        var player = new ServerPlayer(level.getServer(), level, profile, ClientInformation.createDefault());
        // FakePlayer overrides die and awardStat. Use only its packet sink.
        player.connection = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "grave-net")).connection;
        return player;
    }

    private static ServerPlayer player(GameTestHelper helper) {
        var player = serverPlayer(helper);
        placePlayer(helper, player);
        return player;
    }

    private static void placePlayer(GameTestHelper helper, Player player) {
        helper.setBlock(POS.below(), Blocks.DIRT);
        // Clear the test structure's barriers in the column scanned by getGround.
        helper.setBlock(POS, Blocks.AIR);
        helper.setBlock(POS.above(), Blocks.AIR);
        var pos = helper.absolutePos(POS);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
    }

    private static void die(Player player, boolean generateEmpty) {
        boolean original = GSConfigs.GENERATE_EMPTY_PLAYER_GRAVES.get();
        try {
            GSConfigs.GENERATE_EMPTY_PLAYER_GRAVES.set(generateEmpty);
            player.die(player.damageSources().generic());
        } finally {
            GSConfigs.GENERATE_EMPTY_PLAYER_GRAVES.set(original);
        }
    }

    private static void noGrave(GameTestHelper helper) {
        helper.assertTrue(helper.getLevel().isEmptyBlock(helper.absolutePos(POS)), "Unexpected grave at death location");
    }

    static void playerAge(GameTestHelper helper, int ticks, int expectedDays, boolean empty) {
        var player = player(helper);
        if (!empty) {
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND));
        }
        var stat = Stats.CUSTOM.get(Stats.TIME_SINCE_DEATH);
        player.awardStat(stat, ticks);
        die(player, empty);

        var grave = helper.getBlockEntity(POS, GraveStoneBlockEntity.class);
        helper.assertTrue(grave.getAge() == expectedDays, "Expected " + expectedDays + " days, got " + grave.getAge());
        helper.assertTrue(player.getStats().getValue(stat) == 0, "Time since death was not reset");
        helper.succeed();
    }

    static void playerDeath(GameTestHelper helper) {
        var player = player(helper);
        var sword = new ItemStack(Items.IRON_SWORD);
        sword.setDamageValue(23);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Keepsake"));
        player.getInventory().setItem(0, sword.copy());
        player.getInventory().setItem(10, new ItemStack(Items.DIAMOND, 13));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        die(player, false);

        var grave = helper.getBlockEntity(POS, GraveStoneBlockEntity.class);
        helper.assertTrue(player.getUUID().toString().equals(grave.getOwner()), "Wrong grave owner");
        helper.assertTrue(grave.getDeathMessageJson() != null && grave.getDeathMessageJson().contains(player.getScoreboardName()),
                "Missing player name in death message");
        var loot = grave.getInventory().getGraveContent();
        helper.assertTrue(loot.size() == 4, "Expected four stacks, got " + loot);
        for (var expected : new ItemStack[]{sword, new ItemStack(Items.DIAMOND, 13),
                new ItemStack(Items.IRON_HELMET), new ItemStack(Items.SHIELD)}) {
            helper.assertTrue(loot.stream().anyMatch(stack -> ItemStack.matches(stack, expected)), "Missing " + expected);
        }
        helper.assertTrue(player.getInventory().isEmpty(), "Player kept grave items");
        helper.assertTrue(helper.getEntities(EntityTypes.ITEM, POS, 2).isEmpty(), "Grave items also dropped in world");
        helper.succeed();
    }

    static void empty(GameTestHelper helper) {
        var player = player(helper);
        die(player, true);
        helper.assertTrue(helper.getBlockEntity(POS, GraveStoneBlockEntity.class).isEmpty(), "Expected an empty grave");
        helper.succeed();
    }

    static void emptyDisabled(GameTestHelper helper) {
        die(player(helper), false);
        noGrave(helper);
        helper.succeed();
    }

    static void disabled(GameTestHelper helper) {
        var player = player(helper);
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
        boolean original = GSConfigs.GENERATE_PLAYER_GRAVES.get();
        try {
            GSConfigs.GENERATE_PLAYER_GRAVES.set(false);
            die(player, false);
        } finally {
            GSConfigs.GENERATE_PLAYER_GRAVES.set(original);
        }
        noGrave(helper);
        helper.assertItemEntityCountIs(Items.DIAMOND, POS, 2, 7);
        helper.succeed();
    }

    static void keepInventory(GameTestHelper helper) {
        var player = player(helper);
        player.getInventory().setItem(0, new ItemStack(Items.EMERALD, 9));
        var rules = helper.getLevel().getGameRules();
        boolean original = rules.get(GameRules.KEEP_INVENTORY);
        try {
            rules.set(GameRules.KEEP_INVENTORY, true, null);
            die(player, false);
        } finally {
            rules.set(GameRules.KEEP_INVENTORY, original, null);
        }
        noGrave(helper);
        helper.assertTrue(player.getInventory().countItem(Items.EMERALD) == 9, "keepInventory lost items");
        helper.assertTrue(helper.getEntities(EntityTypes.ITEM, POS, 2).isEmpty(), "keepInventory duplicated drops");
        helper.succeed();
    }

    static void gold(GameTestHelper helper) {
        checkMaterial(helper, 40, EnumGraveMaterial.GOLD);
    }

    static void diamond(GameTestHelper helper) {
        checkMaterial(helper, 60, EnumGraveMaterial.DIAMOND);
    }

    private static void checkMaterial(GameTestHelper helper, int level, EnumGraveMaterial expected) {
        var player = player(helper);
        player.experienceLevel = level;
        var drop = new ItemEntity(helper.getLevel(), player.getX(), player.getY(), player.getZ(), new ItemStack(Items.COAL));
        var drops = new ArrayList<ItemEntity>();
        drops.add(drop);
        CommonHooks.onLivingDrops(player, player.damageSources().generic(), drops, false);
        var grave = helper.getBlockEntity(POS, GraveStoneBlockEntity.class);
        helper.assertTrue(grave.getBlockState().getBlock() instanceof BlockGraveStone block && block.material == expected,
                "Expected " + expected + " at level " + level);
        helper.assertTrue(drop.isRemoved() && grave.getInventory().countItem(Items.COAL) == 1, "Drop not transferred");
        helper.succeed();
    }
}
