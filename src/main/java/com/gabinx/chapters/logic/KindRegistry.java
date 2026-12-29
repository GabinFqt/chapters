package com.gabinx.chapters.logic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The kinds of content, until the list is first read; after that it never changes. Mods are constructed in parallel, so
 * the added kinds are put in order of their name: the same mods give the same ids in every run.
 */
final class KindRegistry {
    /** Keys of a stage file that are not the list of a kind, and the prefix that is not one. */
    private static final Set<String> RESERVED = Set.of(
            "restrictions", "requires", "namespaces", ContentEntry.WHOLE_MOD_LIST, "mod");

    private final List<ContentKind> first = new ArrayList<>();
    private final List<ContentKind> added = new ArrayList<>();
    private final Set<String> names = new HashSet<>(RESERVED);
    private volatile ContentKind[] closed;

    /** Keeps the order of the calls. */
    synchronized ContentKind addFirst(ContentKind kind) {
        claimNames(kind);
        first.add(kind);
        return kind;
    }

    synchronized ContentKind add(ContentKind kind) {
        if (closed != null) {
            throw new IllegalStateException("Chapters: too late to add the kind of content '" + kind.noun()
                    + "'. Register it in the constructor of the mod");
        }
        claimNames(kind);
        added.add(kind);
        return kind;
    }

    /** Prefixes and list keys share one set of names, so that no entry can mean two things. */
    private void claimNames(ContentKind kind) {
        List<String> wanted = Stream.of(
                        kind.noun(), kind.listKey(), kind.namespaceListKey(), kind.tagNoun(), kind.tagListKey())
                .filter(name -> name != null)
                .toList();
        for (String name : wanted) {
            if (names.contains(name)) {
                throw new IllegalArgumentException(
                        "Chapters: the name '" + name + "' of the kind of content '" + kind.noun() + "' is taken");
            }
        }
        names.addAll(wanted);
    }

    ContentKind[] all() {
        ContentKind[] kinds = closed;
        return kinds != null ? kinds : close();
    }

    private synchronized ContentKind[] close() {
        if (closed == null) {
            List<ContentKind> kinds = new ArrayList<>(first);
            added.stream().sorted(Comparator.comparing(ContentKind::noun)).forEach(kinds::add);
            for (int i = 0; i < kinds.size(); i++) {
                kinds.get(i).ordinal = i;
            }
            closed = kinds.toArray(ContentKind[]::new);
        }
        return closed;
    }
}
