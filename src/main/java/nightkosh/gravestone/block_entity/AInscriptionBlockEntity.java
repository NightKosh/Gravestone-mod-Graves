package nightkosh.gravestone.block_entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import javax.annotation.Nonnull;

/**
 * GraveStone mod
 *
 * @author NightKosh
 * @license Lesser GNU Public License v3 (http://www.gnu.org/licenses/lgpl.html)
 */
public abstract class AInscriptionBlockEntity extends BlockEntity {

    public static final String TAG_AGE = "Age";
    public static final String TAG_DEATH_MESSAGE = "deathMessageJson";

    protected String deathMessageJson;
    protected int age = -1;

    protected AInscriptionBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static final int SINGLE_LINE_LIMIT = 32;

    public boolean acceptsInscription(String text) {
        return !text.isBlank() && text.length() <= SINGLE_LINE_LIMIT &&
                !text.contains("\n") && !text.contains("\r");
    }

    public double inscriptionReachExtension() {
        return 0;
    }

    public String getDeathMessageJson() {
        return deathMessageJson;
    }

    public void setDeathMessageJson(String deathMessageJson) {
        this.deathMessageJson = deathMessageJson;
    }

    public int getAge() {
        return age;
    }

    public void setAge(int age) {
        this.age = age;
    }

    @Override
    public void handleUpdateTag(@Nonnull ValueInput in) {
        this.loadAdditional(in);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Nonnull
    @Override
    public CompoundTag getUpdateTag(@Nonnull HolderGetter.Provider provider) {
        return this.saveWithoutMetadata(provider);
    }

    @Override
    public void loadAdditional(@Nonnull ValueInput in) {
        super.loadAdditional(in);
        age = in.getIntOr(TAG_AGE, 0);
        deathMessageJson = in.getString(TAG_DEATH_MESSAGE)
                .orElse(null);
    }

    @Override
    public void saveAdditional(@Nonnull ValueOutput out) {
        super.saveAdditional(out);
        out.putInt(TAG_AGE, age);
        if (deathMessageJson != null && !deathMessageJson.isBlank()) {
            out.putString(TAG_DEATH_MESSAGE, deathMessageJson);
        }
    }
}
