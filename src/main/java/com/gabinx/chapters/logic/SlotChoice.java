package com.gabinx.chapters.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Which of the things that a recipe slot accepts a recipe viewer shows. A list without anything locked comes back as it
 * is, the same object: a slot that no stage touches stays the business of the viewer.
 */
public final class SlotChoice {
    private SlotChoice() {
    }

    /**
     * What the slot turns through: what the player carries, else what is not locked. When everything is locked, the first
     * stays alone. {@code null} stands for a slot that may stay empty, and is kept with what is not locked.
     */
    public static <T> List<T> shown(List<T> accepted, Predicate<T> locked, Predicate<T> carried) {
        if (accepted.size() < 2 || countLocked(accepted, locked) == 0) {
            return accepted;
        }
        List<T> free = new ArrayList<>();
        List<T> held = new ArrayList<>();
        T first = null;
        for (T one : accepted) {
            if (one == null) {
                free.add(null);
                continue;
            }
            first = first == null ? one : first;
            if (!locked.test(one)) {
                free.add(one);
                if (carried.test(one)) {
                    held.add(one);
                }
            }
        }
        if (!held.isEmpty()) {
            return held;
        }
        return free.stream().anyMatch(one -> one != null) ? free : List.of(first);
    }

    /** For the list of everything that the slot accepts: what the player carries, then what is free, then what is locked. */
    public static <T> List<T> sorted(List<T> accepted, Predicate<T> locked, Predicate<T> carried) {
        if (accepted.size() < 2 || countLocked(accepted, locked) == 0) {
            return accepted;
        }
        List<T> held = new ArrayList<>();
        List<T> free = new ArrayList<>();
        List<T> last = new ArrayList<>();
        for (T one : accepted) {
            if (one != null && locked.test(one)) {
                last.add(one);
            } else if (one != null && carried.test(one)) {
                held.add(one);
            } else {
                free.add(one);
            }
        }
        held.addAll(free);
        held.addAll(last);
        return held;
    }

    public static <T> int countLocked(List<T> accepted, Predicate<T> locked) {
        int count = 0;
        for (T one : accepted) {
            if (one != null && locked.test(one)) {
                count++;
            }
        }
        return count;
    }
}
