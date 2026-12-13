package ru.nexora.seller;

import cn.nukkit.item.Item;

/** An item of the window and its action; the action is null for decoration and information items. */
record Button(Item item, Click click) {
}
