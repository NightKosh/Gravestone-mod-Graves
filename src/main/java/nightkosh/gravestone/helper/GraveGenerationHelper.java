package nightkosh.gravestone.helper;

import com.google.gson.Gson;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import nightkosh.gravestone.api.IGraveStoneHelper;
import nightkosh.gravestone.api.death_handler.ICustomEntityDeathHandler;
import nightkosh.gravestone.api.grave.EnumGraveMaterial;
import nightkosh.gravestone.core.GSAttachments;
import nightkosh.gravestone.core.config.ConfigsHelper;
import nightkosh.gravestone.core.config.GSConfigs;
import nightkosh.gravestone.gui.container.GraveInventory;
import nightkosh.gravestone.helper.api.APIGraveGeneration;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Collection;

import static nightkosh.gravestone.ModGraveStone.LOGGER;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
public class GraveGenerationHelper implements IGraveStoneHelper {

    public static final IGraveStoneHelper INSTANCE = new GraveGenerationHelper();

    public enum EnumGraveTypeByEntity {
        ALL_GRAVES,
        PLAYER_GRAVES,
        VILLAGERS_GRAVES,
        HUMAN_GRAVES,
        PETS_GRAVES,
        DOGS_GRAVES,
        CATS_GRAVES,
        HORSE_GRAVES
    }

    private static final Gson GSON = new Gson();

    public static void createPlayerGrave(ServerLevel level, ServerPlayer player, Collection<ItemEntity> drops, DamageSource damageSource) {
        if (!isInRestrictedArea(player)) {
            int age = player.getStats().getValue(Stats.CUSTOM.get(Stats.TIME_SINCE_DEATH)) / 24000;
            if (!level.getGameRules().get(GameRules.KEEP_INVENTORY) &&
                    GSConfigs.GRAVE_ITEMS_COUNT.get() > 0) {
                var items = GraveItemsHelper.collectPlayerItems(player, drops, damageSource);
                if (GSConfigs.GENERATE_EMPTY_PLAYER_GRAVES.get() || !items.isEmpty()) {
                    if (createGraveWithAge(player, damageSource, items, EnumGraveTypeByEntity.PLAYER_GRAVES, age)) {
                        // graves successfully created, discard all original items to prevent duplication
                        drops.forEach(Entity::discard);
                    }
                }
            } else if (GSConfigs.GENERATE_EMPTY_PLAYER_GRAVES.get()) {
                if (GSConfigs.DEBUG_MODE.get()) {
                    LOGGER.info("Going to create empty grave.");
                }
                createGraveWithAge(player, damageSource, null, EnumGraveTypeByEntity.PLAYER_GRAVES, age);
            }
        }
    }

    public static void createVillagerGrave(Villager villager, Collection<ItemEntity> drops, DamageSource damageSource) {
        var items = GraveItemsHelper.getDrops(drops);
        for (var additionalItems : APIGraveGeneration.VILLAGER_ITEMS) {
            items.addAll(additionalItems.addItems(villager, damageSource));
        }

        if (createGraveWithAge(villager, damageSource, items, EnumGraveTypeByEntity.VILLAGERS_GRAVES, 0)) {
            // graves successfully created, discard all original items to prevent duplication
            drops.forEach(Entity::discard);
        }
    }

    public static void createDogGrave(Wolf dog, Collection<ItemEntity> drops, DamageSource damageSource) {
        if (dog.isTame()) {
            var items = GraveItemsHelper.getDrops(drops);
            for (var additionalItems : APIGraveGeneration.DOG_ITEMS) {
                items.addAll(additionalItems.addItems(dog, damageSource));
            }

            if (createGrave(dog, damageSource, items,
                    EnumGraveTypeByEntity.DOGS_GRAVES,
                    dog.getData(GSAttachments.TAMED_AT.get()))) {
                // graves successfully created, discard all original items to prevent duplication
                drops.forEach(Entity::discard);
            }
        }
    }

