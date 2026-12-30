package nightkosh.gravestone.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import nightkosh.gravestone.api.grave_position.IGravePositionHandler;
import nightkosh.gravestone.block.BlockGraveStone;
import nightkosh.gravestone.block_entity.GraveStoneBlockEntity;
import nightkosh.gravestone.core.config.GSConfigs;
import nightkosh.gravestone.gui.container.GraveContainerMenu;
import nightkosh.gravestone.helper.api.APIGraveGeneration;

import java.util.ArrayList;
import java.util.UUID;
import java.util.function.Consumer;

import static nightkosh.gravestone.gametest.GraveTestFixture.POS;

final class GraveSafetyTests {
    // Reproduce the position lookup performed by the network constructor after a delayed open packet.
    static void staleOpen(GameTestHelper helper, boolean replaced) {
        var t = new GraveTestFixture(helper);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buf.writeBlockPos(t.grave.getBlockPos());
            helper.setBlock(POS, replaced ? Blocks.CHEST : Blocks.AIR);
            var menu = new GraveContainerMenu(2, t.inventory, buf);
            helper.assertTrue(!menu.stillValid(t.player)
                    && !menu.clickMenuButton(t.player, GraveContainerMenu.TAKE_ALL), "Accepted stale menu");
        } finally {
            buf.release();
        }
        helper.succeed();
    }

    static void swap(GameTestHelper helper, int slot) {
        var t = new GraveTestFixture(helper);
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setDamageValue(12);
        t.loot.addInventoryContent(sword.copy());
        t.menu.clicked(0, slot, ContainerInput.SWAP, t.player);
        helper.assertTrue(ItemStack.matches(t.inventory.getItem(slot), sword), "Swap did not transfer sword");
        helper.assertTrue(t.grave.isEmpty() && t.loot.getGraveContent().isEmpty(), "Swap left empty stack in grave");
        helper.assertTrue(GravePersistenceTests.reload(t).isEmpty(), "Swapped item returned");
        helper.succeed();
    }

    static void mine(GameTestHelper helper, boolean owner) {
        var t = new GraveTestFixture(helper);
        var level = helper.getLevel();
        var pos = t.grave.getBlockPos();
        var miner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "grave-miner"));
        miner.setPos(Vec3.atCenterOf(pos.west()));
        t.grave.setOwner((owner ? miner : t.player).getUUID().toString());
        t.loot.addInventoryContent(new ItemStack(Items.EMERALD, 5));
        helper.runAfterDelay(2, () -> {
            boolean original = GSConfigs.ONLY_OWNER_CAN_LOOT_GRAVE.get();
            try {
                GSConfigs.ONLY_OWNER_CAN_LOOT_GRAVE.set(true);
                helper.assertTrue(!miner.isCreative() && t.grave.canBeLooted(miner) == owner, "Wrong mining setup");
                miner.gameMode.destroyBlock(pos);
                if (owner) {
                    helper.assertTrue(level.isEmptyBlock(pos), "Owner could not break grave");
                    helper.assertItemEntityCountIs(Items.EMERALD, POS, 2, 5);
                } else {
                    helper.assertTrue(level.getBlockEntity(pos) == t.grave, "Stranger destroyed protected grave");
                    t.expectLoot(new ItemStack(Items.EMERALD, 5));
                    helper.assertItemEntityCountIs(Items.EMERALD, POS, 2, 0);
                }
            } finally {
                GSConfigs.ONLY_OWNER_CAN_LOOT_GRAVE.set(original);
            }
            helper.succeed();
        });
    }

    static void occupied(GameTestHelper helper, String scenario) {
        var t = new GraveTestFixture(helper);
        var level = helper.getLevel();
        var pos = t.grave.getBlockPos();
        var owner = scenario.equals("own") ? t.player.getUUID() : UUID.randomUUID();
        if (scenario.equals("waterlogged")) {
            level.setBlockAndUpdate(pos, t.grave.getBlockState().setValue(BlockGraveStone.WATERLOGGED, true));
        }
        helper.setBlock(POS.above(), Blocks.AIR);
        helper.setBlock(POS.above(2), Blocks.AIR);
        // Give the normal search a valid first neighbour when the original column is occupied.
        helper.setBlock(POS.east().below(), Blocks.DIRT);
        helper.setBlock(POS.east(), Blocks.AIR);
        helper.setBlock(POS.east().above(), Blocks.AIR);
        var grave = helper.getBlockEntity(POS, GraveStoneBlockEntity.class);
        grave.setOwner(owner.toString());
        grave.getInventory().addInventoryContent(new ItemStack(Items.EMERALD, 5));
        var handler = new IGravePositionHandler() {
            public boolean condition(Level world, Entity entity, BlockPos at, DamageSource source) {
                return entity == t.player;
            }
            public BlockPos gravePosition(Level world, Entity entity, BlockPos at, DamageSource source) {
                return pos;
            }
            public Direction graveFacing(Level world, Entity entity, BlockPos at, DamageSource source) {
                return Direction.NORTH;
            }
        };
        var original = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Items.DIAMOND, 3));
        var drops = new ArrayList<ItemEntity>();
        drops.add(original);
        if (scenario.equals("handler")) APIGraveGeneration.GRAVE_POSITION_HANDLERS.addFirst(handler);
        try {
            CommonHooks.onLivingDrops(t.player, level.damageSources().generic(), drops, false);
        } finally {
            APIGraveGeneration.GRAVE_POSITION_HANDLERS.remove(handler);
        }
        helper.assertTrue(level.getBlockEntity(pos) == grave, "Original grave replaced at " + pos);
        helper.assertTrue(owner.toString().equals(grave.getOwner()), "Owner overwritten");
        helper.assertTrue(grave.getInventory().getGraveContent().size() == 1
                && ItemStack.matches(grave.getInventory().getItem(0), new ItemStack(Items.EMERALD, 5)), "Graves merged");
        int diamonds = original.isRemoved() ? 0 : original.getItem().getCount();
        for (var candidate : BlockPos.betweenClosed(pos.below(), pos.east().above(2))) {
            if (level.getBlockEntity(candidate) instanceof GraveStoneBlockEntity placed) {
                diamonds += placed.getInventory().countItem(Items.DIAMOND);
            }
        }
        helper.assertTrue(diamonds == 3, "New death items missing or duplicated: " + diamonds);
        helper.succeed();
    }

    static void cancelledDrop(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        t.loot.addInventoryContent(new ItemStack(Items.EMERALD, 5));
        t.loot.addInventoryContent(new ItemStack(Items.DIAMOND, 3));
        var pos = t.grave.getBlockPos();
        helper.runAfterDelay(2, () -> {
            var rejected = new ArrayList<ItemEntity>();
            Consumer<EntityJoinLevelEvent> cancel = event -> {
                if (event.getLevel() == helper.getLevel() && event.getEntity() instanceof ItemEntity item
                        && pos.equals(item.blockPosition()) && item.getItem().is(Items.EMERALD)) {
                    rejected.add(item);
                    event.setCanceled(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(cancel);
            try {
                helper.assertTrue(helper.getLevel().destroyBlock(pos, true, t.player), "Cannot destroy grave");
            } finally {
                NeoForge.EVENT_BUS.unregister(cancel);
            }
            helper.assertTrue(rejected.size() == 1, "Expected exactly one attempt to drop emeralds");
            helper.assertItemEntityCountIs(Items.DIAMOND, POS, 2, 3);
            helper.assertItemEntityCountIs(Items.EMERALD, POS, 2, 0);
            t.expectLoot();
            helper.succeed();
        });
    }
}
