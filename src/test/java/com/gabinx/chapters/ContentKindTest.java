package com.gabinx.chapters;

import com.gabinx.chapters.logic.ContentEntries;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.network.ClientboundStageIndicesPayload;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Map;
import java.util.Set;

import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Runs over every kind, so a new one is covered from its first line. */
class ContentKindTest {
    private static final ResourceLocation STAGE = id("test:stage");
    private static final ResourceLocation CONTENT = id("test:content");
    private static final Map<ResourceLocation, Set<ResourceLocation>> LOCKED = Map.of(CONTENT, Set.of(STAGE));

    static ContentKind[] kinds() {
        return ContentKind.values();
    }

    @ParameterizedTest
    @MethodSource("kinds")
    void anEntryLocksOnlyItsKindAndReachesTheClient(ContentKind kind) {
        LockIndex server = bookOf("{'" + kind.listKey() + "': ['test:content']}").index();
        LockIndex client = sent(server);
        for (ContentKind other : ContentKind.values()) {
            var expected = other == kind ? LOCKED : Map.of();
            assertEquals(expected, server.stages(other), other.noun());
            assertEquals(other.isSentToClients() ? expected : Map.of(), client.stages(other), other.noun());
            for (Restriction flag : other.clientFlags()) {
                assertEquals(expected, client.stages(other, flag), other + " " + flag);
            }
        }
    }

    @ParameterizedTest
    @MethodSource("kinds")
    void aFlagThatIsOffIsNotListed(ContentKind kind) {
        for (Restriction off : kind.clientFlags()) {
            LockIndex client = sent(bookOf(
                    "{'" + kind.listKey() + "': [{'id': 'test:content', '" + off.key() + "': false}]}").index());
            assertEquals(LOCKED, client.stages(kind));
            for (Restriction flag : kind.clientFlags()) {
                assertEquals(flag == off ? Map.of() : LOCKED, client.stages(kind, flag), off + " off, read " + flag);
            }
        }
    }

    @ParameterizedTest
    @MethodSource("kinds")
    void aScriptEntryNamesItsKind(ContentKind kind) {
        String raw = kind == ContentKind.ITEM ? "test:content" : kind.noun().toUpperCase() + ":test:content";
        assertEquals(kind, ContentKind.ofScriptEntry(raw));
        assertEquals("test:content", kind.withoutPrefix(raw));
    }

    @Test
    void aWholeModForItemsCoversFluidsAndChemicals() {
        for (String json : new String[] {"{'items': [' @test ']}", "{'namespaces': ['test']}"}) {
            StageDefinition definition = definitionOf(json);
            for (ContentKind kind : ContentKind.values()) {
                boolean covered = kind == ContentKind.ITEM || kind.followsItemNamespaces();
                ContentEntries entries = definition.entries(kind);
                assertEquals(covered ? Set.of("test") : Set.of(), entries.namespaces().keySet(), json + kind);
            }
        }
        assertEquals(Set.of(ContentKind.FLUID), definitionOf("{'fluids': ['@test']}").content().keySet());
    }

    @Test
    void askingForAFlagThatIsNotListedFails() {
        assertThrows(IllegalArgumentException.class, () -> LockIndex.EMPTY.stages(ContentKind.RECIPE, Restriction.USE));
    }

    private static StageDefinition definitionOf(String json) {
        return StageDefinition.fromJson(STAGE, (JsonObject) JsonParser.parseString(json));
    }

    private static StageBook bookOf(String json) {
        StageBook book = new StageBook(new FixedContentCatalog());
        book.replaceDatapack(Map.of(STAGE, definitionOf(json)));
        return book;
    }

    private static LockIndex sent(LockIndex index) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        ClientboundStageIndicesPayload.STREAM_CODEC.encode(buf, new ClientboundStageIndicesPayload(index));
        return ClientboundStageIndicesPayload.STREAM_CODEC.decode(buf).index();
    }
}
