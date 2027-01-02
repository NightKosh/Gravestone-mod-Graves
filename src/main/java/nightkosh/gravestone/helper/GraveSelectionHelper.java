package nightkosh.gravestone.helper;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.Tags;
import nightkosh.gravestone.api.grave.EnumGraveMaterial;
import nightkosh.gravestone.api.grave.EnumGraveType;
import nightkosh.gravestone.core.config.GSConfigs;
import nightkosh.gravestone.helper.GraveGenerationHelper.EnumGraveTypeByEntity;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

import static nightkosh.gravestone.ModGraveStone.LOGGER;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
public final class GraveSelectionHelper {

    private static final List<EnumGraveType> GENERATED_VILLAGERS_GRAVES_TYPES = List.of(EnumGraveType.VILLAGER_GRAVE_STONE);
    private static final List<EnumGraveType> GENERATED_DOGS_GRAVES_TYPES = List.of(EnumGraveType.DOG_GRAVE_STONE);
    private static final List<EnumGraveType> GENERATED_CAT_GRAVES_TYPES = List.of(EnumGraveType.CAT_GRAVE_STONE);
    private static final List<EnumGraveType> GENERATED_HORSE_GRAVES_TYPES = List.of(EnumGraveType.HORSE_GRAVE_STONE);

    public static GraveInfoOnDeath select(LivingEntity entity, EnumGraveTypeByEntity type, int age, DamageSource source) {
        var level = entity.level();
        var material = getGraveMaterialByAgeOrLevel(entity, age, type);
        if (material == null) {
            material = getGraveMaterialByDeath(source);
        }
        if (material == null) {
            material = getGraveMaterialByBiomes(level, entity.blockPosition());
        }
        var graveType = getDefaultGraveTypes(level.getRandom(), type);
        if (GSConfigs.DEBUG_MODE.get()) {
            LOGGER.info("Chosen graveType {}, material {}", graveType, material);
        }
        return new GraveInfoOnDeath(graveType, material);
    }

    private static EnumGraveMaterial getGraveMaterialByAgeOrLevel(Entity entity, int age, EnumGraveTypeByEntity graveTypeByEntity) {
        if (graveTypeByEntity == EnumGraveTypeByEntity.PLAYER_GRAVES) {
            return getGraveMaterialByLevel(((Player) entity).experienceLevel);
        } else {
            return getGraveMaterialByAge(age);
        }
    }

    @Nullable
    public static EnumGraveMaterial getGraveMaterialByLevel(int level) {
        if (level >= 60) {
            return EnumGraveMaterial.DIAMOND;
        } else if (level >= 40) {
            return EnumGraveMaterial.GOLD;
        }
        return null;
    }

    @Nullable
    public static EnumGraveMaterial getGraveMaterialByAge(int age) {
        if (age > 200) {
            return EnumGraveMaterial.DIAMOND;
        } else if (age > 100) {
            return EnumGraveMaterial.GOLD;
        }
        return null;
    }

    private static EnumGraveType getDefaultGraveTypes(RandomSource random, EnumGraveTypeByEntity graveTypeByEntity) {
        var types = getDefaultGraveTypes(graveTypeByEntity);
        return types.get(random.nextInt(types.size()));
    }

    private static List<EnumGraveType> getDefaultGraveTypes(EnumGraveTypeByEntity graveTypeByEntity) {
        return switch (graveTypeByEntity) {
            case VILLAGERS_GRAVES -> GENERATED_VILLAGERS_GRAVES_TYPES;
            case DOGS_GRAVES -> GENERATED_DOGS_GRAVES_TYPES;
            case CATS_GRAVES -> GENERATED_CAT_GRAVES_TYPES;
            case HORSE_GRAVES -> GENERATED_HORSE_GRAVES_TYPES;
            case PLAYER_GRAVES -> GSConfigs.getPlayerGraveTypes();
            default -> GSConfigs.DEFAULT_PLAYER_TYPES;
        };
    }

    private static EnumGraveMaterial getGraveMaterialByDeath(DamageSource damageSource) {
        return (isFireDamage(damageSource) || isLavaDamage(damageSource)) ?
                EnumGraveMaterial.OBSIDIAN :
                null;
    }

    private static boolean isFireDamage(DamageSource damageSource) {
        return damageSource.is(DamageTypes.IN_FIRE) || damageSource.is(DamageTypes.ON_FIRE);
    }

    private static boolean isLavaDamage(DamageSource damageSource) {
        return damageSource.is(DamageTypes.LAVA);
    }

    private static EnumGraveMaterial getGraveMaterialByBiomes(Level level, BlockPos pos) {
        var biome = level.getBiome(pos);

        List<EnumGraveMaterial> materials = new ArrayList<>();
        if (biome.is(Tags.Biomes.IS_SANDY) || biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_SAVANNA)) {
            materials.add(EnumGraveMaterial.SANDSTONE);
        }
        if (biome.is(BiomeTags.IS_JUNGLE) || biome.is(Tags.Biomes.IS_SWAMP)) {
            materials.add(EnumGraveMaterial.STONE);
        }
        if (biome.is(BiomeTags.IS_MOUNTAIN)) {
            materials.add(EnumGraveMaterial.GRANITE);
        }
        if (biome.is(BiomeTags.IS_HILL)) {
            materials.add(EnumGraveMaterial.DIORITE);
        }
        if (biome.is(Tags.Biomes.IS_PLAINS) || biome.is(Tags.Biomes.IS_MUSHROOM)) {
            materials.add(EnumGraveMaterial.STONE);
        }
        if (biome.is(Tags.Biomes.IS_SNOWY)) {
            materials.add(EnumGraveMaterial.ICE);
        }
        if (biome.is(BiomeTags.IS_NETHER)) {
            materials.add(EnumGraveMaterial.QUARTZ);
        }
        if (biome.is(Tags.Biomes.IS_AQUATIC)) {
            materials.add(EnumGraveMaterial.PRIZMARINE);
        }

        if (materials.isEmpty()) {
            return EnumGraveMaterial.STONE;
        } else {
            return materials.get(level.getRandom().nextInt(materials.size()));
        }
    }

}
