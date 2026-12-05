package net.lunewatch.rpg.api.inventory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;

/**
 * Persistent per-definition death-policy overrides for an entity.
 * @param values mapping from definition identifiers to explicit policies
 */
public record InventoryPolicies(Map<Identifier, DeathPolicy> values) {
    /** Codec used by the policy attachment. */
    public static final MapCodec<InventoryPolicies> CODEC = Codec.unboundedMap(
            Identifier.CODEC, Codec.STRING.xmap(DeathPolicy::valueOf, DeathPolicy::name))
            .fieldOf("policies").xmap(InventoryPolicies::new, InventoryPolicies::values);

    /**
     * Copies the supplied map.
     * @param values mapping of overrides
     * @throws NullPointerException if the map or any key or value is null
     */
    public InventoryPolicies {
        values = Map.copyOf(values);
    }

    /**
     * Returns a copy with one override changed.
     * @param id inventory definition identifier
     * @param policy replacement, or {@code null} to remove the override
     * @return the updated immutable value
     */
    public InventoryPolicies with(Identifier id, DeathPolicy policy) {
        var copy = new HashMap<>(values);
        if (policy == null) copy.remove(id); else copy.put(id, policy);
        return new InventoryPolicies(copy);
    }
}
