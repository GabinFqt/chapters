package com.gabinx.chapters.event;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.hook.InstalledMods;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.Extensions;
import com.gabinx.chapters.stage.PendingChanges;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

//? if >=26 {
/*import net.minecraft.server.permissions.Permissions;
*///?}

/**
 * Locks that are off although the pack asks for them: a broken stage file or script, a hook that found no place in the game, or a
 * mod that Chapters could not connect to.
 * The server starts anyway, and a line in the log is easy to miss, so every operator reads it in chat at login. With
 * {@code strictLoading} the server refuses to start instead.
 */
public final class LoadingProblems {
    private static final int MAX_SHOWN = 5;
    private static final String STAGES_OUT_OF_REACH = "FTB Teams, which keeps the stages of the players: those of a team count"
            + " for nobody now. Nothing is lost, and no item is taken from anybody meanwhile. Use a version that Chapters supports";
    /** What each operator was last told, so that logging in again does not repeat it, {@link #openStages} aside. */
    private static final ServerState.Part<Map<UUID, List<Component>>> TOLD = ServerState.part(HashMap::new);

    /** Connections to other mods that failed. They are made once per game, so they outlive a server. */
    private static final List<String> NOT_CONNECTED = new ArrayList<>();

    /** What still works, only slower. No lock is off, so {@code strictLoading} does not count it. */
    private static final Set<String> SLOWER = new CopyOnWriteArraySet<>();

    private LoadingProblems() {
    }

    /**
     * Connects Chapters to another mod. A failure, mostly a version of that mod with other classes, must not stop the
     * game, so it is reported like a broken file.
     *
     * @param what the mod and what does not work without the connection, for the operators
     * @return whether it worked
     */
    public static boolean connect(String what, Runnable wiring) {
        try {
            wiring.run();
            return true;
        } catch (Exception | LinkageError e) {
            Chapters.LOGGER.error("Could not connect to {}", what, e);
            NOT_CONNECTED.add(what);
            return false;
        }
    }

    /** Mods in a version that Chapters does not support. Nothing here touches them, so what they need is not enforced. */
    public static void reportLeftOut(List<InstalledMods.LeftOut> mods) {
        for (InstalledMods.LeftOut mod : mods) {
            Chapters.LOGGER.error("Chapters leaves {} {} alone. {}", mod.mod(), mod.version(), mod.reason());
            NOT_CONNECTED.add(mod.mod() + " " + mod.version() + ". " + mod.reason());
        }
    }

    /** What {@link #connect} could not do, and the mods left alone. The log says why. */
    public static List<String> notConnected() {
        List<String> mods = new ArrayList<>(NOT_CONNECTED);
        if (EffectiveStages.areOutOfReach()) {
            mods.addFirst(STAGES_OUT_OF_REACH);
        }
        return mods;
    }

    /**
     * Another mod has not the insides that Chapters reads, so Chapters took a slower way that needs none.
     *
     * @return whether nobody has said so before
     */
    public static boolean worksSlower(String what) {
        return SLOWER.add(what);
    }

