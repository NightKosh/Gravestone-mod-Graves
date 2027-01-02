package nightkosh.gravestone.helper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import nightkosh.gravestone.block.BlockGraveStone;
import nightkosh.gravestone.block_entity.GraveStoneBlockEntity;
import nightkosh.gravestone.core.GSBlocks;
import nightkosh.gravestone.core.config.GSConfigs;
import nightkosh.gravestone.gui.container.GraveInventory;
import nightkosh.gravestone.helper.api.APIGraveGeneration;
import org.apache.commons.lang3.StringUtils;

import java.util.List;

import static nightkosh.gravestone.ModGraveStone.GRAVE_LOGGER;
import static nightkosh.gravestone.ModGraveStone.LOGGER;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
public final class GravePlacementHelper {

    public static boolean place(
            Entity entity, Level level, BlockPos pos, String deathMessageJson, List<ItemStack> items,
            int age, GraveInfoOnDeath graveInfo, DamageSource damageSource) {
        BlockPos newPos = null;
        Direction direction = null;
        Level newLevel = level;

        boolean hasCustomLocation = false;
        for (var position : APIGraveGeneration.GRAVE_POSITION_HANDLERS) {
            try {
                if (position.condition(level, entity, pos, damageSource)) {
                    var candidate = position.gravePosition(level, entity, pos, damageSource);
                    if (candidate == null) {
                        continue;
                    }
                    var target = position.getLevel(level, entity, pos, damageSource);
                    var facing = position.graveFacing(level, entity, pos, damageSource);
                    if (target != null && facing != null &&
                            facing.getAxis().isHorizontal() &&
                            !(target.getBlockState(candidate).getBlock() instanceof BlockGraveStone)) {
                        newPos = candidate;
                        newLevel = target;
                        direction = facing;
                        hasCustomLocation = true;
                        break;
                    }
                }
            } catch (Exception e) {
                LOGGER.error("Can't get custom position of grave!", e);
            }
        }

        if (hasCustomLocation) {
            LOGGER.info("Position of grave was changed by other mod");
        } else {
            direction = Direction.fromYRot(entity.getYRot());
            newPos = GravePositionHelper.findPlaceForGrave(level, pos);
        }

        BackupsHelper.addBackup(entity, newLevel, newPos, items);

        if (newPos != null) {
            if (GSConfigs.DEBUG_MODE.get()) {
                LOGGER.info("Trying to place grave at {}", newPos.toShortString());
            }
            // A position handler can point at an existing grave, even one of the same block type.
            // TODO find another place
            if (newLevel.getBlockState(newPos).getBlock() instanceof BlockGraveStone) {
                LOGGER.warn("Skip grave generation for {} at {}, another grave here", entity.getName(), newPos.toShortString());
                return false;
            }
            boolean placed = newLevel.setBlock(
                    newPos,
                    GSBlocks.getGraveBlock(graveInfo.graveType(), graveInfo.material())
                            .defaultBlockState()
                            .setValue(BlockGraveStone.FACING, direction),
                    Block.UPDATE_CLIENTS
            );

            if (placed && newLevel.getBlockEntity(newPos) instanceof GraveStoneBlockEntity graveEntity) {
                graveEntity.setDeathMessageJson(deathMessageJson);
                graveEntity.getInventory().setItems(items);
                graveEntity.setAge(age);
                graveEntity.setSpawner(true);
                if (entity instanceof Player player) {
                    graveEntity.setOwner(player.getUUID().toString());
                } else if (entity instanceof TamableAnimal tamable && tamable.isTame() && tamable.getOwnerReference() != null) {
                    graveEntity.setOwner(tamable.getOwnerReference().getUUID().toString());
                } else if (entity instanceof AbstractHorse horse && horse.isTamed() && horse.getOwnerReference() != null) {
                    graveEntity.setOwner(horse.getOwnerReference().getUUID().toString());
                }
                return true;
            }
            LOGGER.warn("Failed to place grave for {} at {}", entity.getName(), newPos.toShortString());
            return false;
        } else {
            var itemStack = new ItemStack(GSBlocks.getGraveBlock(graveInfo.graveType(), graveInfo.material()).asItem());

            var tag = new CompoundTag();
            if (StringUtils.isNoneBlank(deathMessageJson)) {
                tag.putString(GraveStoneBlockEntity.TAG_DEATH_MESSAGE, deathMessageJson);
            }
            if (age > 0) {
                tag.putInt(GraveStoneBlockEntity.TAG_AGE, age);
            }
            tag.putBoolean(GraveStoneBlockEntity.TAG_IS_SPAWNER, false);

            itemStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            GraveInventory.dropItem(itemStack, level, pos);
            GRAVE_LOGGER.info("Can not create {}'s grave at {}", entity.getName(), pos.toShortString());

            return false;
        }
    }

}
