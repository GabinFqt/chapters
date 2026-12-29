package com.gabinx.chapters.authoring.importer;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.EntryOptions;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageFile;
import com.gabinx.chapters.logic.StageGrants.Trigger;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What an importer has read in the files of another stage mod, and how it becomes stage files of Chapters.
 * <p>
 * The other mods open something when <em>every</em> lock on it is open, Chapters when <em>one</em> of its stages is
 * there. So the locks of one entry are put together here, and written with {@code withStages}.
 */
public final class StageImport {
    /** For the report of the mods whose lock on a structure is a wall around it. */
    static final String STRUCTURES_ARE_OPEN = "a locked structure kept players out. Here they can walk in, but not break, place,"
            + " click or open anything inside";

    /** For the report of every mod that has something like {@code grantedBy}. */
    static final String EARNED = "What gives a stage became 'grantedBy' where it is one advancement, kill, dimension or item."
            + " Other ways, several at once and higher counts are listed above: write an advancement for them.";

    private final Map<ResourceLocation, StageFile> stages = new LinkedHashMap<>();
    private final List<Rule> rules = new ArrayList<>();
    private final Set<String> notes = new LinkedHashSet<>();
    private final List<String> differences = new ArrayList<>();

    /**
     * One line that locks something.
     *
     * @param components {@code components} and {@code predicates} of the entry, or empty
     * @param flags      those that differ from what Chapters does by default
     * @param either     locks with the same name here stand in for each other, {@code null} for none
     */
    record Lock(
            ContentKind kind, String text, JsonObject components, Map<Restriction, Boolean> flags, Needs needs,
            @Nullable String either) {
    }

    /** Lines that one rule of the other mod gave, and what it leaves out of them. */
    private record Rule(List<Lock> locks, Map<ContentKind, Set<String>> excluded, String where) {
    }

    private record Key(ContentKind kind, String text, JsonObject components) {
    }

    /** The files to write, by stage. */
    public Map<ResourceLocation, StageFile> stages() {
        return Collections.unmodifiableMap(stages);
    }

    /** What was not translated, or not exactly. */
    public Set<String> notes() {
        return Collections.unmodifiableSet(notes);
    }

    void note(String where, String text) {
        notes.add(where + ": " + text);
    }

    /** Files are written by hand: one that has a text where a list should be must not stop the others. */
    void attempt(String where, Runnable read) {
        try {
            read.run();
        } catch (RuntimeException e) {
            note(where, "cannot be read, so it is NOT translated: " + e.getMessage());
        }
    }

    /** Something that is true for every pack that comes from this mod. */
    void difference(String text) {
        differences.add(text);
    }

    StageFile stage(ResourceLocation id) {
        return stages.computeIfAbsent(id, key -> new StageFile());
    }

    /** What gives a stage. An entry that cannot be written is noted. */
    void grant(String where, StageFile file, Trigger trigger, String text) {
        if (trigger.entry(text) == null) {
            note(where, "'" + text + "' cannot give the stage in Chapters");
        } else {
            file.grant(trigger, text, true);
        }
    }

    /** @param excluded entries without their {@code !}, by kind */
    void rule(String where, List<Lock> locks, Map<ContentKind, Set<String>> excluded) {
        rules.add(new Rule(List.copyOf(locks), excluded, where));
    }

    static Map<Restriction, Boolean> flags(Object... pairs) {
        Map<Restriction, Boolean> flags = new EnumMap<>(Restriction.class);
        for (int i = 0; i < pairs.length; i += 2) {
            flags.put((Restriction) pairs[i], (Boolean) pairs[i + 1]);
        }
        return flags;
    }

    /** Once every rule is there. */
    StageImport finish() {
        Map<Key, List<Lock>> byEntry = new LinkedHashMap<>();
        for (Rule rule : rules) {
            for (Lock lock : rule.locks()) {
                byEntry.computeIfAbsent(new Key(lock.kind(), lock.text(), lock.components()), key -> new ArrayList<>()).add(lock);
            }
        }
        Map<Key, Set<ResourceLocation>> writtenIn = new HashMap<>();
        byEntry.forEach((key, locks) -> writtenIn.put(key, write(key, locks)));
        for (Rule rule : rules) {
            exclude(rule, writtenIn);
        }
        return this;
    }

