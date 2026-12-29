package com.gabinx.chapters.authoring.importer;

import com.gabinx.chapters.authoring.importer.StageImport.Lock;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.EntryOptions;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageFile;
import com.gabinx.chapters.logic.StageGrants.Trigger;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Stagelock 0.1.4, commit 68de41b: {@code stagelock/restrictions} and {@code stagelock/stages} in the datapacks, as its
 * README describes them ("Restrictions (datapack JSON)" and "Stage definitions").
 */
final class StagelockReader {
    private static final JsonObject NO_COMPONENTS = new JsonObject();

    private final StageImport out = new StageImport();

    StageImport read(Map<String, String> files) {
        files.forEach((path, text) -> {
            String[] parts = path.split("/", 5);
            if (parts.length < 5 || !path.endsWith(".json")) {
                return;
            }
            out.attempt(path, () -> file(path, parts, JsonParser.parseString(text)));
        });
        out.difference("Stage ids without a namespace got 'stagelock:'. Change the rewards of your quests to the full ids.");
        out.difference("Rules written in KubeJS are not in a file, so they are not here.");
        out.difference("Nobody keeps their stages: give them again with /chapters add, and those of the server with /chapters add @server.");
        out.difference("When several rules cover the same thing through a tag, a mod and an id, Stagelock wants the stages of all of"
                + " them and Chapters any one. Only lines with the same text were put together.");
        out.difference("'@mod' in items also locks the fluids and Mekanism chemicals of that mod.");
        out.difference("Messages, hidden names, tooltips and icons are not translated. Chapters names the missing stage.");
        return out.finish();
    }

    /** @param parts of the path: data, namespace, stagelock, stages or restrictions, and the rest */
    private void file(String path, String[] parts, JsonElement json) {
        if (parts[3].equals("stages") && json instanceof JsonObject stage) {
            definition(path, parts[1] + ":" + parts[4].substring(0, parts[4].length() - ".json".length()), stage);
        } else if (parts[3].equals("restrictions")) {
            if (json instanceof JsonObject list && list.get("rules") instanceof JsonArray rules) {
                for (int i = 0; i < rules.size(); i++) {
                    int index = i;
                    out.attempt(path + " rule " + i, () -> rule(path + " rule " + index, rules.get(index)));
                }
            } else {
                rule(path, json);
            }
        }
    }

    private void definition(String path, String fileId, JsonObject json) {
        ResourceLocation id = stage(json.has("id") ? json.get("id").getAsString() : fileId);
        if (id == null) {
            out.note(path, "'" + json.get("id") + "' is not a stage id that Chapters can have");
            return;
        }
        StageFile file = out.stage(id);
        if (json.get("display_name") instanceof JsonElement name && name.isJsonPrimitive()) {
            file.name(name.getAsString());
        } else if (json.has("display_name")) {
            out.note(path, "the display_name is a text component. Copy it to \"name\" of " + id);
        }
        for (JsonElement required : listOf(json.get("requires"))) {
            ResourceLocation other = required.isJsonPrimitive() ? stage(required.getAsString()) : null;
            if (other == null) {
                out.note(path, "requires " + required + " is not translated");
            } else {
                file.require(other, true);
            }
        }
        if (json.get("unlock") instanceof JsonObject unlock) {
            file.global(unlock.has("scope") && unlock.get("scope").getAsString().equals("global"));
            for (JsonElement advancement : listOf(unlock.get("advancements"))) {
                out.grant(path, file, Trigger.ADVANCEMENTS, advancement.getAsString());
            }
            unknown(path + " unlock", unlock, Set.of("advancements", "scope"));
        }
        unknown(path, json, Set.of("id", "display_name", "description", "icon", "requires", "unlock"));
    }

    private void rule(String where, JsonElement element) {
        if (!(element instanceof JsonObject rule) || !rule.has("type") || !rule.has("requires")) {
            out.note(where, "is not a rule");
            return;
        }
        Needs needs = needs(rule.get("requires"));
        if (needs == null) {
            out.note(where, "its 'requires' has a 'not' or a stage id that Chapters cannot have, so the rule is NOT translated");
            return;
        }
        JsonObject actions = rule.get("actions") instanceof JsonObject given ? given : new JsonObject();
        String type = rule.get("type").getAsString();
        switch (type.replaceFirst("^stagelock:", "")) {
            case "item" -> item(where, rule, actions, needs);
            case "recipe" -> recipe(where, rule, needs);
            case "block" -> block(where, rule, actions, needs);
            case "fluid" -> fluid(where, rule, actions, needs);
            case "dimension" -> {
                known(where, rule, "dimensions");
                write(where, ContentKind.DIMENSION, rule, "dimensions", Map.of(), needs);
            }
            case "entity" -> entity(where, rule, actions, needs);
            case "enchantment" -> enchantment(where, rule, actions, needs);
            default -> out.note(where, "Chapters has nothing for the type " + type + ", so the rule is NOT translated");
        }
    }

