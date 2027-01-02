package nightkosh.gravestone.block;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import nightkosh.gravestone.api.grave.EnumGraveMaterial;
import nightkosh.gravestone.api.grave.EnumGraveType;
import nightkosh.gravestone.block_entity.GraveStoneBlockEntity;
import nightkosh.gravestone.helper.GraveStoneHelper;

import javax.annotation.Nonnull;
import java.util.function.Consumer;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
public class ItemBlockGraveStone extends BlockItem {

    public final EnumGraveMaterial material;
    public final EnumGraveType graveType;

    public ItemBlockGraveStone(BlockGraveStone block, ResourceKey id) {
        super(block, new Item.Properties()
                .setId(id)
                .stacksTo(64));
        this.graveType = block.graveType;
        this.material = block.material;
    }

    @Nonnull
    @Override
    public Component getName(@Nonnull ItemStack stack) {
        return Component.translatable("block.gravestone." + graveType.getSerializedName());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nonnull Item.TooltipContext context,
                                @Nonnull TooltipDisplay tooltipDisplay, @Nonnull Consumer<Component> consumer,
                                @Nonnull TooltipFlag flag) {
        consumer.accept(Component.translatable("gravestone.material.title")
                .append(" ")
                .append(this.material.getBlock().getName()));

        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null) {
            var tag = data.copyTag();
            if (tag != null) {
                tag.getString(GraveStoneBlockEntity.TAG_DEATH_MESSAGE).ifPresent(text ->
                        consumer.accept(GraveStoneHelper.readInscription(text, context.registries())));
                if (tag.getIntOr(GraveStoneBlockEntity.TAG_AGE, 0) > 0) {
                    consumer.accept(Component.translatable("item.grave.age")
                            .append(" " + tag.getInt(GraveStoneBlockEntity.TAG_AGE).get() + " ")
                            .append(Component.translatable("item.grave.days")));
                }
            }
            super.appendHoverText(stack, context, tooltipDisplay, consumer, flag);
        }
    }

}
