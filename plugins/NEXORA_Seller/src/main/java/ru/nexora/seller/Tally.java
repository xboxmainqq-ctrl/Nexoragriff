package ru.nexora.seller;

import java.util.HashMap;
import java.util.Map;

/** What a player could sell right now: pieces and their effective, player-specific prices. */
final class Tally {
    private final Map<PriceBook.Entry, Integer> counts = new HashMap<>();
    private final Map<PriceBook.Entry, Long> values = new HashMap<>();
    int pieces;
    long value;

    void add(PriceBook.Entry entry, int count, int unitPrice) {
        counts.merge(entry, count, Integer::sum);
        long worth = (long) unitPrice * count;
        values.merge(entry, worth, Long::sum);
        pieces += count;
        value += worth;
    }

    int count(PriceBook.Entry entry) {
        return counts.getOrDefault(entry, 0);
    }

    int pieces(PriceBook.Category category) {
        int sum = 0;
        for (PriceBook.Entry entry : category.entries) sum += count(entry);
        return sum;
    }

    long value(PriceBook.Category category) {
        long sum = 0;
        for (PriceBook.Entry entry : category.entries) sum += values.getOrDefault(entry, 0L);
        return sum;
    }
}
