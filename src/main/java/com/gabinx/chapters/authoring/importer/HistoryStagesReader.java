package com.gabinx.chapters.authoring.importer;

import com.gabinx.chapters.authoring.importer.StageImport.Lock;
import com.gabinx.chapters.logic.ContentKind;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * History Stages 6.4: {@code config/historystages/global} and {@code individual}, as its wiki describes them
 * (historystages.github.io: "Where Stage Files Live", "Anatomy of a Stage File", "Unlock Actions").
 */
final class HistoryStagesReader {
    private static final JsonObject NO_COMPONENTS = new JsonObject();
    /** What {@code preventUse} covers here. */
    private static final List<String> USES = List.of("use", "attack", "equip", "place", "break");
    /** What a stage costs and what it looks like. Said once for the whole pack. */
    private static final Set<String> SILENT = Set.of(
            "icon", "mode", "research_time", "min_pedestal_tier", "pedestal_tier_mode", "scroll_completion",
            "scroll_color", "notify", "hidden_display", "share_with_team");
    private static final Set<String> READ = Set.of(
            "display_name", "items", "tags", "mods", "mod_exceptions", "recipes", "fluids", "dimensions", "entities",
            "structures", "enchantments", "auto_trigger", "dependencies", "interchangeable", "fixed_lock_actions");

    private final Predicate<ResourceLocation> isBlock;
    private final StageImport out = new StageImport();
    /** File name → stage, for the two folders. */
    private final Map<String, ResourceLocation> global = new TreeMap<>();
    private final Map<String, ResourceLocation> individual = new TreeMap<>();

    HistoryStagesReader(Predicate<ResourceLocation> isBlock) {
        this.isBlock = isBlock;
    }

    StageImport read(Map<String, String> files) {
        Map<String, String> stages = new TreeMap<>();
        files.forEach((path, text) -> {
            // A name that starts with _ is a draft there.
            boolean parked = Arrays.stream(path.split("/")).anyMatch(part -> part.startsWith("_"));
            if (path.endsWith(".json") && !parked && (path.startsWith("global/") || path.startsWith("individual/"))) {
                stages.put(path, text);
            }
        });
        // "global" comes first, and the ids are needed before the first dependency is read.
        stages.keySet().removeIf(path -> !name(path));
        stages.forEach((path, text) -> out.attempt(path, () -> {
            if (JsonParser.parseString(text) instanceof JsonObject json) {
                stage(path, json);
            } else {
                out.note(path, "is not a stage");
            }
        }));
        out.difference("Every stage id got 'historystages:' in front. Change the rewards of your quests to the full ids.");
        out.difference(StageImport.EARNED);
        out.difference("The pedestal, scrolls and conditions other than stages are not translated. Use 'grantedBy', a quest or a"
                + " script.");
        out.difference("Nobody keeps their stages: give them again with /chapters add, and those of the server with"
                + " /chapters add @server.");
        out.difference("When stages lock the same thing through a tag, a mod and an id, History Stages wants all of them and"
                + " Chapters any one. Only lines with the same text were put together.");
        out.difference("A locked block could be broken slowly and dropped nothing. Here it can be broken, and does not answer a"
                + " click. A locked tag does not close the blocks in it.");
        out.difference("'mods' also locks the fluids and Mekanism chemicals of the mod. Trades are not locked.");
        out.difference("Hidden names, icons and messages are not translated. Chapters hides a locked item in the recipe viewer"
                + " and names the missing stage.");
        return out.finish();
    }

    /** Gives the file its stage id, or notes why not. */
    private boolean name(String path) {
        boolean isGlobal = path.startsWith("global/");
        Map<String, ResourceLocation> names = isGlobal ? global : individual;
        String name = path.substring(path.lastIndexOf('/') + 1, path.length() - ".json".length());
        String id = name.toLowerCase(Locale.ROOT);
        ResourceLocation stage = ResourceLocation.tryBuild("historystages", id);
        if (stage == null || names.containsKey(name)) {
            out.note(path, stage == null ? "its name cannot be a stage id" : "another file has the same stage id, and that one counts");
            return false;
        }
        if (!isGlobal && global.containsValue(stage)) {
            stage = ResourceLocation.fromNamespaceAndPath("historystages", "individual/" + id);
            out.note(path, "a global stage has the same id, so this one is " + stage);
        }
        names.put(name, stage);
        return true;
    }

