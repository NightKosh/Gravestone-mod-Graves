package nightkosh.gravestone.gametest;

import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
public final class LocalizationTests {

    public static void run(GameTestHelper helper) {
        String dir = "assets/gravestone/lang/";
        var english = ResourceTests.json(dir + "en_us.json");
        helper.assertTrue(!english.keySet().isEmpty(), "Empty English localization");
        for (String locale : List.of(
                "cs_cz", "de_de", "es_es", "es_mx", "fr_fr", "hu_hu", "id_id",
                "it_it", "ja_jp", "ko_kr", "nl_nl", "pl_pl", "pt_br", "ru_ru",
                "tr_tr", "uk_ua", "vi_vn", "zh_cn", "zh_tw")) {
            helper.assertTrue(GameTests.resources().get(dir + locale + ".json") != null, "Missing locale " + locale);
        }
        GameTests.resources().visitContent(dir, (file, resource) -> {
            if (file.endsWith(".json")) {
                var translations = ResourceTests.json(file);
                for (String key : english.keySet()) {
                    var value = translations.get(key);
                    helper.assertTrue(value != null &&
                            value.isJsonPrimitive() &&
                            value.getAsJsonPrimitive().isString() &&
                            !value.getAsString().isBlank(), 
                            file + ": missing or invalid " + key);
                }
            }
        });
        helper.succeed();
    }

}
