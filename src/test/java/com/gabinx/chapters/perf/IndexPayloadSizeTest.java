package com.gabinx.chapters.perf;

import com.gabinx.chapters.TutorialFixtures;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.network.ClientboundStageIndicesPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every player gets the lock index at login, so its size must not grow by accident. The limits are those of 1.8, which
 * sent four kinds without their names. Since 1.10 each kind adds its name, with its length, the number of its flags and
 * that of its entries that need several stages. The length written before the list takes up to three bytes, the number of
 * kinds and that of the locks on item components one each.
 */
class IndexPayloadSizeTest {
    private static final int LENGTHS = 5;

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
        int perKind = Arrays.stream(ContentKind.values())
                .filter(ContentKind::isSentToClients)
                .mapToInt(kind -> kind.noun().length() + 3)
                .sum();
        int limit = limitOfFourKinds + perKind + LENGTHS;
        int size = encodedSize(new ClientboundStageIndicesPayload(book.index()));
        assertTrue(size <= limit, size + " bytes, the limit is " + limit);
    }

    private static int encodedSize(ClientboundStageIndicesPayload payload) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        ClientboundStageIndicesPayload.STREAM_CODEC.encode(buf, payload);
        return buf.readableBytes();
    }
}
