package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.api.event.StageEvent;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.stage.PendingChanges;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

//? if >=26 {
/*import net.minecraft.server.permissions.LevelBasedPermissionSet;
*///?}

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
        //? if <26 {
        again.server.getCommands().performPrefixedCommand(again.createCommandSourceStack().withPermission(2).withSuppressedOutput(),
                "chapters add @s " + E2eStages.PLANKS);
        //?} else {
        /*again.level().getServer().getCommands().performPrefixedCommand(again.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER).withSuppressedOutput(),
                "chapters add @s " + E2eStages.PLANKS);
        *///?}
        helper.assertTrue(ChaptersAPI.hasStage(again, E2eStages.PLANKS), "@s should still be the player who runs the command");
        helper.succeed();
    }

    /** The operator was told that the stage would be added, so a refusal at login must neither lose it nor hide it. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void refusedAtLogin_isKeptAndReported(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        MinecraftServer server = helper.getLevel().getServer();
        ServerPlayer player = E2ePlayers.join(helper).player();
        String id = player.getUUID().toString();
        E2eSupport.logOut(player);
        // It requires a stage that the player lacks.
        run(helper, "add " + id + " " + E2eStages.RULES);

        ServerPlayer back = E2ePlayers.rejoin(helper, player).player();
        helper.assertTrue(ChaptersAPI.getStages(back).isEmpty(), "the stage should wait for the one it requires");
        List<String> told = refusedTo(server, back);
        helper.assertTrue(told.size() == 1 && told.getFirst().contains(E2eStages.RULES_FIRST.toString()), "operators read " + told);
        E2eSupport.logOut(back);
        run(helper, "add " + id + " " + E2eStages.RULES_FIRST);
        ServerPlayer again = E2ePlayers.rejoin(helper, back).player();
        helper.assertValueEqual(ChaptersAPI.getStages(again), Set.of(E2eStages.RULES_FIRST, E2eStages.RULES), "once it can");
        helper.assertTrue(refusedTo(server, again).isEmpty(), "and then there is nothing to report");
        helper.succeed();
    }

    /** What an operator or another mod does to the stage afterwards counts more than the command that was refused. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void refusedAtLogin_endsWithTheNextChange(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        MinecraftServer server = helper.getLevel().getServer();
        ServerPlayer player = E2ePlayers.join(helper).player();
        String id = player.getUUID().toString();
        E2eSupport.logOut(player);
        run(helper, "add " + id + " " + E2eStages.RULES);
        ServerPlayer back = E2ePlayers.rejoin(helper, player).player();
        helper.assertTrue(run(helper, "remove " + id + " " + E2eStages.RULES) == 1, "remove should cancel it");
        helper.assertTrue(refusedTo(server, back).isEmpty(), "nothing should wait after remove");
        E2eSupport.logOut(back);

        run(helper, "add " + id + " " + E2eStages.RULES);
        ServerPlayer again = E2ePlayers.rejoin(helper, back).player();
        E2eSupport.grant(again, E2eStages.RULES_FIRST);
        E2eSupport.grant(again, E2eStages.RULES);
        E2eSupport.revoke(again, E2eStages.RULES);
        E2eSupport.logOut(again);
        ServerPlayer last = E2ePlayers.rejoin(helper, again).player();
        helper.assertFalse(ChaptersAPI.hasStage(last, E2eStages.RULES), "a stage that was given and taken should not come back");
        helper.succeed();
    }

    /** Another mod breaks on one stage. The login fails, and the next one must still make the changes that were left. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void changeThatThrows_leavesTheOthers(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        UUID id = player.getUUID();
        E2eSupport.logOut(player);
        run(helper, "add " + id + " " + E2eStages.OR_A);
        run(helper, "add " + id + " " + E2eStages.PLANKS);
        Consumer<StageEvent.Adding> broken = event -> {
            if (event.getEntity().getUUID().equals(id) && event.getStage().equals(E2eStages.OR_A)) {
                throw new IllegalStateException("broken on purpose");
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, StageEvent.Adding.class, broken);
        try {
            E2ePlayers.rejoin(helper, player);
        } catch (IllegalStateException expected) {
            // What the listener threw.
        } finally {
            NeoForge.EVENT_BUS.unregister(broken);
        }
        ServerPlayer half = helper.getLevel().getServer().getPlayerList().getPlayer(id);
        if (half != null) {
            E2eSupport.logOut(half);
        }
        ServerPlayer back = E2ePlayers.rejoin(helper, player).player();
        helper.assertTrue(ChaptersAPI.hasStage(back, E2eStages.PLANKS), "the change after the broken one should be made");
        helper.succeed();
    }

    private static List<String> refusedTo(MinecraftServer server, ServerPlayer player) {
        return PendingChanges.refused(server).stream()
                .filter(line -> line.contains(player.getGameProfile().getName()) || line.contains(player.getUUID().toString()))
                .toList();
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
