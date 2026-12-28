package com.gabinx.chapters.e2e;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Checks a stage file with {@code schema/chapters-stage.schema.json}, as an editor does. It knows the part of JSON
 * Schema that this file uses, and fails on a keyword that it does not know rather than passing over it.
 */
public final class StageSchema {
    private static final Set<String> COMMENTS = Set.of(
            "$schema", "$id", "$comment", "title", "description", "default", "definitions", "examples", "markdownDescription");

    private final JsonObject root;

    private StageSchema(JsonObject root) {
        this.root = root;
    }

    /** The run folder of the server is inside the project. */
    public static StageSchema load() throws IOException {
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            Path file = dir.resolve("schema/chapters-stage.schema.json");
            if (Files.exists(file)) {
                return new StageSchema(JsonParser.parseString(Files.readString(file)).getAsJsonObject());
            }
        }
        throw new IOException("no schema above " + Path.of("").toAbsolutePath());
    }

    /** @return what is wrong, or nothing */
    public List<String> check(JsonElement json) {
        List<String> problems = new ArrayList<>();
        check("$", json, root, problems);
        return problems;
    }

    private void check(String at, JsonElement json, JsonElement schema, List<String> problems) {
        if (schema.isJsonPrimitive()) {
            if (!schema.getAsBoolean()) {
                problems.add(at + " is not allowed");
            }
            return;
        }
        JsonObject rules = schema.getAsJsonObject();
        for (Map.Entry<String, JsonElement> rule : rules.entrySet()) {
            JsonElement value = rule.getValue();
            switch (rule.getKey()) {
                case "$ref" -> check(at, json, target(value.getAsString()), problems);
                case "type" -> {
                    if (listOf(value).stream().noneMatch(type -> isType(json, type.getAsString()))) {
                        problems.add(at + " should be " + value);
                    }
                }
                case "enum" -> {
                    if (!value.getAsJsonArray().contains(json)) {
                        problems.add(at + " should be one of " + value);
                    }
                }
                case "anyOf" -> anyOf(at, json, value.getAsJsonArray(), problems);
                case "pattern" -> {
                    if (isType(json, "string") && !Pattern.compile(value.getAsString()).matcher(json.getAsString()).find()) {
                        problems.add(at + " does not match " + value);
                    }
                }
                case "minLength" -> {
                    if (isType(json, "string") && json.getAsString().length() < value.getAsInt()) {
                        problems.add(at + " is too short");
                    }
                }
                case "minItems" -> {
                    if (json instanceof JsonArray list && list.size() < value.getAsInt()) {
                        problems.add(at + " has too few entries");
                    }
                }
                case "items" -> {
                    if (json instanceof JsonArray list) {
                        for (int i = 0; i < list.size(); i++) {
                            check(at + "[" + i + "]", list.get(i), value, problems);
                        }
                    }
                }
                case "required" -> {
                    if (json instanceof JsonObject object) {
                        value.getAsJsonArray().forEach(key -> {
                            if (!object.has(key.getAsString())) {
                                problems.add(at + " needs " + key);
                            }
                        });
                    }
                }
                case "properties", "patternProperties", "additionalProperties" -> {
                    // Together, below.
                }
                default -> {
                    if (!COMMENTS.contains(rule.getKey())) {
                        throw new IllegalStateException("StageSchema does not know the keyword " + rule.getKey());
                    }
                }
            }
        }
        if (json instanceof JsonObject object) {
            keys(at, object, rules, problems);
        }
    }

    private void keys(String at, JsonObject json, JsonObject rules, List<String> problems) {
        JsonObject named = rules.has("properties") ? rules.getAsJsonObject("properties") : new JsonObject();
        JsonObject patterns = rules.has("patternProperties") ? rules.getAsJsonObject("patternProperties") : new JsonObject();
        json.asMap().forEach((key, value) -> {
            boolean known = named.has(key);
            if (known) {
                check(at + "." + key, value, named.get(key), problems);
            }
            for (String pattern : patterns.keySet()) {
                if (Pattern.compile(pattern).matcher(key).find()) {
                    known = true;
                    check(at + "." + key, value, patterns.get(pattern), problems);
                }
            }
            if (!known && rules.has("additionalProperties")) {
                check(at + "." + key, value, rules.get("additionalProperties"), problems);
            }
        });
    }

    private void anyOf(String at, JsonElement json, JsonArray choices, List<String> problems) {
        List<String> all = new ArrayList<>();
        for (JsonElement choice : choices) {
            List<String> found = new ArrayList<>();
            check(at, json, choice, found);
            if (found.isEmpty()) {
                return;
            }
            all.addAll(found);
        }
        problems.add(at + " fits no form: " + all);
    }

    private JsonElement target(String ref) {
        JsonElement found = root;
        for (String part : ref.substring("#/".length()).split("/")) {
            found = found.getAsJsonObject().get(part);
        }
        return found;
    }

    private static List<JsonElement> listOf(JsonElement value) {
        return value instanceof JsonArray list ? list.asList() : List.of(value);
    }

    private static boolean isType(JsonElement json, String type) {
        return switch (type) {
            case "object" -> json.isJsonObject();
            case "array" -> json.isJsonArray();
            case "string" -> json.isJsonPrimitive() && json.getAsJsonPrimitive().isString();
            case "boolean" -> json.isJsonPrimitive() && json.getAsJsonPrimitive().isBoolean();
            case "number", "integer" -> json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber();
            default -> throw new IllegalStateException("StageSchema does not know the type " + type);
        };
    }
}
