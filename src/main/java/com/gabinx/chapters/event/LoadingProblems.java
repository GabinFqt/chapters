package com.gabinx.chapters.event;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Locks that are off although the pack asks for them: a broken stage file, or a hook that found no place in the game.
 * The server starts anyway, and a line in the log is easy to miss, so every operator reads it in chat at login. With
 * {@code strictLoading} the server refuses to start instead.
 */
public final class LoadingProblems {
    private static final int MAX_SHOWN = 5;
    /** What each operator was last told, so that logging in again does not repeat it. */
    private static final ServerState.Part<Map<UUID, List<Component>>> TOLD = ServerState.part(HashMap::new);

    private LoadingProblems() {
    }

    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        if (ChaptersConfig.strictLoading()) {
            requireNone();
        }
    }

    /** @throws IllegalStateException when a lock is off, with what is wrong */
    public static void requireNone() {
        List<String> files = StageManager.get().filesWithoutStage();
        List<String> locks = locksOff();
        if (!files.isEmpty() || !locks.isEmpty()) {
            throw new IllegalStateException("Chapters: strictLoading is on and some locks are off."
                    + " Broken stage files: " + files + ". Locks not enforced: " + locks + ". The log says why.");
        }
    }

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && (player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) || player.level().getServer().isSingleplayerOwner(player.nameAndId()))) {
            List<Component> lines = lines();
            if (!lines.isEmpty() && !lines.equals(TOLD.get().put(player.getUUID(), lines))) {
                lines.forEach(player::sendSystemMessage);
            }
        }
    }

    private static List<Component> lines() {
        List<Component> lines = new ArrayList<>();
        for (String file : StageManager.get().filesWithoutStage()) {
            lines.add(Component.translatable("chapters.problems.file", file));
        }
        for (String lock : locksOff()) {
            lines.add(Component.translatable("chapters.problems.lock", lock));
        }
        if (lines.size() <= MAX_SHOWN) {
            return lines;
        }
        List<Component> shown = new ArrayList<>(lines.subList(0, MAX_SHOWN));
        shown.add(Component.translatable("chapters.problems.more", lines.size() - MAX_SHOWN));
        return shown;
    }

    private static List<String> locksOff() {
        return HookCheck.missingAtStartup().stream().map(HookCheck.Hook::lock).distinct().toList();
    }
}