    /** What {@link #worksSlower} was told. On a dedicated server, never about the recipe viewers of the players. */
    public static List<String> slower() {
        return List.copyOf(SLOWER);
    }

    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        if (ChaptersConfig.strictLoading()) {
            requireNone();
        }
    }

    /**
     * Once more when the server runs, before anybody can join: the stages of scripts are only read now, on a first start
     * no operator is there to read the chat, and the error of a broken file is far up in the log by then.
     */
    public static void onServerStarted(ServerStartedEvent event) {
        if (ChaptersConfig.strictLoading()) {
            requireNone();
        }
        List<String> open = new ArrayList<>();
        StageManager.get().filesWithoutStage().forEach(file -> open.add("the stage file " + file + " is broken"));
        if (StageManager.get().mayMissScriptStages()) {
            open.add("KubeJS server scripts failed to load, and this world has never seen them work: "
                    + String.join("; ", StageManager.get().scriptErrors()));
        }
        StageManager.get().unreadableAndOpenStages().forEach(stage -> open.add("could not read " + stage));
        locksOff().forEach(lock -> open.add("not enforced: " + lock));
        notConnected().forEach(mod -> open.add("could not connect to " + mod));
        if (!open.isEmpty()) {
            Chapters.LOGGER.warn("SOME LOCKS ARE OPEN, and players can join now:\n- {}\n{}", String.join("\n- ", open),
                    "/chapters problems says why. Set strictLoading = true in chapters-common.toml to stop the server instead.");
        }
        if (EffectiveStages.areOutOfReach()) {
            Chapters.LOGGER.error("PLAYERS ARE WITHOUT THE STAGES OF THEIR TEAMS. Chapters could not connect to {}", STAGES_OUT_OF_REACH);
        }
    }

    /**
     * A broken script counts even when the world still knows its stages, as a broken file does: the pack has to be mended.
     *
     * @throws IllegalStateException when a lock is off, with what is wrong
     */
    public static void requireNone() {
        List<String> files = StageManager.get().filesWithoutStage();
        List<String> scripts = StageManager.get().scriptErrors();
        List<String> unreadable = StageManager.get().unreadableStages();
        List<String> locks = locksOff();
        if (!files.isEmpty() || !scripts.isEmpty() || !unreadable.isEmpty() || !locks.isEmpty() || !NOT_CONNECTED.isEmpty()) {
            throw new IllegalStateException("Chapters: strictLoading is on and some locks are off."
                    + " Broken stage files: " + files + ". Errors of scripts: " + scripts + ". Unreadable stages: " + unreadable
                    + ". Locks not enforced: " + locks + ". Mods not connected: " + NOT_CONNECTED + ". The log says why.");
        }
    }

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isOperator(player)) {
            List<Component> lines = lines();
            boolean isNew = !lines.equals(TOLD.get().put(player.getUUID(), lines));
            (isNew ? lines : shortened(openStages())).forEach(player::sendSystemMessage);
        }
    }

    private static boolean isOperator(ServerPlayer player) {
        //? if <26 {
        return player.hasPermissions(2) || player.level().getServer().isSingleplayerOwner(player.getGameProfile());
        //?} else {
        /*return player.hasPermissions(2)
                || player.level().getServer().isSingleplayerOwner(player.nameAndId());
        *///?}
    }

    /** Those who are online. The others read {@link #lines} when they come. */
    static void tellOperators(MinecraftServer server, Component line) {
        server.getPlayerList().getPlayers().stream().filter(LoadingProblems::isOperator)
                .forEach(player -> player.sendSystemMessage(line));
    }

    static List<Component> lines() {
        List<Component> lines = openStages();
        for (StageManager.SkippedFile skipped : StageManager.get().skippedFiles()) {
            if (skipped.keptStage()) {
                lines.add(Component.translatable("chapters.problems.file_kept", skipped.file()));
            }
        }
        List<ResourceLocation> kept = StageManager.get().keptScriptStages();
        if (!kept.isEmpty()) {
            lines.add(Component.translatable("chapters.problems.scripts_kept",
                    kept.stream().map(ResourceLocation::toString).collect(Collectors.joining(", "))));
        }
        for (String source : StageManager.get().unreadableStages()) {
            lines.add(Component.translatable("chapters.problems.source", source));
        }
        for (String lock : locksOff()) {
            lines.add(Component.translatable("chapters.problems.lock", lock));
        }
        for (String mod : notConnected()) {
            lines.add(Component.translatable("chapters.problems.integration", mod));
        }
        Map<String, UnenforcedRecipes.Open> unenforced = UnenforcedRecipes.found();
        if (!unenforced.isEmpty()) {
            lines.add(Component.translatable("chapters.problems.unenforced", UnenforcedRecipes.summary(unenforced)));
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        int refused = server == null ? 0 : PendingChanges.refused(server).size();
        if (refused > 0) {
            lines.add(Component.translatable("chapters.problems.refused_count", refused));
        }
        return shortened(lines);
    }

    /** The broken files and scripts that open locks. An operator reads them at every login: nothing else is as easy to mend. */
    private static List<Component> openStages() {
        List<Component> lines = new ArrayList<>();
        for (String file : StageManager.get().filesWithoutStage()) {
            lines.add(Component.translatable("chapters.problems.file", file));
        }
        if (StageManager.get().mayMissScriptStages()) {
            lines.add(Component.translatable("chapters.problems.scripts"));
        }
        return lines;
    }

    private static List<Component> shortened(List<Component> lines) {
        if (lines.size() <= MAX_SHOWN) {
            return lines;
        }
        List<Component> shown = new ArrayList<>(lines.subList(0, MAX_SHOWN));
        shown.add(Component.translatable("chapters.problems.more", lines.size() - MAX_SHOWN));
        return shown;
    }

    /** The hooks of Chapters that found no place, and what other mods say about theirs. */
    public static List<String> locksOff() {
        return Stream.concat(HookCheck.missingAtStartup().stream().map(HookCheck.Hook::lock), Extensions.notEnforced().stream())
                .distinct()
                .toList();
    }
}