    private void item(String where, JsonObject rule, JsonObject actions, Needs needs) {
        known(where, rule, "items", "except", "actions", "hide_name", "hidden_name", "tooltip");
        write(where, ContentKind.ITEM, rule, "items", itemFlags(where, actions), needs);
    }

    /** There too, what carries a locked enchantment is a locked item. */
    private void enchantment(String where, JsonObject rule, JsonObject actions, Needs needs) {
        known(where, rule, "enchantments", "check_books", "actions");
        if (rule.has("check_books") && !rule.get("check_books").getAsBoolean()) {
            out.note(where, "'check_books: false' left books alone. In Chapters a book with the enchantment is locked too");
        }
        write(where, ContentKind.ENCHANTMENT, rule, "enchantments", itemFlags(where, actions), needs);
    }

    private Map<Restriction, Boolean> itemFlags(String where, JsonObject actions) {
        knownActions(where, actions, "pickup", "use", "place", "attack", "mine", "equip", "hold", "craft", "viewer");
        String hold = actions.has("hold") ? actions.get("hold").getAsString() : "drop";
        if (hold.equals("destroy")) {
            out.note(where, "'hold: destroy' drops the item in Chapters");
        }
        boolean kept = hold.equals("allow");
        return StageImport.flags(
                Restriction.PICKUP, !kept || blocks(actions, "pickup"),
                Restriction.INVENTORY, !kept,
                Restriction.USE, any(where, actions, "preventUse", "use", "place", "attack", "mine", "equip"),
                Restriction.CRAFT, blocks(actions, "craft"),
                Restriction.JEI, hides(actions.get("viewer")));
    }

    private void recipe(String where, JsonObject rule, Needs needs) {
        known(where, rule, "recipes", "outputs", "recipe_types", "viewer");
        Map<Restriction, Boolean> flags = StageImport.flags(Restriction.JEI, hides(rule.get("viewer")));
        write(where, ContentKind.RECIPE, rule, "recipes", flags, needs);
        JsonArray types = new JsonArray();
        listOf(rule.get("recipe_types")).forEach(type -> types.add("#" + type.getAsString()));
        JsonObject ofTypes = new JsonObject();
        ofTypes.add("recipe_types", types);
        write(where, ContentKind.RECIPE, ofTypes, "recipe_types", flags, needs);
        if (rule.has("outputs")) {
            write(where, ContentKind.ITEM, rule, "outputs", StageImport.flags(
                    Restriction.PICKUP, false, Restriction.INVENTORY, false, Restriction.USE, false,
                    Restriction.JEI, false), needs);
            if (hides(rule.get("viewer"))) {
                out.note(where, "'outputs': the recipes cannot be crafted, but recipe viewers still show them");
            }
        }
    }

    private void block(String where, JsonObject rule, JsonObject actions, Needs needs) {
        known(where, rule, "blocks", "except", "actions");
        knownActions(where, actions, "break", "interact", "place");
        // With a disguise, breaking is always allowed there.
        write(where, ContentKind.BLOCK, rule, "blocks", StageImport.flags(
                Restriction.BREAK, blocks(actions, "break") && !rule.has("disguise_as"),
                Restriction.INTERACT, blocks(actions, "interact"),
                Restriction.PLACE, blocks(actions, "place")), needs);
    }

    private void fluid(String where, JsonObject rule, JsonObject actions, Needs needs) {
        known(where, rule, "fluids", "actions");
        knownActions(where, actions, "pickup", "place", "viewer");
        // There, a filled bucket may be kept and recipes go on.
        write(where, ContentKind.FLUID, rule, "fluids", StageImport.flags(
                Restriction.TRANSFER, any(where, actions, "preventTransfer", "pickup", "place"),
                Restriction.INVENTORY, false,
                Restriction.STATION, false,
                Restriction.JEI, hides(actions.get("viewer"))), needs);
    }

    private void entity(String where, JsonObject rule, JsonObject actions, Needs needs) {
        known(where, rule, "entities", "except", "actions");
        knownActions(where, actions, "attack", "interact", "spawn");
        if (actions.has("spawn")) {
            out.note(where, "'spawn': Chapters asks the nearest player, whatever the range, and stops natural spawns, spawners, patrols and"
                    + " raids only");
        }
        write(where, ContentKind.ENTITY, rule, "entities", StageImport.flags(
                Restriction.ATTACK, blocks(actions, "attack"),
                Restriction.INTERACT, blocks(actions, "interact"),
                Restriction.SPAWN, actions.has("spawn")), needs);
    }

