package com.gabinx.chapters.logic;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * How players read a stage. No lock depends on it.
 *
 * @param name   what the file or the script calls the stage, {@code null} when it says nothing
 * @param hidden never tell players which stage it is
 */
public record StageDisplay(@Nullable Component name, boolean hidden) {
    public static final StageDisplay DEFAULT = new StageDisplay(null, false);

    private static final String NAME = "name";
    private static final String HIDDEN = "hidden";

    /** Reads the two keys of a stage file. A wrong value counts as missing: {@link #check} reports it. */
    public static StageDisplay fromJson(JsonObject json) {
        Component name = nameFrom(json.get(NAME));
        boolean hidden = isBoolean(json.get(HIDDEN)) && json.get(HIDDEN).getAsBoolean();
        return name == null && !hidden ? DEFAULT : new StageDisplay(name, hidden);
    }

    /** {@link #fromJson} for a script, which writes the two keys among the flags. Leaves only the flags in {@code json}. */
    public static StageDisplay takeFrom(JsonObject json) {
        StageDisplay display = fromJson(json);
        json.remove(NAME);
        json.remove(HIDDEN);
        return display;
    }

    public static void check(JsonObject json, Consumer<String> problems) {
        JsonElement name = json.get(NAME);
        if (name != null && nameFrom(name) == null) {
            problems.accept("\"" + NAME + "\" must be a text, a translation key or a text component, found "
                    + StageJsonCheck.shapeOf(name) + ", so it is ignored");
        }
        JsonElement hidden = json.get(HIDDEN);
        if (hidden != null && !isBoolean(hidden)) {
            problems.accept("\"" + HIDDEN + "\" must be true or false, found " + hidden + ", so it is ignored");
        }
    }

    /** A plain string is a translation key when a language has it. The game shows it as it is otherwise. */
    @Nullable
    private static Component nameFrom(@Nullable JsonElement json) {
        if (json == null || json.isJsonNull()) {
            return null;
        }
        if (json.isJsonPrimitive()) {
            boolean text = json.getAsJsonPrimitive().isString() && !json.getAsString().isBlank();
            return text ? Component.translatable(json.getAsString()) : null;
        }
        return ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, json).result().orElse(null);
    }

    private static boolean isBoolean(@Nullable JsonElement json) {
        return json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isBoolean();
    }
}
