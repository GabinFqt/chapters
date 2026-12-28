package com.gabinx.chapters.logic;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/** Work that is too long for one tick, done a slice at a time in the order it came. An entry waits only once. */
public final class BudgetedQueue<T> {
    private final Set<T> waiting = new LinkedHashSet<>();
    private final long budgetNanos;
    private final LongSupplier clock;

    public BudgetedQueue(long budgetNanos) {
        this(budgetNanos, System::nanoTime);
    }

    public BudgetedQueue(long budgetNanos, LongSupplier clock) {
        this.budgetNanos = budgetNanos;
        this.clock = clock;
    }

    public void add(T entry) {
        waiting.add(entry);
    }

    public void remove(T entry) {
        waiting.remove(entry);
    }

    public boolean isEmpty() {
        return waiting.isEmpty();
    }

    /** Hands over entries until the budget is spent. At least one, so that slow work still comes to an end. */
    public void runSlice(Consumer<T> work) {
        if (waiting.isEmpty()) {
            return;
        }
        long started = clock.getAsLong();
        Iterator<T> entries = waiting.iterator();
        do {
            T entry = entries.next();
            entries.remove();
            work.accept(entry);
        } while (entries.hasNext() && clock.getAsLong() - started < budgetNanos);
    }
}
