package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.network.ClientboundStageIndicesPayload;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What a reload sends to players, and what the stage commands answer. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class StageLoadingGameTests {
    /** Own batch: a reload started by another test would send its own payload. */
    @GameTest(template = "empty", batch = "chaptersreloadsync", timeoutTicks = 400)
    public static void reload_syncsIndicesOnce(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined joined = E2ePlayers.join(helper);
        joined.drainPayloads();
        MinecraftServer server = joined.player().server;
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

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void commands_reportWhatChanged(GameTestHelper helper) throws CommandSyntaxException {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        helper.assertTrue(run(player, "add") == 1, "the first add should succeed");
        helper.assertTrue(run(player, "add") == 0, "adding an owned stage should fail");
        helper.assertTrue(run(player, "remove") == 1, "removing an owned stage should succeed");
        helper.assertTrue(run(player, "remove") == 0, "removing a stage the player lacks should fail");
        helper.succeed();
    }

    private static int run(ServerPlayer player, String action) throws CommandSyntaxException {
        MinecraftServer server = player.server;
        return server.getCommands().getDispatcher().execute(
                "chapters " + action + " " + player.getGameProfile().getName() + " " + E2eStages.PLANKS,
                server.createCommandSourceStack());
    }
}
