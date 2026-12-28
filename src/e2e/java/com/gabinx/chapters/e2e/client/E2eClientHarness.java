package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.compat.jei.ChaptersJeiModPlugin;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.ClientStageCache;
import com.gabinx.chapters.stage.ClientStageIndices;
import com.gabinx.chapters.stage.LockResolver;
import dev.ftb.mods.ftblibrary.integration.stages.StageHelper;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Drives a fresh creative world through the JEI rows of the flags protocol, through {@link EmiScript} when EMI is
 * installed, or through {@link ChemicalScript} when Mekanism is. With a server to join it runs {@link DedicatedScript}
 * instead, without a world of its own. Writes {@code e2e-report.md}. The process exits 0 only when every row passes.
 */
public final class E2eClientHarness {
    private static final String WORLD_NAME = "flags-e2e";
    /** The EMI runs may have no JEI, so nothing on their way may touch {@link JeiProbes}. */
    private static final boolean EMI = ModList.get().isLoaded("emi");
    /** Takes the pictures of the store pages instead of testing. */
    private static final boolean GALLERY = Boolean.getBoolean("chapters.e2e.gallery");
    private static final Pattern RUNTIME_COUNT = Pattern.compile("at runtime: (\\d+)");
    private static final Pattern REFRESH_MS = Pattern.compile("(\\d+) ms");

    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<String> ROWS = new ArrayList<>();
    private static int bootTicks;
    private static int stepIndex;
    private static boolean createOpened;
    private static boolean createSubmitted;
    private static boolean inWorld;
    private static boolean failed;
    private static boolean finished;
    private static String worldFolder = WORLD_NAME;
    /** JEI runtime seen just before {@code /reload}. The next checks wait for a different instance. */
    private static IJeiRuntime runtimeBeforeReload;
    /** Quartz still in the inventory, read on the server thread. {@code -1} until the first read lands. */
    private static final AtomicInteger serverQuartzCount = new AtomicInteger(-1);
    /** Quartz item entities near the player, read on the server thread. */
    private static final AtomicInteger serverQuartzDrops = new AtomicInteger(-1);
    private static final List<String> PERF = new ArrayList<>();
    private static long bootStartNs;
    private static long perfMarkNs;
    private static long lastFrameNs;
    private static long maxFrameNs;
    private static boolean timingFrames;

    private E2eClientHarness() {
    }

    public static void start() {
        LogTap.install();
        NeoForge.EVENT_BUS.addListener(E2eClientHarness::onTick);
    }

    private static void onTick(ClientTickEvent.Post event) {
        if (finished) {
            return;
        }
        if (timingFrames) {
            long now = System.nanoTime();
            if (lastFrameNs != 0) {
                maxFrameNs = Math.max(maxFrameNs, now - lastFrameNs);
            }
            lastFrameNs = now;
        }
        try {
            tick();
        } catch (Throwable thrown) {
            row("harness", false, thrown.toString());
            finish();
        }
    }

