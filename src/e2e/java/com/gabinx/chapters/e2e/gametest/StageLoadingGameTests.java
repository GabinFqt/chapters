package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.network.ClientboundStageIndicesPayload;
import com.gabinx.chapters.stage.StageManager;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.apache.commons.io.FileUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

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

    /** Own batch, for the same reason. A typo saved on a live server must not open what the file locked. */
    @GameTest(template = "empty", batch = "chaptersbrokenfile", timeoutTicks = 1200)
    public static void brokenFile_keepsItsStageOnReload(GameTestHelper helper) throws IOException {
        E2eSupport.prepare(helper);
        MinecraftServer server = helper.getLevel().getServer();
        Path pack = server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("chapters_e2e_broken");
        Path stages = pack.resolve("data/chapters/chapters/stages");
        try {
            Files.createDirectories(stages);
            Files.writeString(pack.resolve("pack.mcmeta"),
                    "{\"pack\": {\"description\": \"Chapters e2e\", \"pack_format\": 48}}");
            for (String name : List.of("e2e_bad_syntax", "e2e_bad_shape", "e2e_deleted")) {
                Files.writeString(stages.resolve(name + ".json"), "{\"items\": [\"minecraft:barrier\"]}");
            }
            reload(server, true);
            helper.assertTrue(
                    stagesOfBarrier().containsAll(Set.of(id("e2e_bad_syntax"), id("e2e_bad_shape"), id("e2e_deleted"))),
                    "the three stages should load");

            Files.writeString(stages.resolve("e2e_bad_syntax.json"), "{\"items\": [");
            Files.writeString(stages.resolve("e2e_bad_shape.json"), "{\"items\": \"minecraft:barrier\"}");
            Files.delete(stages.resolve("e2e_deleted.json"));
            // Twice: the kept definition must survive the next reload too.
            reload(server, true);
            reload(server, true);
            helper.assertTrue(
                    stagesOfBarrier().equals(Set.of(id("e2e_bad_syntax"), id("e2e_bad_shape"))),
                    "broken files should keep their stage and a deleted file should not, found " + stagesOfBarrier());
        } finally {
            FileUtils.deleteDirectory(pack.toFile());
            reload(server, false);
        }
        helper.assertTrue(stagesOfBarrier().isEmpty(), "the stages should go with the datapack");
        helper.succeed();
    }

    /** Ends before it returns: on the server thread, the game waits for the reload. */
    private static void reload(MinecraftServer server, boolean withPack) {
        server.getPackRepository().reload();
        Set<String> selected = new LinkedHashSet<>(server.getPackRepository().getSelectedIds());
        if (withPack) {
            selected.add("file/chapters_e2e_broken");
        }
        server.reloadResources(selected).join();
    }

    private static Set<ResourceLocation> stagesOfBarrier() {
        return StageManager.get().itemStagesIndexView().getOrDefault(BuiltInRegistries.ITEM.getKey(Items.BARRIER), Set.of());
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("chapters", path);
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
