package net.lunewatch.rpg.api.stat;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** The part of a numeric stat modified by a provider. */
public enum StatTarget implements StringRepresentable {
    /** Modify the value before it is clamped. */
    VALUE("value"),
    /** Modify the definition's minimum bound. */
    MIN("min"),
    /** Modify the definition's maximum bound. */
    MAX("max");

    /** Persistent encoding by target name. */
    public static final Codec<StatTarget> CODEC = StringRepresentable.fromEnum(StatTarget::values);
    /** Network encoding by target ordinal. */
    public static final StreamCodec<ByteBuf, StatTarget> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> values()[i], StatTarget::ordinal);

    private final String id;

    StatTarget(String id) { this.id = id; }

    /** {@inheritDoc} */
    @Override
    public String getSerializedName() { return id; }
}
