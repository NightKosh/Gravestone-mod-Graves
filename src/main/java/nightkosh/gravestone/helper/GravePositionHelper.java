package nightkosh.gravestone.helper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SupportType;
import nightkosh.gravestone.block.BlockGraveStone;


import static nightkosh.gravestone.ModGraveStone.GRAVE_LOGGER;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
public final class GravePositionHelper {

    public static BlockPos findPlaceForGrave(Level level, BlockPos pos) {
        if (pos.getY() <= level.getMinY()) {
            var groundPos = new BlockPos(pos.getX(), level.getMinY() + 1, pos.getZ());
            // TODO replace blocks option?
            if (level.isEmptyBlock(groundPos) && level.isEmptyBlock(groundPos.above())) {
                level.setBlock(groundPos, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                return groundPos.above();
            } else {
                GRAVE_LOGGER.info("Can't find position for grave on death in the void!");
            }
        }

        int x = pos.getX();
        int y = pos.getY() + 2;
        int z = pos.getZ();
        int newY = getGround(level, x, y, z);

        if (canGenerateGraveAtCoordinates(level, new BlockPos(x, newY, z))) {
            return new BlockPos(x, newY, z);
        } else {
            int dx = 1;
            int dz = 1;

            while (Math.abs(dx) < 9 && Math.abs(dz) < 9) {
                if (dx < 0) {
                    for (int newX = x - 1; newX >= x + dx; newX--) {
                        newY = getGround(level, newX, y, z);
                        if (canGenerateGraveAtCoordinates(level, new BlockPos(newX, newY, z))) {
                            return new BlockPos(newX, newY, z);
                        }
                    }
                } else {
                    for (int newX = x + 1; newX <= x + dx; newX++) {
                        newY = getGround(level, newX, y, z);
                        if (canGenerateGraveAtCoordinates(level, new BlockPos(newX, newY, z))) {
                            return new BlockPos(newX, newY, z);
                        }
                    }
                }
                x += dx;

                if (dz < 0) {
                    for (int newZ = z - 1; newZ >= z + dz; newZ--) {
                        newY = getGround(level, x, y, newZ);
                        if (canGenerateGraveAtCoordinates(level, new BlockPos(x, newY, newZ))) {
                            return new BlockPos(x, newY, newZ);
                        }
                    }
                } else {
                    for (int newZ = z + 1; newZ <= z + dz; newZ++) {
                        newY = getGround(level, x, y, newZ);
                        if (canGenerateGraveAtCoordinates(level, new BlockPos(x, newY, newZ))) {
                            return new BlockPos(x, newY, newZ);
                        }
                    }
                }
                z += dz;

                if (dx < 0) {
                    dx = Math.abs(dx) + 1;
                } else {
                    dx = (dx + 1) * -1;
                }

                if (dz < 0) {
                    dz = Math.abs(dz) + 1;
                } else {
                    dz = (dz + 1) * -1;
                }

            }
        }

        return null;
    }

    private static int getGround(Level level, int x, int y, int z) {
        while (true) {
            var pos = new BlockPos(x, y - 1, z);
            var state = level.getBlockState(pos);
            if (y > level.getMinY() + 1 && (level.isEmptyBlock(pos) ||
                    state.canBeReplaced() ||
                    state.getFluidState().isSource())) {
                y--;
            } else {
                return y;
            }
        }
    }

    private static boolean canGenerateGraveAtCoordinates(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        var posDown = pos.below();
        var stateDown = level.getBlockState(pos.below());
        return !(state.getBlock() instanceof BlockGraveStone) &&
                (stateDown.isFaceSturdy(level, posDown, Direction.UP, SupportType.CENTER) ||
                        stateDown.is(Blocks.DIRT_PATH) ||
                        stateDown.is(Blocks.FARMLAND) ||
                        stateDown.is(Blocks.ICE)) &&
                (level.isEmptyBlock(pos) ||
                        state.getFluidState().isSource() ||
                        state.canBeReplaced());
    }

}
