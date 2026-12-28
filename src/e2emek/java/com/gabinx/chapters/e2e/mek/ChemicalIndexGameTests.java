package com.gabinx.chapters.e2e.mek;

import com.gabinx.chapters.compat.kubejs.ChaptersKubeJSBridge;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.network.ClientboundStageIndicesPayload;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.gabinx.chapters.e2e.mek.MekFixtures.DIRTY_STAGE;
import static com.gabinx.chapters.e2e.mek.MekFixtures.HYDROGEN_STAGE;
import static com.gabinx.chapters.e2e.mek.MekFixtures.WHOLE_MOD_STAGE;
import static com.gabinx.chapters.e2e.mek.MekFixtures.mekanism;

/** From the stage files to the lock index, and from there to the client, with Mekanism's real registry. */
@GameTestHolder("chapters_mek")
@PrefixGameTestTemplate(false)
public class ChemicalIndexGameTests {
    /** No injector is required, so this is what tells that a Mekanism update has moved one of the methods we hook. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void everyMekanismHookFoundItsPlace(GameTestHelper helper) {
        helper.assertTrue(HookCheck.missingAtStartup().isEmpty(), "missing hooks: " + HookCheck.missingAtStartup());
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void index_expandsIdTagAndMod(GameTestHelper helper) {
        Map<ResourceLocation, Set<ResourceLocation>> index = StageManager.get().book().index().stages(ContentKind.CHEMICAL);
        helper.assertValueEqual(index.get(mekanism("hydrogen")), Set.of(HYDROGEN_STAGE, WHOLE_MOD_STAGE), "stages of hydrogen");
        helper.assertValueEqual(index.get(mekanism("dirty_iron")), Set.of(DIRTY_STAGE, WHOLE_MOD_STAGE), "stages of dirty iron");
        helper.assertValueEqual(index.get(mekanism("oxygen")), Set.of(WHOLE_MOD_STAGE), "stages of oxygen");
        helper.assertFalse(index.containsKey(mekanism("empty")), "the empty chemical should never be locked");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void payload_carriesChemicals(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ClientboundStageIndicesPayload payload = E2ePlayers.join(helper).drainPayloads().stream()
                .filter(ClientboundStageIndicesPayload.class::isInstance)
                .map(ClientboundStageIndicesPayload.class::cast)
                .findFirst()
                .orElseThrow();
        helper.assertValueEqual(payload.index().stages(ContentKind.CHEMICAL).get(mekanism("hydrogen")),
                Set.of(HYDROGEN_STAGE, WHOLE_MOD_STAGE), "stages sent for hydrogen");
        helper.assertTrue(payload.index().stages(ContentKind.CHEMICAL).containsKey(mekanism("oxygen")), "oxygen should be sent as locked");
        helper.assertTrue(payload.index().stages(ContentKind.CHEMICAL, Restriction.JEI).containsKey(mekanism("hydrogen")), "hydrogen should be sent as hidden");
        helper.assertFalse(payload.index().stages(ContentKind.CHEMICAL, Restriction.JEI).containsKey(mekanism("oxygen")), "oxygen has hideInJei off");
        helper.succeed();
    }

    /** The {@code chemical:} prefix only exists in scripts. Its own batch: the stage is there for every player. */
    @GameTest(template = "empty", batch = "chapters_mek_script", timeoutTicks = 40)
    public static void script_chemicalPrefixLocks(GameTestHelper helper) {
        ResourceLocation stage = MekFixtures.id("script");
        ChaptersKubeJSBridge.defineStage(stage, List.of("chemical:mekanism:steam", "chemical:#mekanism:clean"));
        helper.runAfterDelay(2, () -> {
            Map<ResourceLocation, Set<ResourceLocation>> index = StageManager.get().book().index().stages(ContentKind.CHEMICAL);
            ChaptersKubeJSBridge.clearStage(stage);
            helper.assertTrue(index.get(mekanism("steam")).contains(stage), "chemical:<id> should lock steam");
            helper.assertTrue(index.get(mekanism("clean_iron")).contains(stage), "chemical:#<tag> should lock clean iron");
            helper.assertFalse(index.get(mekanism("oxygen")).contains(stage), "oxygen is not in this stage");
            helper.succeed();
        });
    }
}
