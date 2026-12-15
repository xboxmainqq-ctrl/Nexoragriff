package ru.nexora.api.gui;

import ru.nexora.api.platform.NexoraPlayer;

/** Immutable context passed to a menu button callback. */
public record NexoraMenuClick(
    NexoraPlayer player,
    NexoraMenu menu,
    int slot,
    NexoraMenuButton button,
    NexoraMenuService menuService
) {
}
