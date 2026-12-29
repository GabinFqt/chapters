package com.gabinx.chapters.authoring.importer;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import com.gabinx.chapters.authoring.importer.StageImport.Lock;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageFile;
import com.gabinx.chapters.logic.StageGrants.Trigger;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * ProgressiveStages 3.1.0, commit afcc006: its TOML stage files in the config folder and in datapacks, as its
 * DOCUMENTATION.md describes them (chapters 2.4, 4.1 to 4.20 and 4.30). A folder with a {@code stage.toml} is one stage.
 * The rules of schema 4, which depend on a place, a fight or a timer, are only reported.
 */
final class ProgressiveStagesReader {
    private static final JsonObject NO_COMPONENTS = new JsonObject();
    private static final Map<Restriction, Boolean> ONLY_CRAFT = StageImport.flags(
            Restriction.PICKUP, false, Restriction.INVENTORY, false, Restriction.USE, false, Restriction.JEI, false);
    private static final Map<Restriction, Boolean> ONLY_LOOT = StageImport.flags(
            Restriction.PICKUP, false, Restriction.INVENTORY, false, Restriction.USE, false, Restriction.CRAFT, false,
            Restriction.JEI, false, Restriction.LOOT, true);
    private static final Map<Restriction, Boolean> ONLY_CLICKS =
            StageImport.flags(Restriction.PLACE, false, Restriction.BREAK, false);
    /** What a stage costs, what it gives and what it looks like. Said once for the whole pack. */
    private static final Set<String> SILENT = Set.of("schema", "display", "guide", "rewards", "cost", "unlock", "grants");

    /** Keys of a table with locks, next to the list that is read at that moment. */
    private static final Set<String> READ_BESIDES = Set.of("always_unlocked", "priority", "locked_ids", "locked_items");

    private final Predicate<ResourceLocation> isBlock;
    private final StageImport out = new StageImport();

    ProgressiveStagesReader(Predicate<ResourceLocation> isBlock) {
        this.isBlock = isBlock;
    }

    StageImport read(Map<String, String> files) {
        Map<String, UnmodifiableConfig> read = new TreeMap<>();
        files.forEach((path, text) -> {
            if (path.endsWith(".toml") && !path.endsWith("/triggers.toml") && !path.equals("triggers.toml")) {
                out.attempt(path, () -> read.put(path, new TomlParser().parse(text)));
            }
        });
        // Config first: a stage of a datapack does not count next to one with the same id there.
        Map<ResourceLocation, String> seen = new LinkedHashMap<>();
        stagesOf(read).entrySet().stream()
                .sorted((one, other) -> Boolean.compare(one.getKey().startsWith("data/"), other.getKey().startsWith("data/")))
                .forEach(entry -> out.attempt(entry.getKey(), () -> stage(entry.getKey(), entry.getValue(), seen)));
        out.difference(StageImport.EARNED);
        out.difference("Rewards and costs are not translated. Use a quest, an advancement or a script.");
        out.difference("Nobody keeps their stages: give them again with /chapters add, and those of the server with"
                + " /chapters add @server.");
        out.difference("When stages lock the same thing through a tag, a mod and an id, ProgressiveStages wants all of them and"
                + " Chapters any one. Only lines with the same text were put together.");
        out.difference("'mod:' in items also locks the fluids and Mekanism chemicals of the mod.");
        out.difference("The switches in progressivestages.toml were not read. Chapters throws a locked item out of the inventory:"
                + " write \"restrictions\": {\"dropFromInventory\": false} in a stage where players may keep it.");
        out.difference("A locked screen there is a locked block or a held item. Here it became a block that does not answer a"
                + " click, so a tag of items does nothing.");
        out.difference("Messages, colours, icons and tooltips are not translated. Chapters names the missing stage.");
        return out.finish();
    }

