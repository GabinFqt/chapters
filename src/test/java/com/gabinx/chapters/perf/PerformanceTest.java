package com.gabinx.chapters.perf;

import com.gabinx.chapters.FakeViewer;
import com.gabinx.chapters.FixedContentCatalog;
import com.gabinx.chapters.logic.BlockLock;
import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.CraftGate;
import com.gabinx.chapters.logic.InventoryPlan;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.logic.ParsedStageCache;
import com.gabinx.chapters.logic.RecipeHider;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.network.EncodedIndexChange;
import com.gabinx.chapters.network.EncodedLockIndex;
import com.gabinx.chapters.network.LockIndexCache;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.sun.management.ThreadMXBean;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Block;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

//? if >=26 {
/*import net.minecraft.core.component.DataComponentMap;
*///?}

/**
 * Runs in every build and fails it when Chapters gets much slower. The pack: 40 000 items, half of them locked, 2 000 locked
 * fluids, 2 000 locked recipes, 200 stages, and a player who owns every other stage.
 * <p>
 * Times are medians after a warm-up. Each limit is 2.5 times the slowest of three runs on the machine of
 * {@link MachineSpeed}, and grows on a slower machine. {@link Measure} says when passing one fails the build.
 */
@ExtendWith(ConfirmedTimes.class)
class PerformanceTest {
    private static final int STAGES = 200;
    private static final int ITEMS_PER_STAGE = 100;
    private static final int FLUIDS_PER_STAGE = 10;
    private static final int RECIPES_PER_STAGE = 10;
    private static final int LOCKED_ITEMS = STAGES * ITEMS_PER_STAGE;
    /** Main inventory, armour, offhand and the cursor. */
    private static final int SLOTS = 42;
    private static final int TEAM_STAGES = 10_000;

    private static final FixedContentCatalog CATALOG = new FixedContentCatalog();
    private static final Map<ResourceLocation, StageDefinition> DEFINITIONS = new LinkedHashMap<>();
    private static final Set<ResourceLocation> OWNED = new HashSet<>();
    private static final ResourceLocation[] ITEMS = new ResourceLocation[2 * LOCKED_ITEMS];
    private static final StageBook BOOK = new StageBook(CATALOG);
    private static volatile Object sink;

    @BeforeAll
    static void buildPack() {
        for (int i = 0; i < ITEMS.length; i++) {
            ITEMS[i] = id("mod" + i / ITEMS_PER_STAGE, "item_" + i);
            CATALOG.add(ContentKind.ITEM, ITEMS[i]);
        }
        for (int s = 0; s < STAGES; s++) {
            ResourceLocation stage = id("pack", "stage_" + s);
            DEFINITIONS.put(stage, StageDefinition.fromJson(stage, stageJson(s)));
            if (s % 2 == 0) {
                OWNED.add(stage);
            }
        }
        BOOK.replaceDatapack(DEFINITIONS);
        assertEquals(LOCKED_ITEMS, BOOK.index().stages(ContentKind.ITEM).size());
        assertEquals(STAGES * FLUIDS_PER_STAGE, BOOK.index().stages(ContentKind.FLUID).size());
        assertEquals(STAGES * RECIPES_PER_STAGE, BOOK.index().stages(ContentKind.RECIPE).size());
    }

    /** What a pack pays for an item that needs several stages, or that has a lock on some of its stacks. */
    @Test
    void lockCheckWithRules() {
        StageBook book = new StageBook(CATALOG);
        JsonArray items = new JsonArray();
        for (int i = 0; i < LOCKED_ITEMS; i++) {
            JsonObject entry = new JsonObject();
            entry.addProperty("id", ITEMS[i].toString());
            JsonArray with = new JsonArray();
            for (int s = 0; s < 8; s += 2) {
                with.add("pack:stage_" + s);
            }
            entry.add("withStages", with);
            items.add(entry);
        }
        JsonObject json = new JsonObject();
        json.add("items", items);
        ResourceLocation stage = id("pack", "stage_100");
        book.replaceDatapack(Map.of(stage, StageDefinition.fromJson(stage, json)));
        int[] locked = new int[1];
        double nanos = medianNanos(() -> {
            for (int i = 0; i < LOCKED_ITEMS; i++) {
                if (book.isRestricted(ContentKind.ITEM, ITEMS[i], OWNED, Restriction.PICKUP)) {
                    locked[0]++;
                }
            }
        }) / LOCKED_ITEMS;
        assertEquals(0, locked[0], "the player owns all five stages");
        atMost("One lock check of an item that needs five stages", nanos, 950, "ns");
    }

