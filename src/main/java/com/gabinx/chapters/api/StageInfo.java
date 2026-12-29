package com.gabinx.chapters.api;

import com.gabinx.chapters.logic.ContentEntry;
import com.gabinx.chapters.logic.StageDefinition;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * A stage as a stage file or a script defines it. Read only, and a copy: a reload makes new ones. It holds the entries as
 * written; to know what is locked for a player, ask {@link ChaptersAPI}.
 */
public final class StageInfo {
    private final ResourceLocation id;
    private final Set<ResourceLocation> requires;
    private final boolean global;
    private final Map<LockKind, List<Entry>> entries;

    /**
     * One line of a stage.
     *
     * @param text       an id, {@code #tag} or {@code @mod}, without the prefix of the kind
     * @param excluded   whether the line starts with {@code !}: it takes the content out of the tags and mods of the list
     * @param flags      what the lock does
     * @param withStages other stages that a player needs next to this one, usually none
     * @param components for an item, the JSON text of the {@code components} and {@code predicates} a stack must match
     */
    public record Entry(
            String text,
            boolean excluded,
            Set<LockFlag> flags,
            Set<ResourceLocation> withStages,
            Optional<String> components) {
        public Entry {
            flags = Collections.unmodifiableSet(flags);
            withStages = Set.copyOf(withStages);
        }

        private static Entry of(ContentEntry entry, boolean excluded) {
            return new Entry(
                    entry.text(),
                    excluded,
                    LockFlag.activeIn(entry.options().flags()),
                    entry.options().with(),
                    Optional.ofNullable(entry.options().components()));
        }
    }

    private StageInfo(
            ResourceLocation id, Set<ResourceLocation> requires, boolean global, Map<LockKind, List<Entry>> entries) {
        this.id = id;
        this.requires = requires;
        this.global = global;
        this.entries = Collections.unmodifiableMap(entries);
    }

    static StageInfo of(StageDefinition stage) {
        Map<LockKind, List<Entry>> entries = new LinkedHashMap<>();
        stage.content().forEach((kind, content) -> {
            List<Entry> lines = new ArrayList<>();
            content.listed().forEach(entry -> lines.add(Entry.of(entry, false)));
            content.excluded().forEach(entry -> lines.add(Entry.of(entry, true)));
            entries.put(new LockKind(kind), Collections.unmodifiableList(lines));
        });
        return new StageInfo(stage.id(), stage.requires(), stage.global(), entries);
    }

    public ResourceLocation id() {
        return id;
    }

    /** The stages a player needs before this one can be given. */
    public Set<ResourceLocation> requires() {
        return requires;
    }

    /** Whether the stage belongs to the server: once somebody has it, everybody has. */
    public boolean isGlobal() {
        return global;
    }

    /** The kinds this stage has entries of, with these entries. */
    public Map<LockKind, List<Entry>> entries() {
        return entries;
    }

    /** The entries of one kind, empty when there are none. */
    public List<Entry> entries(LockKind kind) {
        return entries.getOrDefault(kind, List.of());
    }
}
