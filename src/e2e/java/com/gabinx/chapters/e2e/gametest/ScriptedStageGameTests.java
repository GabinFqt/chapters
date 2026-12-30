package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.compat.kubejs.ChaptersKubeJSBridge;
import com.gabinx.chapters.compat.kubejs.bindings.ChaptersEventsBinding;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A stage of a file that a script defines too. Own batch: the locks of that stage change for a moment. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class ScriptedStageGameTests {
    @GameTest(template = "empty", batch = "chaptersreplaced", timeoutTicks = 100)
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

    /** The third argument of {@code defineStage} takes the rules of a stage file, nested ones included. */
    @GameTest(template = "empty", batch = "chaptersscriptrules", timeoutTicks = 100)
    public static void scriptedStage_isEarnedByEverybody(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ResourceLocation stage = ResourceLocation.fromNamespaceAndPath("chapters", "e2e_scripted_rules");
        new ChaptersEventsBinding().defineStage(stage.toString(), List.of("minecraft:structure_void"),
                Map.of("global", true, "grantedBy", Map.of("items", List.of("minecraft:echo_shard"))));
        ServerPlayer player = E2ePlayers.join(helper).player();
        helper.runAfterDelay(3, () -> {
            player.getInventory().add(new ItemStack(Items.ECHO_SHARD));
            // What the tick of a player does: a mock connection has none.
            player.inventoryMenu.broadcastChanges();
            boolean owned = ChaptersAPI.getServerStages().contains(stage);
            ChaptersAPI.removeServerStage(player.level().getServer(), stage);
            ChaptersKubeJSBridge.clearStage(stage);
            helper.assertTrue(owned, "the shard should give the stage to the server");
            helper.succeed();
        });
    }

    /** What a script puts in a stage is read in the tick of the server. A value that throws there must not stop it. */
    @GameTest(template = "empty", batch = "chaptersbrokenscript", timeoutTicks = 100)
    public static void scriptValueThatThrows_leavesTheLastGoodStage(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ResourceLocation stage = ResourceLocation.fromNamespaceAndPath("chapters", "e2e_scripted");
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(Items.STRUCTURE_VOID);
        ChaptersKubeJSBridge.defineStage(stage, List.of(item.toString()));
        helper.runAfterDelay(3, () -> {
            Map<String, Object> containsItself = new HashMap<>(Map.of("id", "minecraft:stick"));
            containsItself.put("self", containsItself);
            ChaptersKubeJSBridge.defineStage(stage, List.of(containsItself));
            helper.runAfterDelay(3, () -> {
                boolean locked = StageManager.get().book().isLocked(ContentKind.ITEM, item, Set.of());
                List<String> told = StageManager.get().unreadableStages();
                ChaptersKubeJSBridge.clearStage(stage);
                helper.assertTrue(locked, "the stage should keep what it had locked");
                helper.assertTrue(told.size() == 1 && told.getFirst().startsWith(stage + " (keeps the definition it had)"),
                        "operators should be told, found " + told);
                helper.runAfterDelay(3, () -> {
                    helper.assertTrue(StageManager.get().unreadableStages().isEmpty(), "until the script is mended");
                    helper.succeed();
                });
            });
        });
    }
}
