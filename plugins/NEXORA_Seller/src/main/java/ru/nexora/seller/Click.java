package ru.nexora.seller;

import cn.nukkit.Player;

/** What happens when a player clicks a button of the window. */
@FunctionalInterface
interface Click {
    void run(Player player);
}
