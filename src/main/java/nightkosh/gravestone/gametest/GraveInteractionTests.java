package nightkosh.gravestone.gametest;

import io.netty.buffer.Unpooled;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import nightkosh.gravestone.block.BlockGraveStone;
import nightkosh.gravestone.block.FlowerType;
import nightkosh.gravestone.core.GSItems;
import nightkosh.gravestone.helper.GraveStoneHelper;
import nightkosh.gravestone.packet.ChiselMessageToServer;

import static nightkosh.gravestone.gametest.GraveTestFixture.POS;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
final class GraveInteractionTests {
    private static GraveTestFixture setup(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        helper.setBlock(POS.below(), Blocks.DIRT);
        t.loot.addInventoryContent(new ItemStack(Items.DIAMOND, 7));
        return t;
    }

    private static InteractionResult use(GraveTestFixture t, Player player, ItemStack stack) {
        var pos = t.grave.getBlockPos();
        var level = t.helper.getLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return level.getBlockState(pos).useItemOn(stack, level, player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static void expectFlower(GraveTestFixture t, FlowerType expected) {
        var grave = t.helper.getLevel().getBlockEntity(t.grave.getBlockPos());
        t.helper.assertTrue(grave == t.grave, "Interaction replaced the grave");
        t.helper.assertTrue(grave.getBlockState().getValue(BlockGraveStone.FLOWER) == expected,
                "Expected flower " + expected);
        t.expectLoot(new ItemStack(Items.DIAMOND, 7));
    }

    static void flowers(GameTestHelper helper) {
        var t = setup(helper);
        for (var flower : FlowerType.values()) {
            if (flower == FlowerType.NONE) {
                continue;
            }
            var stack = new ItemStack(flower.getFlower(), 2);
            helper.assertTrue(use(t, t.player, stack) == InteractionResult.SUCCESS, "Cannot place " + flower);
            helper.assertTrue(stack.getCount() == 1, "Expected to consume one " + flower);
            expectFlower(t, flower);
            var shears = new ItemStack(Items.SHEARS);
            helper.assertTrue(use(t, t.player, shears) == InteractionResult.SUCCESS, "Cannot shear " + flower);
            expectFlower(t, FlowerType.NONE);
            use(t, t.player, shears);
            helper.assertItemEntityCountIs(flower.getFlower(), POS, 2, 1);
        }
        helper.succeed();
    }

    static void occupied(GameTestHelper helper) {
        var t = setup(helper);
        use(t, t.player, new ItemStack(Items.POPPY));
        var second = new ItemStack(Items.DANDELION);
        use(t, t.player, second);
        use(t, t.player, new ItemStack(Items.STICK));
        expectFlower(t, FlowerType.POPPY);
        helper.assertTrue(second.getCount() == 1, "Second flower consumed");
        helper.assertItemEntityCountIs(Items.POPPY, POS, 2, 0);
        helper.succeed();
    }

    static void ground(GameTestHelper helper) {
        var t = new GraveTestFixture(helper);
        t.grave.setOwner(t.player.getUUID().toString());
        t.loot.addInventoryContent(new ItemStack(Items.DIAMOND, 7));
        var flower = new ItemStack(Items.ALLIUM, 2);
        use(t, t.player, flower);
        helper.assertTrue(flower.getCount() == 2 && t.grave.getBlockState().getValue(BlockGraveStone.FLOWER) == FlowerType.NONE,
                "Flower accepted on stone");
        helper.setBlock(POS.below(), Blocks.FARMLAND);
        use(t, t.player, flower);
        helper.assertTrue(flower.getCount() == 1 && t.grave.getBlockState().getValue(BlockGraveStone.FLOWER) == FlowerType.ALLIUM,
                "Flower rejected on farmland");
        helper.succeed();
    }

    static void creative(GameTestHelper helper) {
        var t = setup(helper);
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        GameType.CREATIVE.updatePlayerAbilities(player.getAbilities());
        player.setPos(t.player.position());
        var flower = new ItemStack(Items.CORNFLOWER);
        use(t, player, flower);
        expectFlower(t, FlowerType.CORNFLOWER);
        helper.assertTrue(flower.getCount() == 1, "Creative player lost a flower");
        helper.succeed();
    }

    static void chisel(GameTestHelper helper) {
        var t = setup(helper);
        var chisel = new ItemStack(GSItems.CHISEL.get());
        helper.assertTrue(use(t, t.player, chisel) == InteractionResult.SUCCESS, "Blank grave rejected chisel");
        helper.assertTrue(chisel.getDamageValue() == 1, "Wrong chisel durability cost");
        String original = "\"Existing inscription\"";
        t.grave.setDeathMessageJson(original);
        helper.assertTrue(use(t, t.player, chisel) != InteractionResult.SUCCESS, "Reopened inscribed grave");
        helper.assertTrue(chisel.getDamageValue() == 1 && original.equals(t.grave.getDeathMessageJson()),
                "Existing inscription or chisel changed");
        t.expectLoot(new ItemStack(Items.DIAMOND, 7));
        helper.succeed();
    }

    static void inscription(GameTestHelper helper) {
        var t = setup(helper);
        var pos = t.grave.getBlockPos();
        String text = "Здесь покоится \"Барсик\" 🌹";
        var message = new ChiselMessageToServer(pos.getX(), pos.getY(), pos.getZ(), text);
        var buffer = Unpooled.buffer();
        try {
            ChiselMessageToServer.STREAM_CODEC.encode(buffer, message);
            var decoded = ChiselMessageToServer.STREAM_CODEC.decode(buffer);
            helper.assertTrue(decoded.equals(message), "Chisel packet changed during transfer");
            decoded.applyTo(t.grave);
        } finally {
            buffer.release();
        }
        var restored = GravePersistenceTests.reload(t);
        var component = GraveStoneHelper.readInscription(restored.getDeathMessageJson(), helper.getLevel().registryAccess());
        helper.assertTrue(text.equals(component.getString()), "Inscription changed after reload");
        helper.assertTrue(restored.getInventory().countItem(Items.DIAMOND) == 7, "Inscription changed loot");
        helper.succeed();
    }

    static void legacyText(GameTestHelper helper) {
        var t = setup(helper);
        String oldText = "Здесь покоится \"Барсик\"";
        t.grave.setDeathMessageJson(oldText);
        var restored = GravePersistenceTests.reload(t);
        helper.assertTrue(oldText.equals(restored.getDeathMessageJson()), "Legacy text was rewritten");
        for (String text : new String[]{oldText, "Здесь покоится Барсик", "[Барсик]", "{broken", "{}"}) {
            var component = GraveStoneHelper.readInscription(text, helper.getLevel().registryAccess());
            helper.assertTrue(text.equals(component.getString()), "Changed legacy text: " + text);
            helper.assertTrue(text.equals(GraveStoneHelper.readInscription(text, null).getString()), "Tooltip lost text");
        }
        helper.succeed();
    }

    static void formattedText(GameTestHelper helper) {
        String json = "{\"text\":\"Барсик\",\"bold\":true,\"extra\":[{\"text\":\" 🌹\"}]}";
        var component = GraveStoneHelper.readInscription(json, helper.getLevel().registryAccess());
        helper.assertTrue(component.getStyle().isBold() && "Барсик 🌹".equals(component.getString()),
                "Formatted inscription lost its style or extra text");
        helper.succeed();
    }
}
