package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.compat.emi.ChaptersEmiView;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;

import static com.gabinx.chapters.e2e.client.E2eClientHarness.check;
import static com.gabinx.chapters.e2e.client.E2eClientHarness.command;
import static com.gabinx.chapters.e2e.client.E2eClientHarness.id;
import static com.gabinx.chapters.e2e.client.E2eClientHarness.rejoin;
import static com.gabinx.chapters.e2e.client.E2eClientHarness.settle;
import static com.gabinx.chapters.e2e.client.E2eClientHarness.step;
import static com.gabinx.chapters.e2e.client.E2eClientHarness.until;

/**
 * The hidden / visible rows for EMI. The game rows (drops, respawn, the End) do not depend on the recipe viewer and
 * stay in the JEI script. Runs twice in CI: with EMI alone, and with EMI and JEI.
 */
final class EmiScript {
    /** EMI's load marker before a stage change or a {@code /reload}. */
    private static Object loadBefore;

    private EmiScript() {
    }

    static void build() {
        check("emi.1", () -> EmiProbes.itemVisible(Items.AMETHYST_SHARD) && EmiProbes.itemVisible(Items.QUARTZ),
                "hideInJei false items should be visible");
        check("emi.2", () -> EmiProbes.recipeVisible(id("quartz"), Items.QUARTZ),
                "a hideInJei false item should keep its smelting recipe");
        check("emi.3", () -> !EmiProbes.itemVisible(Items.PRISMARINE_SHARD) && !EmiProbes.itemListed(Items.PRISMARINE_SHARD),
                "prismarine shard should be hidden");
        check("emi.4", EmiScript::planksHidden, "planks and their recipe should be hidden");
        check("emi.5", () -> !EmiProbes.recipeVisible(id("spyglass"), Items.SPYGLASS) && EmiProbes.itemVisible(Items.SPYGLASS),
                "the locked recipe id should be hidden and its item visible");
        check("emi.6", () -> !EmiProbes.fluidVisible(Fluids.WATER) && !EmiProbes.itemVisible(Items.WATER_BUCKET)
                && !EmiProbes.fluidVisible(Fluids.LAVA) && !EmiProbes.itemVisible(Items.LAVA_BUCKET),
                "locked fluids and their buckets should be hidden");

        markLoad();
        command("chapters add @s chapters:e2e_full_prismarine");
        settle();
        check("emi.add.1", () -> EmiProbes.itemVisible(Items.PRISMARINE_SHARD) && EmiProbes.itemListed(Items.PRISMARINE_SHARD),
                "prismarine should reappear without a restart");
        command("chapters add @s chapters:e2e_planks");
        settle();
        check("emi.add.2", EmiScript::planksVisible, "planks and their recipe should be visible");
        command("chapters add @s chapters:e2e_water_transfer");
        settle();
        check("emi.add.3", () -> EmiProbes.fluidVisible(Fluids.WATER) && EmiProbes.itemVisible(Items.WATER_BUCKET),
                "water and its bucket should be visible");
        command("chapters add @s chapters:e2e_recipe_spyglass");
        settle();
        check("emi.add.4", () -> EmiProbes.recipeVisible(id("spyglass"), Items.SPYGLASS), "the spyglass recipe should be visible");

        command("chapters remove @s chapters:e2e_recipe_spyglass");
        command("chapters remove @s chapters:e2e_water_transfer");
        command("chapters remove @s chapters:e2e_planks");
        settle();
        check("emi.remove.1", EmiScript::planksHidden, "planks should hide again");
        check("emi.remove.2", () -> !EmiProbes.fluidVisible(Fluids.WATER) && !EmiProbes.itemVisible(Items.WATER_BUCKET)
                && !EmiProbes.recipeVisible(id("spyglass"), Items.SPYGLASS), "water and the spyglass recipe should hide again");
        check("emi.no-reload", () -> EmiProbes.loadMarker() == loadBefore, "a stage change should not reload EMI");

        // EMI rebuilds its lists here: the filter must come back, and the owned stage must still count.
        command("reload");
        untilLoadedAgain("emi.reload");
        check("emi.reload.1", () -> EmiProbes.itemVisible(Items.PRISMARINE_SHARD), "an owned item should stay visible");
        check("emi.reload.2", EmiScript::planksHidden, "locked planks should stay hidden");
        rejoin("emi.rejoin");
        settle();
        check("emi.rejoin.1", () -> EmiProbes.itemVisible(Items.PRISMARINE_SHARD), "an owned item should stay visible");
        check("emi.rejoin.2", EmiScript::planksHidden, "locked planks should stay hidden");
        ViewerTiming.build("emi", EmiProbes::itemVisible, EmiProbes::ready, Items.BIRCH_PLANKS);

        // The way back when EMI's fields change: EMI's own plugin API and one reload per change.
        markLoad();
        step(ChaptersEmiView::useFullReload);
        untilLoadedAgain("emi.full");
        check("emi.full.1", () -> EmiProbes.itemVisible(Items.PRISMARINE_SHARD) && planksHidden(), "same content as before");
        markLoad();
        command("chapters add @s chapters:e2e_planks");
        untilLoadedAgain("emi.full.add");
        check("emi.full.2", EmiScript::planksVisible, "planks should be visible after the reload");
        markLoad();
        command("chapters remove @s chapters:e2e_planks");
        untilLoadedAgain("emi.full.remove");
        check("emi.full.3", EmiScript::planksHidden, "planks should be hidden after the reload");
    }

    private static boolean planksVisible() {
        return EmiProbes.itemVisible(Items.OAK_PLANKS)
                && EmiProbes.itemVisible(Items.BIRCH_PLANKS)
                && EmiProbes.recipeVisible(id("birch_planks"), Items.BIRCH_PLANKS)
                && EmiProbes.onCraftingTablePage(id("birch_planks"));
    }

    private static boolean planksHidden() {
        return !EmiProbes.itemVisible(Items.OAK_PLANKS)
                && !EmiProbes.itemVisible(Items.BIRCH_PLANKS)
                && !EmiProbes.recipeVisible(id("birch_planks"), Items.BIRCH_PLANKS)
                && !EmiProbes.onCraftingTablePage(id("birch_planks"));
    }

    private static void markLoad() {
        step(() -> loadBefore = EmiProbes.loadMarker());
    }

    private static void untilLoadedAgain(String row) {
        until(row, () -> EmiProbes.ready() && EmiProbes.loadMarker() != loadBefore, "EMI should load again");
        settle();
    }
}
