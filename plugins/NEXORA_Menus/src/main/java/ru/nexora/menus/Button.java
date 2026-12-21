package ru.nexora.menus;

import cn.nukkit.item.Item;

/** An item of a menu and its action; the action is null for decoration and information items. */
record Button(Item item, Click click) {
}
