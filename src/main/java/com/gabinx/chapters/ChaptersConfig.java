package com.gabinx.chapters;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Common config ({@code config/chapters-common.toml}).
 */
public final class ChaptersConfig {
    public static final ModConfigSpec.BooleanValue SYNC_WITH_FTB_TEAMS;
    public static final ModConfigSpec.BooleanValue LOCK_MACHINES_BY_OWNER;
    public static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("ftb");
        SYNC_WITH_FTB_TEAMS = builder
                .comment(
                        "When true (default) and FTB Teams is installed, chapter unlocks are stored on the player's",
                        "team (TEAM_STAGES) and shared with party members. When false, Chapters always uses the",
                        "per-player attachment store even if FTB Teams is present (standalone mode).",
                        "Turning it off in an existing world does not copy team stages back to the players.",
                        "FTB Library / Quests Stage Reward and Stage Task still work either way.")
                .define("syncWithFtbTeams", true);
        builder.pop();
        builder.push("machines");
        LOCK_MACHINES_BY_OWNER = builder
                .comment(
                        "When true (default), furnaces, blast furnaces, smokers and Crafters refuse a craft that is locked",
                        "for the player who placed them (or for that player's FTB team). A machine with no known owner,",
                        "such as one placed before this option existed, always crafts. When false, these blocks always craft.",
                        "One entry can opt out with the preventStationCraft flag instead.")
                .define("lockMachinesByOwner", true);
        builder.pop();
        SPEC = builder.build();
    }

    private ChaptersConfig() {
    }

    public static boolean syncWithFtbTeams() {
        return SYNC_WITH_FTB_TEAMS.get();
    }

    public static boolean lockMachinesByOwner() {
        return LOCK_MACHINES_BY_OWNER.get();
    }
}
