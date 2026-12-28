package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Team rules used by the FTB Teams listeners, kept free of FTB types so they can be unit tested.
 * <ul>
 *   <li>Party join: union of party + previous team + player attachment into the party</li>
 *   <li>Party leave: the personal team gets a copy of the party stages, or only those the player brought or earned</li>
 *   <li>Legacy migration: attachment → personal team only (never into a party)</li>
 * </ul>
 */
public final class StageAccounts {
    private StageAccounts() {
    }

    public static Set<ResourceLocation> mergeOnPartyJoin(
            Set<ResourceLocation> partyStages,
            Set<ResourceLocation> previousTeamStages,
            Set<ResourceLocation> attachmentStages
    ) {
        Set<ResourceLocation> merged = new LinkedHashSet<>();
        if (partyStages != null) {
            merged.addAll(partyStages);
        }
        if (previousTeamStages != null) {
            merged.addAll(previousTeamStages);
        }
        if (attachmentStages != null) {
            merged.addAll(attachmentStages);
        }
        return merged;
    }

    /**
     * @param ownStages what the player had before the party or earned in it
     * @param keepAll   whether the player leaves with every party stage. Otherwise they keep their own ones, except those
     *                  that the party has lost since
     */
    public static Set<ResourceLocation> stagesAfterPartyLeave(
            Set<ResourceLocation> partyStages, Set<ResourceLocation> ownStages, boolean keepAll) {
        Set<ResourceLocation> kept = new LinkedHashSet<>(partyStages);
        if (!keepAll) {
            kept.retainAll(ownStages);
        }
        return kept;
    }

    public static boolean shouldMigrateLegacy(boolean isPartyTeam, boolean legacyEmpty) {
        return !isPartyTeam && !legacyEmpty;
    }
}
