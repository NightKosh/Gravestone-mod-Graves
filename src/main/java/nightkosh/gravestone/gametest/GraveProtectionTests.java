package nightkosh.gravestone.gametest;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import nightkosh.gravestone.core.config.GSConfigs;
import nightkosh.gravestone.gui.container.GraveContainerMenu;

import java.util.OptionalInt;
import java.util.UUID;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
final class GraveProtectionTests {

    static void owner(GameTestHelper helper) {
        var t = protectedGrave(helper);
        // A new player instance with the same UUID must retain ownership.
        var owner = new Viewer(helper.getLevel(), t.player.getUUID(), GameType.SURVIVAL);
        checkAccess(t, owner, true, true);
        helper.succeed();
    }

    static void stranger(GameTestHelper helper) {
        var t = protectedGrave(helper);
        var stranger = new Viewer(helper.getLevel(), UUID.randomUUID(), GameType.SURVIVAL);
        checkAccess(t, stranger, true, false);
        t.expectLoot(new ItemStack(Items.DIAMOND, 7));
        helper.assertTrue(stranger.getInventory().countItem(Items.DIAMOND) == 0, "Stranger received loot");
        helper.succeed();
    }

    static void creative(GameTestHelper helper) {
        var t = protectedGrave(helper);
        checkAccess(t, new Viewer(helper.getLevel(), UUID.randomUUID(), GameType.CREATIVE), true, true);
        helper.succeed();
    }

    static void disabled(GameTestHelper helper) {
        var t = protectedGrave(helper);
        var stranger = new Viewer(helper.getLevel(), UUID.randomUUID(), GameType.SURVIVAL);
        checkAccess(t, stranger, true, false);
        checkAccess(t, stranger, false, true);
        helper.succeed();
    }

    static void unowned(GameTestHelper helper) {
        var t = protectedGrave(helper);
        var viewer = new Viewer(helper.getLevel(), UUID.randomUUID(), GameType.SURVIVAL);
        t.grave.setOwner(null);
        checkAccess(t, viewer, true, true);
        t.loot.addInventoryContent(new ItemStack(Items.DIAMOND, 7));
        t.grave.setOwner("");
        checkAccess(t, viewer, true, true);
        helper.succeed();
    }

    static void empty(GameTestHelper helper) {
        var t = protectedGrave(helper);
        var stranger = new Viewer(helper.getLevel(), UUID.randomUUID(), GameType.SURVIVAL);
        t.loot.clearContent();
        checkAccess(t, stranger, true, true);
        t.loot.addInventoryContent(new ItemStack(Items.DIAMOND, 7));
        checkAccess(t, stranger, true, false);
        helper.succeed();
    }

    private static GraveTestFixture protectedGrave(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        t.grave.setOwner(t.player.getUUID().toString());
        t.loot.addInventoryContent(new ItemStack(Items.DIAMOND, 7));
        return t;
    }

    private static void checkAccess(GraveTestFixture t, Viewer viewer, boolean ownerOnly, boolean allowed) {
        var pos = t.grave.getBlockPos();
        var center = Vec3.atCenterOf(pos);
        viewer.setPos(center);
        viewer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SHOVEL));
        viewer.opened = null;
        int before = viewer.getInventory().countItem(Items.DIAMOND);
        int loot = t.loot.countItem(Items.DIAMOND);
        boolean original = GSConfigs.ONLY_OWNER_CAN_LOOT_GRAVE.get();
        try {
            GSConfigs.ONLY_OWNER_CAN_LOOT_GRAVE.set(ownerOnly);
            var result = t.grave.getBlockState().useItemOn(viewer.getMainHandItem(), t.helper.getLevel(),
                    viewer, InteractionHand.MAIN_HAND, new BlockHitResult(center, Direction.UP, pos, false));
            if (allowed) {
                t.helper.assertTrue(result == InteractionResult.SUCCESS && viewer.opened != null, "Grave did not open");
                t.helper.assertTrue(viewer.opened.clickMenuButton(viewer, GraveContainerMenu.TAKE_ALL), "Take all rejected");
                t.expectLoot();
            } else {
                t.helper.assertTrue(result == InteractionResult.FAIL && viewer.opened == null, "Protected grave opened");
                t.helper.assertTrue(t.loot.countItem(Items.DIAMOND) == loot, "Blocked interaction changed loot");
            }
            t.helper.assertTrue(viewer.getInventory().countItem(Items.DIAMOND) == before + (allowed ? loot : 0),
                    "Unexpected number of diamonds after interaction");
        } finally {
            GSConfigs.ONLY_OWNER_CAN_LOOT_GRAVE.set(original);
            if (viewer.opened != null) {
                viewer.opened.removed(viewer);
            }
        }
    }

    // The standard GameTest mock ignores openMenu. Capture the actual server menu without a client connection.
    private static final class Viewer extends Player {
        private final GameType mode;
        private GraveContainerMenu opened;

        Viewer(Level level, UUID id, GameType mode) {
            super(level, new GameProfile(id, "grave-viewer"));
            this.mode = mode;
        }

        @Override
        public GameType gameMode() {
            return mode;
        }

        @Override
        public boolean isClientAuthoritative() {
            return false;
        }

        @Override
        public OptionalInt openMenu(MenuProvider provider) {
            opened = (GraveContainerMenu) provider.createMenu(1, getInventory(), this);
            return OptionalInt.of(1);
        }
    }
}
