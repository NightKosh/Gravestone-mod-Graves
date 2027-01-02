package nightkosh.gravestone.core.event;

import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.AnimalTameEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import nightkosh.gravestone.api.ModInfo;
import nightkosh.gravestone.block_entity.GraveStoneBlockEntity;
import nightkosh.gravestone.core.GSAdvancements;
import nightkosh.gravestone.core.GSCommands;
import nightkosh.gravestone.core.MobHandler;
import nightkosh.gravestone.core.config.GSConfigs;
import nightkosh.gravestone.core.logger.GravesLogger;
import nightkosh.gravestone.helper.AdvancementsHelper;
import nightkosh.gravestone.helper.BackupsHelper;
import nightkosh.gravestone.helper.GSEnchantmentHelper;
import nightkosh.gravestone.helper.GraveGenerationHelper;
import nightkosh.gravestone.helper.api.APIGraveGeneration;

import static nightkosh.gravestone.ModGraveStone.LOGGER;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
@EventBusSubscriber(modid = ModInfo.ID)
public class GSEventsHandler {

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onGraveBreak(BreakBlockEvent event) {
        if (event.getState().hasBlockEntity() &&
                event.getLevel().getBlockEntity(event.getPos()) instanceof GraveStoneBlockEntity grave &&
                !grave.canBeLooted(event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.isWasDeath()) {
            if (GSConfigs.DEBUG_MODE.get()) {
                LOGGER.info("PlayerEvent.Clone event triggered for {}", event.getEntity().getScoreboardName());
            }
            BackupsHelper.clonePlayer(event.getOriginal(), event.getEntity());
            GSEnchantmentHelper.restoreSoulBoundItems(event.getOriginal(), event.getEntity());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerDrops(LivingDropsEvent event) {
        if (!event.getEntity().level().isClientSide()) {
            if (GSConfigs.DEBUG_MODE.get()) {
                LOGGER.info("LivingDropsEvent event triggered");
            }

            GSEnchantmentHelper.keepSoulBoundItems(event.getEntity(), event.getDrops());

            if (!GSConfigs.GENERATE_GRAVES_IN_LAVA.get() && event.getSource().is(DamageTypes.LAVA)) {
                if (GSConfigs.DEBUG_MODE.get()) {
                    LOGGER.info("Event skipped - death in lava");
                }
                return;
            }

            if (GSConfigs.GENERATE_PLAYER_GRAVES.get() && event.getEntity() instanceof Player player) {
                if (!GSConfigs.PLAYER_GRAVES_DIMENSIONAL_BLACKLIST.get().contains(
                        player.level().dimension().identifier().toString())) {
                    for (var playerDeathHandler : APIGraveGeneration.PLAYER_DEATH_HANDLERS) {
                        if (playerDeathHandler.cancelGraveGeneration(player, event.getSource())) {
                            if (GSConfigs.DEBUG_MODE.get()) {
                                LOGGER.info("Player {} grave generation cancelled", player.getScoreboardName());
                            }
                            return;
                        }
                    }

                    if (event.getSource().is(DamageTypes.LAVA)) {
                        AdvancementsHelper.giveAdvancement(player, player.level(), GSAdvancements.THIS_IS_FINE);
                    } else if (event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)) {
                        AdvancementsHelper.giveAdvancement(player, player.level(), GSAdvancements.VOID_INSURANCE);
                    }
                    GraveGenerationHelper.createPlayerGrave(player, event.getDrops(), event.getSource(), MobHandler.getAndRemoveSpawnTime(player));
                } else {
                    LOGGER.info("Grave generation for {} cancelled by PlayerGravesDimensionalBlackList in {} at {}",
                            player.getScoreboardName(), player.level().dimension().identifier(), player.blockPosition().toShortString());
                    return;
                }
            } else if (GSConfigs.GENERATE_VILLAGER_GRAVES.get() && event.getEntity() instanceof Villager villager) {
                for (var villagerDeathHandler : APIGraveGeneration.VILLAGER_DEATH_HANDLERS) {
                    if (villagerDeathHandler.cancelGraveGeneration(villager, event.getSource())) {
                        if (GSConfigs.DEBUG_MODE.get()) {
                            LOGGER.info("Villager grave generation cancelled");
                        }
                        return;
                    }
                }
                GraveGenerationHelper.createVillagerGrave(villager, event.getDrops(), event.getSource());
                return;
            } else if (GSConfigs.GENERATE_PET_GRAVES.get()) {
                if (event.getEntity() instanceof TamableAnimal) {
                    if (event.getEntity() instanceof Wolf dog) {
                        for (var dogDeathHandler : APIGraveGeneration.DOG_DEATH_HANDLERS) {
                            if (dogDeathHandler.cancelGraveGeneration(dog, event.getSource())) {
                                if (GSConfigs.DEBUG_MODE.get()) {
                                    LOGGER.info("Dog grave generation cancelled");
                                }
                                return;
                            }
                        }
                        GraveGenerationHelper.createDogGrave(dog, event.getDrops(), event.getSource());
                        return;
                    } else if (event.getEntity() instanceof Cat cat) {
                        for (var catDeathHandler : APIGraveGeneration.CAT_DEATH_HANDLERS) {
                            if (catDeathHandler.cancelGraveGeneration(cat, event.getSource())) {
                                if (GSConfigs.DEBUG_MODE.get()) {
                                    LOGGER.info("Cat grave generation cancelled");
                                }
                                return;
                            }
                        }
                        GraveGenerationHelper.createCatGrave(cat, event.getDrops(), event.getSource());
                        return;
                    }
                } else if (event.getEntity() instanceof AbstractHorse horse) {
                    for (var horseDeathHandler : APIGraveGeneration.HORSE_DEATH_HANDLERS) {
                        if (horseDeathHandler.cancelGraveGeneration(horse, event.getSource())) {
                            if (GSConfigs.DEBUG_MODE.get()) {
                                LOGGER.info("Horse grave generation cancelled");
                            }
                            return;
                        }
                    }
                    GraveGenerationHelper.createHorseGrave(horse, event.getDrops(), event.getSource());
                    return;
                }
            }

            for (var customEntityDeathHandler : APIGraveGeneration.CUSTOM_ENTITY_DEATH_HANDLERS) {
                if (event.getEntity().getClass().equals(customEntityDeathHandler.getEntityClass()) &&
                        customEntityDeathHandler.canGenerateGrave(event.getEntity(), event.getSource())) {
                    GraveGenerationHelper.createCustomGrave(event.getEntity(), event, customEntityDeathHandler);
                    return;
                }
            }
        }
    }

    private static boolean isTamedPet(LivingEntity entity) {
        return entity instanceof Wolf wolf && wolf.isTame() ||
                entity instanceof Cat cat && cat.isTame() ||
                entity instanceof AbstractHorse horse && horse.isTamed();
    }

    @SubscribeEvent
    public static void entityJoinWorldEvent(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel &&
                event.getEntity() instanceof LivingEntity entity &&
                isTamedPet(entity)) {
            MobHandler.setMobSpawnTime(entity);
        }
    }

    @SubscribeEvent
    public static void onAnimalTame(AnimalTameEvent event) {
        var animal = event.getAnimal();
        if (animal.level() instanceof ServerLevel level &&
                (animal instanceof Wolf ||
                        animal instanceof Cat ||
                        animal instanceof AbstractHorse)) {
            var server = level.getServer();
            long time = level.getGameTime();
            server.schedule(new TickTask(server.getTickCount(), () -> {
                if (!event.isCanceled() && animal.isAlive() && isTamedPet(animal)) {
                    MobHandler.recordTaming(animal, time);
                }
            }));
        }
    }

    @SubscribeEvent
    public static void entityLeaveLevelEvent(EntityLeaveLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel &&
                event.getEntity() instanceof LivingEntity entity &&
                entity.getRemovalReason() != null &&
                entity.getRemovalReason().shouldDestroy() &&
                isTamedPet(entity)) {
            MobHandler.removeSpawnTime(entity);
        }
    }

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel serverLevel &&
                serverLevel.dimension() == Level.OVERWORLD &&
                !serverLevel.isClientSide()) {
            if (GSConfigs.DEBUG_MODE.get()) {
                LOGGER.info("LevelEvent.Load event triggered");
            }
            var worldPath = serverLevel.getServer().getWorldPath(LevelResource.ROOT);
            MobHandler.loadMobsSpawnTime(serverLevel, worldPath);
            GravesLogger.setWorldDirectory(worldPath);
        }
    }

    @SubscribeEvent
    public static void playerLoggedInEvent(PlayerEvent.PlayerLoggedInEvent event) {
        if (!event.getEntity().level().isClientSide()) {
            if (GSConfigs.DEBUG_MODE.get()) {
                LOGGER.info("PlayerEvent.PlayerLoggedInEvent triggered for {}", event.getEntity().getScoreboardName());
            }
            MobHandler.setMobSpawnTime(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void playerRespawnInEvent(PlayerEvent.PlayerRespawnEvent event) {
        if (!event.getEntity().level().isClientSide()) {
            if (GSConfigs.DEBUG_MODE.get()) {
                LOGGER.info("PlayerEvent.PlayerRespawnEvent triggered for {}", event.getEntity().getScoreboardName());
            }
            MobHandler.setMobSpawnTime(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        if (GSConfigs.DEBUG_MODE.get()) {
            LOGGER.info("RegisterCommandsEvent triggered");
        }

        var dispatcher = event.getDispatcher();
        var node = dispatcher.register(GSCommands.root());
        dispatcher.register(GSCommands.getAlias().redirect(node));
    }

}
