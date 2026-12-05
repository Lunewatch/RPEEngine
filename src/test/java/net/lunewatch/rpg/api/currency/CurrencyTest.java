package net.lunewatch.rpg.api.currency;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.junit.jupiter.api.Test;

class CurrencyTest {
    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("currency_test", path);
    }

    @Test
    void validatesBalanceRulesAndPreservesMetadata() {
        Currency ordinary = new Currency("Gold", "$", " gold", 2.5);
        assertFalse(ordinary.allowNegative());
        assertFalse(ordinary.wholeOnly());
        assertEquals(new Currency("Gold", "$", " gold", 3.25), ordinary.withValue(3.25));
        assertThrows(IllegalArgumentException.class, () -> ordinary.withValue(-1));
        assertThrows(IllegalArgumentException.class, () -> ordinary.withValue(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> ordinary.withValue(Double.POSITIVE_INFINITY));
        Currency wholeWithDebt = new Currency("Tokens", "", "t", -2.0, true, true);
        assertEquals(-3, wholeWithDebt.withValue(-3).value());
        assertThrows(IllegalArgumentException.class, () -> wholeWithDebt.withValue(-2.5));
        assertThrows(IllegalArgumentException.class, () -> new Currency("Tokens", "", "", 0.5, false, true));
        Currency legacy = Currency.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"name\":\"Gold\",\"prefix\":\"\",\"suffix\":\"g\",\"value\":1.0}")).getOrThrow();
        assertEquals(new Currency("Gold", "", "g", 1.0), legacy);
    }

    @Test
    void registersDefinitionsOnceAndExposesReadOnlyView() {
        CurrencyRegistry registry = new CurrencyRegistry("currency_test_registry");
        Currency currency = new Currency("Silver", "", "s", 10.0);
        registry.register("silver", currency);
        Identifier id = Identifier.fromNamespaceAndPath("currency_test_registry", "silver");
        assertEquals(currency, CurrencyRegistry.find(id).orElseThrow());
        assertThrows(IllegalArgumentException.class, () -> registry.register("silver", currency));
        assertThrows(UnsupportedOperationException.class, () -> CurrencyRegistry.CURRENCIES.clear());
        assertTrue(CurrencyRegistry.find(id("missing")).isEmpty());
    }

    @Test
    void attachmentIsImmutableAndDiskCodecRoundTrips() {
        Currency currency = new Currency("Gold", "§", " coins", 2.5, true, false);
        Map<Identifier, Currency> input = new HashMap<>();
        input.put(id("gold"), currency);
        CurrencyAttachment original = new CurrencyAttachment(input);
        input.clear();
        assertEquals(2.5, original.value(id("gold")).orElseThrow());
        assertTrue(original.value(id("missing")).isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> original.currencies().clear());
        CurrencyAttachment updated = original.withValue(id("gold"), currency, -5);
        assertEquals(2.5, original.value(id("gold")).orElseThrow());
        assertEquals(-5, updated.value(id("gold")).orElseThrow());
        var json = CurrencyAttachment.CODEC.encodeStart(JsonOps.INSTANCE, updated).getOrThrow();
        assertEquals(updated, CurrencyAttachment.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
    }

    @Test
    void balanceChangesUseDefaultsAndEnforceRulesWithoutModifyingOriginal() {
        CurrencyAttachment initial = new CurrencyAttachment(Map.of());
        Currency gold = new Currency("Gold", "", "", 10.0);
        Currency tokens = new Currency("Tokens", "", "", 1.0, true, true);
        assertEquals(10, initial.value(id("gold"), gold));
        CurrencyAttachment updated = initial.change(id("gold"), gold, 2.5, false)
                .change(id("tokens"), tokens, 3, true);
        assertEquals(12.5, updated.value(id("gold"), gold));
        assertEquals(-2, updated.value(id("tokens"), tokens));
        assertTrue(initial.currencies().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> updated.change(id("gold"), gold, 13, true));
        assertThrows(IllegalArgumentException.class, () -> updated.change(id("gold"), gold, -1, false));
        assertThrows(IllegalArgumentException.class, () -> updated.change(id("gold"), gold, Double.NaN, false));
        assertThrows(IllegalArgumentException.class, () -> updated.change(id("tokens"), tokens, 0.5, false));
        Currency large = new Currency("Large", "", "", Double.MAX_VALUE);
        assertThrows(IllegalArgumentException.class, () -> initial.change(id("large"), large, Double.MAX_VALUE, false));
    }

    @Test
    void streamCodecRoundTripsMultipleUnicodeCurrencies() {
        CurrencyAttachment attachment = new CurrencyAttachment(Map.of(
                id("gold"), new Currency("Gold", "§", " coins", 42.5),
                id("debt"), new Currency("Debt", "-", " tokens", -8.0, true, true)));
        RegistryFriendlyByteBuf buf = buffer();
        try {
            CurrencyAttachment.STREAM_CODEC.encode(buf, attachment);
            assertEquals(attachment, CurrencyAttachment.STREAM_CODEC.decode(buf));
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    void streamCodecRejectsInvalidSizesAndDuplicateIds() {
        RegistryFriendlyByteBuf buf = buffer();
        try {
            buf.writeVarInt(-1);
            assertThrows(IllegalArgumentException.class, () -> CurrencyAttachment.STREAM_CODEC.decode(buf));
            buf.clear();
            buf.writeVarInt(16385);
            assertThrows(IllegalArgumentException.class, () -> CurrencyAttachment.STREAM_CODEC.decode(buf));
            buf.clear();
            buf.writeVarInt(2);
            for (int i = 0; i < 2; i++) {
                Identifier.STREAM_CODEC.encode(buf, id("gold"));
                Currency.STREAM_CODEC.encode(buf, new Currency("Gold", "", "", 0.0));
            }
            assertThrows(IllegalArgumentException.class, () -> CurrencyAttachment.STREAM_CODEC.decode(buf));
        } finally {
            buf.release();
        }
    }

    private static RegistryFriendlyByteBuf buffer() {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
    }
}
