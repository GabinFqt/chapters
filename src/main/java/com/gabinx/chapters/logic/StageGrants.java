package com.gabinx.chapters.logic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * What gives a stage without a quest mod: its {@code grantedBy}. Any one of them is enough. Several things at once, or
 * ten of them, are what an advancement can ask for, and that is the first of the four.
 */
public record StageGrants(Map<Trigger, List<ContentEntry>> entries) {
    public static final String KEY = "grantedBy";
    public static final StageGrants NONE = new StageGrants(Map.of());

    /** One thing that a player does, and that the game tells about when it happens. */
    public enum Trigger {
        /** Earned, by its id. */
        ADVANCEMENTS(null, Set.of()),
        /** An entity type that the player kills, by the rule of the game for "slain by". */
        KILLS(ContentKind.ENTITY, Set.of(Restriction.ATTACK)),
        /** Entered. */
        DIMENSIONS(ContentKind.DIMENSION, Set.of(Restriction.TRAVEL)),
        /** In the inventory of the player, wherever it comes from. */
        ITEMS(ContentKind.ITEM, Set.of(Restriction.PICKUP, Restriction.INVENTORY));

        @Nullable
        private final ContentKind kind;

        private final Set<Restriction> stoppedBy;

        Trigger(@Nullable ContentKind kind, Set<Restriction> stoppedBy) {
            this.kind = kind;
            this.stoppedBy = stoppedBy;
        }

        /** The flags of a lock that keep a player from doing it. */
        Set<Restriction> stoppedBy() {
            return stoppedBy;
        }

        /** Of its ids, or {@code null} for advancements, which no stage can lock and which have no tags. */
        @Nullable
        public ContentKind kind() {
            return kind;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** The trigger with this {@link #key}, or {@code null}. */
        @Nullable
        public static Trigger byKey(String key) {
            for (Trigger trigger : values()) {
                if (trigger.key().equals(key)) {
                    return trigger;
                }
            }
            return null;
        }

        /** An id, or for what has tags a {@code #tag} or {@code @mod}. {@code null} when it is none of them. */
        @Nullable
        public ContentEntry entry(String raw) {
            String text = raw.trim();
            if (kind != null && text.startsWith("@")) {
                String mod = text.substring(1).trim();
                return mod.isEmpty() || !ResourceLocation.isValidNamespace(mod)
                        ? null : new ContentEntry(ContentEntry.Selector.MOD, null, mod, EntryOptions.DEFAULT);
            }
            boolean tag = kind != null && text.startsWith("#");
            String id = tag ? text.substring(1).trim() : text;
            ResourceLocation parsed = id.isEmpty() ? null : ResourceLocation.tryParse(id);
            return parsed == null ? null : new ContentEntry(
                    tag ? ContentEntry.Selector.TAG : ContentEntry.Selector.ID, parsed, null, EntryOptions.DEFAULT);
        }
    }

    public StageGrants {
        Map<Trigger, List<ContentEntry>> copy = new EnumMap<>(Trigger.class);
        entries.forEach((trigger, list) -> copy.put(trigger, List.copyOf(list)));
        entries = Collections.unmodifiableMap(copy);
    }

    public List<ContentEntry> of(Trigger trigger) {
        return entries.getOrDefault(trigger, List.of());
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    /** Reads the value of {@link #KEY}. What is wrong in it is left out here and reported by {@link #check}. */
    public static StageGrants fromJson(@Nullable JsonElement json) {
        if (!(json instanceof JsonObject lists)) {
            return NONE;
        }
        Map<Trigger, List<ContentEntry>> entries = new EnumMap<>(Trigger.class);
        for (Trigger trigger : Trigger.values()) {
            List<ContentEntry> read = new ArrayList<>();
            if (lists.get(trigger.key()) instanceof JsonArray list) {
                for (JsonElement element : list) {
                    ContentEntry entry = element.isJsonPrimitive() ? trigger.entry(element.getAsString()) : null;
                    if (entry != null) {
                        read.add(entry);
                    }
                }
            }
            if (!read.isEmpty()) {
                entries.put(trigger, read);
            }
        }
        return entries.isEmpty() ? NONE : new StageGrants(entries);
    }

    public static void check(@Nullable JsonElement json, Consumer<String> problems) {
        if (json == null) {
            return;
        }
        if (!(json instanceof JsonObject lists)) {
            problems.accept("\"" + KEY + "\" must be an object, found " + StageJsonCheck.shapeOf(json) + ", so it is ignored");
            return;
        }
        for (String key : lists.keySet()) {
            Trigger trigger = Trigger.byKey(key);
            if (trigger == null) {
                if (!key.startsWith("_")) {
                    problems.accept(KEY + ": unknown key \"" + key + "\", so it is ignored");
                }
            } else if (lists.get(key) instanceof JsonArray list) {
                for (JsonElement element : list) {
                    if (!element.isJsonPrimitive() || trigger.entry(element.getAsString()) == null) {
                        problems.accept(KEY + " " + key + ": " + element + " is not a valid id");
                    }
                }
            } else {
                problems.accept(KEY + ": \"" + key + "\" must be a list, found " + StageJsonCheck.shapeOf(lists.get(key))
                        + ", so it is ignored");
            }
        }
    }
}
