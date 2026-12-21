package ru.nexora.api.gui;

/** Helpers for common menu layouts. */
public final class NexoraMenuTemplates {
    private NexoraMenuTemplates() {
    }

    /** Fills only empty slots, preserving buttons already placed by the caller. */
    public static NexoraMenu fillEmptySlots(NexoraMenu menu, NexoraMenuButton filler) {
        if (menu == null || filler == null) {
            throw new IllegalArgumentException("Menu and filler must not be null");
        }
        for (int slot = 0; slot < menu.size(); slot++) {
            if (menu.getButton(slot) == null) {
                menu.setButton(slot, filler);
            }
        }
        return menu;
    }

    /** Adds a decorative border without replacing existing buttons. */
    public static NexoraMenu addBorder(NexoraMenu menu, NexoraMenuButton borderButton) {
        if (menu == null || borderButton == null) {
            throw new IllegalArgumentException("Menu and border button must not be null");
        }
        int rows = menu.size() / 9;
        for (int slot = 0; slot < menu.size(); slot++) {
            int row = slot / 9;
            int column = slot % 9;
            boolean edge = row == 0 || row == rows - 1 || column == 0 || column == 8;
            if (edge && menu.getButton(slot) == null) {
                menu.setButton(slot, borderButton);
            }
        }
        return menu;
    }
}
