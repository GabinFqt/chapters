package com.gabinx.chapters.logic;

import org.jetbrains.annotations.Nullable;

import java.util.AbstractSet;
import java.util.Iterator;
import java.util.Set;
import java.util.stream.Stream;

/** Two sets seen as one, without a copy: lock checks ask for it each time and only call {@link #contains}. */
public final class BothSets<T> extends AbstractSet<T> {
    private final Set<T> one;
    private final Set<T> other;

    private BothSets(Set<T> one, Set<T> other) {
        this.one = one;
        this.other = other;
    }

    /** @return {@code null} when the first set is, and the first set itself when the other one is empty */
    @Nullable
    public static <T> Set<T> of(@Nullable Set<T> one, Set<T> other) {
        return one == null || other.isEmpty() ? one : new BothSets<>(one, other);
    }

    @Override
    public boolean contains(Object value) {
        return one.contains(value) || other.contains(value);
    }

    @Override
    public Iterator<T> iterator() {
        return Stream.concat(one.stream(), other.stream().filter(value -> !one.contains(value))).iterator();
    }

    @Override
    public int size() {
        return one.size() + (int) other.stream().filter(value -> !one.contains(value)).count();
    }

    @Override
    public boolean isEmpty() {
        return false;
    }
}
