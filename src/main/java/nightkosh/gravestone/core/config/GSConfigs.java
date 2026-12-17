package nightkosh.gravestone.core.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import java.util.List;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
public class GSConfigs {

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static ModConfigSpec.ConfigValue<Boolean> CAN_PLACE_GRAVES_EVERY_WHERE;
    public static ModConfigSpec.ConfigValue<Boolean> GENERATE_PLAYER_GRAVES;
    public static ModConfigSpec.ConfigValue<Boolean> GENERATE_VILLAGER_GRAVES;
    public static ModConfigSpec.ConfigValue<Boolean> GENERATE_PET_GRAVES;
    public static ModConfigSpec.ConfigValue<Boolean> GENERATE_GRAVES_IN_LAVA;
    public static ModConfigSpec.ConfigValue<Boolean> GENERATE_EMPTY_PLAYER_GRAVES;
    public static ModConfigSpec.ConfigValue<Boolean> ONLY_OWNER_CAN_LOOT_GRAVE;
    public static ModConfigSpec.ConfigValue<Boolean> REMOVE_EMPTY_GRAVES;
    public static ModConfigSpec.ConfigValue<Boolean> EMPTY_GRAVE_AUTO_REMOVAL_LOGGING;
    public static ModConfigSpec.ConfigValue<Boolean> DROP_GRAVE_BLOCK_AT_DESTRUCTION;
    public static ModConfigSpec.ConfigValue<Boolean> CREATE_BACKUPS;

    public static ModConfigSpec.ConfigValue<Integer> GRAVE_ITEMS_COUNT;

    public static ModConfigSpec.ConfigValue<List<? extends String>> PLAYER_GRAVES_DIMENSIONAL_BLACKLIST;

    public static ModConfigSpec.ConfigValue<String> RESTRICT_GRAVE_GENERATION_IN_AREA;

    public static ModConfigSpec.ConfigValue<Boolean> DEBUG_MODE;

    static {
        BUILDER.push("Configs for Gravestone mod - Graves");

        CAN_PLACE_GRAVES_EVERY_WHERE = BUILDER.define("AllowToPlaceGravesEveryWhere", false);
        GENERATE_PLAYER_GRAVES = BUILDER.define("GeneratePlayersGraves", true);
        GENERATE_VILLAGER_GRAVES = BUILDER.define("GenerateVillagersGraves", true);
        GENERATE_PET_GRAVES = BUILDER.define("GeneratePetsGraves", true);
        GENERATE_GRAVES_IN_LAVA = BUILDER.define("GenerateGravesInLava", true);
        GENERATE_EMPTY_PLAYER_GRAVES = BUILDER.define("GenerateEmptyPlayerGraves", true);
        ONLY_OWNER_CAN_LOOT_GRAVE = BUILDER.define("OnlyOwnerCanLootGrave", false);
        REMOVE_EMPTY_GRAVES = BUILDER.define("RemoveEmptyGraves", false);
        EMPTY_GRAVE_AUTO_REMOVAL_LOGGING = BUILDER.define("EmptyGraveAutoRemovalLogging", true);
        DROP_GRAVE_BLOCK_AT_DESTRUCTION = BUILDER.define("DropGraveBlockAtDestruction", true);
        CREATE_BACKUPS = BUILDER.define("CreateBackups", true);

        GRAVE_ITEMS_COUNT = BUILDER.comment("This value is amount of items which should be saved in percents. It should be in range of 0 an 100!")
                .defineInRange("AmountOfSavedItems", 100, 0, 100);

        RESTRICT_GRAVE_GENERATION_IN_AREA = BUILDER
                .comment("Disable grave generation for deaths inside these areas (inclusive corners).",
                        "Separate areas with semicolons. Every area requires a dimension, including the Overworld.",
                        "Format: namespace:path,x1,y1,z1,x2,y2,z2",
                        "Example: minecraft:overworld,-10,-64,-10,10,320,10;minecraft:the_nether,0,0,0,20,127,20")
                .define("RestrictGraveGenerationInArea", "");

        PLAYER_GRAVES_DIMENSIONAL_BLACKLIST = BUILDER
                .comment("List of dimensions where player graves should not be created",
                        "Format: \"namespace:path\" (example: minecraft:the_nether)")
                .defineList(
                        "PlayerGravesDimensionalBlackList",
                        List.of(),
                        o -> o instanceof String
                );


        DEBUG_MODE = BUILDER.comment("Enable debug mode for additional dev logs")
                .define("Debug Mode", false);

        BUILDER.pop();
        SPEC = BUILDER.build();
    }

}
