package nightkosh.gravestone.core.config;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

import static nightkosh.gravestone.ModGraveStone.LOGGER;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
public class ConfigsHelper {

    private static String lastConfig = "";
    private static List<RestrictedArea> areas = List.of();

    public static boolean isInRestrictedArea(Level level, BlockPos pos) {
        String config = GSConfigs.RESTRICT_GRAVE_GENERATION_IN_AREA.get();
        if (!config.equals(lastConfig)) {
            areas = parseAreas(config);
            lastConfig = config;
        }
        return areas.stream().anyMatch(area -> area.contains(level.dimension().identifier(), pos));
    }

    static List<RestrictedArea> parseAreas(String config) {
        var parsed = new ArrayList<RestrictedArea>();
        for (String entry : config.split(";")) {
            if (entry.isBlank()) {
                continue;
            }
            try {
                parsed.add(RestrictedArea.parse(entry));
            } catch (IllegalArgumentException e) {
                LOGGER.warn("Ignoring invalid RestrictGraveGenerationInArea entry '{}': {}", entry, e.getMessage());
            }
        }
        return parsed;
    }

    record RestrictedArea(Identifier dimension, BlockPos first, BlockPos last) {
        static RestrictedArea parse(String entry) {
            String[] fields = entry.split(",", -1);
            if (fields.length != 7) {
                throw new IllegalArgumentException("Expected namespace:path,x1,y1,z1,x2,y2,z2");
            }
            String id = fields[0].trim();
            Identifier dimension = id.indexOf(':') > 0 && !id.endsWith(":") ? Identifier.tryParse(id) : null;
            if (dimension == null) {
                throw new IllegalArgumentException("Expected a dimension in namespace:path format");
            }
            return new RestrictedArea(dimension, corner(fields, 1), corner(fields, 4));
        }

        private static BlockPos corner(String[] fields, int index) {
            return new BlockPos(Integer.parseInt(fields[index].trim()), Integer.parseInt(fields[index + 1].trim()),
                    Integer.parseInt(fields[index + 2].trim()));
        }

        boolean contains(Identifier id, BlockPos pos) {
            return dimension.equals(id) && between(pos.getX(), first.getX(), last.getX())
                    && between(pos.getY(), first.getY(), last.getY())
                    && between(pos.getZ(), first.getZ(), last.getZ());
        }

        private static boolean between(int value, int a, int b) {
            return value >= Math.min(a, b) && value <= Math.max(a, b);
        }
    }
}
