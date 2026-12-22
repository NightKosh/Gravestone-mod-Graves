package nightkosh.gravestone.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import nightkosh.gravestone.api.grave_position.IGravePositionHandler;
import nightkosh.gravestone.helper.api.APIGraveGeneration;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.CommonHooks;
import nightkosh.gravestone.api.grave.EnumGraveMaterial;
import nightkosh.gravestone.block.BlockGraveStone;
import nightkosh.gravestone.block_entity.GraveStoneBlockEntity;
import nightkosh.gravestone.core.config.GSConfigs;

import java.util.ArrayList;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
final class GravePlacementTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    private static BlockPos column(GameTestHelper helper, Block feet, Block head) {
        helper.setBlock(POS.below(), Blocks.DIRT);
        helper.setBlock(POS, feet);
        helper.setBlock(POS.above(), head);
        return helper.absolutePos(POS);
    }

    private static ItemEntity drop(GameTestHelper helper, BlockPos death, DamageSource source) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(death.getX() + 0.5, death.getY(), death.getZ() + 0.5);
        var item = new ItemEntity(level, player.getX(), player.getY(), player.getZ(), new ItemStack(Items.DIAMOND, 3));
        var drops = new ArrayList<ItemEntity>();
        drops.add(item);
        boolean cancelled = CommonHooks.onLivingDrops(player, source, drops, false);
        helper.assertTrue(!cancelled && drops.contains(item), "Unexpected change to death drop collection");
        return item;
    }

    private static GraveStoneBlockEntity place(GameTestHelper helper, BlockPos death, DamageSource source, BlockPos expected) {
        var item = drop(helper, death, source);
        var entity = helper.getLevel().getBlockEntity(expected);
        helper.assertTrue(entity instanceof GraveStoneBlockEntity, "Expected grave at " + expected + ", got "
                + helper.getLevel().getBlockState(expected));
        var grave = (GraveStoneBlockEntity) entity;
        helper.assertTrue(item.isRemoved() && grave.getInventory().countItem(Items.DIAMOND) == 3,
                "Death drops lost or duplicated at " + expected);
        return grave;
    }

    static void crossDimension(GameTestHelper helper) {
        checkDestination(helper, helper.getLevel()
                .getServer()
                .getLevel(Level.END));
    }

    static void missingDimension(GameTestHelper helper) {
        checkDestination(helper, null);
    }

    private static void checkDestination(GameTestHelper helper, Level destination) {
        var origin = helper.getLevel();
        var death = column(helper, Blocks.AIR, Blocks.AIR);
        int top = destination == null
                ? origin.getMaxY()
                : Math.min(origin.getMaxY(), destination.getMaxY());
        var target = new BlockPos(death.getX(), top - 2, death.getZ());
        helper.assertTrue(origin.isEmptyBlock(target) && (destination == null || destination.isEmptyBlock(target)),
                "Test site occupied");
        var handler = new IGravePositionHandler() {
            @Override
            public boolean condition(Level level, Entity entity, BlockPos pos, DamageSource source) {
                return level == origin && death.equals(pos);
            }

            @Override
            public BlockPos gravePosition(Level level, Entity entity, BlockPos pos, DamageSource source) {
                return target;
            }

            @Override
            public Direction graveFacing(Level level, Entity entity, BlockPos pos, DamageSource source) {
                return Direction.NORTH;
            }

            @Override
            public Level getLevel(Level level, Entity entity, BlockPos pos, DamageSource source) {
                return destination;
            }
        };
        APIGraveGeneration.GRAVE_POSITION_HANDLERS.addFirst(handler);
        try {
            var item = drop(helper, death, origin.damageSources()
                    .generic());
            helper.assertTrue(origin.isEmptyBlock(target), "Grave placed in death dimension");
            var graveEntity = destination == null
                    ? origin.getBlockEntity(death)
                    : destination.getBlockEntity(target);
            helper.assertTrue(graveEntity instanceof GraveStoneBlockEntity grave &&
                    grave.getInventory()
                            .countItem(Items.DIAMOND) == 3 && item.isRemoved(), "Death drops not transferred");
        } finally {
            APIGraveGeneration.GRAVE_POSITION_HANDLERS.remove(handler);
            if (destination != null) {
                destination.removeBlock(target, false);
            }
            origin.removeBlock(target, false);
        }
        helper.succeed();
    }

    static void water(GameTestHelper helper) {
        var pos = column(helper, Blocks.WATER, Blocks.WATER);
        place(helper, pos, helper.getLevel().damageSources().drown(), pos);
        helper.assertTrue(helper.getLevel().getBlockState(pos.above()).is(Blocks.WATER), "Water above grave replaced");
        helper.succeed();
    }

    static void lava(GameTestHelper helper) {
        var pos = column(helper, Blocks.LAVA, Blocks.LAVA);
        var grave = place(helper, pos, helper.getLevel().damageSources().lava(), pos);
        helper.assertTrue(grave.getBlockState().getBlock() instanceof BlockGraveStone block
                && block.material == EnumGraveMaterial.OBSIDIAN, "Expected obsidian grave in lava");
        helper.succeed();
    }

    static void lavaDisabled(GameTestHelper helper) {
        var pos = column(helper, Blocks.LAVA, Blocks.LAVA);
        boolean original = GSConfigs.GENERATE_GRAVES_IN_LAVA.get();
        try {
            GSConfigs.GENERATE_GRAVES_IN_LAVA.set(false);
            var item = drop(helper, pos, helper.getLevel().damageSources().lava());
            helper.assertTrue(!item.isRemoved() && item.getItem().getCount() == 3, "Lava restriction consumed drops");
            helper.assertTrue(helper.getLevel().getBlockState(pos).is(Blocks.LAVA), "Lava replaced despite restriction");
        } finally {
            GSConfigs.GENERATE_GRAVES_IN_LAVA.set(original);
        }
        helper.succeed();
    }

    static void buried(GameTestHelper helper) {
        var pos = column(helper, Blocks.OBSIDIAN, Blocks.OBSIDIAN);
        helper.setBlock(POS.above(2), Blocks.AIR);
        var level = helper.getLevel();
        place(helper, pos, level.damageSources().inWall(), pos.above(2));
        helper.assertTrue(level.getBlockState(pos).is(Blocks.OBSIDIAN)
                && level.getBlockState(pos.above()).is(Blocks.OBSIDIAN), "Solid blocks overwritten");
        helper.succeed();
    }

    static void neighbor(GameTestHelper helper) {
        var pos = column(helper, Blocks.STONE_SLAB, Blocks.AIR);
        var level = helper.getLevel();
        var next = pos.east();
        level.setBlock(next.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(next, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(next.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        place(helper, pos, level.damageSources().generic(), next);
        helper.assertTrue(level.getBlockState(pos).is(Blocks.STONE_SLAB), "Slab overwritten");
        helper.succeed();
    }

    static void falling(GameTestHelper helper) {
        var pos = column(helper, Blocks.AIR, Blocks.AIR);
        for (int i = 2; i <= 5; i++) {
            helper.setBlock(POS.above(i), Blocks.AIR);
        }
        place(helper, pos.above(4), helper.getLevel().damageSources().fall(), pos);
        helper.succeed();
    }

    static void voidDeath(GameTestHelper helper) {
        checkBoundary(helper, true);
    }

    static void heightLimit(GameTestHelper helper) {
        checkBoundary(helper, false);
    }

    private static void checkBoundary(GameTestHelper helper, boolean belowWorld) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(POS);
        var pos = new BlockPos(origin.getX(), belowWorld ? level.getMinY() + 2 : level.getMaxY(), origin.getZ());
        var ground = pos.below();
        // These positions lie outside the test structure, so restore both blocks even on failure.
        var oldGround = level.getBlockState(ground);
        var oldBlock = level.getBlockState(pos);
        helper.assertTrue(!oldGround.hasBlockEntity() && !oldBlock.hasBlockEntity(), "Occupied boundary test column");
        try {
            level.setBlock(ground, (belowWorld ? Blocks.AIR : Blocks.DIRT).defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            if (belowWorld) {
                place(helper, pos.below(12), level.damageSources().fellOutOfWorld(), pos);
            } else {
                place(helper, pos, level.damageSources().generic(), pos);
            }
            helper.assertTrue(level.getBlockState(ground).is(Blocks.DIRT), "Missing support below grave");
        } finally {
            level.setBlock(pos, oldBlock, Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
            level.setBlock(ground, oldGround, Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
        }
        helper.succeed();
    }
}