    /**
     * What a pack pays for a potion that has locks on its components, with the game's own item predicates. None of the
     * ten matches and the player has none of their stages, so all of them are compared with the stack.
     */
    @Test
    void lockCheckOnComponents() {
        var json = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY).createSerializationContext(JsonOps.INSTANCE);
        StageBook book = new StageBook(new FixedContentCatalog() {
            @Override
            public DataResult<Predicate<ItemStack>> itemVariant(String components) {
                //? if <26 {
                return ItemPredicate.CODEC.parse(json, JsonParser.parseString(components)).map(predicate -> predicate);
                //?} else {
                /*return ItemPredicate.CODEC.parse(json, JsonParser.parseString(components)).map(predicate -> predicate::test);
                *///?}
            }
        });
        ResourceLocation potion = ResourceLocation.withDefaultNamespace("potion");
        JsonArray items = new JsonArray();
        for (String name : List.of("strength", "swiftness", "leaping", "healing", "harming", "poison", "regeneration",
                "weakness", "luck", "turtle_master")) {
            items.add(JsonParser.parseString("{\"id\": \"minecraft:potion\", \"components\": "
                    + "{\"minecraft:potion_contents\": {\"potion\": \"minecraft:" + name + "\"}}}"));
        }
        JsonObject stage = new JsonObject();
        stage.add("items", items);
        ResourceLocation id = id("pack", "brewing");
        book.replaceDatapack(Map.of(id, StageDefinition.fromJson(id, stage)));
        assertEquals(10, book.variants(potion).size());
        // A server binds them when it loads its datapacks.
        //? if >=26 {
        /*Items.POTION.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
        *///?}
        ItemStack locked = PotionContents.createItemStack(Items.POTION, Potions.STRENGTH);
        assertTrue(book.isStackRestricted(potion, null, locked, OWNED, Restriction.PICKUP));

