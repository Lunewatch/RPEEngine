package net.lunewatch.rpg.statengine;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.Unpooled;
import java.util.HashMap;
import java.util.Map;
import net.lunewatch.rpg.api.stat.NumericStat;
import net.lunewatch.rpg.api.stat.StatRegistry;
import net.lunewatch.rpg.api.stat.StatValue;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.junit.jupiter.api.Test;

class StatSnapshotTest {
    @Test
    void roundTripsFiftyStatsAndTheirDynamicBounds() {
        StatRegistry registry = new StatRegistry("snapshot_test");
        Map<Identifier, StatValue> values = new HashMap<>();
        for (int i = 0; i < 50; i++) {
            NumericStat stat = registry.register("stat_" + i, 0, -10, 10);
            values.put(stat.id(), new StatValue(i, -20, 100));
        }
        StatSnapshot snapshot = new StatSnapshot(values);
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
        try {
            StatSnapshot.STREAM_CODEC.encode(buffer, snapshot);
            assertEquals(snapshot, StatSnapshot.STREAM_CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    void rejectsUnknownStatsAndInvalidLengths() {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
        try {
            buffer.writeVarInt(1);
            Identifier.STREAM_CODEC.encode(buffer, Identifier.fromNamespaceAndPath("missing", "stat"));
            buffer.writeDouble(1);
            buffer.writeDouble(0);
            buffer.writeDouble(2);
            assertThrows(IllegalArgumentException.class, () -> StatSnapshot.STREAM_CODEC.decode(buffer));
            buffer.clear();
            buffer.writeVarInt(16385);
            assertThrows(IllegalArgumentException.class, () -> StatSnapshot.STREAM_CODEC.decode(buffer));
        } finally {
            buffer.release();
        }
    }
}
