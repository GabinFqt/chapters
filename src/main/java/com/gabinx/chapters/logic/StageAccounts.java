package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Team rules used by the FTB Teams listeners, kept free of FTB types so they can be unit tested.
 * <ul>
 *   <li>Party join: union of party + previous team + player attachment into the party</li>
 *   <li>What leaves the party again: {@link BroughtStages}</li>
 *   <li>Party leave: the personal team gets a copy of the party stages, or only those the player brought or earned</li>
 *   <li>A write of another mod: refused for a stage whose required stages are not all there</li>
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

    /**
     * The {@code requires} rule for stages that somebody wrote straight into a team: what must go again. Stages that
     * arrive together may require each other. One that the team already had stays, whatever it requires.
     *
     * @param requires the stages that a stage requires
     * @return refused stage → what it lacks
     */
    public static Map<ResourceLocation, Set<ResourceLocation>> refusedOnTeam(
            Set<ResourceLocation> before,
            Set<ResourceLocation> now,
            Function<ResourceLocation, Set<ResourceLocation>> requires) {
        Map<ResourceLocation, Set<ResourceLocation>> refused = new LinkedHashMap<>();
        Set<ResourceLocation> kept = new LinkedHashSet<>(now);
        boolean changed = true;
        // Again after each refusal: another new stage may require the one that is gone.
        while (changed) {
            changed = false;
            for (ResourceLocation stage : now) {
                if (before.contains(stage) || !kept.contains(stage)) {
                    continue;
                }
                Set<ResourceLocation> missing = new LinkedHashSet<>(requires.apply(stage));
                missing.removeAll(kept);
                if (!missing.isEmpty()) {
                    kept.remove(stage);
                    refused.put(stage, missing);
                    changed = true;
                }
            }
        }
        return refused;
    }

    public static boolean shouldMigrateLegacy(boolean isPartyTeam, boolean legacyEmpty) {
        return !isPartyTeam && !legacyEmpty;
    }
}
