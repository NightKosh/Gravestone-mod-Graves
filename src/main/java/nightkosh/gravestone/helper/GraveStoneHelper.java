package nightkosh.gravestone.helper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import nightkosh.gravestone.block.BlockGraveStone;
import nightkosh.gravestone.block_entity.GraveStoneBlockEntity;
import nightkosh.gravestone.core.GSBlocks;
import nightkosh.gravestone.core.config.GSConfigs;
import org.apache.commons.lang3.StringUtils;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
public class GraveStoneHelper {

    /**
     * Check ground type and replace it on dirt if it grass or mycelium
     */
    public static void replaceGround(Level level, BlockPos pos) {
        var block = level.getBlockState(pos).getBlock();

        if (block.equals(Blocks.GRASS_BLOCK) ||
                block.equals(Blocks.MYCELIUM) ||
                block.equals(Blocks.DIRT_PATH) ||
                block.equals(Blocks.PODZOL)) {
            level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 3);
        } else if (block.equals(Blocks.STONE)) {
            level.setBlock(pos, Blocks.COBBLESTONE.defaultBlockState(), 3);
        }
    }

    /**
     * Check can be grave placed on this type of surface
     */
    public static boolean canPlaceBlockAt(BlockState state) {
        return GSConfigs.CAN_PLACE_GRAVES_EVERY_WHERE.get() ||
                state.is(BlockTags.MINEABLE_WITH_SHOVEL);
    }

    public static boolean canFlowerBePlaced(Level level, BlockPos pos, ItemStack itemStack, GraveStoneBlockEntity entity) {
        if (Block.byItem(itemStack.getItem()) instanceof FlowerBlock) {
            var belowBlockState = level.getBlockState(pos.below());
            return belowBlockState.is(BlockTags.DIRT) || belowBlockState.getBlock() instanceof FarmlandBlock;
        }
        return false;
    }


    /**
     * Get grave block as item block
     */
    public static ItemStack getBlockItemStack(Level level, BlockPos pos, BlockState state) {
        if (GSConfigs.DROP_GRAVE_BLOCK_AT_DESTRUCTION.get() &&
                level.getBlockEntity(pos) instanceof GraveStoneBlockEntity grave) {
            var graveBlock = ((BlockGraveStone) grave.getBlockState().getBlock());
            var itemStack = new ItemStack(GSBlocks.getGraveBlock(graveBlock.graveType, graveBlock.material).asItem());

            var tag = new CompoundTag();
            if (grave.getAge() > 0) {
                tag.putInt(GraveStoneBlockEntity.TAG_AGE, grave.getAge());
            }

            if (StringUtils.isNoneBlank(grave.getDeathMessageJson())) {
                tag.putString(GraveStoneBlockEntity.TAG_DEATH_MESSAGE, grave.getDeathMessageJson());
            }

            itemStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            return itemStack;
        }
        return ItemStack.EMPTY;
    }

}