    public static void createCatGrave(Cat cat, Collection<ItemEntity> drops, DamageSource damageSource) {
        if (cat.isTame()) {
            var items = GraveItemsHelper.getDrops(drops);
            for (var additionalItems : APIGraveGeneration.CAT_ITEMS) {
                items.addAll(additionalItems.addItems(cat, damageSource));
            }

            if (createGrave(cat, damageSource, items,
                    EnumGraveTypeByEntity.CATS_GRAVES,
                    cat.getData(GSAttachments.TAMED_AT.get()))) {
                // graves successfully created, discard all original items to prevent duplication
                drops.forEach(Entity::discard);
            }
        }
    }


    public static void createHorseGrave(AbstractHorse horse, Collection<ItemEntity> drops, DamageSource damageSource) {
        if (horse.isTamed()) {
            var items = GraveItemsHelper.getDrops(drops);
            for (var additionalItems : APIGraveGeneration.HORSE_ITEMS) {
                items.addAll(additionalItems.addItems(horse, damageSource));
            }

            if (createGrave(horse, damageSource, items,
                    EnumGraveTypeByEntity.HORSE_GRAVES,
                    horse.getData(GSAttachments.TAMED_AT.get()))) {
                // graves successfully created, discard all original items to prevent duplication
                drops.forEach(Entity::discard);
            }
        }
    }

    public static boolean createGrave(
            LivingEntity entity, DamageSource damageSource, List<ItemStack> items,
            EnumGraveTypeByEntity graveTypeByEntity, long spawnTime) {
        return createGraveWithAge(entity, damageSource, items, graveTypeByEntity,
                (int) ((entity.level().getGameTime() - spawnTime) / 24000));
    }

    private static boolean createGraveWithAge(
            LivingEntity entity, DamageSource damageSource, List<ItemStack> items,
            EnumGraveTypeByEntity graveTypeByEntity, int age) {
        if (!isInRestrictedArea(entity)) {
            var pos = entity.blockPosition();
            var graveInfo = GraveSelectionHelper.select(entity, graveTypeByEntity, age, damageSource);
            var deathMessageJson = serializeDeathMessage(entity, damageSource);
            return GravePlacementHelper.place(entity, entity.level(), pos, deathMessageJson, items, age, graveInfo, damageSource);
        }
        return false;
    }

    public static boolean createCustomGrave(LivingEntity entity, LivingDropsEvent event, ICustomEntityDeathHandler deathHandler) {
        if (isInRestrictedArea(entity)) {
            if (deathHandler.getItems() != null) {
                deathHandler.getItems().stream().filter(item -> item != null).forEach(item -> {
                    GraveInventory.dropItem(item, entity.level(), entity.blockPosition());
                });
            }
            return false;
        } else {
            int age = deathHandler.getAge();
            var graveInfo = new GraveInfoOnDeath(
                    deathHandler.getGraveType(entity, event.getSource()),
                    deathHandler.getGraveMaterial(entity, event.getSource()));

            var pos = new BlockPos(entity.getBlockX(), entity.getBlockY(), entity.getBlockZ() - 1);

            var deathMessageJson = serializeDeathMessage(entity, event.getSource());
            return GravePlacementHelper.place(entity, entity.level(), pos, deathMessageJson, deathHandler.getItems(), age, graveInfo, event.getSource());
        }
    }

    private static String serializeDeathMessage(LivingEntity entity, DamageSource damageSource) {
        return GSON.toJson(
                ComponentSerialization.CODEC.encodeStart(
                        RegistryOps.create(JsonOps.INSTANCE, entity.level().registryAccess()),
                        damageSource.getLocalizedDeathMessage(entity))
                .getOrThrow());
    }

    private static boolean isInRestrictedArea(LivingEntity entity) {
        var level = entity.level();
        var pos = entity.blockPosition();
        if (ConfigsHelper.isInRestrictedArea(level, pos)) {
            LOGGER.info("Grave generation for {} cancelled by RestrictGraveGenerationInArea in {} at {}",
                    entity.getName().getString(), level.dimension().identifier(), pos.toShortString());
            return true;
        }
        return false;
    }

    @Nullable
    @Override
    public EnumGraveMaterial getGraveMaterialByLevel(int level) {
        return GraveSelectionHelper.getGraveMaterialByLevel(level);
    }

    @Nullable
    @Override
    public EnumGraveMaterial getGraveMaterialByAge(int age) {
        return GraveSelectionHelper.getGraveMaterialByAge(age);
    }

}
