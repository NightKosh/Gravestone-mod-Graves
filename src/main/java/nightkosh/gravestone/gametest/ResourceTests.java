package nightkosh.gravestone.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import nightkosh.gravestone.api.grave.EnumGraveMaterial;
import nightkosh.gravestone.api.grave.EnumGraveType;
import nightkosh.gravestone.block.FlowerType;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.util.List;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
final class ResourceTests {

    static JsonObject json(String file) {
        try {
            return JsonParser.parseString(new String(GameTests.resources().get(file).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Cannot read " + file + ": " + e.getMessage(), e);
        }
    }

    static void run(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        for (String name : List.of("press_f", "proper_burial", "last_words", "faithful_to_the_end",
                "dead_men_trade_no_emeralds", "tomb_raider", "this_is_fine", "void_insurance",
                "soulbound", "unlock/graves", "unlock/chisel")) {
            helper.assertTrue(server.getAdvancements().get(GameTests.id(name)) != null, "Missing advancement " + name);
        }
        var enchantment = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(GameTests.id("soulbound"));
        helper.assertTrue(enchantment.isPresent(), "Missing soulbound enchantment");
        for (String tag : List.of("treasure", "tradeable", "on_random_loot")) {
            helper.assertTrue(enchantment.orElseThrow().is(TagKey.create(Registries.ENCHANTMENT,
                    Identifier.withDefaultNamespace(tag))), "Soulbound missing from " + tag);
        }

        helper.assertTrue(json("pack.mcmeta").has("pack"), "Missing pack metadata");
        checkFile(helper, "META-INF/neoforge.mods.toml");
        checkFile(helper, "META-INF/accesstransformer.cfg");
        checkTexture(helper, "logo.png");
        String assets = "assets/gravestone/";
        checkItem(helper, assets, "chisel", "item/chisel");
        for (var type : EnumGraveType.values()) {
            for (var material : EnumGraveMaterial.values()) {
                String name = type.getSerializedName() + "_" + material.getSerializedName();
                String model = "block/" + type.getSerializedName() + "/" + material.getSerializedName();
                checkItem(helper, assets, name, model);
                var parts = json(assets + "blockstates/" + name + ".json").getAsJsonArray("multipart");
                helper.assertTrue(!parts.isEmpty(), "Empty blockstate " + name);
                for (var part : parts) {
                    var entry = part.getAsJsonObject();
                    String ref = entry.getAsJsonObject("apply").get("model").getAsString();
                    if (!entry.getAsJsonObject("when").has("flower")) {
                        helper.assertTrue(ref.equals("gravestone:" + model), "Wrong model for " + name);
                    }
                    checkReference(helper, assets, name, ref, "models/", ".json");
                }
            }
        }
        for (var flower : FlowerType.values()) {
            if (flower != FlowerType.NONE) {
                for (String direction : List.of("horizontal", "vertical")) {
                    json(assets + "models/block/grave_flower/" + direction + "/" + flower.getSerializedName() + ".json");
                }
            }
        }
        for (String sword : List.of("wooden", "stone", "iron", "golden", "diamond")) {
            checkFile(helper, assets + "textures/block/swords/" + sword + ".png");
        }
        GameTests.resources().visitContent(assets, (file, resource) -> {
            if (file.endsWith(".png")) {
                checkTexture(helper, file);
            } else if (file.startsWith(assets + "models/") && file.endsWith(".json")) {
                var model = json(file);
                if (model.has("parent")) {
                    checkReference(helper, assets, file, model.get("parent").getAsString(), "models/", ".json");
                } else {
                    helper.assertTrue(!model.getAsJsonArray("elements").isEmpty(), "Empty model " + file);
                }
                if (model.has("textures")) {
                    for (var texture : model.getAsJsonObject("textures").entrySet()) {
                        checkReference(helper, assets, file, texture.getValue().getAsString(), "textures/", ".png");
                    }
                }
            }
        });
        helper.succeed();
    }

    private static void checkItem(GameTestHelper helper, String assets, String name, String model) {
        var item = json(assets + "items/" + name + ".json").getAsJsonObject("model");
        helper.assertTrue(item.get("type").getAsString().equals("minecraft:model")
                && item.get("model").getAsString().equals("gravestone:" + model), "Wrong item model for " + name);
        checkFile(helper, assets + "models/" + model + ".json");
        checkFile(helper, assets + "textures/" + model + ".png");
    }

    private static void checkReference(GameTestHelper helper, String assets, String source, String ref, String folder, String suffix) {
        if (ref.startsWith("gravestone:")) {
            var target = assets + folder + Identifier.parse(ref).getPath() + suffix;
            helper.assertTrue(GameTests.resources().get(target) != null, source + " references missing " + target);
        }
    }

    private static void checkTexture(GameTestHelper helper, String file) {
        try (var stream = GameTests.resources().get(file).open()) {
            helper.assertTrue(ImageIO.read(stream) != null, "Invalid texture " + file);
        } catch (IOException e) {
            helper.fail("Cannot decode " + file + ": " + e);
        }
    }

    private static void checkFile(GameTestHelper helper, String file) {
        helper.assertTrue(GameTests.resources().get(file) != null, "Missing " + file);
    }

}
