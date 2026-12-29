package com.gabinx.chapters.command;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.logic.UnknownOwner;

import java.util.ArrayList;
import java.util.List;

/**
 * What the options of this server leave open. Not a problem, so it is not counted as one: the pack may want it. But whoever
 * looks for a hole should not have to read the config. The first section of {@code wiki/Limits.md} has the same list.
 */
final class OpenChoices {
    private OpenChoices() {
    }

    /** What is open, with the option that closes it. */
    static List<String> lines() {
        List<String> open = new ArrayList<>();
        add(open, ChaptersConfig.lockMachinesByOwner() && ChaptersConfig.machinesWithoutOwner() == UnknownOwner.ALLOW,
                "a machine crafts everything when nobody knows who placed it", "machinesWithoutOwner = \"NEAREST_PLAYER\"");
        add(open, !ChaptersConfig.strictLoading(),
                "the server starts with a broken stage file, a failed script or a lock that is off", "strictLoading = true");
        add(open, ChaptersConfig.lockMachinesByOwner() && ChaptersConfig.machinesWorkForLastUser(),
                "a machine also makes what the last player who used it with another stage may make", "machinesWorkForLastUser = false");
        add(open, !ChaptersConfig.lockMachinesByOwner(),
                "furnaces, Crafters and machines craft locked recipes, because lockMachinesByOwner is off", "lockMachinesByOwner = true");
        add(open, ChaptersConfig.lockMachinesByOwner() && !ChaptersConfig.lockMachinesOfOtherMods(),
                "machines of mods that Chapters does not know craft locked recipes, because lockMachinesOfOtherMods is off",
                "lockMachinesOfOtherMods = true");
        add(open, !ChaptersConfig.fakePlayersFollowOwner(), "no lock stops a machine that acts as a player", "fakePlayersFollowOwner = true");
        add(open, !ChaptersConfig.checkCarriedContainers(),
                "locked items can be carried in a shulker box, a bundle or a backpack", "checkCarriedContainers = true");
        add(open, ChaptersConfig.syncWithFtbTeams() && ChaptersConfig.keepPartyStagesOnLeave(),
                "a player leaves an FTB party with a copy of all its stages", "keepPartyStagesOnLeave = false");
        add(open, ChaptersConfig.syncWithFtbTeams() && ChaptersConfig.partyKeepsBroughtStages(),
                "an FTB party keeps the stages of a player who has left it", "partyKeepsBroughtStages = false");
        return open;
    }

    private static void add(List<String> open, boolean isOpen, String what, String closedBy) {
        if (isOpen) {
            open.add(what + " (" + closedBy + " closes it)");
        }
    }
}
