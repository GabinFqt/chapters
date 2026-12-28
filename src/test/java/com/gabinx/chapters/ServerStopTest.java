package com.gabinx.chapters;

import com.gabinx.chapters.compat.kubejs.ChaptersKubeJSBridge;
import com.gabinx.chapters.event.ServerStopHandler;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.logic.ParsedStageCache;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.network.EncodedLockIndex;
import com.gabinx.chapters.network.StageSync;
import com.gabinx.chapters.stage.StageChanges;
import com.gabinx.chapters.stage.StageManager;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A world that closes must leave nothing for the next one opened in the same game. */
class ServerStopTest {
    private static final ResourceLocation STAGE = id("test:stage");

    @Test
    void theStagesAndLocksOfTheServerAreGone() {
        StageManager.get().book().replaceDatapack(Map.of(STAGE, StageDefinition.fromJson(
                STAGE, JsonParser.parseString("{\"recipes\":[\"test:recipe\"]}").getAsJsonObject())));
        assertFalse(StageManager.get().recipeStagesIndexView().isEmpty());
        assertFalse(StageSync.currentIndex().hash().equals(emptyHash()));

        ServerStopHandler.forgetServer();

        assertTrue(StageManager.get().allDefinitions().isEmpty());
        assertEquals(LockIndex.EMPTY, StageManager.get().book().index());
        assertEquals(emptyHash(), StageSync.currentIndex().hash());
    }

    @Test
    void theStagesOfScriptsAreGone() {
        ChaptersKubeJSBridge.defineStage(STAGE, List.of("recipe:test:recipe"));
        ServerStopHandler.forgetServer();
        assertNull(ChaptersKubeJSBridge.takeScheduled(), "the next server must not be given the last one's stages");
    }

    /** These two empty themselves as players leave, so only a server that crashed needs it. */
    @Test
    @SuppressWarnings("unchecked")
    void nobodyIsRemembered() throws ReflectiveOperationException {
        var known = (Map<UUID, Set<ResourceLocation>>) field(StageChanges.class, "KNOWN");
        var offered = (Set<UUID>) field(StageSync.class, "OFFERED");
        known.put(UUID.randomUUID(), Set.of(STAGE));
        offered.add(UUID.randomUUID());
        var lastSent = (Map<UUID, EncodedLockIndex>) field(StageSync.class, "KNOWN");
        lastSent.put(UUID.randomUUID(), StageSync.currentIndex());

        var opened = (Map<UUID, Object[]>) field(Class.forName("com.gabinx.chapters.event.CarriedContainers"), "SEEN");
        opened.put(UUID.randomUUID(), new Object[1]);

        ServerStopHandler.forgetServer();

        assertTrue(opened.isEmpty());
        assertTrue(known.isEmpty());
        assertTrue(offered.isEmpty());
        assertTrue(lastSent.isEmpty());
    }

    /** The FTB Teams bridge does not load in unit tests. This is what it empties. */
    @Test
    void parsedTeamStagesAreGone() {
        ParsedStageCache<String> cache = new ParsedStageCache<>();
        Set<ResourceLocation> before = cache.get("team", Set.of("test:stage"));
        cache.clear();
        assertNotSame(before, cache.get("team", Set.of("test:stage")));
    }

    private static Object emptyHash() {
        return EncodedLockIndex.of(LockIndex.EMPTY).hash();
    }

    private static Object field(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }
}
