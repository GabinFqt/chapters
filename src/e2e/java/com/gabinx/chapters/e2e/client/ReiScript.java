package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.hook.HookCheck;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluids;

import java.util.Locale;

import static com.gabinx.chapters.e2e.client.HarnessSteps.check;
import static com.gabinx.chapters.e2e.client.HarnessSteps.command;
import static com.gabinx.chapters.e2e.client.HarnessSteps.id;
import static com.gabinx.chapters.e2e.client.HarnessSteps.pause;
import static com.gabinx.chapters.e2e.client.HarnessSteps.settle;
import static com.gabinx.chapters.e2e.client.HarnessSteps.step;
import static com.gabinx.chapters.e2e.client.HarnessSteps.until;
import static com.gabinx.chapters.e2e.client.WorldTrips.rejoin;

/**
 * The hidden / visible rows for REI. The game rows (drops, respawn, the End) do not depend on the recipe viewer and stay
 * in the JEI script. Runs twice in CI: with REI alone, and with REI and JEI, which both draw their own list.
 */
final class ReiScript {
    /** REI's load marker before a stage change or a new load. */
    private static Object loadBefore;
    private static int spongeBefore;

    private ReiScript() {
    }

    /** @param jei whether JEI is installed too. Nothing may touch {@link JeiProbes} without it. */
    static void build(boolean jei) {
        check("rei.hooks", () -> HookCheck.missingAtStartup().isEmpty(), "missing hooks: " + HookCheck.missingAtStartup());
        check("rei.1", () -> ReiProbes.itemVisible(Items.AMETHYST_SHARD) && ReiProbes.itemVisible(Items.QUARTZ),
                "hideInJei false items should be visible");
        check("rei.2", () -> ReiProbes.recipeVisible(id("quartz"), Items.QUARTZ),
                "a hideInJei false item should keep its smelting recipe");
        check("rei.3", () -> !ReiProbes.itemVisible(Items.PRISMARINE_SHARD), "prismarine shard should be hidden");
        check("rei.4", ReiScript::planksHidden, "planks and their recipe should be hidden");
        check("rei.5", () -> !ReiProbes.recipeVisible(id("spyglass"), Items.SPYGLASS) && ReiProbes.itemVisible(Items.SPYGLASS),
                "the locked recipe id should be hidden and its item visible");
        check("rei.6", () -> !ReiProbes.fluidVisible(Fluids.WATER) && !ReiProbes.itemVisible(Items.WATER_BUCKET)
                && !ReiProbes.fluidVisible(Fluids.LAVA) && !ReiProbes.itemVisible(Items.LAVA_BUCKET),
                "locked fluids and their buckets should be hidden");
        check("rei.7", () -> ReiProbes.recipeVisible(id("prismarine"), Items.PRISMARINE),
                "a recipe that only uses a locked item should stay visible, as in JEI and EMI");
        check("rei.8", () -> !ReiProbes.potionVisible(Potions.STRENGTH) && ReiProbes.potionVisible(Potions.SWIFTNESS),
                "only the potion that the stage names should be hidden");

        SlotScript.build("rei", ReiSlot::new);

        // What the player scrolls, with the screen open while the stage comes and goes.
        step(() -> Minecraft.getInstance().setScreen(new InventoryScreen(Minecraft.getInstance().player)));
        settle();
        step(() -> ReiProbes.search("prismarine"));
        until("rei.screen.searched", () -> ReiProbes.onScreen(Items.PRISMARINE), 600, "the search should find prismarine");
        check("rei.screen.hidden", () -> !ReiProbes.onScreen(Items.PRISMARINE_SHARD), "the search should not find the locked shard");
        step(() -> loadBefore = ReiProbes.loadMarker());
        command("chapters add @s chapters:e2e_full_prismarine");
        until("rei.screen.shown", () -> ReiProbes.onScreen(Items.PRISMARINE_SHARD), 600, "the open list should show the shard");
        command("chapters remove @s chapters:e2e_full_prismarine");
        until("rei.screen.relocked", () -> !ReiProbes.onScreen(Items.PRISMARINE_SHARD) && ReiProbes.onScreen(Items.PRISMARINE), 600,
                "the open list should lose the shard");
        step(() -> {
            ReiProbes.search("");
            Minecraft.getInstance().setScreen(null);
        });
        settle();

        command("chapters add @s chapters:e2e_full_prismarine");
        settle();
        check("rei.add.1", () -> ReiProbes.itemVisible(Items.PRISMARINE_SHARD), "prismarine should reappear without a restart");
        command("chapters add @s chapters:e2e_planks");
        settle();
        check("rei.add.2", ReiScript::planksVisible, "planks and their recipe should be visible");
        check("rei.add.order", () -> ReiProbes.position(Items.OAK_PLANKS) < ReiProbes.position(Items.SPYGLASS)
                && ReiProbes.position(Items.OAK_PLANKS) > ReiProbes.position(Items.STONE), "planks should be back in their place");
        command("chapters add @s chapters:e2e_water_transfer");
        settle();
        check("rei.add.3", () -> ReiProbes.fluidVisible(Fluids.WATER) && ReiProbes.itemVisible(Items.WATER_BUCKET),
                "water and its bucket should be visible");
        command("chapters add @s chapters:e2e_recipe_spyglass");
        settle();
        check("rei.add.4", () -> ReiProbes.recipeVisible(id("spyglass"), Items.SPYGLASS), "the spyglass recipe should be visible");
        if (jei) {
            check("rei.jei.add", () -> JeiProbes.itemVisible(Items.BIRCH_PLANKS) && JeiProbes.fluidVisible(Fluids.WATER),
                    "JEI should show the same content");
        }

        command("chapters remove @s chapters:e2e_recipe_spyglass");
        command("chapters remove @s chapters:e2e_water_transfer");
        command("chapters remove @s chapters:e2e_planks");
        settle();
        check("rei.remove.1", ReiScript::planksHidden, "planks should hide again");
        check("rei.remove.2", () -> !ReiProbes.fluidVisible(Fluids.WATER) && !ReiProbes.itemVisible(Items.WATER_BUCKET)
                && !ReiProbes.recipeVisible(id("spyglass"), Items.SPYGLASS), "water and the spyglass recipe should hide again");
        check("rei.no-reload", () -> ReiProbes.loadMarker() == loadBefore, "a stage change should not reload REI");
        if (jei) {
            check("rei.jei.remove", () -> !JeiProbes.itemVisible(Items.BIRCH_PLANKS) && !JeiProbes.fluidVisible(Fluids.WATER),
                    "JEI should hide the same content");
        }

        // REI makes its lists again here: the locks must come back, and the owned stage must still count.
        command("reload");
        untilLoadedAgain("rei.reload");
        check("rei.reload.1", () -> ReiProbes.itemVisible(Items.PRISMARINE_SHARD), "an owned item should stay visible");
        check("rei.reload.2", ReiScript::planksHidden, "locked planks should stay hidden");
        rejoin("rei.rejoin");
        // REI keeps its lists when it made them a few seconds ago. Time for it to start, if it makes them again.
        pause(100);
        until("rei.rejoin.loaded", ReiProbes::ready, "REI should be done");
        settle();
        check("rei.rejoin.1", () -> ReiProbes.itemVisible(Items.PRISMARINE_SHARD), "an owned item should stay visible");
        check("rei.rejoin.2", ReiScript::planksHidden, "locked planks should stay hidden");
        command("chapters add @s chapters:e2e_planks");
        settle();
        check("rei.rejoin.3", ReiScript::planksVisible, "a stage gained after the second login should show its content");
        command("chapters remove @s chapters:e2e_planks");
        settle();

        if (!jei) {
            // The two together would be timed as one.
            step(() -> spongeBefore = ReiProbes.position(Items.SPONGE));
            ViewerTiming.build("rei", ReiProbes::itemVisible, ReiProbes::ready, Items.BIRCH_PLANKS);
            check("timing.rei.order", () -> ReiProbes.position(Items.SPONGE) == spongeBefore,
                    "the list should have its old order after everything was hidden and shown");
            step(() -> ViewerTiming.report("timing.rei.list", String.format(Locale.ROOT,
                    "%.1f ms to change the list for the real locks", LogTap.lastWork("REI matches the locks").workNanos() / 1e6)));
        }
    }

    private static boolean planksVisible() {
        return ReiProbes.itemVisible(Items.OAK_PLANKS)
                && ReiProbes.itemVisible(Items.BIRCH_PLANKS)
                && ReiProbes.recipeVisible(id("birch_planks"), Items.BIRCH_PLANKS)
                && ReiProbes.onCraftingTablePage(id("birch_planks"));
    }

    private static boolean planksHidden() {
        return !ReiProbes.itemVisible(Items.OAK_PLANKS)
                && !ReiProbes.itemVisible(Items.BIRCH_PLANKS)
                && !ReiProbes.recipeVisible(id("birch_planks"), Items.BIRCH_PLANKS)
                && !ReiProbes.onCraftingTablePage(id("birch_planks"));
    }

    private static void untilLoadedAgain(String row) {
        until(row, () -> ReiProbes.ready() && ReiProbes.loadMarker() != loadBefore, "REI should load again");
        settle();
    }
}
