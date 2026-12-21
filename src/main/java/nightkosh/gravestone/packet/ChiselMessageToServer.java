package nightkosh.gravestone.packet;

import com.google.gson.JsonObject;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import nightkosh.gravestone.api.ModInfo;
import nightkosh.gravestone.block_entity.AInscriptionBlockEntity;
import nightkosh.gravestone.core.config.GSConfigs;
import nightkosh.gravestone.core.GSItems;
import org.apache.commons.lang3.StringUtils;
import net.minecraft.world.level.block.Block;

import javax.annotation.Nonnull;

import static net.minecraft.resources.Identifier.fromNamespaceAndPath;
import static nightkosh.gravestone.ModGraveStone.LOGGER;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
public record ChiselMessageToServer(
        int xPos,
        int yPos,
        int zPos,
        String text
) implements CustomPacketPayload {

    public static final Type<ChiselMessageToServer> TYPE =
            new Type<>(fromNamespaceAndPath(ModInfo.ID, "chisel"));

    public static final StreamCodec<ByteBuf, ChiselMessageToServer> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT, ChiselMessageToServer::xPos,
                    ByteBufCodecs.INT, ChiselMessageToServer::yPos,
                    ByteBufCodecs.INT, ChiselMessageToServer::zPos,
                    ByteBufCodecs.STRING_UTF8, ChiselMessageToServer::text,
                    ChiselMessageToServer::new
            );

    @Nonnull
    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ChiselMessageToServer msg, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (GSConfigs.DEBUG_MODE.get()) {
                LOGGER.info("Going to handle ChiselMessageToServer");
            }
            var pos = new BlockPos(msg.xPos, msg.yPos, msg.zPos);
            var player = context.player();
            var level = player.level();
            if (player.isHolding(GSItems.CHISEL.get()) && level.hasChunkAt(pos) &&
                    level.getBlockEntity(pos) instanceof AInscriptionBlockEntity grave &&
                    player.isWithinBlockInteractionRange(pos, grave.inscriptionReachExtension()) &&
                    StringUtils.isBlank(grave.getDeathMessageJson()) &&
                    grave.acceptsInscription(msg.text())) {
                if (GSConfigs.DEBUG_MODE.get()) {
                    LOGGER.info("Going to set grave text at {}", pos.toShortString());
                }
                msg.applyTo(grave);
                grave.setChanged();
                var state = grave.getBlockState();
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
        });
    }

    public void applyTo(AInscriptionBlockEntity grave) {
        if (!text.isBlank()) {
            var inscription = new JsonObject();
            inscription.addProperty("text", text);
            grave.setDeathMessageJson(inscription.toString());
        }
    }
}
