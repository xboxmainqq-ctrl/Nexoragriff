package ru.nexora.menus;

import cn.nukkit.Player;

/** What happens when a player clicks a button of a menu. */
@FunctionalInterface
interface Click {
    void run(Player player);
}
