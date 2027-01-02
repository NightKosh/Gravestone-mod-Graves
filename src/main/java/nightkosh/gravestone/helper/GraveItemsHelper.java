package nightkosh.gravestone.helper;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import nightkosh.gravestone.core.config.GSConfigs;
import nightkosh.gravestone.helper.api.APIGraveGeneration;

import java.util.ArrayList;
import java.util.List;
import java.util.Collection;

import static nightkosh.gravestone.ModGraveStone.LOGGER;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
public final class GraveItemsHelper {

    public static List<ItemStack> collectPlayerItems(ServerPlayer player, Collection<ItemEntity> drops, DamageSource damageSource) {
        if (GSConfigs.DEBUG_MODE.get()) {
            LOGGER.info("Player {} has {} items.", player.getScoreboardName(), drops.size());
        }
        var items = getDrops(drops);

        for (var additionalItems : APIGraveGeneration.PLAYER_ITEMS) {
            try {
                var modItems = additionalItems.addItems(player, damageSource);
                if (modItems != null && !modItems.isEmpty()) {
                    items.addAll(modItems);
                    if (GSConfigs.DEBUG_MODE.get()) {
                        LOGGER.info("{} added {} stacks to the grave of {}",
                                additionalItems.getClass().getName(), modItems.size(), player.getScoreboardName());
                    }
                }
            } catch (Exception e) {
                LOGGER.error("Compatibility error occurred in additionalItems.addItems", e);
            }
        }

        // remove some items by other mods
        for (var additionalItems : APIGraveGeneration.PLAYER_ITEMS) {
            try {
                int stacksBefore = items.size();
                additionalItems.getItems(player, damageSource, items);
                if (GSConfigs.DEBUG_MODE.get()) {
                    LOGGER.info("{} processed grave items for {}: {} stacks before, {} after",
                            additionalItems.getClass().getName(), player.getScoreboardName(), stacksBefore, items.size());
                }
            } catch (Exception e) {
                LOGGER.error("Compatibility error occurred in additionalItems.getItems", e);
            }
        }
        return items;
    }

    public static List<ItemStack> getDrops(Collection<ItemEntity> drops) {
        var items = new ArrayList<ItemStack>(drops.size());

        for (var entityItem : drops) {
            if (GSConfigs.DEBUG_MODE.get()) {
                LOGGER.info("Next item will be placed to the grave {} x {}",
                        entityItem.getItem().getHoverName().getString(),
                        entityItem.getItem().getCount());
            }
            items.add(entityItem.getItem().copy());
        }

        return items;
    }

}
