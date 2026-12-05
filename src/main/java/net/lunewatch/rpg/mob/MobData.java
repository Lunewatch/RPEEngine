package net.lunewatch.rpg.mob;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.Objects;
import net.minecraft.resources.Identifier;

/**
 * Persistent per-entity state of an RPG mob: type, current health, and the
 * entity's own base stat values (overriding the type template).
 */
public record MobData(Identifier type, double health, Map<Identifier, Double> stats) {
    public static final MapCodec<MobData> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.fieldOf("type").forGetter(MobData::type),
            Codec.DOUBLE.fieldOf("health").forGetter(MobData::health),
            Codec.unboundedMap(Identifier.CODEC, Codec.DOUBLE).optionalFieldOf("stats", Map.of()).forGetter(MobData::stats)
    ).apply(instance, MobData::new));

    public MobData {
        Objects.requireNonNull(type, "type");
        if (!Double.isFinite(health) || health < 0) {
            throw new IllegalArgumentException("Invalid mob health: " + health);
        }
        stats = Map.copyOf(stats);
    }

    public MobData withHealth(double health) { return new MobData(type, health, stats); }

    public MobData withStats(Map<Identifier, Double> stats) { return new MobData(type, health, stats); }
}
