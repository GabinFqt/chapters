package com.gabinx.chapters.stage;

import com.gabinx.chapters.api.extension.StageSource;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageProblems;
import com.gabinx.chapters.stage.StageManager.RuntimeStages;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

//? if <26 {
import net.minecraft.nbt.CompoundTag;
//?} else {
/*import net.minecraft.nbt.NbtOps;
*///?}

/** Scripts and other mods are asked in the tick of the server: what they throw must not reach it, nor open a lock. */
class RuntimeSourcesTest {
    private static final ResourceLocation STAGE = ResourceLocation.fromNamespaceAndPath("test", "stage");
    private static final ResourceLocation OTHER = ResourceLocation.fromNamespaceAndPath("test", "other");

    private KnownStages world = new KnownStages();
    private RuntimeSources sources = new RuntimeSources(() -> world);
    private final BrokenSource broken = new BrokenSource();
    private RuntimeStages nextLoad;
    private final Supplier<RuntimeStages> scripts = () -> nextLoad;

    private static final class BrokenSource implements StageSource {
        private int revision;
        private RuntimeException onRevision;
        private RuntimeException onStages;
        private Map<ResourceLocation, JsonObject> stages = Map.of(STAGE, json("{\"items\": [\"minecraft:stick\"]}"));

        @Override
        public int revision() {
            if (onRevision != null) {
                throw onRevision;
            }
            return revision;
        }

        @Override
        public Map<ResourceLocation, JsonObject> stages() {
            if (onStages != null) {
                throw onStages;
            }
            return stages;
        }
    }

    @Test
    void aSourceThatThrowsKeepsItsStages() {
        assertEquals(Set.of(STAGE), ids(take()));
        broken.revision = 1;
        broken.onStages = new IllegalStateException("half written config");
        assertNull(take(), "nothing changed, so no lock has to be worked out again");
        assertNull(take());
        assertEquals(1, sources.unreadable().size());
        assertTrue(sources.unreadable().getFirst().contains("half written config"), sources.unreadable().toString());

        broken.revision = 2;
        broken.onStages = null;
        assertEquals(Set.of(STAGE), ids(take()));
        assertEquals(List.of(), sources.unreadable());
    }

    /** It cannot say when it changes, so it is read again as soon as it can. */
    @Test
    void aSourceWithoutRevisionIsReadAgainLater() {
        take();
        broken.onRevision = new IllegalStateException("not ready");
        assertNull(take());
        assertEquals(1, sources.unreadable().size());
        broken.onRevision = null;
        assertEquals(Set.of(STAGE), ids(take()));
        assertEquals(List.of(), sources.unreadable());
    }

    @Test
    void oneBadStageOfASourceKeepsWhatItHad() {
        RuntimeStages before = take();
        broken.revision = 1;
        broken.stages = Map.of(STAGE, json("{\"items\": \"minecraft:stick\"}"), OTHER, json("{\"items\": 5}"));
        RuntimeStages after = take();
        assertEquals(List.copyOf(before.definitions()), List.copyOf(after.definitions()));
        assertEquals(2, sources.unreadable().size());
        assertTrue(sources.unreadable().stream().anyMatch(line -> line.startsWith("test:other (what it locks is open)")),
                sources.unreadable().toString());
    }

    @Test
    void scriptsThatThrowDoNotStopTheOtherSources() {
        Supplier<RuntimeStages> scripts = () -> {
            throw new NoSuchMethodError("another KubeJS");
        };
        assertEquals(Set.of(STAGE), ids(sources.takeChanges(List.of(scripts), List.of(broken))));
        assertEquals(1, sources.unreadable().size());
    }

    @Test
    void aBrokenScriptKeepsTheStagesThatTheWorldKnowsAcrossARestart() {
        assertEquals(Set.of(STAGE, OTHER), ids(load(List.of(), STAGE, OTHER)));
        assertNull(sources.brokenScripts());
        restart();

        assertEquals(Set.of(STAGE, OTHER), ids(load(List.of("a.js#3: oops"), OTHER)));
        assertEquals(new RuntimeSources.BrokenScripts(List.of("a.js#3: oops"), List.of(STAGE), false), sources.brokenScripts());
        // A second start with the same error finds them too.
        restart();
        assertEquals(Set.of(STAGE, OTHER), ids(load(List.of("a.js#3: oops"))));

        assertEquals(Set.of(OTHER), ids(load(List.of(), OTHER)), "mended, and the script does not define it any more");
        assertNull(sources.brokenScripts());
        restart();
        assertEquals(Set.of(OTHER), ids(load(List.of("a.js#3: oops"))));
    }

    /** Nobody can say which stages are missing then, so the operators have to hear that locks are open. */
    @Test
    void scriptsThatNeverWorkedMayMissStages() {
        load(List.of("a.js#3: oops"), STAGE);
        assertTrue(sources.brokenScripts().open());
        restart();
        assertEquals(Set.of(STAGE), ids(load(List.of("a.js#1: oops"))), "what was read is kept all the same");
        assertTrue(sources.brokenScripts().open());
    }

    @Test
    void anUnreadableStageOfAScriptHasItsDefinitionOfTheWorld() {
        load(List.of(), STAGE);
        restart();
        Supplier<RuntimeStages> script = () -> new RuntimeStages(List.of(), new StageProblems(),
                Map.of(STAGE, new IllegalStateException("bad object")), new StageManager.ScriptLoad(Map.of(), List.of()));
        assertEquals(Set.of(STAGE), ids(sources.takeChanges(List.of(script), List.of())));
        assertEquals(1, sources.unreadable().size());
        assertEquals(List.of(), sources.unreadableAndOpen());
    }

    private void restart() {
        //? if <26 {
        world = KnownStages.load(world.save(new CompoundTag(), null), null);
        //?} else {
        /*world = KnownStages.CODEC.parse(
                NbtOps.INSTANCE, KnownStages.CODEC.encodeStart(NbtOps.INSTANCE, world).getOrThrow()).getOrThrow();
        *///?}
        sources = new RuntimeSources(() -> world);
    }

    private RuntimeStages load(List<String> errors, ResourceLocation... defined) {
        Map<ResourceLocation, JsonObject> files = new LinkedHashMap<>();
        for (ResourceLocation id : defined) {
            files.put(id, json("{\"items\": [\"minecraft:stick\"]}"));
        }
        List<StageDefinition> definitions = files.entrySet().stream()
                .map(file -> StageDefinition.fromJson(file.getKey(), file.getValue())).toList();
        nextLoad = new RuntimeStages(
                definitions, new StageProblems(), Map.of(), new StageManager.ScriptLoad(files, errors));
        return sources.takeChanges(List.of(scripts), List.of());
    }

    private RuntimeStages take() {
        return sources.takeChanges(List.of(), List.of(broken));
    }

    private static Set<ResourceLocation> ids(RuntimeStages stages) {
        return stages.definitions().stream().map(stage -> stage.id()).collect(Collectors.toSet());
    }

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }
}