    private void stage(String path, JsonObject json) {
        boolean isGlobal = path.startsWith("global/");
        String name = path.substring(path.lastIndexOf('/') + 1, path.length() - ".json".length());
        ResourceLocation id = (isGlobal ? global : individual).get(name);
        StageFile file = out.stage(id);
        if (json.has("display_name")) {
            file.name(json.get("display_name").getAsString());
        }
        file.global(isGlobal);
        triggers(path, json, file);
        Reading stage = new Reading(path, json, Needs.of(id),
                json.has("interchangeable") && json.get("interchangeable").getAsBoolean()
                        ? isGlobal ? "global" : "individual" : null);
        stage.read(isGlobal);
        dependencies(path, json, file, isGlobal);
        for (String key : json.keySet()) {
            boolean isOff = json.get(key).isJsonPrimitive() && json.get(key).getAsString().equals("false");
            if (!READ.contains(key) && !SILENT.contains(key) && !isOff) {
                out.note(path, "\"" + key + "\" is not translated");
            }
        }
    }

    /** Only what the game tells about once. A stage for a time is none that Chapters has. */
    private void triggers(String path, JsonObject json, StageFile file) {
        String mode = json.has("mode") ? json.get("mode").getAsString() : "default";
        if (mode.equals("temporary")) {
            out.note(path, "a stage for a time does not exist in Chapters. Once given, this one stays");
        }
        if (!mode.equals("auto") && !mode.equals("temporary") || !(json.get("auto_trigger") instanceof JsonObject auto)) {
            return;
        }
        List<JsonElement> triggers = StagelockReader.listOf(auto.get("triggers"));
        if (triggers.size() > 1 && auto.has("mode") && auto.get("mode").getAsString().equalsIgnoreCase("all")) {
            out.note(path, "it is earned by several triggers together, which is not translated. Write an advancement");
            return;
        }
        for (JsonElement element : triggers) {
            out.attempt(path + " auto_trigger", () -> trigger(path, element.getAsJsonObject(), file));
        }
    }

    private void trigger(String path, JsonObject json, StageFile file) {
        String subject = json.has("sub_mode") ? json.get("sub_mode").getAsString() : "any";
        Trigger trigger = switch (json.get("type").getAsString()) {
            case "advancement" -> Trigger.ADVANCEMENTS;
            case "dimension" -> Trigger.DIMENSIONS;
            case "item" -> Trigger.ITEMS;
            case "entity" -> subject.equals("interact") ? null : Trigger.KILLS;
            default -> null;
        };
        if (trigger == null) {
            out.note(path, "the trigger " + json + " is not translated");
            return;
        }
        if (trigger == Trigger.KILLS && !subject.equals("kill")) {
            out.note(path, "a right click on " + idOf(json) + " gave the stage too. Here only a kill does");
        }
        out.grant(path, file, trigger, idOf(json));
    }

    /** One stage file while its entries are read. */
    private final class Reading {
        private final String path;
        private final JsonObject json;
        private final Needs needs;
        @Nullable
        private final String either;
        private final List<Lock> locks = new ArrayList<>();

        private Reading(String path, JsonObject json, Needs needs, @Nullable String either) {
            this.path = path;
            this.json = json;
            this.needs = needs;
            this.either = either;
        }

        private void read(boolean isGlobal) {
            items("items", "");
            items("tags", "#");
            entries("recipes", entry -> lock(ContentKind.RECIPE, idOf(entry), Map.of()));
            entries("dimensions", entry -> lock(ContentKind.DIMENSION, idOf(entry), Map.of()));
            entries("fluids", this::fluid);
            entries("enchantments", this::enchantment);
            entities(isGlobal);
            structures();
            out.rule(path, locks, Map.of());
            mods();
        }

        private void items(String key, String mark) {
            entries(key, entry -> {
                if (hasCriterion(key, entry)) {
                    return;
                }
                String id = mark + withoutMark(idOf(entry));
                item(entry, id);
                if (mark.isEmpty() && isLocked("items", entry, "gui") && isBlock(id)) {
                    clicks(id);
                }
            });
        }

        /** Apart from the tags, because the exceptions only count for whole mods. */
        private void mods() {
            locks.clear();
            entries("mods", entry -> {
                String mod = "@" + idOf(entry);
                item(entry, mod);
                if (isLocked("items", entry, "gui")) {
                    clicks(mod);
                }
            });
            Set<String> items = new LinkedHashSet<>();
            Set<String> blocks = new LinkedHashSet<>();
            entries("mod_exceptions", entry -> {
                if (!hasCriterion("mod_exceptions", entry)) {
                    items.add(idOf(entry));
                    if (isBlock(idOf(entry))) {
                        blocks.add(idOf(entry));
                    }
                }
            });
            out.rule(path, locks, Map.of(ContentKind.ITEM, items, ContentKind.BLOCK, blocks));
        }

