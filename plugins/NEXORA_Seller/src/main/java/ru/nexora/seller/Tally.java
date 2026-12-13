package ru.nexora.seller;

import java.util.HashMap;
import java.util.Map;

/** What a player could sell right now: pieces per price-list record, and the totals. */
final class Tally {
    private final Map<PriceBook.Entry, Integer> counts = new HashMap<>();
    int pieces;
    long value;

    void add(PriceBook.Entry entry, int count) {
        counts.merge(entry, count, Integer::sum);
        pieces += count;
        value += (long) entry.price * count;
    }

    int count(PriceBook.Entry entry) {
        return counts.getOrDefault(entry, 0);
    }

    int pieces(PriceBook.Category category) {
        int sum = 0;
        for (PriceBook.Entry entry : category.entries) {
            sum += count(entry);
        }
        return sum;
    }

    long value(PriceBook.Category category) {
        long sum = 0;
        for (PriceBook.Entry entry : category.entries) {
            sum += (long) count(entry) * entry.price;
        }
        return sum;
    }
}
