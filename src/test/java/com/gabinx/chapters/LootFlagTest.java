package com.gabinx.chapters;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageDefinition;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import static com.gabinx.chapters.TutorialFixtures.DIAMOND;
import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code preventLoot} destroys items, so only a pack that writes it gets it. */
class LootFlagTest {
    @Test
    void itIsTheOnlyFlagThatIsOffByDefault() {
        assertEquals(List.of(Restriction.LOOT),
                Arrays.stream(Restriction.values()).filter(flag -> !flag.isOnByDefault()).toList());
        StageBook book = book("{'items': ['minecraft:diamond']}");
        assertTrue(book.leavesLootAlone());
        for (Restriction flag : Restriction.values()) {
            assertEquals(flag.isOnByDefault(), book.isRestricted(ContentKind.ITEM, DIAMOND, Set.of(), flag), flag.key());
        }
    }

    @Test
    void anEntryOrAStageTurnsItOn() {
        for (String json : List.of(
                "{'items': [{'id': 'minecraft:diamond', 'preventLoot': true}]}",
                "{'restrictions': {'preventLoot': true}, 'items': ['minecraft:diamond']}")) {
            StageBook book = book(json);
            assertFalse(book.leavesLootAlone(), json);
            assertTrue(book.isRestricted(ContentKind.ITEM, DIAMOND, Set.of(), Restriction.LOOT), json);
        }
        assertTrue(book("{'restrictions': {'preventLoot': true}, 'entities': ['minecraft:cow']}").leavesLootAlone());
    }

    /** The shortcut for packs without it must see the locks that are not on a whole item. */
    @Test
    void bucketsAndSomeStacksCountToo() {
        assertFalse(book("{'fluids': [{'id': 'minecraft:lava', 'preventLoot': true}]}").leavesLootAlone());
        String potion = "{'items': [{'id': 'minecraft:potion', 'components': {'a': 1}, 'preventLoot': %s}]}";
        assertFalse(book(potion.formatted("true")).leavesLootAlone());
        assertTrue(book(potion.formatted("false")).leavesLootAlone());
    }

    /** While it is locked, one stage that asks for it is enough. */
    @Test
    void twoStagesAddUp() {
        Map<ResourceLocation, StageDefinition> stages = new HashMap<>();
        stages.put(id("test:quiet"), stage(id("test:quiet"), "{'items': ['minecraft:diamond']}"));
        stages.put(id("test:asks"), stage(id("test:asks"), "{'items': [{'id': 'minecraft:diamond', 'preventLoot': true}]}"));
        StageBook book = new StageBook(new FixedContentCatalog());
        book.replaceDatapack(stages);
        assertTrue(book.isRestricted(ContentKind.ITEM, DIAMOND, Set.of(), Restriction.LOOT));
        assertFalse(book.isRestricted(ContentKind.ITEM, DIAMOND, Set.of(id("test:quiet")), Restriction.LOOT));
    }

    private static StageBook book(String json) {
        ResourceLocation id = id("test:stage");
        StageBook book = new StageBook(new FixedContentCatalog() {
            @Override
            public DataResult<Predicate<ItemStack>> itemVariant(String components) {
                return DataResult.success(stack -> true);
            }
        });
        book.replaceDatapack(Map.of(id, stage(id, json)));
        return book;
    }

    private static StageDefinition stage(ResourceLocation id, String json) {
        return StageDefinition.fromJson(id, JsonParser.parseString(json).getAsJsonObject());
    }
}