        private void item(JsonElement entry, String text) {
            boolean pickup = isLocked("items", entry, "pickup");
            boolean recipe = isLocked("items", entry, "recipe");
            lock(ContentKind.ITEM, text, StageImport.flags(
                    Restriction.PICKUP, pickup,
                    Restriction.INVENTORY, pickup,
                    Restriction.USE, any("items", entry, "preventUse", USES),
                    Restriction.CRAFT, recipe,
                    Restriction.JEI, recipe,
                    Restriction.LOOT, isLocked("items", entry, "loot")));
        }

        /** The screen of a block, and nothing else of it. */
        private void clicks(String text) {
            lock(ContentKind.BLOCK, text, StageImport.flags(Restriction.PLACE, false, Restriction.BREAK, false));
        }

        private void fluid(JsonElement entry) {
            boolean recipe = isLocked("fluids", entry, "recipe");
            if (isLocked("fluids", entry, "ingredient")) {
                out.note(path, "fluid " + idOf(entry) + ": recipes that use it up stay open ('ingredient')");
            }
            lock(ContentKind.FLUID, idOf(entry), StageImport.flags(
                    Restriction.TRANSFER, any("fluids", entry, "preventTransfer", List.of("use", "place", "pickup")),
                    Restriction.INVENTORY, isLocked("fluids", entry, "pickup"),
                    Restriction.STATION, recipe,
                    Restriction.JEI, recipe,
                    Restriction.LOOT, isLocked("fluids", entry, "loot")));
        }

        private void enchantment(JsonElement entry) {
            String id = idOf(entry);
            Set<String> more = keysNextToId(entry);
            more.removeAll(Set.of("unlock_actions", "lock_actions"));
            if (!more.isEmpty()) {
                out.note(path, "enchantment " + id + " is NOT translated: Chapters locks every level of it on every item, and has"
                        + " nothing for " + more);
                return;
            }
            boolean pickup = isLocked("enchantments", entry, "pickup");
            boolean station = any("enchantments", entry, "preventStationCraft", List.of("enchanting_table", "anvil"));
            boolean recipe = isLocked("enchantments", entry, "recipe");
            lock(ContentKind.ENCHANTMENT, id, StageImport.flags(
                    Restriction.PICKUP, pickup,
                    Restriction.INVENTORY, pickup,
                    Restriction.USE, any("enchantments", entry, "preventUse", List.of("use", "attack", "equip")),
                    // The flag for stations only counts next to the one for crafting.
                    Restriction.CRAFT, recipe || station,
                    Restriction.STATION, station,
                    Restriction.JEI, recipe,
                    Restriction.TRADE, isLocked("enchantments", entry, "trade"),
                    Restriction.LOOT, isLocked("enchantments", entry, "loot")));
        }

        private void entities(boolean isGlobal) {
            if (!(json.get("entities") instanceof JsonObject lists)) {
                return;
            }
            for (String list : lists.keySet()) {
                Restriction flag = switch (list) {
                    case "attacklock" -> Restriction.ATTACK;
                    case "interactionlock" -> Restriction.INTERACT;
                    case "spawnlock" -> Restriction.SPAWN;
                    default -> null;
                };
                if (flag == null || flag == Restriction.SPAWN && !isGlobal) {
                    out.note(path, "entities \"" + list + "\" is not translated");
                    continue;
                }
                for (JsonElement entry : StagelockReader.listOf(lists.get(list))) {
                    Set<String> more = keysNextToId(entry);
                    if (more.equals(Set.of("unlock_actions")) && flag == Restriction.INTERACT) {
                        out.note(path, idOf(entry) + ": Chapters stops every right click, also those in 'unlock_actions'");
                    } else if (!more.isEmpty()) {
                        out.note(path, list + " " + entry + " is NOT translated: Chapters has nothing for " + more);
                        continue;
                    }
                    lock(ContentKind.ENTITY, idOf(entry), StageImport.flags(
                            Restriction.ATTACK, flag == Restriction.ATTACK,
                            Restriction.INTERACT, flag == Restriction.INTERACT,
                            Restriction.SPAWN, flag == Restriction.SPAWN));
                }
                if (flag == Restriction.SPAWN) {
                    out.note(path, "'spawnlock': Chapters asks the nearest player, and stops natural spawns, spawners, patrols and raids only");
                }
            }
        }

        private void structures() {
            JsonElement value = json.get("structures");
            JsonElement list = value instanceof JsonObject object ? object.get("structures") : value;
            boolean any = false;
            for (JsonElement entry : StagelockReader.listOf(list)) {
                if (!entry.isJsonPrimitive()) {
                    out.note(path, "structure " + entry + " is NOT translated");
                } else {
                    lock(ContentKind.STRUCTURE, entry.getAsString().trim(), Map.of());
                    any = true;
                }
            }
            if (any) {
                out.note(path, StageImport.STRUCTURES_ARE_OPEN);
            }
            if (value instanceof JsonObject object && object.has("block_generation")) {
                out.note(path, "structures \"block_generation\" is not translated");
            }
        }

