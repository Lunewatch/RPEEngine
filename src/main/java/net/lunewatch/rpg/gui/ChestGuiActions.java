package net.lunewatch.rpg.gui;

import net.lunewatch.rpg.api.gui.ChestGuiClick;

import java.util.Objects;
import java.util.function.Consumer;

/** Tracks slot revisions so queued clicks cannot act on a replaced button. */
final class ChestGuiActions {
    private final Button[] buttons;

    ChestGuiActions(int size) {
        buttons = new Button[size];
    }

    void set(int slot, Consumer<ChestGuiClick> action) {
        buttons[Objects.checkIndex(slot, buttons.length)] = new Button(Objects.requireNonNull(action, "action"));
    }

    void clear(int slot) {
        buttons[Objects.checkIndex(slot, buttons.length)] = null;
    }

    Button get(int slot) {
        return buttons[Objects.checkIndex(slot, buttons.length)];
    }

    boolean isCurrent(int slot, Button button) {
        return buttons[Objects.checkIndex(slot, buttons.length)] == button;
    }

    int size() {
        return buttons.length;
    }

    record Button(Consumer<ChestGuiClick> action) {
    }
}
