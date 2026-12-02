package net.lunewatch.rpg.api.gui;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChestGuiTest {
    @Test
    void acceptsOneThroughSixRowsAndChecksSlotBounds() {
        for (int rows = 1; rows <= 6; rows++) {
            ChestGui.Builder builder = ChestGui.builder(Component.literal("Test"), rows);
            builder.slot(0, ItemStack.EMPTY).slot(rows * 9 - 1, ItemStack.EMPTY).build();
            assertThrows(IndexOutOfBoundsException.class, () -> builder.slot(-1, ItemStack.EMPTY));
            int size = rows * 9;
            assertThrows(IndexOutOfBoundsException.class, () -> builder.slot(size, ItemStack.EMPTY));
        }
        assertThrows(IllegalArgumentException.class, () -> ChestGui.builder(Component.literal("Test"), 0));
        assertThrows(IllegalArgumentException.class, () -> ChestGui.builder(Component.literal("Test"), 7));
    }

    @Test
    void rejectsNullInputsAndAllowsBuilderReuse() {
        assertThrows(NullPointerException.class, () -> ChestGui.builder(null, 1));
        ChestGui.Builder builder = ChestGui.builder(Component.literal("Test"), 1);
        assertThrows(NullPointerException.class, () -> builder.slot(0, null));
        assertThrows(NullPointerException.class, () -> builder.slot(0, ItemStack.EMPTY, null));
        assertThrows(NullPointerException.class, () -> builder.fill(null));
        assertThrows(NullPointerException.class, () -> builder.onClose(null));
        ChestGui first = builder.fill(ItemStack.EMPTY).build();
        ChestGui second = builder.slot(0, ItemStack.EMPTY, click -> {}).build();
        assertNotSame(first, second);
    }
}
