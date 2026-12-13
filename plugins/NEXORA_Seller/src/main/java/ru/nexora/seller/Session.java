package ru.nexora.seller;

import cn.nukkit.level.Level;

import java.util.HashMap;
import java.util.Map;

/** What the server remembers about the shop window of one player. */
final class Session {
    /** Position of the first (lead) fake chest; the second one is at x + 1. */
    int x;
    int y;
    int z;
    Level level;
    /** True while the two fake chests are shown to the client. */
    boolean placed;
    /** The window the player has open now, or null. */
    SellerMenu current;
    /** Grows with every open/close; a delayed task runs only if the value did not change. */
    int token;
    long lastClick;
    /**
     * Window ids the server has just closed itself (window id -> time until which the client's confirmation is
     * expected). The client answers a server-initiated close with a close packet of its own; the window is
     * already gone by then and Nukkit-MOT would answer it with a "response" close the client never asked for.
     */
    final Map<Integer, Long> serverClosed = new HashMap<>();
}