        ItemStack water = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        int[] blocked = new int[1];
        int checks = 1_000;
        double nanos = medianNanos(() -> {
            for (int i = 0; i < checks; i++) {
                if (book.isStackRestricted(potion, null, water, OWNED, Restriction.PICKUP)) {
                    blocked[0]++;
                }
            }
        }) / checks;
        assertEquals(0, blocked[0], "water is free");
        atMost("One lock check of a potion with ten locks on components", nanos, 750, "ns");
    }

    /** One stage in four locks a whole mod, one a tag, and two list their items one by one. */
    private static JsonObject stageJson(int s) {
        ResourceLocation[] items = Arrays.copyOfRange(ITEMS, s * ITEMS_PER_STAGE, (s + 1) * ITEMS_PER_STAGE);
        JsonArray entries = new JsonArray();
        if (s % 4 == 0) {
            entries.add("@mod" + s);
        } else if (s % 4 == 1) {
            CATALOG.addTag(ContentKind.ITEM, id("pack", "tag_" + s), items);
            entries.add("#pack:tag_" + s);
        } else {
            for (ResourceLocation item : items) {
                entries.add(item.toString());
            }
        }
        JsonArray fluids = new JsonArray();
        for (int i = 0; i < FLUIDS_PER_STAGE; i++) {
            ResourceLocation fluid = id("fluids", "fluid_" + (s * FLUIDS_PER_STAGE + i));
            CATALOG.setBucket(fluid, id("fluids", fluid.getPath() + "_bucket"));
            fluids.add(fluid.toString());
        }
        JsonArray recipes = new JsonArray();
        for (int i = 0; i < RECIPES_PER_STAGE; i++) {
            recipes.add("pack:recipe_" + (s * RECIPES_PER_STAGE + i));
        }
        JsonObject json = new JsonObject();
        json.add("items", entries);
        json.add("fluids", fluids);
        json.add("recipes", recipes);
        return json;
    }

    @Test
    void lockCheck() {
        int[] locked = new int[1];
        Runnable checkEveryItem = () -> {
            for (ResourceLocation item : ITEMS) {
                if (BOOK.isRestricted(ContentKind.ITEM, item, OWNED, Restriction.PICKUP)) {
                    locked[0]++;
                }
            }
        };
        double nanos = medianNanos(checkEveryItem) / ITEMS.length;
        locked[0] = 0;
        long allocated = allocatedBy(checkEveryItem);
        assertEquals(LOCKED_ITEMS / 2, locked[0], "the player owns every other stage");
        atMost("One lock check", nanos, 75, "ns");
        // Walking the stages of an item takes a small iterator. A copy of the player's stages would take thousands.
        atMost("Memory allocated by one lock check", (double) allocated / ITEMS.length, 100, "bytes");
    }

    /** What a click, a hit or a placed block pays, with every block of the game locked, then none. */
    @Test
    void blockCheck() {
        FixedContentCatalog catalog = new FixedContentCatalog();
        JsonArray blocks = new JsonArray();
        for (ResourceLocation block : BuiltInRegistries.BLOCK.keySet()) {
            catalog.add(ContentKind.BLOCK, block);
            blocks.add(block.toString());
        }
        JsonObject json = new JsonObject();
        json.add("blocks", blocks);
        ResourceLocation missing = id("pack", "blocks");
        StageBook book = new StageBook(catalog);
        book.replaceDatapack(Map.of(missing, StageDefinition.fromJson(missing, json)));
        StageBook empty = new StageBook(catalog);
        empty.replaceDatapack(Map.of());
        List<Block> all = BuiltInRegistries.BLOCK.stream().toList();
        int[] locked = new int[1];
        double lockedNanos = medianNanos(() -> checkBlocks(book, all, locked)) / all.size();
        assertEquals(100 * all.size(), locked[0], "every check of every run finds a locked block");
        double freeNanos = medianNanos(() -> checkBlocks(empty, all, locked)) / all.size();
        assertEquals(100 * all.size(), locked[0], "no block is locked without a stage");
        atMost("One lock check of a locked block", lockedNanos, 230, "ns");
        atMost("One lock check of a block in no stage", freeNanos, 90, "ns");
    }

    private static void checkBlocks(StageBook book, List<Block> blocks, int[] locked) {
        for (Block block : blocks) {
            if (BlockLock.isRestricted(book, block, () -> OWNED, Restriction.BREAK)) {
                locked[0]++;
            }
        }
    }

    @Test
    void indexRebuild() {
        StageBook book = new StageBook(CATALOG);
        atMost("Rebuild of the whole lock index", millis(() -> book.replaceDatapack(DEFINITIONS)), 28, "ms");
    }

    @Test
    void lockListForClients(@TempDir Path directory) {
        LockIndex index = BOOK.index();
        EncodedLockIndex sent = EncodedLockIndex.of(index);
        byte[] bytes = sent.bytes();
        assertEquals(index.forClients(), EncodedLockIndex.decode(bytes).index());
        atMost("Lock list, size", bytes.length / 1024.0, 320, "KiB");
        atMost("Lock list, encoding (once per reload)",
                millis(() -> sink = EncodedLockIndex.of(index).hash()), 33, "ms");
        atMost("Lock list, decoding on the client", millis(() -> sink = EncodedLockIndex.decode(bytes)), 17, "ms");
        LockIndexCache cache = new LockIndexCache(directory);
        cache.save(sent);
        assertTrue(cache.load(sent.hash()).isPresent());
        atMost("Lock list, reading the client's own copy", millis(() -> sink = cache.load(sent.hash())), 18, "ms");
    }

    /** A pack author adds one item to one stage and reloads. */
    @Test
    void lockListAfterOneChange() {
        Map<ResourceLocation, StageDefinition> edited = new LinkedHashMap<>(DEFINITIONS);
        ResourceLocation stage = id("pack", "stage_7");
        JsonObject json = stageJson(7);
        json.getAsJsonArray("items").add(ITEMS[LOCKED_ITEMS].toString());
        edited.put(stage, StageDefinition.fromJson(stage, json));
        StageBook book = new StageBook(CATALOG);
        book.replaceDatapack(edited);
        EncodedLockIndex before = EncodedLockIndex.of(BOOK.index());
        EncodedLockIndex after = EncodedLockIndex.of(book.index());
        EncodedIndexChange change = EncodedIndexChange.between(before, after);
        EncodedLockIndex client = EncodedLockIndex.decode(before.bytes());
        assertEquals(after.index(), change.appliedTo(client).index());
        atMost("One changed lock, size with the hash", change.bytes().length + 32, 100, "bytes");
        atMost("One changed lock, finding it (once per reload)",
                millis(() -> sink = EncodedIndexChange.between(before, after).bytes()), 8.5, "ms");
        atMost("One changed lock, new list on the client", millis(() -> sink = change.appliedTo(client)), 37, "ms");
    }

    @Test
    void hiddenContentAfterAStageChange() {
        ClientStageView client = new ClientStageView();
        client.replaceIndex(EncodedLockIndex.decode(EncodedLockIndex.of(BOOK.index()).bytes()).index());
        client.setStages(OWNED);
        ResourceLocation stage = OWNED.iterator().next();
        boolean[] has = {true};
        double millis = millis(() -> {
            if (has[0]) {
                client.removeStage(stage);
            } else {
                client.addStage(stage);
            }
            has[0] = !has[0];
            sink = client.hidden(CATALOG);
        });
        client.setStages(OWNED);
        // Half of the locked items, and the buckets of half of the fluids.
        assertEquals(LOCKED_ITEMS / 2 + STAGES * FLUIDS_PER_STAGE / 2, client.hidden(CATALOG).of(ContentKind.ITEM).size());
        atMost("What to hide after one stage change", millis, 3.7, "ms");
    }

    /**
     * What Chapters itself adds to JEI's work on recipes, with 40 000 recipes of which 20 000 make a locked item. The
     * viewer is a fake that answers at once, so JEI's own part is not in these numbers: the client runs measure it.
     */
    @Test
    void recipesOfLockedItems() {
        FakeViewer viewer = new FakeViewer();
        for (int i = 0; i < ITEMS.length; i++) {
            viewer.add("type_" + i % 50, ITEMS[i].toString(), ITEMS[(i + 1) % ITEMS.length].toString());
        }
        List<String> locks = Arrays.stream(ITEMS, 0, LOCKED_ITEMS).map(ResourceLocation::toString).toList();
        RecipeHider<String, String, FakeViewer.FakeRecipe> hider = new RecipeHider<>(viewer, System::nanoTime);
        double[] longest = new double[1];
        double[] longestSlices = new double[15];
        long[] hideNanos = new long[15];
        long[] showNanos = new long[15];
        for (int i = 0; i < 2 * hideNanos.length; i++) {
            int run = i % hideNanos.length;
            longest[0] = 0;
            hideNanos[run] = finish(hider, () -> hider.hide(locks), longest);
            // The recipe before the first locked item makes it as a second output.
            assertEquals(LOCKED_ITEMS + 1, viewer.hiddenCount());
            showNanos[run] = finish(hider, () -> hider.show(locks), longest);
            assertEquals(0, viewer.hiddenCount());
            longestSlices[run] = longest[0];
        }
        assertEquals(0, viewer.lookups, "nobody should wait for thousands of lookups");
        Arrays.sort(hideNanos);
        Arrays.sort(showNanos);
        Arrays.sort(longestSlices);
        atMost("Recipes of 20 000 locked items: hiding, all slices", hideNanos[hideNanos.length / 2] / 1e6, 60, "ms");
        atMost("Recipes of 20 000 locked items: showing, all slices", showNanos[showNanos.length / 2] / 1e6, 25, "ms");
        atMost("Recipes of 20 000 locked items: longest slice", longestSlices[longestSlices.length / 2] / 1e6, 25, "ms");

        finish(hider, () -> hider.hide(locks), longest);
        List<String> one = List.of(locks.getFirst());
        double single = millis(() -> {
            finish(hider, () -> hider.show(one), longest);
            finish(hider, () -> hider.hide(one), longest);
        });
        atMost("One item unlocked and locked again, 20 000 others locked", single, 0.02, "ms");
    }

    private static long finish(RecipeHider<?, ?, ?> hider, Runnable change, double[] longest) {
        long start = System.nanoTime();
        change.run();
        while (hider.isBusy()) {
            long slice = System.nanoTime();
            hider.runSlice(8_000_000L);
            longest[0] = Math.max(longest[0], System.nanoTime() - slice);
        }
        return System.nanoTime() - start;
    }

    @Test
    void inventoryAudit() {
        List<ResourceLocation> slots = new ArrayList<>();
        for (int slot = 0; slot < SLOTS; slot++) {
            // Unlocked items and items of owned stages: nothing drops, so every slot is checked to the end.
            slots.add(ITEMS[slot % 2 == 0 ? LOCKED_ITEMS + slot : 2 * slot * ITEMS_PER_STAGE]);
        }
        assertEquals(List.of(), InventoryPlan.slotsToDrop(slots, BOOK, OWNED, item -> null));
        int audits = 1_000;
        double nanos = medianNanos(() -> {
            for (int i = 0; i < audits; i++) {
                sink = InventoryPlan.slotsToDrop(slots, BOOK, OWNED, item -> null);
            }
        }) / audits;
        atMost("Inventory audit of one player, once per second", nanos / 1_000, 3.5, "µs");
    }

    /** With FTB Teams each lock check of listed content reads the team's stages, stored as strings by another mod. */
    @Test
    void teamStageRead() {
        ParsedStageCache<UUID> teams = new ParsedStageCache<>();
        UUID team = new UUID(0, 1);
        Set<String> stored = new HashSet<>();
        for (int i = 0; i < TEAM_STAGES; i++) {
            stored.add("pack:chapter_" + i);
        }
        assertEquals(TEAM_STAGES, teams.get(team, stored).size());
        int reads = 1_000;
        double nanos = medianNanos(() -> {
            for (int i = 0; i < reads; i++) {
                sink = teams.get(team, stored);
            }
        }) / reads;
        atMost("Reading the stages of a team that owns 10 000", nanos, 85, "ns");
    }

    /** A lit furnace asks this on every tick. The output is free, then locked by a stage that the owner has. */
    @Test
    void furnaceTick() {
        ResourceLocation recipe = id("pack", "smelting");
        ResourceLocation free = ITEMS[LOCKED_ITEMS];
        ResourceLocation unlocked = ITEMS[0];
        int[] blocked = new int[1];
        int ticks = 1_000;
        double freeNanos = medianNanos(() -> smelt(recipe, free, ticks, blocked)) / ticks;
        double unlockedNanos = medianNanos(() -> smelt(recipe, unlocked, ticks, blocked)) / ticks;
        assertEquals(0, blocked[0]);
        atMost("One tick of a lit furnace, output in no stage", freeNanos, 160, "ns");
        atMost("One tick of a lit furnace, output unlocked by its owner", unlockedNanos, 160, "ns");
    }

    /** What a hit, a right click and a spawn attempt ask, with every type of a very large game locked. */
    @Test
    void entityCheck() {
        ResourceLocation[] types = new ResourceLocation[2_000];
        JsonArray entities = new JsonArray();
        for (int i = 0; i < types.length; i++) {
            types[i] = id("mobs", "mob_" + i);
            entities.add(types[i].toString());
        }
        JsonObject json = new JsonObject();
        json.add("entities", entities);
        StageBook book = new StageBook(CATALOG);
        ResourceLocation stage = id("pack", "beasts");
        book.replaceDatapack(Map.of(stage, StageDefinition.fromJson(stage, json)));
        int[] refused = new int[1];
        double nanos = medianNanos(() -> {
            refused[0] = 0;
            for (ResourceLocation type : types) {
                if (book.isRestricted(ContentKind.ENTITY, type, OWNED, Restriction.SPAWN)) {
                    refused[0]++;
                }
            }
        }) / types.length;
        assertEquals(types.length, refused[0]);
        atMost("One check of an entity", nanos, 75, "ns");
    }

    /** A chest of 27 stacks, half of them locked with {@code preventLoot}. A pack without the flag stops before that. */
    @Test
    void lootRoll() {
        JsonArray items = new JsonArray();
        for (int i = 0; i < LOCKED_ITEMS; i++) {
            items.add(ITEMS[i].toString());
        }
        JsonObject flags = new JsonObject();
        flags.addProperty("preventLoot", true);
        JsonObject json = new JsonObject();
        json.add("items", items);
        json.add("restrictions", flags);
        StageBook book = new StageBook(CATALOG);
        ResourceLocation stage = id("pack", "treasure");
        book.replaceDatapack(Map.of(stage, StageDefinition.fromJson(stage, json)));
        assertTrue(BOOK.leavesLootAlone(), "nothing asks for it in the pack of the other tests");
        int[] removed = new int[1];
        int rolls = 1_000;
        double nanos = medianNanos(() -> {
            removed[0] = 0;
            for (int i = 0; i < 27 * rolls; i++) {
                ResourceLocation item = ITEMS[i % 2 == 0 ? i % LOCKED_ITEMS : LOCKED_ITEMS + i % LOCKED_ITEMS];
                if (!book.leavesLootAlone() && book.isRestricted(ContentKind.ITEM, item, OWNED, Restriction.LOOT)) {
                    removed[0]++;
                }
            }
        }) / rolls;
        assertEquals(27 * rolls / 2, removed[0]);
        atMost("One loot roll of 27 stacks", nanos / 1_000, 5, "µs");
    }

    private static void smelt(ResourceLocation recipe, ResourceLocation output, int ticks, int[] blocked) {
        for (int i = 0; i < ticks; i++) {
            if (CraftGate.blocksStation(BOOK, recipe, output, null, () -> OWNED)) {
                blocked[0]++;
            }
        }
    }

    private static void atMost(String what, double measured, double limit, String unit) {
        boolean time = unit.endsWith("s") && !unit.equals("bytes");
        ConfirmedTimes.add(time ? Measure.time(what, measured, unit, limit) : Measure.exact(what, measured, unit, limit));
    }

    private static double millis(Runnable action) {
        return medianNanos(action) / 1e6;
    }

    /** The best of three medians: another program can only make a run slower. */
    private static double medianNanos(Runnable action) {
        for (int i = 0; i < 25; i++) {
            action.run();
        }
        double best = Double.MAX_VALUE;
        long[] nanos = new long[25];
        for (int attempt = 0; attempt < 3; attempt++) {
            for (int i = 0; i < nanos.length; i++) {
                long start = System.nanoTime();
                action.run();
                nanos[i] = System.nanoTime() - start;
            }
            Arrays.sort(nanos);
            best = Math.min(best, nanos[nanos.length / 2]);
        }
        return best;
    }

    private static long allocatedBy(Runnable action) {
        ThreadMXBean threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        long before = threads.getCurrentThreadAllocatedBytes();
        action.run();
        return threads.getCurrentThreadAllocatedBytes() - before;
    }

    private static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }

    /** {@code scripts/measures.py} makes the table of the run from it. */
    @AfterAll
    static void writeReport() throws IOException {
        Path out = Path.of(System.getProperty("chapters.perf.out"));
        Files.createDirectories(out);
        List<String> lines = new ArrayList<>(ConfirmedTimes.measures().stream().map(Measure::line).toList());
        lines.add(Measure.shown("Machine speed factor", MachineSpeed.factor(), "").line());
        Files.write(out.resolve("perf-unit.tsv"), lines);
    }
}