        private void lock(ContentKind kind, String text, Map<Restriction, Boolean> flags) {
            locks.add(new Lock(kind, text, NO_COMPONENTS, flags, needs, either));
        }

        private boolean hasCriterion(String list, JsonElement entry) {
            boolean criterion = entry instanceof JsonObject object && (object.has("nbt") || object.has("components"));
            if (criterion) {
                out.note(path, list + " " + idOf(entry) + " with a criterion is NOT translated. Write it with 'components' or"
                        + " 'predicates': " + entry);
            }
            return criterion;
        }

        private boolean any(String fixed, JsonElement entry, String flag, List<String> actions) {
            long locked = actions.stream().filter(action -> isLocked(fixed, entry, action)).count();
            if (locked > 0 && locked < actions.size()) {
                out.note(path, idOf(entry) + ": it leaves only some of " + String.join(", ", actions)
                        + " free. In Chapters they are one flag, " + flag + ", which is on");
            }
            return locked > 0;
        }

        /** What the stage fixes wins over what the entry says. {@code unlock_actions} lists what stays free. */
        private boolean isLocked(String fixed, JsonElement entry, String action) {
            if (json.get("fixed_lock_actions") instanceof JsonObject all
                    && all.get(fixed) instanceof JsonObject values && values.has(action)) {
                return values.get(action).getAsBoolean();
            }
            if (entry instanceof JsonObject object) {
                if (object.get("unlock_actions") instanceof JsonArray free) {
                    return !contains(free, action);
                }
                if (object.get("lock_actions") instanceof JsonArray locked) {
                    return contains(locked, action);
                }
            }
            return true;
        }

        private void entries(String key, Consumer<JsonElement> read) {
            for (JsonElement entry : StagelockReader.listOf(json.get(key))) {
                out.attempt(path + " " + key, () -> read.accept(entry));
            }
        }
    }

    private void dependencies(String path, JsonObject json, StageFile file, boolean isGlobal) {
        for (JsonElement element : StagelockReader.listOf(json.get("dependencies"))) {
            if (!(element instanceof JsonObject group)) {
                continue;
            }
            Set<String> conditions = new LinkedHashSet<>(group.keySet());
            conditions.removeAll(Set.of("id", "logic", "stages", "individual_stages"));
            List<JsonElement> globals = StagelockReader.listOf(group.get("stages"));
            List<JsonElement> individuals = StagelockReader.listOf(group.get("individual_stages"));
            boolean or = group.has("logic") && group.get("logic").getAsString().equalsIgnoreCase("OR");
            if (or && conditions.size() + globals.size() + individuals.size() > 1) {
                out.note(path, "a dependency group with OR is not translated: " + group);
                continue;
            }
            for (JsonElement stage : globals) {
                require(path, file, global.get(stage.getAsString()), stage);
            }
            for (JsonElement stage : individuals) {
                boolean own = !isGlobal && stage instanceof JsonObject object
                        && object.has("mode") && object.get("mode").getAsString().equals("player");
                require(path, file, own ? individual.get(stage.getAsJsonObject().get("stage_id").getAsString()) : null, stage);
            }
            if (!conditions.isEmpty()) {
                out.note(path, "conditions to earn it are not translated: " + String.join(", ", conditions));
            }
        }
    }

    private void require(String path, StageFile file, @Nullable ResourceLocation stage, JsonElement written) {
        if (stage == null) {
            out.note(path, "the dependency on the stage " + written + " is not translated");
        } else {
            file.require(stage, true);
        }
    }

    private boolean isBlock(String id) {
        ResourceLocation block = ResourceLocation.tryParse(id);
        return block != null && isBlock.test(block);
    }

    private static Set<String> keysNextToId(JsonElement entry) {
        Set<String> keys = new LinkedHashSet<>(entry instanceof JsonObject object ? object.keySet() : Set.of());
        keys.remove("id");
        return keys;
    }

    private static String idOf(JsonElement entry) {
        return (entry instanceof JsonObject object ? object.get("id") : entry).getAsString().trim();
    }

    private static String withoutMark(String tag) {
        return tag.startsWith("#") ? tag.substring(1) : tag;
    }

    private static boolean contains(JsonArray list, String text) {
        return list.asList().stream().anyMatch(element -> element.getAsString().equals(text));
    }
}
