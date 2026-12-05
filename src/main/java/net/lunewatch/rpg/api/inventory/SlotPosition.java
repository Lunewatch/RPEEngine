package net.lunewatch.rpg.api.inventory;

/**
 * Slot coordinates relative to the upper-left corner of the screen.
 * @param x horizontal coordinate
 * @param y vertical coordinate
 */
public record SlotPosition(int x, int y) {}
