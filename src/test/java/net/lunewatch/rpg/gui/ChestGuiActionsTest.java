package net.lunewatch.rpg.gui;

import net.lunewatch.rpg.api.gui.ChestGuiClick;
import org.junit.jupiter.api.Test;

import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class ChestGuiActionsTest {
    @Test
    void replacementAndClearInvalidateQueuedClicksEvenWithSameCallback() {
        ChestGuiActions actions = new ChestGuiActions(9);
        Consumer<ChestGuiClick> callback = click -> {};
        assertNull(actions.get(0));
        actions.set(0, callback);
        ChestGuiActions.Button first = actions.get(0);
        assertTrue(actions.isCurrent(0, first));
        actions.set(0, callback);
        ChestGuiActions.Button replacement = actions.get(0);
        assertFalse(actions.isCurrent(0, first));
        assertTrue(actions.isCurrent(0, replacement));
        assertSame(callback, replacement.action());
        actions.clear(0);
        assertFalse(actions.isCurrent(0, replacement));
        assertNull(actions.get(0));
    }

    @Test
    void slotsAreIndependentAndChecked() {
        ChestGuiActions actions = new ChestGuiActions(2);
        actions.set(0, click -> {});
        actions.set(1, click -> {});
        ChestGuiActions.Button other = actions.get(1);
        actions.clear(0);
        assertTrue(actions.isCurrent(1, other));
        assertThrows(IndexOutOfBoundsException.class, () -> actions.get(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> actions.clear(2));
        assertThrows(NullPointerException.class, () -> actions.set(0, null));
    }
}