    /** One stage per file, or per folder that has a {@code stage.toml}. */
    private static Map<String, List<UnmodifiableConfig>> stagesOf(Map<String, UnmodifiableConfig> files) {
        Set<String> folders = new LinkedHashSet<>();
        files.keySet().stream().filter(path -> path.endsWith("/stage.toml"))
                .forEach(path -> folders.add(path.substring(0, path.lastIndexOf('/') + 1)));
        Map<String, List<UnmodifiableConfig>> stages = new TreeMap<>();
        files.forEach((path, config) -> {
            String home = folders.stream().filter(path::startsWith).findFirst().orElse(path);
            stages.computeIfAbsent(home, key -> new ArrayList<>()).add(config);
        });
        return stages;
    }

    private void stage(String path, List<UnmodifiableConfig> configs, Map<ResourceLocation, String> seen) {
        // The parser gives the tables in no order. The same files must give the same stages.
        Map<String, Object> tables = new TreeMap<>();
        for (UnmodifiableConfig config : configs) {
            config.entrySet().forEach(entry -> {
                if (tables.putIfAbsent(entry.getKey(), entry.getValue()) != null) {
                    out.note(path, "[" + entry.getKey() + "] is in several files, and only the first one was read");
                }
            });
        }
        UnmodifiableConfig stage = table(tables, "stage");
        String name = path.replaceFirst("\\.toml$|/$", "");
        name = name.substring(name.lastIndexOf('/') + 1);
        ResourceLocation id = stageId(stage != null && stage.contains("id") ? stage.<Object>get("id").toString() : name);
        if (id == null) {
            out.note(path, "has no stage id that Chapters can have");
            return;
        }
        if (seen.putIfAbsent(id, path) != null) {
            out.note(path, "the stage " + id + " is also in " + seen.get(id) + ", and that one counts");
            return;
        }
        StageFile file = out.stage(id);
        if (stage != null) {
            describe(path, stage, file);
        }
        for (Object rule : listOf(tables.get("triggers"))) {
            if (rule instanceof UnmodifiableConfig config) {
                out.attempt(path + " [[triggers]]", () -> trigger(path + " [[triggers]]", config, file));
            }
        }
        locks(path, tables, Needs.of(id));
    }

    /** One rule, of which any gives the stage. It has its only condition in itself, or a list of them. */
    private void trigger(String where, UnmodifiableConfig rule, StageFile file) {
        List<?> conditions = rule.contains("conditions") ? listOf(rule.get("conditions")) : List.of(rule);
        String mode = rule.contains("mode") ? rule.<Object>get("mode").toString() : "all_of";
        if (conditions.size() > 1 && !mode.toLowerCase(Locale.ROOT).startsWith("any")) {
            out.note(where, "several conditions together are not translated. Write an advancement");
            return;
        }
        for (Object condition : conditions) {
            if (condition instanceof UnmodifiableConfig one) {
                condition(where, one, file);
            }
        }
    }

    private void condition(String where, UnmodifiableConfig condition, StageFile file) {
        String type = String.valueOf(condition.<Object>get("type")).toLowerCase(Locale.ROOT);
        Trigger trigger = switch (type) {
            case "advancement" -> Trigger.ADVANCEMENTS;
            case "kill" -> Trigger.KILLS;
            case "dimension" -> Trigger.DIMENSIONS;
            case "craft", "pickup", "has_item" -> Trigger.ITEMS;
            default -> null;
        };
        Object count = condition.get("count");
        Object subject = trigger == null ? null : condition.get(
                trigger == Trigger.KILLS ? "entity" : trigger == Trigger.ITEMS ? "item" : type);
        if (subject == null || count instanceof Number number && number.longValue() > 1) {
            out.note(where, "the condition " + type + (count == null ? "" : " with count " + count) + " is not translated");
            return;
        }
        Set<String> selector = new LinkedHashSet<>();
        addSelector(where, subject, selector);
        selector.forEach(text -> out.grant(where, file, trigger, text));
    }

