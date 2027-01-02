package nightkosh.gravestone.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.ProblemReporter;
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
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import nightkosh.gravestone.core.GSAttachments;
import nightkosh.gravestone.api.grave.EnumGraveMaterial;
import nightkosh.gravestone.api.grave.EnumGraveType;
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
final class PetGraveTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    static void ageTracking(GameTestHelper helper) {
        var level = helper.getLevel();
        var owner = helper.makeMockPlayer(GameType.SURVIVAL);
        var wolf = mob(helper, EntityTypes.WOLF);
        var cat = mob(helper, EntityTypes.CAT);
        var horse = mob(helper, EntityTypes.HORSE);
        var villager = mob(helper, EntityTypes.VILLAGER);
        cat.tame(owner);
        long joined = level.getGameTime();
        for (var mob : java.util.List.of(wolf, cat, horse, villager)) {
            helper.assertTrue(level.addFreshEntity(mob), "Failed to add " + mob.getType());
        }
        helper.runAfterDelay(2, () -> {
            long now = level.getGameTime();
            for (var mob : java.util.List.of(wolf, horse, villager)) {
                helper.assertTrue(!mob.hasData(GSAttachments.TAMED_AT.get()), "Unexpected tracking: " + mob.getType());
            }
            helper.assertTrue(cat.getData(GSAttachments.TAMED_AT.get()) == joined, "Tamed cat not tracked on load");
            helper.assertTrue(!EventHooks.onAnimalTame(wolf, owner), "Taming cancelled");
            wolf.tame(owner);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(wolf.getData(GSAttachments.TAMED_AT.get()) == now, "Wrong taming time");
                helper.succeed();
            });
        });
    }

    static void agePersistence(GameTestHelper helper, int days, EnumGraveMaterial expected) {
        var level = helper.getLevel();
        var wolf = mob(helper, EntityTypes.WOLF);
        wolf.tame(helper.makeMockPlayer(GameType.SURVIVAL));
        long tamedAt = level.getGameTime() - days * 24000L - 23999;
        wolf.setData(GSAttachments.TAMED_AT.get(), tamedAt);

        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        wolf.saveWithoutId(out);
        var restored = mob(helper, EntityTypes.WOLF);
        restored.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
        helper.assertTrue(restored.hasData(GSAttachments.TAMED_AT.get()), "Missing saved taming time");
        helper.assertTrue(level.addFreshEntity(restored), "Failed to load pet");
        helper.assertTrue(restored.getData(GSAttachments.TAMED_AT.get()) == tamedAt, "Taming time changed on load");

        var grave = generate(helper, restored, EnumGraveType.DOG_GRAVE_STONE);
        helper.assertTrue(grave.getAge() == days, "Expected " + days + " days, got " + grave.getAge());
        helper.assertTrue(((BlockGraveStone) grave.getBlockState().getBlock()).material == expected,
                "Wrong material for " + days + " days");
        helper.succeed();
    }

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
        helper.assertTrue(grave.getAge() == 0, "Villager grave has an age");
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
