package com.gabinx.chapters.message;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.api.event.StageEvent;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Notices a player who is given a stage that no file and no script defines, or a loot table that asks for one. The
 * stage is stored, since the API allows it, but it opens nothing: nearly always a typo, or a quest reward written
 * {@code iron_age}, which means {@code minecraft:iron_age}. One warning in the log for each stage, and {@code /chapters problems} lists them.
 */
public final class UnknownGrants {
    /** A script that makes ids up must not fill the memory or the log. */
    private static final int MAX = 50;

    /** Stage → who first granted it or asked for it, as the end of the line. Server thread only. */
    private static final ServerState.Part<Map<ResourceLocation, String>> SOURCES = ServerState.part(LinkedHashMap::new);

    private UnknownGrants() {
    }

    /** Call it before the grant. @param source who grants the stage, as the start of a sentence */
    public static void check(String source, ResourceLocation stage) {
        note("so it opens nothing. Granted by: " + source, stage);
    }

    /** Call it when the answer is no. @param source who asks whether a player has the stage, as the start of a sentence */
    public static void checkAsked(String source, ResourceLocation stage) {
        note("so nobody has it. Asked by: " + source, stage);
    }

    private static void note(String what, ResourceLocation stage) {
        Map<ResourceLocation, String> sources = SOURCES.get();
        if (sources.size() >= MAX || sources.containsKey(stage) || isDefined(stage)) {
            return;
        }
        sources.put(stage, what);
        Chapters.LOGGER.warn("Unknown stage: {}", describe(stage, what));
    }

    /** The ways in that nobody announced: a team Stage Reward writes to the team itself, and other mods use the API. */
    static void onStageAdded(StageEvent.Added event) {
        check((event.isFromTeam() ? "A change of the FTB team of " : "Another mod, for ")
                + event.getEntity().getGameProfile().getName(), event.getStage());
    }

    /** One line for each stage that is still not defined. */
    public static List<String> lines() {
        return SOURCES.get().entrySet().stream()
                .filter(entry -> !isDefined(entry.getKey()))
                .map(entry -> describe(entry.getKey(), entry.getValue()))
                .toList();
    }

    private static boolean isDefined(ResourceLocation stage) {
        return StageManager.get().get(stage).isPresent();
    }

    private static String describe(ResourceLocation stage, String what) {
        return "'" + stage + "', which no stage file or script defines, " + what + "."
                + meant(stage).map(id -> " Did you mean '" + id + "'?").orElse("");
    }

    /** A defined stage with the same path: the namespace is what people forget. */
    public static Optional<ResourceLocation> meant(ResourceLocation unknown) {
        return StageManager.get().stageIds().stream()
                .filter(stage -> stage.getPath().equals(unknown.getPath()))
                .sorted()
                .findFirst();
    }
}