    private void describe(String path, UnmodifiableConfig stage, StageFile file) {
        if (stage.contains("display_name")) {
            file.name(stage.<Object>get("display_name").toString().replaceAll("&[0-9a-fk-orA-FK-OR]", ""));
        }
        Object needed = stage.contains("dependency") ? stage.get("dependency") : stage.get("dependencies");
        if (stage.contains("dependency_mode") && !stage.<Object>get("dependency_mode").toString().equalsIgnoreCase("all")) {
            out.note(path, "dependency_mode is not translated, so the stage requires nothing: " + needed);
        } else {
            for (Object other : listOf(needed)) {
                ResourceLocation required = stageId(other.toString());
                if (required == null) {
                    out.note(path, "the dependency on " + other + " is not translated");
                } else {
                    file.require(required, true);
                }
            }
        }
        file.global(stage.contains("scope") && stage.<Object>get("scope").toString().equalsIgnoreCase("server"));
        Set<String> known = Set.of("scope", "id", "display_name", "description", "icon", "unlock_message", "dependency", "dependencies",
                "dependency_mode", "category", "tags", "color", "priority");
        for (UnmodifiableConfig.Entry entry : stage.entrySet()) {
            String key = entry.getKey();
            if (!known.contains(key)) {
                out.note(path, "[stage] " + key + " is not translated");
            }
        }
    }

    private void locks(String path, Map<String, Object> tables, Needs needs) {
        for (String name : tables.keySet()) {
            switch (name) {
                case "items" -> list(path, tables, name, "locked", ContentKind.ITEM, Map.of(), needs, "items", "mods");
                // Breaking a locked block is allowed there.
                case "blocks" -> list(path, tables, name, "locked", ContentKind.BLOCK,
                        StageImport.flags(Restriction.BREAK, false), needs, "", "");
                // A filled bucket may be kept there, and machines make the fluid.
                case "fluids" -> list(path, tables, name, "locked", ContentKind.FLUID, StageImport.flags(
                        Restriction.INVENTORY, false, Restriction.STATION, false), needs, "fluids", "");
                case "recipes" -> {
                    list(path, tables, name, "locked_ids", ContentKind.RECIPE, Map.of(), needs, "", "");
                    list(path, tables, name, "locked_items", ContentKind.ITEM, ONLY_CRAFT, needs, "", "");
                }
                case "dimensions" -> list(path, tables, name, "locked", ContentKind.DIMENSION, Map.of(), needs, "dimensions", "");
                case "entities" -> list(path, tables, name, "locked", ContentKind.ENTITY, Map.of(), needs, "entities", "");
                case "mobs" -> list(path, tables, name, "locked_spawns", ContentKind.ENTITY, StageImport.flags(
                        Restriction.ATTACK, false, Restriction.INTERACT, false), needs, "", "");
                case "loot" -> list(path, tables, name, "locked", ContentKind.ITEM, ONLY_LOOT, needs, "", "");
                case "screens" -> list(path, tables, name, "locked", ContentKind.BLOCK, ONLY_CLICKS, needs, "", "");
                case "structures" -> {
                    list(path, tables, name, "locked_entry", ContentKind.STRUCTURE, Map.of(), needs, "", "");
                    if (table(tables, name) != null && !isEmpty(table(tables, name).get("locked_entry"))) {
                        out.note(path, StageImport.STRUCTURES_ARE_OPEN);
                    }
                }
                case "enchants" -> list(path, tables, name, "locked", ContentKind.ENCHANTMENT, Map.of(), needs, "", "");
                case "stage", "triggers", "unlocks" -> {
                }
                default -> {
                    if (!SILENT.contains(name) && !isEmpty(tables.get(name))) {
                        out.note(path, "[" + name + "] is NOT translated");
                    }
                }
            }
        }
        if (table(tables, "entities") != null || table(tables, "mobs") != null) {
            out.note(path, "Chapters stops natural spawns, spawners, patrols and raids next to a player without the stage. Eggs, commands and the"
                    + " mobs that come with terrain or a structure are free");
        }
    }

