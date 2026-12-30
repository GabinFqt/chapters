package com.gabinx.chapters.e2e.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static com.gabinx.chapters.e2e.client.HarnessSteps.row;

/**
 * Creates a fresh creative world and drives it through the script of the run: {@link JeiScript}, {@link EmiScript} when
 * EMI is installed, {@link ReiScript} when REI is, {@link ChemicalScript} when Mekanism is, {@link PerfScript} or {@link LargePackScript}. With a
 * server to join it runs {@link DedicatedScript} instead, without a world of its own. Writes {@code e2e-report.md}. The
 * process exits 0 only when every row passes.
 */
public final class E2eClientHarness {
    private static final String WORLD_NAME = "flags-e2e";
    /** The EMI and REI runs may have no JEI, so nothing on their way may touch {@link JeiProbes}. */
    //? if <26 {
    static final boolean EMI = ModList.get().isLoaded("emi");
    /** The REI runs may have no JEI either. */
    //?}
    static final boolean REI = ModList.get().isLoaded("roughlyenoughitems");
    private static final boolean JEI = ModList.get().isLoaded("jei");
    /** Takes the pictures of the store pages instead of testing. */
    //? if <26 {
    private static final boolean GALLERY = Boolean.getBoolean("chapters.e2e.gallery");
    //?}
    /** Times the recipe viewer on the pack of {@code generateE2eLargePack} instead of testing. */
    private static final boolean LARGE = Boolean.getBoolean("chapters.e2e.large");

    private static int bootTicks;
    private static boolean createOpened;
    private static boolean createSubmitted;
    private static boolean inWorld;
    private static boolean finished;
    private static String worldFolder = WORLD_NAME;

    private E2eClientHarness() {
    }

    static String worldFolder() {
        return worldFolder;
    }

    public static void start() {
        LogTap.install();
        NeoForge.EVENT_BUS.addListener(E2eClientHarness::onTick);
    }

    private static void onTick(ClientTickEvent.Post event) {
        if (finished) {
            return;
        }
        PerfScript.onTick();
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
        WorldTrips.dismissWinScreen(minecraft);
        if (HarnessSteps.allDone()) {
            finish();
            return;
        }
        HarnessSteps.tick(minecraft);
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
        if (createSubmitted && minecraft.player != null) {
            PerfScript.playerJoined();
        }
        if (createSubmitted
                && minecraft.player != null
                && minecraft.level != null
                && minecraft.screen == null
                && WorldTrips.viewerReady()
                && !shardVisible()) {
            LogTap.mark();
            PerfScript.locksApplied();
            inWorld = true;
            buildScript();
            return;
        }
        //? if <26 {
        int bootLimit = GALLERY || PerfScript.wanted() ? 10800 : 3600;
        //?} else {
        /*int bootLimit = PerfScript.wanted() ? 10800 : 3600;
        *///?}
        if (bootTicks > bootLimit) {
            row("0.boot", false, "timed out waiting for a world with recipe viewer locks applied");
            finish();
        }
    }

    private static boolean shardVisible() {
        //? if <26 {
        if (EMI) {
            return EmiProbes.itemVisible(Items.PRISMARINE_SHARD);
        }
        //?}
        return REI ? ReiProbes.itemVisible(Items.PRISMARINE_SHARD) : JeiProbes.itemVisible(Items.PRISMARINE_SHARD);
    }

    private static void submitWorld(CreateWorldScreen screen) {
        WorldCreationUiState ui = screen.getUiState();
        ui.setName(WORLD_NAME);
        ui.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        ui.setAllowCommands(true);
        selectFlat(ui.getNormalPresetList(), ui);
        selectFlat(ui.getAltPresetList(), ui);
        //? if <26 {
        if (GALLERY) {
            // The same bare ground in every run, with no village behind the scene.
            ui.setSeed("chapters");
            ui.setGenerateStructures(false);
        }
        //?}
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
        //? if <26 {
        if (GALLERY) {
            GalleryScript.build(EMI);
            return;
        }
        if (LARGE) {
            LargePackScript.build(EMI, REI);
            return;
        }
        if (ModList.get().isLoaded("mekanism")) {
            ChemicalScript.build(EMI);
            return;
        }
        if (EMI) {
            EmiScript.build();
        //?} else {
        /*if (LARGE) {
            LargePackScript.build(REI);
        *///?}
            return;
        }
        if (REI) {
            ReiScript.build(JEI);
            return;
        }
        if (PerfScript.wanted()) {
            PerfScript.build();
            return;
        }
        JeiScript.build();
    }

    static void finish() {
        if (finished) {
            return;
        }
        finished = true;
        Minecraft minecraft = Minecraft.getInstance();
        Path report = minecraft.gameDirectory.toPath().resolve("e2e-report.md");
        StringBuilder text = new StringBuilder();
        text.append("# Chapters e2e\n\n");
        text.append(HarnessSteps.anyFailed() ? "Result: FAIL\n\n" : "Result: PASS\n\n");
        text.append("| Id | Result | Detail |\n| --- | --- | --- |\n");
        for (String line : HarnessSteps.rows()) {
            text.append(line).append('\n');
        }
        try {
            Files.writeString(report, text.toString());
            if (PerfScript.wanted()) {
                PerfScript.write(minecraft);
            }
        } catch (Exception e) {
            System.err.println("Could not write " + report + ": " + e);
        }
        System.exit(HarnessSteps.anyFailed() ? 1 : 0);
    }
}
