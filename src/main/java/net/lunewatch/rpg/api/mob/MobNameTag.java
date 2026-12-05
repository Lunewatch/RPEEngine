package net.lunewatch.rpg.api.mob;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;

/**
 * Builds an RPG mob's always-visible name tag from its current state.
 * It is re-evaluated whenever custom health changes, so it can act as a health bar.
 */
@FunctionalInterface
public interface MobNameTag {
    /**
     * Builds the tag.
     * @param entity the RPG mob
     * @param health current custom health
     * @param maxHealth effective maximum health
     * @return component to display
     */
    Component build(LivingEntity entity, double health, double maxHealth);

    /**
     * Name followed by a colored bar and numeric health, e.g. {@code Goblin ||||||---- 12/20}.
     * @param name display name
     * @param segments number of bar segments
     * @return a name tag
     */
    static MobNameTag healthBar(Component name, int segments) {
        if (segments < 1) throw new IllegalArgumentException("segments must be positive");
        return (entity, health, max) -> {
            int filled = (int) Math.ceil(Math.min(1, health / max) * segments);
            double ratio = health / max;
            ChatFormatting color = ratio > 0.6 ? ChatFormatting.GREEN : ratio > 0.3 ? ChatFormatting.YELLOW : ChatFormatting.RED;
            return Component.empty().append(name).append(" ")
                    .append(Component.literal("|".repeat(filled)).withStyle(color))
                    .append(Component.literal("|".repeat(segments - filled)).withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.literal(" " + Math.round(health) + "/" + Math.round(max)).withStyle(ChatFormatting.GRAY));
        };
    }
}
