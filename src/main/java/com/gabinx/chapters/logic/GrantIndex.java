package com.gabinx.chapters.logic;

import com.gabinx.chapters.logic.StageGrants.Trigger;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which stages each thing gives, with tags and mods resolved. The game tells about every kill and every item that moves
 * in an inventory, so the answer is one hash lookup, whatever the number of stages.
 */
public final class GrantIndex {
    private final Map<Trigger, Map<Identifier, List<Identifier>>> stages = new EnumMap<>(Trigger.class);

    GrantIndex(Collection<StageDefinition> definitions, ContentCatalog catalog) {
        for (Trigger trigger : Trigger.values()) {
            Map<Identifier, Set<Identifier>> byId = new LinkedHashMap<>();
            for (StageDefinition stage : definitions) {
                for (ContentEntry entry : stage.grants().of(trigger)) {
                    for (Identifier id : idsOf(trigger, entry, catalog)) {
                        byId.computeIfAbsent(id, key -> new LinkedHashSet<>()).add(stage.id());
                    }
                }
            }
            Map<Identifier, List<Identifier>> done = new HashMap<>();
            byId.forEach((id, given) -> done.put(id, inOrder(given, definitions)));
            stages.put(trigger, done);
        }
    }

    static Set<Identifier> idsOf(Trigger trigger, ContentEntry entry, ContentCatalog catalog) {
        return switch (entry.by()) {
            case ID -> Set.of(entry.id());
            case TAG -> catalog.inTag(trigger.kind(), entry.id());
            case MOD, WHOLE_MOD -> catalog.inNamespace(trigger.kind(), entry.namespace());
        };
    }

    /** A stage that requires another one of the list comes after it, so that one kill can give both. */
    private static List<Identifier> inOrder(Set<Identifier> given, Collection<StageDefinition> definitions) {
        if (given.size() == 1) {
            return List.copyOf(given);
        }
        Map<Identifier, Set<Identifier>> requires = new HashMap<>();
        definitions.forEach(stage -> requires.put(stage.id(), stage.requires()));
        List<Identifier> ordered = new ArrayList<>();
        Set<Identifier> left = new LinkedHashSet<>(given);
        while (!left.isEmpty()) {
            // Two that require each other can never be given, and then any order will do.
            Identifier next = left.stream()
                    .filter(stage -> requires.get(stage).stream().noneMatch(left::contains))
                    .findFirst().orElseGet(() -> left.iterator().next());
            left.remove(next);
            ordered.add(next);
        }
        return List.copyOf(ordered);
    }

    /** False for nearly every trigger of nearly every pack: ask first, it reads one map. */
    public boolean uses(Trigger trigger) {
        return !stages.get(trigger).isEmpty();
    }

    /** The stages that {@code id} gives. */
    public List<Identifier> givenBy(Trigger trigger, Identifier id) {
        return stages.get(trigger).getOrDefault(id, List.of());
    }

    /** Everything that gives a stage in this way. */
    public Set<Identifier> ids(Trigger trigger) {
        return stages.get(trigger).keySet();
    }
}
