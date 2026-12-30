package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.ClientStageCache;
import com.gabinx.chapters.stage.ClientStageIndices;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import java.nio.file.Files;

import static com.gabinx.chapters.e2e.client.HarnessSteps.add;
import static com.gabinx.chapters.e2e.client.HarnessSteps.check;
import static com.gabinx.chapters.e2e.client.HarnessSteps.command;
import static com.gabinx.chapters.e2e.client.HarnessSteps.expect;
import static com.gabinx.chapters.e2e.client.HarnessSteps.mark;
import static com.gabinx.chapters.e2e.client.HarnessSteps.pause;
import static com.gabinx.chapters.e2e.client.HarnessSteps.row;
import static com.gabinx.chapters.e2e.client.HarnessSteps.until;

/** The ways out of a world and back in: death, {@code /reload}, the End credits, and leaving for the title screen. */
final class WorldTrips {
    /** JEI runtime seen just before {@code /reload}. The next checks wait for a different instance. */
    private static IJeiRuntime runtimeBeforeReload;

    private WorldTrips() {
    }

    /** Sends {@code /reload} and waits until JEI has built a new runtime, then one more second. */
    static void reloadAndWait(String id) {
        add(minecraft -> {
            runtimeBeforeReload = E2eJeiPlugin.runtime();
            return true;
        });
        command("reload");
        until(id, WorldTrips::jeiRestarted, 3600, "reload should rebuild JEI");
        pause(20);
    }

    private static boolean jeiRestarted() {
        IJeiRuntime runtime = E2eJeiPlugin.runtime();
        return runtime != null && runtime != runtimeBeforeReload && settledInWorld();
    }

    static void respawn(String id) {
        mark();
        command("kill @s");
        // A kill sent during the previous respawn reports success and does not open a new death screen.
        add(new HarnessSteps.Step() {
            private int ticks;

            @Override
            public boolean tick(Minecraft minecraft) {
                if (deathOrGone()) {
                    row(id, true, "");
                    return true;
                }
                if (ticks > 0 && ticks % 40 == 0 && minecraft.player instanceof LocalPlayer local && local.isAlive()) {
                    local.connection.sendCommand("kill @s");
                }
                if (++ticks > 1200) {
                    row(id, false, "death screen (no screen)");
                    return true;
                }
                return false;
            }
        });
        add(minecraft -> {
            if (minecraft.player instanceof LocalPlayer local && (local.isDeadOrDying() || minecraft.screen instanceof DeathScreen)) {
                local.respawn();
            }
            return true;
        });
        until(id + "-back", WorldTrips::aliveInWorld, 1200, "respawn");
        pause(40);
        expect(id + "-log", ViewerLog::noIngredientLines, "respawn should not touch JEI ingredients");
    }

    static void rejoin(String id) {
        mark();
        add(minecraft -> {
            quitToTitle(minecraft);
            return true;
        });
        until(id + "-title", () -> {
            Minecraft minecraft = Minecraft.getInstance();
            return minecraft.player == null && minecraft.screen instanceof TitleScreen;
        }, 600, "should reach the title screen");
        checkForgot(id);
        add(minecraft -> {
            minecraft.tell(() -> minecraft.createWorldOpenFlows().openWorld(E2eClientHarness.worldFolder(), () -> {
                row(id, false, "could not reopen " + E2eClientHarness.worldFolder());
                E2eClientHarness.finish();
            }));
            return true;
        });
        until(id, WorldTrips::settledInWorld, 3600, "should rejoin the world");
        check(id + "-index", () -> !ClientStageIndices.stages(ContentKind.ITEM).isEmpty(),
                "the lock index should come again with the login");
        check(id + "-no-copy", () -> !Files.exists(Minecraft.getInstance().gameDirectory.toPath().resolve("chapters/lock-index-cache")),
                "a single-player world hands the index over and should write no copy of it");
    }

    static void checkForgot(String id) {
        check(id + "-forgot", () -> ClientStageCache.snapshot().isEmpty()
                        && ClientStageIndices.stages(ContentKind.ITEM).isEmpty()
                        && ClientStageIndices.stages(ContentKind.ITEM, Restriction.USE).isEmpty()
                        && ClientStageIndices.stages(ContentKind.FLUID).isEmpty(),
                "the client should forget the stages and locks of the world it left");
    }

    static void quitToTitle(Minecraft minecraft) {
        if (minecraft.level != null) {
            //? if <26 {
            minecraft.level.disconnect();
        }
        minecraft.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
            //?} else {
            /*minecraft.level.disconnect(Component.translatable("menu.savingLevel"));
        }
        minecraft.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")), false);
            *///?}
        minecraft.setScreen(new TitleScreen());
    }

    private static boolean deathOrGone() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.screen instanceof DeathScreen || minecraft.player == null || minecraft.player.isDeadOrDying();
    }

    private static boolean aliveInWorld() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null
                && minecraft.player.isAlive()
                && minecraft.level != null
                && !(minecraft.screen instanceof DeathScreen);
    }

    static boolean settledInWorld() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null && minecraft.player.isAlive() && minecraft.level != null && minecraft.screen == null && viewerReady();
    }

    static boolean viewerReady() {
        //? if <26 {
        if (E2eClientHarness.EMI) {
            return EmiProbes.ready();
        }
        //?}
        return E2eClientHarness.REI ? ReiProbes.ready() : JeiProbes.ready();
    }

    /**
     * Closing the credits screen with {@code setScreen(null)} only calls {@code removed()}.
     * {@link WinScreen#onClose()} is what sends the respawn and actually leaves the End.
     */
    static void dismissWinScreen(Minecraft minecraft) {
        if (minecraft.screen instanceof WinScreen win && minecraft.player != null) {
            win.onClose();
        }
    }

    static boolean backInOverworld() {
        Minecraft minecraft = Minecraft.getInstance();
        dismissWinScreen(minecraft);
        return minecraft.player != null
                && minecraft.player.isAlive()
                && minecraft.level != null
                && minecraft.level.dimension() == Level.OVERWORLD
                && minecraft.screen == null;
    }
}
