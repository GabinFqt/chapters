package com.gabinx.chapters.compat.kubejs;

import com.gabinx.chapters.logic.StageDefinition;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The first stage with a {@code lootReplacement} decides, so the order of a script says something. */
class ScriptOrderTest {
    @AfterEach
    void forget() {
        ids().forEach(ChaptersKubeJSBridge::clearStage);
        ChaptersKubeJSBridge.takeScheduled();
    }

    @Test
    void stagesKeepTheOrderOfTheScript() {
        List<ResourceLocation> ids = ids();
        ids.forEach(id -> ChaptersKubeJSBridge.defineStage(id, List.of("minecraft:stick")));
        assertEquals(ids, ChaptersKubeJSBridge.takeScheduled().definitions().stream().map(StageDefinition::id).toList());
    }

    private static List<ResourceLocation> ids() {
        List<ResourceLocation> ids = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            ids.add(ResourceLocation.fromNamespaceAndPath("test", "stage_" + i));
        }
        Collections.reverse(ids);
        return ids;
    }
}
