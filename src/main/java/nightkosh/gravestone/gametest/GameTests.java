package nightkosh.gravestone.gametest;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import nightkosh.gravestone.api.ModInfo;
import nightkosh.gravestone.api.grave.EnumGraveMaterial;

import net.neoforged.fml.jarcontents.JarContents;
import java.util.Map;
import java.util.function.Consumer;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
@EventBusSubscriber(modid = ModInfo.ID)
public final class GameTests {

    private static final Map<String, Consumer<GameTestHelper>> TESTS = Map.ofEntries(
            Map.entry("malformed/no_seed", h -> GraveDataTests.malformed(h, "no_seed")),
            Map.entry("malformed/no_context", h -> GraveDataTests.malformed(h, "no_context")),
            Map.entry("malformed/bad_table_id", h -> GraveDataTests.malformed(h, "bad_table_id")),
            Map.entry("malformed/unknown_with_table", h -> GraveDataTests.malformed(h, "unknown_with_table")),
            Map.entry("persistence/backups", GraveDataTests::backups),
            Map.entry("loot/idle", GraveLifecycleTests::idle),
            Map.entry("loot/reentrant", h -> GraveLifecycleTests.factory(h, true)),
            Map.entry("loot/empty_factory", h -> GraveLifecycleTests.factory(h, false)),
            Map.entry("loot/empty_result", h -> GraveLifecycleTests.transfer(h, -1)),
            Map.entry("loot/full_inventory", h -> GraveLifecycleTests.transfer(h, 0)),
            Map.entry("loot/partial", h -> GraveLifecycleTests.transfer(h, 1)),
            Map.entry("loot/viewers", GraveLifecycleTests::viewers),
            Map.entry("loot/broken_destroy", h -> GraveLifecycleTests.destroy(h, true)),
            Map.entry("loot/open_destroy", h -> GraveLifecycleTests.destroy(h, false)),
            Map.entry("destruction/cancelled_drop", GraveSafetyTests::cancelledDrop),
            Map.entry("safety/hotbar", h -> GraveSafetyTests.swap(h, 0)),
            Map.entry("safety/offhand", h -> GraveSafetyTests.swap(h, 40)),
            Map.entry("safety/owner", h -> GraveSafetyTests.mine(h, true)),
            Map.entry("safety/stranger", h -> GraveSafetyTests.mine(h, false)),
            Map.entry("safety/occupied_own", h -> GraveSafetyTests.occupied(h, "own")),
            Map.entry("safety/occupied_foreign", h -> GraveSafetyTests.occupied(h, "foreign")),
            Map.entry("safety/occupied_handler", h -> GraveSafetyTests.occupied(h, "handler")),
            Map.entry("safety/occupied_waterlogged", h -> GraveSafetyTests.occupied(h, "waterlogged")),
            Map.entry("safety/missing_block_entity", h -> GraveSafetyTests.staleOpen(h, false)),
            Map.entry("safety/replaced_block_entity", h -> GraveSafetyTests.staleOpen(h, true)),
            Map.entry("recipes", RecipeTests::run),
            Map.entry("resources", ResourceTests::run),
            Map.entry("localizations", LocalizationTests::run),
            Map.entry("inventory/pickup", GraveInventoryTests::pickup),
            Map.entry("inventory/shift_click", GraveInventoryTests::shiftClick),
            Map.entry("inventory/partial_transfer", GraveInventoryTests::partialTransfer),
            Map.entry("inventory/take_all", GraveInventoryTests::takeAll),
            Map.entry("inventory/components", GraveInventoryTests::components),
            Map.entry("inventory/capacity", GraveInventoryTests::capacity),
            Map.entry("inventory/shared_grave", GraveInventoryTests::sharedGrave),
            Map.entry("loot/player_grave", GraveLootTests::playerGrave),
            Map.entry("loot/protected", GraveLootTests::protectedLoot),
            Map.entry("loot/open", GraveLootTests::open),
            Map.entry("loot/unavailable", GraveLootTests::unavailable),
            Map.entry("loot/broken", GraveLootTests::broken),
            Map.entry("loot/destroy", GraveLootTests::destroy),
            Map.entry("loot/conflict", GraveLootTests::conflict),
            Map.entry("loot/conflict_destroy", GraveLootTests::conflictDestroy),
            Map.entry("persistence/metadata", GravePersistenceTests::metadata),
            Map.entry("persistence/items", GravePersistenceTests::items),
            Map.entry("persistence/pickup", GravePersistenceTests::pickup),
            Map.entry("persistence/shift_click", GravePersistenceTests::shiftClick),
            Map.entry("persistence/take_all", GravePersistenceTests::takeAll),
            Map.entry("persistence/partial_transfer", GravePersistenceTests::partialTransfer),
            Map.entry("generation/player_age_partial_day", h -> GraveGenerationTests.playerAge(h, 23999, 0, false)),
            Map.entry("generation/player_age_full_day", h -> GraveGenerationTests.playerAge(h, 24000, 1, true)),
            Map.entry("generation/player_age_days", h -> GraveGenerationTests.playerAge(h, 72123, 3, false)),
            Map.entry("generation/player_death", GraveGenerationTests::playerDeath),
            Map.entry("generation/empty", GraveGenerationTests::empty),
            Map.entry("generation/empty_disabled", GraveGenerationTests::emptyDisabled),
            Map.entry("generation/disabled", GraveGenerationTests::disabled),
            Map.entry("generation/keep_inventory", GraveGenerationTests::keepInventory),
            Map.entry("generation/gold", GraveGenerationTests::gold),
            Map.entry("generation/diamond", GraveGenerationTests::diamond),
            Map.entry("placement/missing_dimension", GravePlacementTests::missingDimension),
            Map.entry("placement/cross_dimension", GravePlacementTests::crossDimension),
            Map.entry("placement/water", GravePlacementTests::water),
            Map.entry("placement/lava", GravePlacementTests::lava),
            Map.entry("placement/lava_disabled", GravePlacementTests::lavaDisabled),
            Map.entry("placement/buried", GravePlacementTests::buried),
            Map.entry("placement/neighbor", GravePlacementTests::neighbor),
            Map.entry("placement/falling", GravePlacementTests::falling),
            Map.entry("placement/void", GravePlacementTests::voidDeath),
            Map.entry("placement/height_limit", GravePlacementTests::heightLimit),
            Map.entry("soulbound/compatibility", SoulboundTests::compatibility),
            Map.entry("soulbound/mixed_loot", SoulboundTests::mixedLoot),
            Map.entry("soulbound/full_inventory", SoulboundTests::fullInventory),
            Map.entry("soulbound/same_slots", SoulboundTests::sameSlots),
            Map.entry("soulbound/equipment", SoulboundTests::equipment),
            Map.entry("soulbound/graves_disabled", SoulboundTests::gravesDisabled),
            Map.entry("soulbound/logout_before_respawn", SoulboundTests::logoutBeforeRespawn),
            Map.entry("soulbound/respawn", SoulboundTests::respawn),
            Map.entry("soulbound/non_death_clone", SoulboundTests::nonDeathClone),
            Map.entry("protection/owner", GraveProtectionTests::owner),
            Map.entry("protection/stranger", GraveProtectionTests::stranger),
            Map.entry("protection/creative", GraveProtectionTests::creative),
            Map.entry("protection/disabled", GraveProtectionTests::disabled),
            Map.entry("protection/unowned", GraveProtectionTests::unowned),
            Map.entry("protection/empty", GraveProtectionTests::empty),
            Map.entry("destruction/contents", GraveDestructionTests::contents),
            Map.entry("destruction/grave_item", GraveDestructionTests::graveItem),
            Map.entry("destruction/flower", GraveDestructionTests::flower),
            Map.entry("destruction/explosion", GraveDestructionTests::explosion),
            Map.entry("destruction/auto_removal", GraveDestructionTests::autoRemoval),
            Map.entry("destruction/support", GraveDestructionTests::support),
            Map.entry("advancement/proper_burial", AdvancementTests::properBurial),
            Map.entry("advancement/press_f", AdvancementTests::pressF),
            Map.entry("advancement/last_words", AdvancementTests::lastWords),
            Map.entry("advancement/tomb_raider", AdvancementTests::tombRaider),
            Map.entry("advancement/faithful_dog", AdvancementTests::faithfulDog),
            Map.entry("advancement/faithful_cat", AdvancementTests::faithfulCat),
            Map.entry("advancement/dead_men_trade_no_emeralds", AdvancementTests::villager),
            Map.entry("advancement/this_is_fine", AdvancementTests::thisIsFine),
            Map.entry("advancement/void_insurance", AdvancementTests::voidInsurance),
            Map.entry("advancement/soulbound", AdvancementTests::soulbound),
            Map.entry("config/blacklisted_dimension", GraveConfigTests::blacklistedDimension),
            Map.entry("config/other_dimension", GraveConfigTests::otherDimension),
            Map.entry("config/restricted_area", GraveConfigTests::restrictedArea),
            Map.entry("config/area_bounds", GraveConfigTests::areaBounds),
            Map.entry("config/invalid_areas", GraveConfigTests::invalidAreas),
            Map.entry("config/area_reload", GraveConfigTests::areaReload),
            Map.entry("config/player_grave_types", GraveConfigTests::playerGraveTypes),
            Map.entry("config/empty_player_grave_types", GraveConfigTests::emptyPlayerGraveTypes),
            Map.entry("config/multiple_player_grave_types", GraveConfigTests::multiplePlayerGraveTypes),
            Map.entry("config/save_none", GraveConfigTests::saveNone),
            Map.entry("config/save_half", GraveConfigTests::saveHalf),
            Map.entry("config/save_all", GraveConfigTests::saveAll),
            Map.entry("pets/age_gold", h -> PetGraveTests.agePersistence(h, 101, EnumGraveMaterial.GOLD)),
            Map.entry("pets/age_diamond", h -> PetGraveTests.agePersistence(h, 201, EnumGraveMaterial.DIAMOND)),
            Map.entry("pets/age_tracking", PetGraveTests::ageTracking),
            Map.entry("pets/dog", PetGraveTests::dog),
            Map.entry("pets/cat", PetGraveTests::cat),
            Map.entry("pets/horse", PetGraveTests::horse),
            Map.entry("pets/villager", PetGraveTests::villager),
            Map.entry("pets/offline_owner", PetGraveTests::offlineOwner),
            Map.entry("pets/wild_wolf", PetGraveTests::wildWolf),
            Map.entry("pets/wild_cat", PetGraveTests::wildCat),
            Map.entry("pets/wild_horse", PetGraveTests::wildHorse),
            Map.entry("pets/disabled", PetGraveTests::petsDisabled),
            Map.entry("pets/villagers_disabled", PetGraveTests::villagersDisabled),
            Map.entry("interaction/flowers", GraveInteractionTests::flowers),
            Map.entry("interaction/occupied", GraveInteractionTests::occupied),
            Map.entry("interaction/ground", GraveInteractionTests::ground),
            Map.entry("interaction/creative", GraveInteractionTests::creative),
            Map.entry("interaction/chisel", GraveInteractionTests::chisel),
            Map.entry("interaction/inscription", GraveInteractionTests::inscription),
            Map.entry("interaction/legacy_text", GraveInteractionTests::legacyText),
            Map.entry("interaction/formatted_text", GraveInteractionTests::formattedText));

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ModInfo.ID, path);
    }

    static JarContents resources() {
        return ModList.get().getModFileById(ModInfo.ID).getFile().getContents();
    }

    @SubscribeEvent
    public static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry ->
                TESTS.forEach((name, test) -> registry.register(id(name), test)));
    }

    @SubscribeEvent
    public static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(id("default"));
        var data = new TestData<>(environment, Identifier.withDefaultNamespace("empty"), 100, 0, true);
        for (String name : TESTS.keySet()) {
            event.registerTest(id(name), new FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, id(name)), data));
        }
    }

}
