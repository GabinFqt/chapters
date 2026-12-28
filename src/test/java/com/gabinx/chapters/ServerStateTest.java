package com.gabinx.chapters;

import com.gabinx.chapters.compat.kubejs.ChaptersKubeJSBridge;
import com.gabinx.chapters.event.ServerStopHandler;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.network.EncodedLockIndex;
import com.gabinx.chapters.network.StageSync;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A world that closes must leave nothing for the next one opened in the same game. */
class ServerStateTest {
    private static final ResourceLocation STAGE = id("test:stage");
    private static final ServerState.Part<List<String>> PART = ServerState.part(ArrayList::new);

    @AfterEach
    void stop() {
        ServerStopHandler.onServerStopped(null);
    }

    @Test
    void aPartLivesAsLongAsItsServer() {
        List<String> first = PART.get();
        first.add("a player");
        assertSame(first, PART.get());
        stop();
        assertNotSame(first, PART.get());
        assertTrue(PART.get().isEmpty());
    }

    @Test
    void theStagesAndLocksOfTheServerAreGone() {
        StageManager.get().book().replaceDatapack(Map.of(STAGE, StageDefinition.fromJson(
                STAGE, JsonParser.parseString("{\"recipes\":[\"test:recipe\"]}").getAsJsonObject())));
        assertFalse(StageManager.get().book().index().stages(ContentKind.RECIPE).isEmpty());
        assertNotEquals(emptyHash(), StageSync.currentIndex().hash());

        stop();

        assertTrue(StageManager.get().allDefinitions().isEmpty());
        assertEquals(LockIndex.EMPTY, StageManager.get().book().index());
        assertEquals(emptyHash(), StageSync.currentIndex().hash());
    }

    @Test
    void theStagesOfScriptsAreGone() {
        ChaptersKubeJSBridge.defineStage(STAGE, List.of("recipe:test:recipe"));
        stop();
        assertNull(ChaptersKubeJSBridge.takeScheduled(), "the next server must not be given the last one's stages");
    }

    private static Object emptyHash() {
        return EncodedLockIndex.of(LockIndex.EMPTY).hash();
    }
}