    /**
     * @param carved the list of [unlocks] that takes ids out of this one, or empty
     * @param mods   the same for whole mods
     */
    private void list(
            String path, Map<String, Object> tables, String name, String key, ContentKind kind,
            Map<Restriction, Boolean> flags, Needs needs, String carved, String mods) {
        UnmodifiableConfig table = table(tables, name);
        if (table == null) {
            return;
        }
        String where = path + " [" + name + "]";
        Set<String> free = new LinkedHashSet<>();
        UnmodifiableConfig unlocks = table(tables, "unlocks");
        listOf(table.get("always_unlocked")).forEach(entry -> addSelector(where, entry, free));
        if (unlocks != null && !carved.isEmpty()) {
            listOf(unlocks.get(carved)).forEach(entry -> addSelector(where, entry, free));
        }
        if (unlocks != null && !mods.isEmpty()) {
            listOf(unlocks.get(mods)).forEach(mod -> free.add("@" + mod.toString().replaceFirst("^mod:", "")));
        }
        List<Lock> locks = new ArrayList<>();
        Set<String> selectors = new LinkedHashSet<>();
        listOf(table.get(key)).forEach(entry -> addSelector(where, entry, selectors));
        for (String selector : selectors) {
            ResourceLocation id = ResourceLocation.tryParse(selector);
            if (name.equals("screens") && id != null && !isBlock.test(id)) {
                out.note(where, selector + " is not a block. If it is an item, its screen stays open");
            } else if (!free.contains(selector)) {
                locks.add(new Lock(kind, selector, NO_COMPONENTS, flags, needs, null));
            }
        }
        out.rule(where, locks, free.isEmpty() ? Map.of() : Map.of(kind, free));
        for (UnmodifiableConfig.Entry entry : table.entrySet()) {
            String other = entry.getKey();
            if (!other.equals(key) && !READ_BESIDES.contains(other) && !isEmpty(table.get(other))) {
                out.note(where, other + " is not translated");
            }
        }
    }

    /** {@code id:}, {@code mod:}, {@code tag:} or {@code #}, as Chapters writes them. */
    private void addSelector(String where, Object entry, Set<String> to) {
        String text = entry.toString().trim();
        int priority = text.lastIndexOf("|priority=");
        if (priority > 0) {
            out.note(where, "the priority of " + text + " is not translated");
            text = text.substring(0, priority).trim();
        }
        String prefix = text.contains(":") ? text.substring(0, text.indexOf(':')).toLowerCase(Locale.ROOT) : "";
        String rest = text.substring(text.indexOf(':') + 1).trim();
        switch (prefix) {
            case "id" -> to.add(rest);
            case "mod" -> to.add("@" + rest.toLowerCase(Locale.ROOT));
            case "tag" -> to.add("#" + rest);
            case "name", "all" -> out.note(where, "'" + text + "' is NOT translated: Chapters has ids, #tags and @mods");
            default -> to.add(text);
        }
    }

    @Nullable
    private static UnmodifiableConfig table(Map<String, Object> tables, String name) {
        return tables.get(name) instanceof UnmodifiableConfig config ? config : null;
    }

    private static boolean isEmpty(@Nullable Object value) {
        return switch (value) {
            case null -> true;
            case List<?> list -> list.isEmpty();
            case UnmodifiableConfig config -> config.entrySet().stream().allMatch(entry -> isEmpty(entry.getValue()));
            default -> value.equals(false);
        };
    }

    private static List<?> listOf(@Nullable Object value) {
        return value == null ? List.of() : value instanceof List<?> list ? list : List.of(value);
    }

    @Nullable
    private static ResourceLocation stageId(String raw) {
        String id = raw.trim().toLowerCase(Locale.ROOT);
        return ResourceLocation.tryParse(id.contains(":") ? id : "progressivestages:" + id);
    }
}
