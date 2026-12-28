package com.gabinx.chapters.logic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;

/**
 * How one entry of a stage locks what it names.
 *
 * @param with       stages the player needs next to the stage of the entry, usually none
 * @param components for an item, which stacks of it: the {@code components} and {@code predicates} of a vanilla item
 *                   predicate, as text that is equal when they are. {@code null} for the whole item
 */
public record EntryOptions(RestrictionFlags flags, Set<ResourceLocation> with, @Nullable String components) {
    public static final String WITH_STAGES = "withStages";
    /** The keys of a vanilla item predicate that an entry takes. */
    public static final List<String> COMPONENT_KEYS = List.of("components", "predicates");

    public EntryOptions {
        with = Set.copyOf(with);
    }

    public static EntryOptions of(RestrictionFlags flags) {
        return new EntryOptions(flags, Set.of(), null);
    }

    /** Reads an entry written as an object. What is wrong in it is skipped here and reported by {@link StageJsonCheck}. */
    public static EntryOptions fromJson(RestrictionFlags stageDefaults, JsonObject entry) {
        Set<ResourceLocation> with = new LinkedHashSet<>();
        if (entry.get(WITH_STAGES) instanceof JsonArray stages) {
            stages.forEach(stage -> {
                ResourceLocation id = stage.isJsonPrimitive() ? ResourceLocation.tryParse(stage.getAsString().trim()) : null;
                if (id != null) {
                    with.add(id);
                }
            });
        }
        JsonObject predicate = new JsonObject();
        for (String key : COMPONENT_KEYS) {
            if (entry.has(key)) {
                predicate.add(key, entry.get(key));
            }
        }
        return new EntryOptions(
                stageDefaults.withOverrides(entry), with, predicate.isEmpty() ? null : canonical(predicate).toString());
    }

    /** Keys in order and whole numbers without a fraction: a script writes {@code 1.0} where a file has {@code 1}. */
    private static JsonElement canonical(JsonElement json) {
        if (json instanceof JsonObject object) {
            JsonObject sorted = new JsonObject();
            new TreeMap<>(object.asMap()).forEach((key, value) -> sorted.add(key, canonical(value)));
            return sorted;
        }
        if (json instanceof JsonArray array) {
            JsonArray copy = new JsonArray();
            array.forEach(value -> copy.add(canonical(value)));
            return copy;
        }
        if (json instanceof JsonPrimitive primitive && primitive.isNumber()) {
            double number = primitive.getAsDouble();
            if (number == Math.rint(number) && Math.abs(number) < 1L << 53) {
                return new JsonPrimitive((long) number);
            }
        }
        return json;
    }
}