    /** @return the stages that got the entry */
    private Set<ResourceLocation> write(Key key, List<Lock> locks) {
        String entry = new StageFile.Entry(key.kind(), key.text(), key.components()).script();
        Map<String, Needs> either = new LinkedHashMap<>();
        Needs needs = Needs.NOTHING;
        for (Lock lock : locks) {
            if (lock.either() == null) {
                needs = needs.and(lock.needs());
            } else {
                either.merge(lock.either(), lock.needs(), Needs::or);
            }
        }
        for (Needs group : either.values()) {
            needs = needs.and(group);
        }
        if (needs.isNothing()) {
            note(entry, "nothing is needed to open it, so it is not locked");
            return Set.of();
        }
        if (needs.groups().isEmpty() || needs.groups().size() > Needs.MAX_GROUPS) {
            note(entry, "the stages that open it cannot be written in Chapters, so it is NOT locked. Write it by hand");
            return Set.of();
        }
        Map<Restriction, Boolean> flags = together(locks);
        if (locks.stream().anyMatch(lock -> !same(lock.flags(), flags) && !lock.needs().equals(locks.getFirst().needs()))) {
            note(entry, "several stages lock different things of it. In Chapters all of that stays locked until the player"
                    + " has every one of these stages");
        }
        Set<ResourceLocation> homes = new LinkedHashSet<>();
        for (Set<ResourceLocation> group : needs.groups()) {
            // One stage cannot list an entry twice, for "a with b" and "a with c". The second is "c with a".
            ResourceLocation home = group.stream().filter(stage -> !homes.contains(stage)).findFirst().orElse(null);
            if (home == null) {
                note(entry, "one more way to open it is not written: the stages " + group + " together");
                continue;
            }
            homes.add(home);
            JsonObject options = key.components().deepCopy();
            JsonArray with = new JsonArray();
            for (ResourceLocation other : group) {
                if (!other.equals(home)) {
                    // A player can only be given a stage that has a file.
                    stage(other);
                    with.add(other.toString());
                }
            }
            if (!with.isEmpty()) {
                options.add(EntryOptions.WITH_STAGES, with);
            }
            flags.forEach((flag, on) -> {
                if (on != flag.isOnByDefault()) {
                    options.addProperty(flag.key(), on);
                }
            });
            stage(home).add(key.kind(), key.text(), options);
        }
        return homes;
    }

    private static boolean same(Map<Restriction, Boolean> one, Map<Restriction, Boolean> other) {
        return Arrays.stream(Restriction.values()).allMatch(flag -> value(one, flag) == value(other, flag));
    }

    private static boolean value(Map<Restriction, Boolean> flags, Restriction flag) {
        return flags.getOrDefault(flag, flag.isOnByDefault());
    }

    /** What at least one of them stops. */
    private static Map<Restriction, Boolean> together(List<Lock> locks) {
        Map<Restriction, Boolean> flags = new EnumMap<>(Restriction.class);
        for (Restriction flag : Restriction.values()) {
            flags.put(flag, locks.stream().anyMatch(lock -> value(lock.flags(), flag)));
        }
        return flags;
    }

    /** A {@code !} counts for every {@code #tag} and {@code @mod} of its list in the same stage. */
    private void exclude(Rule rule, Map<Key, Set<ResourceLocation>> writtenIn) {
        rule.excluded().forEach((kind, entries) -> {
            Set<String> groups = new LinkedHashSet<>();
            Set<ResourceLocation> homes = new LinkedHashSet<>();
            for (Lock lock : rule.locks()) {
                if (lock.kind() == kind && (lock.text().startsWith("#") || lock.text().startsWith("@"))) {
                    groups.add(lock.text());
                    homes.addAll(writtenIn.get(new Key(kind, lock.text(), lock.components())));
                }
            }
            for (ResourceLocation home : homes) {
                StageFile file = stage(home);
                List<String> others = file.entries().stream()
                        .filter(entry -> entry.kind() == kind && !groups.contains(entry.text()))
                        .map(StageFile.Entry::text)
                        .filter(text -> text.startsWith("#") || text.startsWith("@"))
                        .toList();
                for (String entry : entries) {
                    file.add(kind, "!" + entry, new JsonObject());
                    if (!others.isEmpty()) {
                        note(rule.where(), "'!" + entry + "' in the stage " + home + " also leaves it out of "
                                + String.join(", ", others));
                    }
                }
            }
        });
    }

    /** A page for the person who moves the pack. */
    public String report(String source, List<String> notWritten) {
        StringBuilder text = new StringBuilder("# Stages imported from ").append(source).append("\n\n");
        text.append("Stages written: ").append(stages.size() - notWritten.size()).append("\n\n");
        stages.forEach((id, file) -> {
            if (!notWritten.contains(id.toString())) {
                text.append("- ").append(id).append(": ").append(file.entries().size()).append(" entries\n");
            }
        });
        section(text, "Not written, because the file was made or changed by hand (add 'force' to replace it)", notWritten);
        section(text, "Not translated, or not exactly: " + notes.size(), notes);
        section(text, "What is different for every pack", differences);
        return text.toString();
    }

    private static void section(StringBuilder text, String title, Iterable<String> lines) {
        if (lines.iterator().hasNext()) {
            text.append("\n## ").append(title).append("\n\n");
            lines.forEach(line -> text.append("- ").append(line).append('\n'));
        }
    }
}
