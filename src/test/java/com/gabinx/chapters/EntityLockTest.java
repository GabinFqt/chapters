package com.gabinx.chapters;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageContentCheck;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageProblems;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityLockTest {
    private static final ResourceLocation STAGE = id("test:stage");
    private static final ResourceLocation COW = id("minecraft:cow");
    private static final ResourceLocation GOAT = id("minecraft:goat");
    private static final ResourceLocation GOLEM = id("mymod:golem");

    private final FixedContentCatalog catalog = new FixedContentCatalog()
            .addTag(ContentKind.ENTITY, id("test:beasts"), COW, GOAT)
            .add(ContentKind.ENTITY, GOLEM)
            .add(ContentKind.ITEM, id("mymod:gear"));

    @Test
    void tagsModsAndExclusions() {
        StageBook book = book("{'entities': ['#test:beasts', '!minecraft:goat', {'id': '@mymod', 'preventSpawn': false}]}");
        assertEquals(Set.of(COW, GOLEM), book.index().stages(ContentKind.ENTITY).keySet());
        assertTrue(book.isRestricted(ContentKind.ENTITY, COW, Set.of(), Restriction.SPAWN));
        assertFalse(book.isRestricted(ContentKind.ENTITY, GOLEM, Set.of(), Restriction.SPAWN));
        assertTrue(book.isRestricted(ContentKind.ENTITY, GOLEM, Set.of(), Restriction.ATTACK));
        assertFalse(book.isRestricted(ContentKind.ENTITY, GOLEM, Set.of(STAGE), Restriction.ATTACK));
    }

    /** Packs lock whole mods since the first version. An update must not lock their mobs. */
    @Test
    void aWholeModOfItemsLeavesItsEntitiesFree() {
        for (String json : List.of("{'items': ['@mymod']}", "{'namespaces': ['mymod']}")) {
            assertTrue(book(json).hasNoLocks(ContentKind.ENTITY), json);
        }
    }

    @Test
    void mistakesAreReported() {
        StageProblems problems = new StageProblems();
        StageBook book = book("{'entities': ['minecraft:cwo', '#test:none', '@nomod']}");
        StageContentCheck.check(book.allDefinitions().values(), catalog, problems);
        String found = String.join("\n", problems.lines());
        assertEquals(3, problems.count(), found);
        assertTrue(found.contains("unknown entity 'minecraft:cwo'"), found);
        assertTrue(found.contains("entity tag '#test:none' is empty or unknown"), found);
        assertTrue(found.contains("'@nomod' matches no entity"), found);
    }

    private StageBook book(String json) {
        StageBook book = new StageBook(catalog);
        book.replaceDatapack(Map.of(STAGE, StageDefinition.fromJson(STAGE, JsonParser.parseString(json).getAsJsonObject())));
        return book;
    }
}
