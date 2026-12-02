package net.lunewatch.rpg.statengine;

import java.util.HashMap;
import java.util.Map;
import net.lunewatch.rpg.api.stat.NumericStat;
import net.lunewatch.rpg.api.stat.StatRegistry;
import net.lunewatch.rpg.api.stat.StatValue;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** Transient client-visible values; never persisted. */
public record StatSnapshot(Map<Identifier, StatValue> values) {
    private static final int MAX_STATS = 16384;
    public static final StreamCodec<RegistryFriendlyByteBuf, StatSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, snapshot) -> {
                if (snapshot.values.size() > MAX_STATS) throw new IllegalArgumentException("Too many stats to sync");
                buf.writeVarInt(snapshot.values.size());
                snapshot.values.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
                    Identifier.STREAM_CODEC.encode(buf, entry.getKey());
                    buf.writeDouble(entry.getValue().value());
                    buf.writeDouble(entry.getValue().min());
                    buf.writeDouble(entry.getValue().max());
                });
            },
            buf -> {
                int size = buf.readVarInt();
                if (size < 0 || size > MAX_STATS) throw new IllegalArgumentException("Invalid stat snapshot size " + size);
                Map<Identifier, StatValue> values = new HashMap<>();
                for (int i = 0; i < size; i++) {
                    Identifier id = Identifier.STREAM_CODEC.decode(buf);
                    StatValue value = new StatValue(buf.readDouble(), buf.readDouble(), buf.readDouble());
                    NumericStat stat = StatRegistry.find(id).orElseThrow(() -> new IllegalArgumentException("Unknown synced stat " + id));
                    if (stat.visibility() != NumericStat.Visibility.BOTH || values.putIfAbsent(id, value) != null) {
                        throw new IllegalArgumentException("Invalid synced stat value for " + id);
                    }
                }
                return new StatSnapshot(values);
            });

    public StatSnapshot {
        values = Map.copyOf(values);
    }
}
