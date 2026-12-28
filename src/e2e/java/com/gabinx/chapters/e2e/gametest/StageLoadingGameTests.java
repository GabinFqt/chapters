package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.network.ClientboundStageIndicesPayload;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** What a reload sends to players, and what the stage commands answer. */
public class StageLoadingGameTests {
    /** Own batch: a reload started by another test would send its own payload. */
    public static void reload_syncsIndicesOnce(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined joined = E2ePlayers.join(helper);
        joined.drainPayloads();
        MinecraftServer server = joined.player().level().getServer();
        server.reloadResources(server.getPackRepository().getSelectedIds()).whenCompleteAsync((ignored, error) -> {
            try {
                helper.assertTrue(error == null, "reload failed: " + error);
                long sent = joined.drainPayloads().stream()
                        .filter(ClientboundStageIndicesPayload.class::isInstance)
                        .count();
                helper.assertTrue(sent == 1, "one reload should send the lock index once, sent " + sent);
                helper.succeed();
            } catch (Throwable thrown) {
                helper.fail(thrown.toString());
            }
        }, server);
    }

    public static void commands_reportWhatChanged(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        helper.assertTrue(run(player, "add") == 1, "the first add should succeed");
        helper.assertTrue(run(player, "add") == 0, "adding an owned stage should fail");
        helper.assertTrue(run(player, "remove") == 1, "removing an owned stage should succeed");
        helper.assertTrue(run(player, "remove") == 0, "removing a stage the player lacks should fail");
        helper.succeed();
    }

    private static int run(ServerPlayer player, String action) {
        MinecraftServer server = player.level().getServer();
        try {
            return server.getCommands().getDispatcher().execute(
                    "chapters " + action + " " + player.getGameProfile().name() + " " + E2eStages.PLANKS,
                    server.createCommandSourceStack());
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }
}