    private void write(
            String where, ContentKind kind, JsonObject rule, String key, Map<Restriction, Boolean> flags, Needs needs) {
        Set<String> excluded = new LinkedHashSet<>();
        for (JsonElement entry : listOf(rule.get("except"))) {
            if (entry.isJsonPrimitive()) {
                excluded.add(entry.getAsString().trim());
            } else {
                out.note(where, "the exception " + entry + " is not translated, so it is locked too");
            }
        }
        List<Lock> locks = new ArrayList<>();
        for (JsonElement entry : listOf(rule.get(key))) {
            if (entry instanceof JsonObject predicate) {
                predicate(where, kind, predicate, flags, needs, locks);
            } else if (!excluded.contains(entry.getAsString().trim())) {
                locks.add(new Lock(kind, entry.getAsString().trim(), NO_COMPONENTS, flags, needs, null));
            }
        }
        out.rule(where, locks, excluded.isEmpty() ? Map.of() : Map.of(kind, excluded));
    }

    /** A vanilla item predicate, whose two keys for components an entry of Chapters has too. */
    private void predicate(
            String where, ContentKind kind, JsonObject predicate, Map<Restriction, Boolean> flags, Needs needs, List<Lock> locks) {
        JsonObject components = new JsonObject();
        EntryOptions.COMPONENT_KEYS.stream().filter(predicate::has).forEach(key -> components.add(key, predicate.get(key)));
        Set<String> others = new HashSet<>(predicate.keySet());
        others.removeAll(EntryOptions.COMPONENT_KEYS);
        others.remove("items");
        if (kind != ContentKind.ITEM || !predicate.has("items") || !others.isEmpty()) {
            out.note(where, "the entry " + predicate + " is NOT translated");
            return;
        }
        for (JsonElement item : listOf(predicate.get("items"))) {
            locks.add(new Lock(kind, item.getAsString().trim(), components, flags, needs, null));
        }
    }

    /** @return {@code null} when Chapters has no way to say it */
    @Nullable
    private static Needs needs(JsonElement requires) {
        if (requires.isJsonPrimitive()) {
            ResourceLocation id = stage(requires.getAsString());
            return id == null ? null : Needs.of(id);
        }
        boolean any = requires instanceof JsonObject object && object.has("any_of");
        JsonElement children = requires instanceof JsonObject object
                ? object.get(any ? "any_of" : "all_of") : requires;
        if (!(children instanceof JsonArray list)) {
            return null;
        }
        // An empty list always passes, in both forms.
        Needs all = any && !list.isEmpty() ? Needs.IMPOSSIBLE : Needs.NOTHING;
        for (JsonElement child : list) {
            Needs one = needs(child);
            if (one == null) {
                return null;
            }
            all = any ? all.or(one) : all.and(one);
            if (all.groups().size() > Needs.MAX_GROUPS) {
                return null;
            }
        }
        return all;
    }

    @Nullable
    private static ResourceLocation stage(String raw) {
        String id = raw.trim().toLowerCase(Locale.ROOT);
        return ResourceLocation.tryParse(id.contains(":") ? id : "stagelock:" + id);
    }

    /** Everything is blocked unless it says {@code false}. */
    private static boolean blocks(JsonObject actions, String action) {
        JsonElement value = actions.get(action);
        return value == null || !value.isJsonPrimitive() || !value.getAsString().equals("false") && !value.getAsString().equals("allow");
    }

    private static boolean hides(@Nullable JsonElement viewer) {
        return viewer == null || viewer.getAsString().equals("hide") || viewer.getAsString().equals("true");
    }

    /** One flag of Chapters for several actions of Stagelock. */
    private boolean any(String where, JsonObject actions, String flag, String... names) {
        long blocked = Arrays.stream(names).filter(name -> blocks(actions, name)).count();
        if (blocked > 0 && blocked < names.length) {
            out.note(where, "it allows only some of " + String.join(", ", names) + ". In Chapters they are one flag, "
                    + flag + ", which is on");
        }
        return blocked > 0;
    }

    private void known(String where, JsonObject rule, String... keys) {
        Set<String> known = new HashSet<>(Set.of(keys));
        known.addAll(Set.of("type", "requires", "message"));
        unknown(where, rule, known);
    }

    private void knownActions(String where, JsonObject actions, String... keys) {
        unknown(where + " actions", actions, Set.of(keys));
    }

    private void unknown(String where, JsonObject json, Set<String> known) {
        for (String key : json.keySet()) {
            if (!known.contains(key)) {
                out.note(where, "\"" + key + "\" is not translated");
            }
        }
    }

    /** A field takes one entry or a list of them. */
    static List<JsonElement> listOf(@Nullable JsonElement value) {
        return value == null ? List.of() : value instanceof JsonArray list ? list.asList() : List.of(value);
    }
}