    private static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.options.pauseOnLostFocus = false;
        if (!inWorld) {
            boot(minecraft);
            return;
        }
        // A late credits screen blocks every wait that needs no screen, including /reload.
        dismissWinScreen(minecraft);
        if (stepIndex >= STEPS.size()) {
            finish();
            return;
        }
        if (STEPS.get(stepIndex).tick(minecraft)) {
            stepIndex++;
        }
    }

    private static void boot(Minecraft minecraft) {
        bootTicks++;
        if (DedicatedScript.wanted()) {
            if (minecraft.isGameLoadFinished() && minecraft.getOverlay() == null) {
                inWorld = true;
                DedicatedScript.build();
            } else if (bootTicks > 3600) {
                row("0.boot", false, "timed out waiting for the title screen");
                finish();
            }
            return;
        }
        if (!createOpened) {
            createOpened = true;
            deleteWorld(minecraft);
            minecraft.tell(() -> CreateWorldScreen.openFresh(minecraft, null));
            return;
        }
        if (!createSubmitted && minecraft.screen instanceof CreateWorldScreen screen) {
            submitWorld(screen);
            createSubmitted = true;
            return;
        }
        if (createSubmitted && minecraft.player != null && bootStartNs == 0) {
            bootStartNs = System.nanoTime();
        }
        if (createSubmitted
                && minecraft.player != null
                && minecraft.level != null
                && minecraft.screen == null
                && viewerReady()
                && !(EMI ? EmiProbes.itemVisible(Items.PRISMARINE_SHARD) : JeiProbes.itemVisible(Items.PRISMARINE_SHARD))) {
            LogTap.mark();
            perfMarkNs = System.nanoTime();
            inWorld = true;
            buildScript();
            return;
        }
        int bootLimit = GALLERY || Boolean.getBoolean("chapters.e2e.perf") ? 10800 : 3600;
        if (bootTicks > bootLimit) {
            row("0.boot", false, "timed out waiting for a world with recipe viewer locks applied");
            finish();
        }
    }

    private static void submitWorld(CreateWorldScreen screen) {
        WorldCreationUiState ui = screen.getUiState();
        ui.setName(WORLD_NAME);
        ui.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        ui.setAllowCommands(true);
        selectFlat(ui.getNormalPresetList(), ui);
        selectFlat(ui.getAltPresetList(), ui);
        if (GALLERY) {
            // The same bare ground in every run, with no village behind the scene.
            ui.setSeed("chapters");
            ui.setGenerateStructures(false);
        }
        worldFolder = ui.getTargetFolder();
        try {
            Method onCreate = CreateWorldScreen.class.getDeclaredMethod("onCreate");
            onCreate.setAccessible(true);
            onCreate.invoke(screen);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not create the e2e world", e);
        }
    }

    private static void selectFlat(List<WorldCreationUiState.WorldTypeEntry> entries, WorldCreationUiState ui) {
        for (WorldCreationUiState.WorldTypeEntry entry : entries) {
            if (entry.preset() != null && entry.preset().is(WorldPresets.FLAT)) {
                ui.setWorldType(entry);
                return;
            }
        }
    }

    private static void deleteWorld(Minecraft minecraft) {
        Path saves = minecraft.gameDirectory.toPath().resolve("saves").resolve(WORLD_NAME);
        if (Files.exists(saves)) {
            deleteRecursively(saves);
        }
    }

    private static void deleteRecursively(Path path) {
        try {
            if (Files.isDirectory(path)) {
                try (var children = Files.list(path)) {
                    children.forEach(E2eClientHarness::deleteRecursively);
                }
            }
            Files.deleteIfExists(path);
        } catch (Exception ignored) {
            // A leftover lock is reported by world creation if it still blocks the new world.
        }
    }

    private static void buildScript() {
        if (GALLERY) {
            GalleryScript.build(EMI);
            return;
        }
        if (ModList.get().isLoaded("mekanism")) {
            ChemicalScript.build(EMI);
            return;
        }
        if (EMI) {
            EmiScript.build();
            return;
        }
        if (Boolean.getBoolean("chapters.e2e.perf")) {
            buildPerfScript();
            return;
        }
        // Items leave JEI at once, their recipes over the next ticks.
        STEPS.add(new Until("0.recipes", () -> !ChaptersJeiModPlugin.hasPendingOutputs(), 200,
                "recipes of locked content should be hidden soon after joining"));
        // Visible even while locked (hideInJei false).
        check("1A.1", () -> JeiProbes.itemVisible(Items.AMETHYST_SHARD), "amethyst shard should be visible");
        check("2A.1", () -> JeiProbes.itemVisible(Items.QUARTZ), "quartz should be visible");
        // Real server tick, not the harness settle() that posts PlayerTickEvent by hand.
        STEPS.add(minecraft -> {
            serverQuartzCount.set(-1);
            serverQuartzDrops.set(-1);
            return true;
        });
        // The world is a creative one, and no lock stops a creative player. Back to creative at 13.1.
        command("gamemode survival");
        command("give @s minecraft:quartz 16");
        STEPS.add(new Until("2A.2-real", E2eClientHarness::quartzDroppedByServerTick, 80, "the server tick should drop locked quartz"));
        check("3A.1", () -> !JeiProbes.itemVisible(Items.PRISMARINE_SHARD) && !JeiProbes.itemListed(Items.PRISMARINE_SHARD),
                "prismarine shard should be hidden");
        check("4A.3", () -> !JeiProbes.itemVisible(Items.BIRCH_PLANKS), "birch planks should be hidden");
        check("4A.4", () -> !JeiProbes.itemVisible(Items.OAK_PLANKS), "oak planks should be hidden");
        check("4A.5", () -> !JeiProbes.craftingRecipeVisible(id("birch_planks"), Items.BIRCH_PLANKS),
                "birch planks recipe should be hidden while the output is locked");
        check("4A.6", JeiProbes::otherModsRecipeStillHidden, "the oak planks recipe should be hidden by the e2e plugin");
        check("12A.1", () -> !JeiProbes.machineRecipeVisible(E2eJeiPlugin.DIAMOND_BYPRODUCT),
                "a machine recipe with a locked by-product should be hidden");
        check("12A.2", () -> JeiProbes.machineRecipeVisible(E2eJeiPlugin.FREE),
                "a machine recipe without locked outputs should be visible");
        check("2A.3", JeiProbes::quartzSmeltingVisible, "a hideInJei false item should keep its smelting recipe");
        check("5A.3", () -> !JeiProbes.spyglassRecipeVisible(), "spyglass recipe should be hidden");
        check("6A.1", () -> !JeiProbes.fluidVisible(net.minecraft.world.level.material.Fluids.LAVA)
                && !JeiProbes.itemVisible(Items.LAVA_BUCKET), "lava and lava bucket should be hidden");
        check("7A.1", () -> !JeiProbes.fluidVisible(net.minecraft.world.level.material.Fluids.WATER)
                && !JeiProbes.itemVisible(Items.WATER_BUCKET), "water and water bucket should be hidden");
        // The server does not send the hand back after a refused use: a predicted success would leave a ghost bucket.
        check("7A.2-place", () -> clientRefusesBucket(Items.WATER_BUCKET, Blocks.STONE),
                "the client should not predict that locked water is poured");
        check("7A.2-fill", () -> clientRefusesBucket(Items.BUCKET, Blocks.WATER),
                "the client should not predict that locked water is picked up");

        // The client predicts preventUse from the synced index. Creative is exempt, so check it in survival.
        command("gamemode creative");
        command("item replace entity @s weapon.mainhand with minecraft:sponge");
        settle();
        check("13.0", () -> !clientRefusesBucket(Items.WATER_BUCKET, Blocks.STONE),
                "creative should not predict a refused bucket either");
        check("13.1", () -> !heldItemUseLocked(), "creative should not predict a locked use");
        command("gamemode survival");
        settle();
        check("13.2", E2eClientHarness::heldItemUseLocked, "the client should predict that the locked item is refused");
        // What a Stage Barrier of FTB Quests asks on the client before it lets the player through.
        check("13.4", () -> !barrierOpensFor("chapters:e2e_use"), "a barrier should be closed without the stage");
        command("chapters add @s chapters:e2e_use");
        settle();
        check("13.5", () -> barrierOpensFor("chapters:e2e_use"), "a barrier should open for a player with the stage");
        check("13.3", () -> !heldItemUseLocked(), "the unlocked item should be usable on the client");
        command("chapters remove @s chapters:e2e_use");
        command("gamemode creative");
        command("item replace entity @s weapon.mainhand with minecraft:air");
        settle();

        mark();
        command("chapters add @s chapters:e2e_full_prismarine");
        settle();
        check("3B.1", () -> JeiProbes.itemVisible(Items.PRISMARINE_SHARD) && JeiProbes.itemListed(Items.PRISMARINE_SHARD),
                "prismarine should reappear without a restart");
        command("chapters remove @s chapters:e2e_full_prismarine");
        settle();
        check("3C.1", () -> !JeiProbes.itemVisible(Items.PRISMARINE_SHARD), "prismarine should hide again");

        mark();
        command("chapters add @s chapters:e2e_planks");
        settle();
        check("4B.2", () -> JeiProbes.itemVisible(Items.OAK_PLANKS) && JeiProbes.itemVisible(Items.BIRCH_PLANKS),
                "oak and birch should both be visible");
        check("4B.3", () -> JeiProbes.craftingRecipeVisible(id("birch_planks"), Items.BIRCH_PLANKS),
                "birch planks recipe should be visible once the output is unlocked");
        check("4B.4", JeiProbes::otherModsRecipeStillHidden,
                "unlocking oak planks should not reveal a recipe that another mod hid");
        expect("11D.1", lines -> countAdded(lines, "ItemStack") == 1 && addedCount(lines, "ItemStack") > 1,
                "one added ItemStack line, count greater than 1");
        mark();
        command("chapters remove @s chapters:e2e_planks");
        settle();
        expect("11D.2", lines -> countRemoved(lines, "ItemStack") == 1, "one removed ItemStack line");
        check("4C.1", () -> !JeiProbes.craftingRecipeVisible(id("birch_planks"), Items.BIRCH_PLANKS),
                "birch planks recipe should hide again");

        mark();
        command("chapters add @s chapters:e2e_water_transfer");
        settle();
        check("7B.2", () -> JeiProbes.fluidVisible(net.minecraft.world.level.material.Fluids.WATER)
                && JeiProbes.itemVisible(Items.WATER_BUCKET), "water and the bucket should be visible");
        expect("11D.3", lines -> countAdded(lines, "ItemStack") == 1 && countAdded(lines, "FluidStack") == 1,
                "one added ItemStack line and one added FluidStack line");
        mark();
        command("chapters remove @s chapters:e2e_water_transfer");
        settle();
        expect("11D.4", lines -> countRemoved(lines, "ItemStack") == 1 && countRemoved(lines, "FluidStack") == 1,
                "one removed line per type");
        check("11D.5", () -> !JeiProbes.itemVisible(Items.BIRCH_PLANKS)
                && !JeiProbes.fluidVisible(net.minecraft.world.level.material.Fluids.WATER)
                && !JeiProbes.itemVisible(Items.WATER_BUCKET), "planks, water, and the bucket should be hidden");

        mark();
        command("chapters add @s chapters:e2e_lava_no_transfer");
        settle();
        check("6B.1", () -> JeiProbes.fluidVisible(net.minecraft.world.level.material.Fluids.LAVA)
                && JeiProbes.itemVisible(Items.LAVA_BUCKET), "lava and the bucket should be visible");
        command("chapters remove @s chapters:e2e_lava_no_transfer");
        settle();
        check("6C.1", () -> !JeiProbes.fluidVisible(net.minecraft.world.level.material.Fluids.LAVA)
                && !JeiProbes.itemVisible(Items.LAVA_BUCKET), "lava and the bucket should hide again");

        mark();
        command("chapters add @s chapters:e2e_recipe_spyglass");
        settle();
        check("5B.2", JeiProbes::spyglassRecipeVisible, "spyglass recipe should be visible");
        command("chapters remove @s chapters:e2e_recipe_spyglass");
        settle();
        check("5C.1", () -> !JeiProbes.spyglassRecipeVisible(), "spyglass recipe should hide again");

        // Two stages lock the same item. Hiding it must wait until both are gone.
        check("9.1", () -> !JeiProbes.itemVisible(Items.DIAMOND)
                && !JeiProbes.craftingRecipeVisible(id("diamond"), Items.DIAMOND),
                "diamond and its recipe should be hidden with neither stage");
        command("chapters add @s chapters:e2e_or_a");
        settle();
        check("9.2", () -> JeiProbes.itemVisible(Items.DIAMOND)
                && JeiProbes.craftingRecipeVisible(id("diamond"), Items.DIAMOND),
                "owning or_a should reveal diamond");
        check("12B.1", () -> JeiProbes.machineRecipeVisible(E2eJeiPlugin.DIAMOND_BYPRODUCT),
                "unlocking the by-product should reveal the machine recipe");
        check("12B.2", () -> !JeiProbes.machineRecipeVisible(E2eJeiPlugin.TWO_LOCKED),
                "a machine recipe should stay hidden while its other output is locked");
        command("chapters add @s chapters:e2e_or_b");
        settle();
        command("chapters remove @s chapters:e2e_or_a");
        settle();
        check("9.3", () -> JeiProbes.itemVisible(Items.DIAMOND), "or_b alone should keep diamond visible");
        command("chapters remove @s chapters:e2e_or_b");
        settle();
        check("9.4", () -> !JeiProbes.itemVisible(Items.DIAMOND), "removing the last stage should hide diamond");
        check("12C.1", () -> !JeiProbes.machineRecipeVisible(E2eJeiPlugin.DIAMOND_BYPRODUCT),
                "locking the by-product again should hide the machine recipe");

        // The same recipe is held by two locks. The other unlock order, then both.
        command("chapters add @s chapters:e2e_full_prismarine");
        settle();
        check("12C.2", () -> !JeiProbes.machineRecipeVisible(E2eJeiPlugin.TWO_LOCKED),
                "prismarine alone should not reveal a recipe that also makes diamond");
        command("chapters add @s chapters:e2e_or_a");
        settle();
        check("12C.3", () -> JeiProbes.machineRecipeVisible(E2eJeiPlugin.TWO_LOCKED),
                "the recipe should be visible once both outputs are unlocked");
        command("chapters remove @s chapters:e2e_or_a");
        command("chapters remove @s chapters:e2e_full_prismarine");
        settle();

        // Respawn with the stages (11A), then without them (11B).
        command("chapters add @s chapters:e2e_full_prismarine");
        command("chapters add @s chapters:e2e_planks");
        settle();
        check("11A.1", () -> JeiProbes.itemVisible(Items.PRISMARINE_SHARD) && JeiProbes.itemVisible(Items.BIRCH_PLANKS),
                "unlocked items should be visible before dying");
        for (String respawnId : new String[] {"11A.2", "11A.8a", "11A.8b"}) {
            respawn(respawnId);
        }
        check("11A.3", () -> JeiProbes.itemVisible(Items.PRISMARINE_SHARD) && JeiProbes.itemVisible(Items.BIRCH_PLANKS),
                "unlocked items should stay visible after respawn");
        check("11A.4", () -> JeiProbes.craftingRecipeVisible(id("birch_planks"), Items.BIRCH_PLANKS),
                "birch planks recipe should be visible");
        command("gamerule keepInventory true");
        STEPS.add(new Wait(10));
        check("11A.9-rule", E2eClientHarness::keepInventoryOn, "keepInventory should be on before the kill");
        respawn("11A.9");
        check("11A.9b", () -> JeiProbes.itemVisible(Items.PRISMARINE_SHARD), "keepInventory respawn should keep JEI");
        command("gamerule keepInventory false");

        command("chapters remove @s chapters:e2e_full_prismarine");
        command("chapters remove @s chapters:e2e_planks");
        settle();
        check("11B.1", () -> !JeiProbes.itemVisible(Items.PRISMARINE_SHARD) && !JeiProbes.itemVisible(Items.BIRCH_PLANKS),
                "locks should hide the items again");
        respawn("11B.2");
        check("11B.3", () -> !JeiProbes.itemVisible(Items.PRISMARINE_SHARD) && !JeiProbes.itemVisible(Items.BIRCH_PLANKS),
                "respawn should not reveal locked items");

        // End exit uses the same server path as respawn.
        command("chapters add @s chapters:e2e_end_travel");
        command("chapters add @s chapters:e2e_full_prismarine");
        settle();
        mark();
        // forceload takes block coordinates. Chunk 0,0 is not the portal at x=100.
        command("execute in minecraft:the_end run forceload add 80 -16 112 16");
        STEPS.add(new Wait(40));
        command("execute in minecraft:the_end run fill 98 79 -2 102 79 2 minecraft:obsidian");
        command("execute in minecraft:the_end run setblock 100 80 0 minecraft:end_portal");
        STEPS.add(new Wait(10));
        command("execute in minecraft:the_end run tp @s 100.5 80.5 0.5");
        STEPS.add(new Until("11C.1", E2eClientHarness::backInOverworld, 600, "should return to the Overworld"));
        check("11C.2", () -> JeiProbes.itemVisible(Items.PRISMARINE_SHARD), "prismarine should stay visible after leaving the End");
        STEPS.add(new Wait(40));
        expect("11C.3", E2eClientHarness::noIngredientLines, "leaving the End should not touch JEI ingredients");
        command("chapters remove @s chapters:e2e_end_travel");
        command("chapters remove @s chapters:e2e_full_prismarine");
        settle();

        mark();
        reloadAndWait("11E.1");
        expect("11E.2", E2eClientHarness::reloadLogOk, "at most one removed line per type, no added lines, no count of 1");
        check("11E.3", () -> !JeiProbes.itemVisible(Items.PRISMARINE_SHARD)
                && !JeiProbes.itemListed(Items.PRISMARINE_SHARD)
                && !JeiProbes.itemVisible(Items.BIRCH_PLANKS)
                && !JeiProbes.fluidVisible(net.minecraft.world.level.material.Fluids.WATER),
                "locked items should stay hidden after reload");
        check("11E.4", () -> JeiProbes.itemVisible(Items.QUARTZ) && JeiProbes.itemVisible(Items.AMETHYST_SHARD),
                "hideInJei false items should stay visible");
        command("chapters add @s chapters:e2e_full_prismarine");
        settle();
        mark();
        reloadAndWait("11E.5a");
        check("11E.5", () -> JeiProbes.itemVisible(Items.PRISMARINE_SHARD) && JeiProbes.itemListed(Items.PRISMARINE_SHARD),
                "an owned item should stay visible across reload");
        expect("11E.5b", lines -> countAdded(lines, "ItemStack") == 0, "reload should not add ingredients");
        command("chapters remove @s chapters:e2e_full_prismarine");
        settle();

        rejoin("11F.1");
        expect("11F.2", E2eClientHarness::reloadLogOk, "rejoin should remove at most once per type and add nothing");
        check("11F.3", () -> !JeiProbes.itemVisible(Items.PRISMARINE_SHARD), "prismarine should be hidden after rejoin");

        command("chapters add @s chapters:e2e_full_prismarine");
        settle();
        command("chapters add @s chapters:e2e_planks");
        settle();
        rejoin("10.3-rejoin");
        check("10.3", () -> JeiProbes.itemVisible(Items.PRISMARINE_SHARD), "the stage should still be owned after rejoin");
        check("10.3-recipe", () -> JeiProbes.craftingRecipeVisible(id("birch_planks"), Items.BIRCH_PLANKS),
                "an owned recipe should stay visible after rejoin");
        command("chapters remove @s chapters:e2e_planks");
        settle();
        command("chapters remove @s chapters:e2e_full_prismarine");
        settle();

        mark();
        command("chapters add @s chapters:e2e_big");
        STEPS.add(new Until("11I.1", () -> JeiProbes.itemVisible(Items.WHITE_WOOL), 600, "big stage should reveal wool"));
        expect("11I.2", lines -> countAdded(lines, "ItemStack") == 1 && addedCount(lines, "ItemStack") > 1,
                "one added ItemStack line for the whole stage");
        STEPS.add(minecraft -> {
            String ms = refreshMillis(LogTap.sinceMark());
            row("11I.3", ms != null, ms == null ? "missing Recipe viewer refresh line" : "refresh " + ms + " ms");
            return true;
        });
        check("11I.4", () -> JeiProbes.itemVisible(Items.WHITE_WOOL)
                && JeiProbes.itemVisible(Items.RED_BED)
                && JeiProbes.itemVisible(Items.WHITE_BANNER), "wool, bed, and banner should be visible");
        check("11I.5", () -> JeiProbes.craftingRecipeVisible(id("red_bed"), Items.RED_BED),
                "red bed recipe should be visible");
        mark();
        command("chapters remove @s chapters:e2e_big");
        settle();
        expect("11I.6", lines -> countRemoved(lines, "ItemStack") == 1, "one removed ItemStack line");
        check("11I.6b", () -> !JeiProbes.itemVisible(Items.WHITE_WOOL) && !JeiProbes.itemVisible(Items.RED_BED),
                "wool and beds should hide again");
        STEPS.add(minecraft -> {
            String ms = refreshMillis(LogTap.sinceMark());
            row("11I.7", ms != null, ms == null ? "missing remove refresh line" : "remove " + ms + " ms");
            return true;
        });
        for (int cycle = 2; cycle <= 3; cycle++) {
            int n = cycle;
            mark();
            command("chapters add @s chapters:e2e_big");
            STEPS.add(new Until("11I.8-add-" + n, () -> JeiProbes.itemVisible(Items.WHITE_WOOL), 600, "cycle add"));
            mark();
            command("chapters remove @s chapters:e2e_big");
            STEPS.add(new Until("11I.8-remove-" + n, () -> !JeiProbes.itemVisible(Items.WHITE_WOOL), 600, "cycle remove"));
        }
        command("chapters add @s chapters:e2e_planks");
        command("chapters add @s chapters:e2e_big");
        settle();
        command("chapters remove @s chapters:e2e_big");
        settle();
        check("11I.9", () -> JeiProbes.itemVisible(Items.BIRCH_PLANKS) && !JeiProbes.itemVisible(Items.WHITE_WOOL),
                "planks stay visible when only the big stage is removed");
        ViewerTiming.build("jei", JeiProbes::itemVisible, () -> !ChaptersJeiModPlugin.hasPendingOutputs(), Items.WHITE_WOOL);
    }

    private static void buildPerfScript() {
        net.minecraft.world.item.Item bulk = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id("chapters_e2e", "perf_0"));
        perf("boot_locks_ms", (System.nanoTime() - bootStartNs) / 1_000_000.0);
        startFrames();
        command("chapters add @s chapters:e2e_perf_bulk");
        STEPS.add(new Until("perf-add", () -> JeiProbes.itemVisible(bulk), 2400, "bulk stage should reveal a perf item"));
        STEPS.add(minecraft -> {
            perf("add_visible_ms", (System.nanoTime() - perfMarkNs) / 1_000_000.0);
            perf("add_refresh_ms", refreshNumber(LogTap.sinceMark()));
            perf("add_max_frame_ms", maxFrameNs / 1_000_000.0);
            return true;
        });
        startFrames();
        command("chapters remove @s chapters:e2e_perf_bulk");
        STEPS.add(new Until("perf-remove", () -> !JeiProbes.itemVisible(bulk), 2400, "bulk stage should hide the perf item"));
        STEPS.add(minecraft -> {
            perf("remove_visible_ms", (System.nanoTime() - perfMarkNs) / 1_000_000.0);
            perf("remove_refresh_ms", refreshNumber(LogTap.sinceMark()));
            perf("remove_max_frame_ms", maxFrameNs / 1_000_000.0);
            return true;
        });
        STEPS.add(new Until("perf-remove-recipes", () -> !ChaptersJeiModPlugin.hasPendingOutputs(), 2400,
                "recipes of the bulk items should be hidden"));
        STEPS.add(minecraft -> {
            perf("remove_recipes_ms", (System.nanoTime() - perfMarkNs) / 1_000_000.0);
            perf("remove_recipes_max_frame_ms", maxFrameNs / 1_000_000.0);
            return true;
        });
        startFrames();
        reloadAndWait("perf-reload");
        STEPS.add(minecraft -> {
            perf("reload_ms", (System.nanoTime() - perfMarkNs) / 1_000_000.0);
            perf("reload_max_frame_ms", maxFrameNs / 1_000_000.0);
            return true;
        });
        startFrames();
        respawn("perf-respawn");
        STEPS.add(minecraft -> {
            perf("respawn_ms", (System.nanoTime() - perfMarkNs) / 1_000_000.0);
            perf("respawn_max_frame_ms", maxFrameNs / 1_000_000.0);
            return true;
        });
    }

    private static void startFrames() {
        STEPS.add(minecraft -> {
            perfMarkNs = System.nanoTime();
            LogTap.mark();
            lastFrameNs = 0;
            maxFrameNs = 0;
            timingFrames = true;
            return true;
        });
    }

    private static void perf(String name, double value) {
        PERF.add(name + "\t" + String.format(java.util.Locale.ROOT, "%.3f", value));
    }

    private static double refreshNumber(List<String> lines) {
        String ms = refreshMillis(lines);
        return ms == null ? -1 : Double.parseDouble(ms);
    }

    static net.minecraft.resources.ResourceLocation id(String namespace, String path) {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(namespace, path);
    }

    static net.minecraft.resources.ResourceLocation id(String path) {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("minecraft", path);
    }

    /** Sends {@code /reload} and waits until JEI has built a new runtime, then one more second. */
    private static void reloadAndWait(String id) {
        STEPS.add(minecraft -> {
            runtimeBeforeReload = ChaptersJeiModPlugin.runtimeOrNull();
            return true;
        });
        command("reload");
        STEPS.add(new Until(id, E2eClientHarness::jeiRestarted, 3600, "reload should rebuild JEI"));
        STEPS.add(new Wait(20));
    }

    private static boolean jeiRestarted() {
        IJeiRuntime runtime = ChaptersJeiModPlugin.runtimeOrNull();
        return runtime != null && runtime != runtimeBeforeReload && settledInWorld();
    }

    private static boolean quartzDroppedByServerTick() {
        Minecraft minecraft = Minecraft.getInstance();
        var server = minecraft.getSingleplayerServer();
        if (server == null || minecraft.player == null) {
            return false;
        }
        UUID uuid = minecraft.player.getUUID();
        server.submit(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null) {
                serverQuartzCount.set(-1);
                serverQuartzDrops.set(0);
                return;
            }
            serverQuartzCount.set(player.getInventory().countItem(Items.QUARTZ));
            serverQuartzDrops.set(player.level().getEntitiesOfClass(
                    net.minecraft.world.entity.item.ItemEntity.class,
                    player.getBoundingBox().inflate(8),
                    entity -> entity.getItem().is(Items.QUARTZ)).size());
        });
        // Inventory empty before the give is not a pass: a drop entity has to exist.
        return serverQuartzCount.get() == 0 && serverQuartzDrops.get() > 0;
    }

    private static boolean keepInventoryOn() {
        Minecraft minecraft = Minecraft.getInstance();
        var server = minecraft.getSingleplayerServer();
        return server != null && server.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
    }

    private static void respawn(String id) {
        mark();
        command("kill @s");
        // A kill sent during the previous respawn reports success and does not open a new death screen.
        STEPS.add(new Step() {
            private int ticks;

            @Override
            public boolean tick(Minecraft minecraft) {
                if (deathOrGone()) {
                    row(id, true, "");
                    return true;
                }
                if (ticks > 0 && ticks % 40 == 0 && minecraft.player instanceof LocalPlayer local && local.isAlive()) {
                    local.connection.sendCommand("kill @s");
                }
                if (++ticks > 1200) {
                    row(id, false, "death screen (no screen)");
                    return true;
                }
                return false;
            }
        });
        STEPS.add(minecraft -> {
            if (minecraft.player instanceof LocalPlayer local && (local.isDeadOrDying() || minecraft.screen instanceof DeathScreen)) {
                local.respawn();
            }
            return true;
        });
        STEPS.add(new Until(id + "-back", E2eClientHarness::aliveInWorld, 1200, "respawn"));
        STEPS.add(new Wait(40));
        expect(id + "-log", E2eClientHarness::noIngredientLines, "respawn should not touch JEI ingredients");
    }

    static void rejoin(String id) {
        mark();
        STEPS.add(minecraft -> {
            quitToTitle(minecraft);
            return true;
        });
        STEPS.add(new Until(id + "-title", () -> {
            Minecraft minecraft = Minecraft.getInstance();
            return minecraft.player == null && minecraft.screen instanceof TitleScreen;
        }, 600, "should reach the title screen"));
        checkForgot(id);
        STEPS.add(minecraft -> {
            minecraft.tell(() -> minecraft.createWorldOpenFlows().openWorld(worldFolder, () -> {
                row(id, false, "could not reopen " + worldFolder);
                finish();
            }));
            return true;
        });
        STEPS.add(new Until(id, E2eClientHarness::settledInWorld, 3600, "should rejoin the world"));
        check(id + "-index", () -> !ClientStageIndices.stages(ContentKind.ITEM).isEmpty(),
                "the lock index should come again with the login");
        check(id + "-no-copy", () -> !Files.exists(Minecraft.getInstance().gameDirectory.toPath().resolve("chapters/lock-index-cache")),
                "a single-player world hands the index over and should write no copy of it");
    }

    static void checkForgot(String id) {
        check(id + "-forgot", () -> ClientStageCache.snapshot().isEmpty()
                        && ClientStageIndices.stages(ContentKind.ITEM).isEmpty()
                        && ClientStageIndices.stages(ContentKind.ITEM, Restriction.USE).isEmpty()
                        && ClientStageIndices.stages(ContentKind.FLUID).isEmpty(),
                "the client should forget the stages and locks of the world it left");
    }

    static void quitToTitle(Minecraft minecraft) {
        if (minecraft.level != null) {
            minecraft.level.disconnect();
        }
        minecraft.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
        minecraft.setScreen(new TitleScreen());
    }

    private static boolean deathOrGone() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.screen instanceof DeathScreen || minecraft.player == null || minecraft.player.isDeadOrDying();
    }

    private static boolean aliveInWorld() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null
                && minecraft.player.isAlive()
                && minecraft.level != null
                && !(minecraft.screen instanceof DeathScreen);
    }

    static boolean settledInWorld() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null && minecraft.player.isAlive() && minecraft.level != null && minecraft.screen == null && viewerReady();
    }

    private static boolean viewerReady() {
        return EMI ? EmiProbes.ready() : JeiProbes.ready();
    }

    /**
     * Closing the credits screen with {@code setScreen(null)} only calls {@code removed()}.
     * {@link WinScreen#onClose()} is what sends the respawn and actually leaves the End.
     */
    private static void dismissWinScreen(Minecraft minecraft) {
        if (minecraft.screen instanceof WinScreen win && minecraft.player != null) {
            win.onClose();
        }
    }

    private static boolean backInOverworld() {
        Minecraft minecraft = Minecraft.getInstance();
        dismissWinScreen(minecraft);
        return minecraft.player != null
                && minecraft.player.isAlive()
                && minecraft.level != null
                && minecraft.level.dimension() == Level.OVERWORLD
                && minecraft.screen == null;
    }

    private static boolean heldItemUseLocked() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.getMainHandItem().is(Items.SPONGE)
                && LockResolver.isUseLocked(player, player.getMainHandItem());
    }

    /** Uses a bucket on the client alone, on a block under the player's eyes that only the client sees. */
    private static boolean barrierOpensFor(String stage) {
        return StageHelper.INSTANCE.getProvider().has(Minecraft.getInstance().player, stage);
    }

    private static boolean clientRefusesBucket(Item bucket, Block target) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        BlockPos pos = player.blockPosition();
        BlockState before = minecraft.level.getBlockState(pos);
        ItemStack held = player.getMainHandItem();
        float pitch = player.getXRot();
        try {
            minecraft.level.setBlock(pos, target.defaultBlockState(), Block.UPDATE_CLIENTS);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(bucket));
            player.setXRot(90.0F);
            return bucket.use(minecraft.level, player, InteractionHand.MAIN_HAND).getResult() == InteractionResult.FAIL;
        } finally {
            player.setXRot(pitch);
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
            minecraft.level.setBlock(pos, before, Block.UPDATE_CLIENTS);
        }
    }

    static void command(String command) {
        STEPS.add(minecraft -> {
            if (!(minecraft.player instanceof LocalPlayer local)) {
                row("command", false, "no player for /" + command);
                return true;
            }
            local.connection.sendCommand(command);
            return true;
        });
    }

    static void step(Runnable action) {
        STEPS.add(minecraft -> {
            action.run();
            return true;
        });
    }

    static void until(String id, BooleanSupplier condition, String why) {
        until(id, condition, 3600, why);
    }

    static void until(String id, BooleanSupplier condition, int ticks, String why) {
        STEPS.add(new Until(id, condition, ticks, why));
    }

    static void settle() {
        STEPS.add(new Wait(20));
    }

    static void mark() {
        STEPS.add(minecraft -> {
            LogTap.mark();
            return true;
        });
    }

    static void check(String id, BooleanSupplier ok, String why) {
        STEPS.add(minecraft -> {
            boolean pass;
            try {
                pass = ok.getAsBoolean();
            } catch (RuntimeException e) {
                row(id, false, e.toString());
                return true;
            }
            row(id, pass, pass ? "" : why);
            return true;
        });
    }

    private static void expect(String id, Predicate<List<String>> test, String why) {
        STEPS.add(minecraft -> {
            List<String> lines = LogTap.sinceMark();
            boolean pass;
            try {
                pass = test.test(lines);
            } catch (RuntimeException e) {
                row(id, false, e.toString());
                return true;
            }
            row(id, pass, pass ? "" : why + " lines=" + lines);
            return true;
        });
    }

    private static boolean noIngredientLines(List<String> lines) {
        return lines.stream().noneMatch(line -> line.contains("Ingredients are being"));
    }

    private static boolean reloadLogOk(List<String> lines) {
        return countAdded(lines, "ItemStack") == 0
                && countAdded(lines, "FluidStack") == 0
                && countRemoved(lines, "ItemStack") <= 1
                && countRemoved(lines, "FluidStack") <= 1
                && lines.stream().noneMatch(line -> line.contains("at runtime: 1 "));
    }

    private static long countAdded(List<String> lines, String type) {
        return lines.stream().filter(line -> line.contains("are being added") && line.contains(type)).count();
    }

    private static long countRemoved(List<String> lines, String type) {
        return lines.stream().filter(line -> line.contains("are being removed") && line.contains(type)).count();
    }

    private static int addedCount(List<String> lines, String type) {
        for (String line : lines) {
            if (line.contains("are being added") && line.contains(type)) {
                Matcher matcher = RUNTIME_COUNT.matcher(line);
                if (matcher.find()) {
                    return Integer.parseInt(matcher.group(1));
                }
            }
        }
        return -1;
    }

    private static String refreshMillis(List<String> lines) {
        for (String line : lines) {
            if (line.contains("Recipe viewer refresh")) {
                Matcher matcher = REFRESH_MS.matcher(line);
                if (matcher.find()) {
                    return matcher.group(1);
                }
            }
        }
        return null;
    }

    static void row(String id, boolean pass, String detail) {
        if (!pass) {
            failed = true;
        }
        ROWS.add("| " + id + " | " + (pass ? "PASS" : "FAIL") + " | " + detail.replace("|", "/") + " |");
    }

    private static void finish() {
        if (finished) {
            return;
        }
        finished = true;
        Minecraft minecraft = Minecraft.getInstance();
        Path report = minecraft.gameDirectory.toPath().resolve("e2e-report.md");
        StringBuilder text = new StringBuilder();
        text.append("# Chapters e2e\n\n");
        text.append(failed ? "Result: FAIL\n\n" : "Result: PASS\n\n");
        text.append("| Id | Result | Detail |\n| --- | --- | --- |\n");
        for (String line : ROWS) {
            text.append(line).append('\n');
        }
        try {
            Files.writeString(report, text.toString());
            if (Boolean.getBoolean("chapters.e2e.perf")) {
                Path perf = minecraft.gameDirectory.toPath().resolve("perf-client.tsv");
                Files.writeString(perf, String.join("\n", PERF) + "\n");
            }
        } catch (Exception e) {
            System.err.println("Could not write " + report + ": " + e);
        }
        System.exit(failed ? 1 : 0);
    }

    @FunctionalInterface
    private interface Step {
        boolean tick(Minecraft minecraft);
    }

    private static final class Wait implements Step {
        private int left;

        private Wait(int ticks) {
            this.left = ticks;
        }

        @Override
        public boolean tick(Minecraft minecraft) {
            return --left <= 0;
        }
    }

    private static final class Until implements Step {
        private final String id;
        private final BooleanSupplier condition;
        private int left;
        private final String why;

        private Until(String id, BooleanSupplier condition, int timeout, String why) {
            this.id = id;
            this.condition = condition;
            this.left = timeout;
            this.why = why;
        }

        @Override
        public boolean tick(Minecraft minecraft) {
            if (condition.getAsBoolean()) {
                row(id, true, "");
                return true;
            }
            if (--left <= 0) {
                String screen = minecraft.screen == null ? "no screen" : minecraft.screen.getClass().getSimpleName();
                row(id, false, why + " (" + screen + ")");
                return true;
            }
            return false;
        }
    }
}
