package com.gabinx.chapters;

import com.gabinx.chapters.logic.UnknownOwner;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Common config ({@code config/chapters-common.toml}).
 */
public final class ChaptersConfig {
    public static final ModConfigSpec.BooleanValue SYNC_WITH_FTB_TEAMS;
    public static final ModConfigSpec.BooleanValue KEEP_PARTY_STAGES_ON_LEAVE;
    public static final ModConfigSpec.BooleanValue PARTY_KEEPS_BROUGHT_STAGES;
    public static final ModConfigSpec.BooleanValue CHECK_CARRIED_CONTAINERS;
    public static final ModConfigSpec.BooleanValue LOCK_MACHINES_BY_OWNER;
    public static final ModConfigSpec.BooleanValue FAKE_PLAYERS_FOLLOW_OWNER;
    public static final ModConfigSpec.BooleanValue MACHINES_WORK_FOR_LAST_USER;
    public static final ModConfigSpec.BooleanValue LOCK_MACHINES_OF_OTHER_MODS;
    public static final ModConfigSpec.EnumValue<UnknownOwner> MACHINES_WITHOUT_OWNER;
    public static final ModConfigSpec.BooleanValue STRICT_LOADING;
    public static final ModConfigSpec.BooleanValue SHOW_STAGE_NAMES;
    public static final ModConfigSpec.BooleanValue LOCKED_TOOLTIP;
    public static final ModConfigSpec.BooleanValue LOCKED_ICON;
    public static final ModConfigSpec.BooleanValue RECIPE_SLOTS_SHOW_UNLOCKED;
    public static final ModConfigSpec.BooleanValue PLAYERS_CAN_ASK_WHY;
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
        KEEP_PARTY_STAGES_ON_LEAVE = builder
                .comment(
                        "When false (default), a player who leaves a party keeps the stages they had when they joined and",
                        "those they were given themselves in the party (a Stage Reward they claimed, a command or a script",
                        "on them). A stage given to the whole team stays with the party, like its quest progress. When",
                        "true, they leave with a copy of all its stages, so one visit to an advanced party unlocks",
                        "everything it has.")
                .define("keepPartyStagesOnLeave", false);
        PARTY_KEEPS_BROUGHT_STAGES = builder
                .comment(
                        "A party has the stages of all its members. When false (default), a stage that a player had before",
                        "they joined leaves the party with them, unless another member brought it too, the party has been given",
                        "it since, or one of its other stages requires it. When true, the party keeps it for good, so one visit",
                        "of an advanced player unlocks everything they have. Stages brought before this option existed stay.")
                .define("partyKeepsBroughtStages", false);
        builder.pop();
        builder.push("inventory");
        CHECK_CARRIED_CONTAINERS = builder
                .comment(
                        "When true (default), a locked item inside a shulker box, bundle or backpack that a player carries is",
                        "thrown out like one in the inventory. They are opened when their content changes or a screen closes,",
                        "never on every tick. The item tag chapters:unchecked_containers lists containers to leave alone,",
                        "such as a bag that opens a storage shared between players. When false, their content is free.")
                .define("checkCarriedContainers", true);
        builder.pop();
        builder.push("machines");
        LOCK_MACHINES_BY_OWNER = builder
                .comment(
                        "When true (default), furnaces, blast furnaces, smokers, brewing stands and Crafters refuse a craft that is locked",
                        "for the player who placed them (or for that player's FTB team), and so do the machines of other mods",
                        "that Chapters covers. Nobody takes a result that is locked for them out of a furnace or a machine of",
                        "Mekanism. See machinesWorkForLastUser for who else counts.",
                        "When false, all of them always craft.",
                        "One entry can opt out with the preventStationCraft flag instead.")
                .define("lockMachinesByOwner", true);
        MACHINES_WORK_FOR_LAST_USER = builder
                .comment(
                        "When true (default), a machine also works for the last player who opened its screen or put something in",
                        "by hand and had a stage it lacked. When false, only the stages of whoever placed it count.")
                .define("machinesWorkForLastUser", true);
        LOCK_MACHINES_OF_OTHER_MODS = builder
                .comment(
                        "When true (default), lockMachinesByOwner also stops machines of mods that Chapters does not know, when they",
                        "ask the game for a recipe in their own tick, as most do. The block tag chapters:unchecked_machines lists",
                        "machines to leave alone. When false, only the machines of the game, Mekanism, Create and the mods that",
                        "ask Chapters themselves are stopped.")
                .define("lockMachinesOfOtherMods", true);
        MACHINES_WITHOUT_OWNER = builder
                .comment(
                        "What a machine does when nobody knows who placed it: a schematic or a command did, or it is older than",
                        "Chapters in this world. ALLOW (default): it crafts everything. NEAREST_PLAYER: the nearest player within",
                        "64 blocks becomes its owner for good, when it is placed or when it first tries a locked craft. While",
                        "nobody is that near, it crafts everything.")
                .defineEnum("machinesWithoutOwner", UnknownOwner.ALLOW);
        FAKE_PLAYERS_FOLLOW_OWNER = builder
                .comment(
                        "Some machines act as a player who does not exist: a Deployer, a block breaker or placer. When true",
                        "(default), every lock of their owner holds for them too, when the owner is known: the player whose id",
                        "the machine uses, or whoever owns the machine it stands in, by the options above. An unknown owner means",
                        "that no lock applies. When false, no lock ever applies to such a machine.")
                .define("fakePlayersFollowOwner", true);
        builder.pop();
        builder.push("loading");
        STRICT_LOADING = builder
                .comment(
                        "When false (default), the server starts even if a stage file or a KubeJS server script is broken or a",
                        "lock could not be put in place, and tells the operators in chat when they log in. When true, it",
                        "refuses to start instead.")
                .define("strictLoading", false);
        builder.pop();
        builder.push("messages");
        SHOW_STAGE_NAMES = builder
                .comment(
                        "When true (default), the message of a refused action and the tooltip of a locked item name the stage",
                        "to get. When false, they only say that it is locked. A stage with \"hidden\": true is never named.",
                        "The server decides for its messages, each client for its tooltips.")
                .define("showStageNames", true);
        LOCKED_TOOLTIP = builder
                .comment(
                        "When true (default), the tooltip of a locked item, and Jade on a locked block, have a line that says so.",
                        "Read by the client.")
                .define("lockedTooltip", true);
        LOCKED_ICON = builder
                .comment(
                        "When true (default), a locked item has a small padlock on its icon, in slots, the hotbar and recipe",
                        "viewers that show it. Read by the client.")
                .define("lockedIcon", true);
        //? if <26 {
        RECIPE_SLOTS_SHOW_UNLOCKED = builder
                .comment(
                        "When true (default), a recipe slot of JEI, EMI or REI that accepts several items, some of them locked,",
                        "shows the one the player carries, or else turns through the unlocked ones only. Its tooltip counts them",
                        "and lists the locked ones last. Read by the client.")
                .define("recipeSlotsShowUnlocked", true);
        //?} else {
        /*RECIPE_SLOTS_SHOW_UNLOCKED = builder
                .comment(
                        "When true (default), a recipe slot of JEI or REI that accepts several items, some of them locked,",
                        "shows the one the player carries, or else turns through the unlocked ones only. Its tooltip counts them",
                        "and lists the locked ones last. Read by the client.")
                .define("recipeSlotsShowUnlocked", true);
        *///?}
        builder.pop();
        builder.push("commands");
        PLAYERS_CAN_ASK_WHY = builder
                .comment(
                        "When true, every player can run /chapters why without an argument, about the item they hold. When",
                        "false (default), only operators can. Players see the change when they join again.")
                .define("playersCanAskWhy", false);
        builder.pop();
        SPEC = builder.build();
    }

    private ChaptersConfig() {
    }

    public static boolean syncWithFtbTeams() {
        return SYNC_WITH_FTB_TEAMS.get();
    }

    public static boolean keepPartyStagesOnLeave() {
        return KEEP_PARTY_STAGES_ON_LEAVE.get();
    }

    public static boolean partyKeepsBroughtStages() {
        return PARTY_KEEPS_BROUGHT_STAGES.get();
    }

    public static boolean checkCarriedContainers() {
        return CHECK_CARRIED_CONTAINERS.get();
    }

    public static boolean strictLoading() {
        return STRICT_LOADING.get();
    }

    public static boolean showStageNames() {
        return SHOW_STAGE_NAMES.get();
    }

    public static boolean lockedTooltip() {
        return LOCKED_TOOLTIP.get();
    }

    public static boolean lockedIcon() {
        return LOCKED_ICON.get();
    }

    public static boolean recipeSlotsShowUnlocked() {
        return RECIPE_SLOTS_SHOW_UNLOCKED.get();
    }

    public static boolean playersCanAskWhy() {
        return PLAYERS_CAN_ASK_WHY.get();
    }

    public static boolean fakePlayersFollowOwner() {
        return FAKE_PLAYERS_FOLLOW_OWNER.get();
    }

    public static boolean lockMachinesByOwner() {
        return LOCK_MACHINES_BY_OWNER.get();
    }

    public static boolean machinesWorkForLastUser() {
        return MACHINES_WORK_FOR_LAST_USER.get();
    }

    public static boolean lockMachinesOfOtherMods() {
        return LOCK_MACHINES_OF_OTHER_MODS.get();
    }

    public static UnknownOwner machinesWithoutOwner() {
        return MACHINES_WITHOUT_OWNER.get();
    }
}
