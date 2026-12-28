package com.gabinx.chapters.perf;

import com.gabinx.chapters.TutorialFixtures;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.stage.StageDefinition;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every player gets the lock index at login, so its size must not grow by accident. The limits are those of 1.8, which
 * sent four kinds; a kind that locks nothing costs one byte.
 */
class IndexPayloadSizeTest {
    @Test
    void bigModpack() {
        PerfScenario pack = new PerfScenario();
        Map<ResourceLocation, StageDefinition> definitions = new LinkedHashMap<>();
        pack.stageJson.forEach((id, json) -> definitions.put(id, StageDefinition.fromJson(id, json)));
        StageBook book = new StageBook(pack.catalog);
        book.replaceDatapack(definitions);
        assertAtMost(367_203, book);
    }

    @Test
    void smallPack() throws IOException {
        assertAtMost(303, TutorialFixtures.loadTutorialBook());
    }

    private static void assertAtMost(int limitOfFourKinds, StageBook book) {
        long sentKinds = Arrays.stream(ContentKind.values()).filter(ContentKind::isSentToClients).count();
        long limit = limitOfFourKinds + sentKinds - 4;
        int size = PerfBenchmarkTest.encode(PerfBenchmarkTest.payloadFrom(book)).length;
        assertTrue(size <= limit, size + " bytes, the limit is " + limit);
    }
}
