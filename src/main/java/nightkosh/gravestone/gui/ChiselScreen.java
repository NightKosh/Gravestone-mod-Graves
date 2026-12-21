package nightkosh.gravestone.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import nightkosh.gravestone.block_entity.AInscriptionBlockEntity;
import nightkosh.gravestone.core.event.GSMessages;
import nightkosh.gravestone.packet.ChiselMessageToServer;

import javax.annotation.Nonnull;

/**
 * GraveStone mod
 *
 * @author metroidfood
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
public class ChiselScreen extends Screen {

    private final Component title = Component.translatable("gui.gravestone.chisel.title");
    private final AInscriptionBlockEntity grave;

    private EditBox nameField;

    public ChiselScreen(AInscriptionBlockEntity grave) {
        super(Component.empty());
        this.grave = grave;
    }

    public static void open(AInscriptionBlockEntity grave) {
        Minecraft.getInstance().setScreenAndShow(new ChiselScreen(grave));
    }

    @Override
    public void init() {
        int x = this.width / 2;
        int y = this.height / 4;

        this.nameField = new EditBox(this.font, x - 50, 100, 100, 20,
                null, Component.empty());
        this.nameField.setMaxLength(AInscriptionBlockEntity.SINGLE_LINE_LIMIT);
        this.nameField.setFocused(true);
        this.nameField.setCanLoseFocus(false);
        this.nameField.moveCursorToEnd(false);

        this.addRenderableWidget(
                Button.builder(CommonComponents.GUI_DONE, (button) -> {
                            var pos = grave.getBlockPos();
                            var message = new ChiselMessageToServer(pos.getX(), pos.getY(), pos.getZ(), nameField.getValue());
                            message.applyTo(grave);
                            GSMessages.sendToServer(message);
                            this.minecraft.setScreenAndShow(null); // close GUI
                        })
                        .bounds(x + 5, y + 120, 55, 20)
                        .build()
        );
        this.addRenderableWidget(nameField);
    }

    @Override
    public void extractRenderState(@Nonnull GuiGraphicsExtractor guiGraphics) {
        super.extractRenderState(guiGraphics);

        guiGraphics.centeredText(this.font, this.title, this.width / 2, 60, 0xFFFFFFFF);
    }

    @Override
    public boolean keyPressed(@Nonnull KeyEvent keyEvent) {
        this.nameField.keyPressed(keyEvent);
        return super.keyPressed(keyEvent);
    }

    @Override
    public boolean charTyped(@Nonnull CharacterEvent characterEvent) {
        return this.nameField.charTyped(characterEvent);
    }

}
