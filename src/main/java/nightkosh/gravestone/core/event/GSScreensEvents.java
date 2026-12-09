package nightkosh.gravestone.core.event;

import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
import nightkosh.gravestone.api.ModInfo;
import nightkosh.gravestone.core.GSMenus;
import nightkosh.gravestone.gui.GraveInventoryScreen;
import nightkosh.gravestone.gui.container.GraveContainerMenu;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
@EventBusSubscriber(modid = ModInfo.ID, value = Dist.CLIENT)
public class GSScreensEvents {

    @SubscribeEvent
    public static void clientSetup(RegisterEvent event) {
        event.register(ClientRegistries.MENU_SCREEN, helper -> {
            helper.register(
                    GSMenus.GRAVE.getId(),
                    (MenuScreens.ScreenConstructor< GraveContainerMenu, GraveInventoryScreen>) GraveInventoryScreen::new
            );
        });
    }

}
