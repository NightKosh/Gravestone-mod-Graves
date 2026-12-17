package nightkosh.gravestone.gametest;

import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
final class LocalizationTests {

    static void run(GameTestHelper helper) {
        String dir = "assets/gravestone/lang/";
        var english = ResourceTests.json(dir + "en_us.json");
        helper.assertTrue(!english.keySet().isEmpty(), "Empty English localization");
        for (String locale : List.of("cs_cz", "de_de", "es_es", "es_mx", "fr_fr", "id_id",
                "it_it", "pt_br", "ru_ru", "uk_ua", "zh_cn")) {
            helper.assertTrue(GameTests.resources().get(dir + locale + ".json") != null, "Missing locale " + locale);
        }
        GameTests.resources().visitContent(dir, (file, resource) -> {
            if (file.endsWith(".json")) {
                var translations = ResourceTests.json(file);
                for (String key : english.keySet()) {
                    var value = translations.get(key);
                    helper.assertTrue(value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
                            && !value.getAsString().isBlank(), file + ": missing or invalid " + key);
                }
            }
        });
        helper.succeed();
    }

}
