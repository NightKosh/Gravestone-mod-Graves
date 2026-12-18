package nightkosh.gravestone.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.CommonHooks;
import nightkosh.gravestone.api.grave.EnumGraveType;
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
final class PetGraveTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    static void dog(GameTestHelper helper) {
        checkPet(helper, EntityTypes.WOLF, EnumGraveType.DOG_GRAVE_STONE);
    }

    static void cat(GameTestHelper helper) {
        checkPet(helper, EntityTypes.CAT, EnumGraveType.CAT_GRAVE_STONE);
    }

    static void horse(GameTestHelper helper) {
        checkPet(helper, EntityTypes.HORSE, EnumGraveType.HORSE_GRAVE_STONE);
    }

    static void villager(GameTestHelper helper) {
        var grave = generate(helper, mob(helper, EntityTypes.VILLAGER), EnumGraveType.VILLAGER_GRAVE_STONE);
        helper.assertTrue(grave.getOwner() == null || grave.getOwner().isBlank(), "Villager grave has a player owner");
        helper.succeed();
    }

    static void offlineOwner(GameTestHelper helper) {
        var wolf = mob(helper, EntityTypes.WOLF);
        var owner = UUID.randomUUID();
        wolf.setTame(true, true);
        wolf.setOwnerReference(EntityReference.of(owner));
        helper.assertTrue(wolf.getOwner() == null, "Expected absent owner");
        var grave = generate(helper, wolf, EnumGraveType.DOG_GRAVE_STONE);
        helper.assertTrue(owner.toString().equals(grave.getOwner()), "Offline owner's UUID lost");
        helper.succeed();
    }

    static void wildWolf(GameTestHelper helper) {
        expectNoGrave(helper, mob(helper, EntityTypes.WOLF));
    }

    static void wildCat(GameTestHelper helper) {
        expectNoGrave(helper, mob(helper, EntityTypes.CAT));
    }

    static void wildHorse(GameTestHelper helper) {
        expectNoGrave(helper, mob(helper, EntityTypes.HORSE));
    }

    static void petsDisabled(GameTestHelper helper) {
        var cat = mob(helper, EntityTypes.CAT);
        cat.tame(helper.makeMockPlayer(GameType.SURVIVAL));
        boolean original = GSConfigs.GENERATE_PET_GRAVES.get();
        try {
            GSConfigs.GENERATE_PET_GRAVES.set(false);
            expectNoGrave(helper, cat);
        } finally {
            GSConfigs.GENERATE_PET_GRAVES.set(original);
        }
    }

    static void villagersDisabled(GameTestHelper helper) {
        boolean original = GSConfigs.GENERATE_VILLAGER_GRAVES.get();
        try {
            GSConfigs.GENERATE_VILLAGER_GRAVES.set(false);
            expectNoGrave(helper, mob(helper, EntityTypes.VILLAGER));
        } finally {
            GSConfigs.GENERATE_VILLAGER_GRAVES.set(original);
        }
    }

    private static <T extends LivingEntity> T mob(GameTestHelper helper, EntityType<T> type) {
        helper.setBlock(POS.below(), Blocks.DIRT);
        helper.setBlock(POS, Blocks.AIR);
        helper.setBlock(POS.above(), Blocks.AIR);
        var mob = type.create(helper.getLevel(), EntitySpawnReason.COMMAND);
        helper.assertTrue(mob != null, "Cannot create " + type);
        var pos = helper.absolutePos(POS);
        mob.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        return mob;
    }

    private static void checkPet(GameTestHelper helper, EntityType<? extends LivingEntity> type, EnumGraveType expected) {
        var owner = helper.makeMockPlayer(GameType.SURVIVAL);
        var pet = mob(helper, type);
        if (pet instanceof TamableAnimal animal) {
            animal.tame(owner);
        } else if (pet instanceof AbstractHorse horse) {
            horse.tameWithName(owner);
        }
        var grave = generate(helper, pet, expected);
        helper.assertTrue(owner.getUUID().toString().equals(grave.getOwner()), "Wrong owner for " + type);
        helper.succeed();
    }

    private static ItemEntity drop(GameTestHelper helper, LivingEntity mob) {
        var item = new ItemEntity(helper.getLevel(), mob.getX(), mob.getY(), mob.getZ(), new ItemStack(Items.EMERALD, 5));
        var drops = new ArrayList<ItemEntity>();
        drops.add(item);
        boolean cancelled = CommonHooks.onLivingDrops(mob, mob.damageSources().generic(), drops, false);
        helper.assertTrue(!cancelled && drops.contains(item), "Unexpected change to death drop collection");
        return item;
    }

    private static GraveStoneBlockEntity generate(GameTestHelper helper, LivingEntity mob, EnumGraveType expected) {
        var item = drop(helper, mob);
        var grave = helper.getBlockEntity(POS, GraveStoneBlockEntity.class);
        helper.assertTrue(grave.getGraveType() == expected, "Expected " + expected + ", got " + grave.getGraveType());
        helper.assertTrue(item.isRemoved(), "Original drop was not discarded");
        var loot = grave.getInventory().getGraveContent();
        helper.assertTrue(loot.size() == 1 && ItemStack.matches(loot.getFirst(), new ItemStack(Items.EMERALD, 5)),
                "Incorrect grave contents: " + loot);
        return grave;
    }

    private static void expectNoGrave(GameTestHelper helper, LivingEntity mob) {
        var item = drop(helper, mob);
        helper.assertTrue(helper.getLevel().isEmptyBlock(mob.blockPosition()), "Unexpected grave for " + mob.getType());
        helper.assertTrue(!item.isRemoved() && ItemStack.matches(item.getItem(), new ItemStack(Items.EMERALD, 5)),
                "Death drop lost without grave");
        helper.succeed();
    }
}
