package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Set;
import java.util.UUID;

/** {@code /chapters add} and {@code remove} for a player who is away. The party case is in {@link TeamGameTests}. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class OfflinePlayerGameTests {
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void changesWaitForTheNextLogin(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        E2eSupport.grant(player, E2eStages.OR_A);
        String id = player.getUUID().toString();
        E2eSupport.logOut(player);

        helper.assertTrue(run(helper, "add " + id + " " + E2eStages.PLANKS) == 1, "the command should accept a player who is away");
        run(helper, "remove " + id + " " + E2eStages.OR_A);
        run(helper, "add " + id + " " + E2eStages.OR_B);
        run(helper, "remove " + id + " " + E2eStages.OR_B);
        // It requires a stage that the player lacks.
        run(helper, "add " + id + " " + E2eStages.RULES);

        ServerPlayer back = E2ePlayers.rejoin(helper, player).player();
        helper.assertValueEqual(ChaptersAPI.getStages(back), Set.of(E2eStages.PLANKS), "stages after the login");
        E2eSupport.revoke(back, E2eStages.PLANKS);
        E2eSupport.logOut(back);
        ServerPlayer again = E2ePlayers.rejoin(helper, back).player();
        helper.assertTrue(ChaptersAPI.getStages(again).isEmpty(), "a change should be made once");

        helper.assertTrue(run(helper, "add " + UUID.randomUUID() + " " + E2eStages.PLANKS) == 0, "nobody with this id was ever here");
        helper.assertTrue(run(helper, "add " + again.getGameProfile().getName() + " " + E2eStages.PLANKS) == 1
                && ChaptersAPI.hasStage(again, E2eStages.PLANKS), "a name should still find a player who is online");
        E2eSupport.revoke(again, E2eStages.PLANKS);
        // What functions and quests use.
        again.server.getCommands().performPrefixedCommand(again.createCommandSourceStack().withPermission(2).withSuppressedOutput(),
                "chapters add @s " + E2eStages.PLANKS);
        helper.assertTrue(ChaptersAPI.hasStage(again, E2eStages.PLANKS), "@s should still be the player who runs the command");
        helper.succeed();
    }

    /** @return the result of the command, 0 when it fails */
    static int run(GameTestHelper helper, String arguments) {
        MinecraftServer server = helper.getLevel().getServer();
        int[] result = {0};
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput()
                .withCallback((success, value) -> result[0] = success ? value : 0), "chapters " + arguments);
        return result[0];
    }
}
