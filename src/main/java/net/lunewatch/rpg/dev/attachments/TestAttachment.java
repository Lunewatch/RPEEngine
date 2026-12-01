package net.lunewatch.rpg.dev.attachments;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record TestAttachment(int value) {
    public static final Codec<TestAttachment> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("value", 0).forGetter(TestAttachment::value)
    ).apply(i, TestAttachment::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, TestAttachment> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, TestAttachment::value, TestAttachment::new);

    public final TestAttachment withValue(int newValue) {
        return new TestAttachment(newValue);
    }
}