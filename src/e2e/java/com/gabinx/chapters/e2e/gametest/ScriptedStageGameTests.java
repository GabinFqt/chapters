package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.compat.kubejs.ChaptersKubeJSBridge;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;

/** A stage of a file that a script defines too. Own batch: the locks of that stage change for a moment. */
public class ScriptedStageGameTests {
    public static void scriptThatReplacesAFile_isAProblem(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        int before = StageManager.get().problemCount();
        ChaptersKubeJSBridge.defineStage(E2eStages.TEASE_QUARTZ, List.of("minecraft:quartz"));
        // The stages of scripts count from the end of the tick.
        helper.runAfterDelay(3, () -> {
            int during = StageManager.get().problemCount();
            ChaptersKubeJSBridge.clearStage(E2eStages.TEASE_QUARTZ);
            helper.assertTrue(during == before + 1, "a replaced file should be one problem, found " + (during - before));
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(StageManager.get().problemCount() == before, "and none once the script no longer defines it");
                helper.succeed();
            });
        });
    }
}
