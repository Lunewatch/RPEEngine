package net.lunewatch.rpg.api.stat;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * Operations are applied as {@code (initial + sum(ADD)) * product(MULTIPLY)
 * * (1 + sum(ADDITIVE_MULTIPLY - 1))}. Negative and zero factors are allowed.
 */
public enum StatOperation implements StringRepresentable {
    /** Adds the amount to the initial value. */
    ADD("add"),
    /** Multiplies by the supplied factor. */
    MULTIPLY("multiply"),
    /** Adds the factor's offset from one to a shared multiplier pool. */
    ADDITIVE_MULTIPLY("additive_multiply");

    /** Persistent encoding by operation name. */
    public static final Codec<StatOperation> CODEC = StringRepresentable.fromEnum(StatOperation::values);
    /** Network encoding by operation ordinal. */
    public static final StreamCodec<ByteBuf, StatOperation> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> values()[i], StatOperation::ordinal);

    private final String id;

    StatOperation(String id) {
        this.id = id;
    }

    /** {@inheritDoc} */
    @Override
    public String getSerializedName() {
        return id;
    }
}
