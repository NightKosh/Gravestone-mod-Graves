package nightkosh.gravestone.gametest;

import com.mojang.authlib.GameProfile;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import nightkosh.gravestone.api.grave.EnumGraveMaterial;
import nightkosh.gravestone.api.grave.EnumGraveType;
import nightkosh.gravestone.block_entity.GraveStoneBlockEntity;
import nightkosh.gravestone.core.GSAdvancements;
import nightkosh.gravestone.core.GSBlocks;
import nightkosh.gravestone.core.GSEnchantments;
import nightkosh.gravestone.core.GSItems;
import nightkosh.gravestone.core.config.GSConfigs;
import nightkosh.gravestone.helper.GSEnchantmentHelper;

import java.util.ArrayList;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
final class AdvancementTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);
    private final GameTestHelper helper;
    private final ServerPlayer player;
    private final Identifier target;

    private AdvancementTests(GameTestHelper helper, Identifier target) {
        this.helper = helper;
        this.target = target;
        var level = helper.getLevel();
        player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "advancement-test"),
                ClientInformation.createDefault()) {
            @Override
            public OptionalInt openMenu(MenuProvider provider) {
                // Create the server menu without sending packets to a client.
                containerMenu = provider.createMenu(1, getInventory(), this);
                return OptionalInt.of(1);
            }
        };
        player.setPos(Vec3.atCenterOf(helper.absolutePos(POS)));
        check(false);
    }

    private void check(boolean expected) {
        var advancement = helper.getLevel().getServer().getAdvancements().get(target);
        helper.assertTrue(advancement != null, "Missing advancement " + target);
        boolean done = player.getAdvancements().getOrStartProgress(advancement).isDone();
        helper.assertTrue(done == expected, (expected ? "Not awarded: " : "Awarded too early: ") + target);
    }

    private void finish() {
        check(true);
        helper.succeed();
    }

    private GraveStoneBlockEntity grave(EnumGraveType type) {
        helper.setBlock(POS.below(), Blocks.DIRT);
        helper.setBlock(POS, GSBlocks.getGraveBlock(type, EnumGraveMaterial.STONE));
        return helper.getBlockEntity(POS, GraveStoneBlockEntity.class);
    }

    private void use(ItemStack stack) {
        var pos = helper.absolutePos(POS);
        var level = helper.getLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        level.getBlockState(pos).useItemOn(stack, level, player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    static void properBurial(GameTestHelper helper) {
        var t = new AdvancementTests(helper, GSAdvancements.PROPER_BURIAL);
        var grave = t.grave(EnumGraveType.GRAVE_STONE);
        t.check(false);
        var state = grave.getBlockState();
        state.getBlock().setPlacedBy(helper.getLevel(), grave.getBlockPos(), state, t.player, new ItemStack(state.getBlock()));
        t.finish();
    }

    static void pressF(GameTestHelper helper) {
        var t = new AdvancementTests(helper, GSAdvancements.PRESS_F);
        t.grave(EnumGraveType.GRAVE_STONE);
        t.use(new ItemStack(Items.STICK));
        t.check(false);
        t.use(new ItemStack(Items.POPPY));
        t.finish();
    }

    static void lastWords(GameTestHelper helper) {
        var t = new AdvancementTests(helper, GSAdvancements.LAST_WORDS);
        var grave = t.grave(EnumGraveType.GRAVE_STONE);
        grave.setDeathMessageJson("\"Existing inscription\"");
        t.use(new ItemStack(GSItems.CHISEL.get()));
        t.check(false);
        grave.setDeathMessageJson("");
        t.use(new ItemStack(GSItems.CHISEL.get()));
        t.finish();
    }

    static void tombRaider(GameTestHelper helper) {
        var t = new AdvancementTests(helper, GSAdvancements.TOMB_RAIDER);
        var grave = t.grave(EnumGraveType.GRAVE_STONE);
        grave.getInventory().addInventoryContent(new ItemStack(Items.DIAMOND));
        t.use(new ItemStack(Items.IRON_PICKAXE));
        t.check(false);
        t.use(new ItemStack(Items.IRON_SHOVEL));
        t.player.containerMenu.removed(t.player);
        t.finish();
    }

    static void faithfulDog(GameTestHelper helper) {
        readInscription(helper, EnumGraveType.DOG_GRAVE_STONE, GSAdvancements.FAITHFUL_TO_THE_END);
    }

    static void faithfulCat(GameTestHelper helper) {
        readInscription(helper, EnumGraveType.CAT_GRAVE_STONE, GSAdvancements.FAITHFUL_TO_THE_END);
    }

    static void villager(GameTestHelper helper) {
        readInscription(helper, EnumGraveType.VILLAGER_GRAVE_STONE, GSAdvancements.DEAD_MEN_TRADE_NO_EMERALDS);
    }

    private static void readInscription(GameTestHelper helper, EnumGraveType type, Identifier target) {
        var t = new AdvancementTests(helper, target);
        var grave = t.grave(type);
        t.use(ItemStack.EMPTY);
        t.check(false);
        grave.setDeathMessageJson("\"In memory\"");
        t.use(ItemStack.EMPTY);
        t.finish();
    }

    static void thisIsFine(GameTestHelper helper) {
        death(helper, GSAdvancements.THIS_IS_FINE, helper.getLevel().damageSources().lava());
    }

    static void voidInsurance(GameTestHelper helper) {
        death(helper, GSAdvancements.VOID_INSURANCE, helper.getLevel().damageSources().fellOutOfWorld());
    }

    private static void death(GameTestHelper helper, Identifier target, DamageSource source) {
        var t = new AdvancementTests(helper, target);
        boolean original = GSConfigs.GENERATE_EMPTY_PLAYER_GRAVES.get();
        try {
            GSConfigs.GENERATE_EMPTY_PLAYER_GRAVES.set(false);
            CommonHooks.onLivingDrops(t.player, t.player.damageSources().generic(), new ArrayList<>(), false);
            t.check(false);
            CommonHooks.onLivingDrops(t.player, source, new ArrayList<>(), false);
        } finally {
            GSConfigs.GENERATE_EMPTY_PLAYER_GRAVES.set(original);
        }
        t.finish();
    }

    static void soulbound(GameTestHelper helper) {
        var t = new AdvancementTests(helper, GSAdvancements.SOULBOUND);
        var inventory = t.player.getInventory();
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        inventory.setItem(0, sword);
        CriteriaTriggers.INVENTORY_CHANGED.trigger(t.player, inventory, sword);
        t.check(false);
        sword.enchant(GSEnchantmentHelper.getEnchantmentHolder(helper.getLevel(), GSEnchantments.SOULBOUND), 1);
        CriteriaTriggers.INVENTORY_CHANGED.trigger(t.player, inventory, sword);
        t.finish();
    }
}
