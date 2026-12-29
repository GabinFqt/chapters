package com.gabinx.chapters.compat.ftb;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.api.ChaptersExtensions;
import com.gabinx.chapters.event.LoadingProblems;
import com.gabinx.chapters.hook.InstalledMods;
import com.gabinx.chapters.stage.EffectiveStages;
import net.neoforged.fml.ModList;

/**
 * Single entry point for FTB Library / FTB Teams compatibility.
 * <p>
 * This class itself never touches any FTB types directly — it only references
 * {@link FtbLibraryHook} and {@link FtbTeamsListeners}, which are loaded
 * lazily on first invocation. Combined with {@code InstalledMods.isUsable(...)}
 * gating, that ensures the JVM never tries to resolve FTB symbols when the
 * corresponding mod is absent.
 * <p>
 * Team storage is additionally gated by {@link com.gabinx.chapters.ChaptersConfig#syncWithFtbTeams()}
 * via {@link TeamStageOwnership#isOn()}.
 */
public final class FtbCompat {
    private static final String FTB_LIBRARY = "ftblibrary";
    private static final String FTB_TEAMS = "ftbteams";

    private static boolean teamsActive;

    private FtbCompat() {
    }

    public static void bootstrap() {
        if (InstalledMods.isUsable(FTB_LIBRARY)
                && LoadingProblems.connect("FTB Library (stage rewards, tasks and barriers of FTB Quests)",
                        () -> FtbLibraryHook.installStageProvider())) {
            Chapters.LOGGER.info("Chapters: registered as FTB Library stage provider");
        }
        if (ModList.get().isLoaded(FTB_TEAMS)) {
            // An unsupported version, or one that could not be connected: the stages are still on the teams.
            EffectiveStages.outOfReachWhile(() -> !teamsActive && ChaptersConfig.syncWithFtbTeams());
        }
        if (InstalledMods.isUsable(FTB_TEAMS)
                && LoadingProblems.connect("FTB Teams (stages shared in a party)", () -> {
                    FtbTeamsListeners.register();
                    ChaptersExtensions.registerOwnership(new TeamStageOwnership());
                    teamsActive = true;
                })) {
            Chapters.LOGGER.info("Chapters: FTB Teams detected (team sync follows config syncWithFtbTeams)");
        }
    }

    public static boolean isTeamsLoaded() {
        return teamsActive;
    }
}
