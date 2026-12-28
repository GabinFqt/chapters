package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.network.ClientboundIndexOfferPayload;
import com.gabinx.chapters.network.ClientboundStageIndicesPayload;
import com.gabinx.chapters.network.EncodedLockIndex;
import com.gabinx.chapters.network.ServerboundIndexRequestPayload;
import com.gabinx.chapters.stage.StageManager;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.apache.commons.io.FileUtils;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** What a reload sends to players, and what the stage commands answer. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class StageLoadingGameTests {
    /** The login offers a hash, and the index follows once, only when the client asks. Both handlers run for real. */
    @GameTest(template = "empty", batch = "chaptersindexoffer", timeoutTicks = 40)
    public static void login_sendsTheIndexOnlyWhenAsked(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined joined = E2ePlayers.join(helper);
        List<CustomPacketPayload> login = joined.drainWithoutAnswering();
        helper.assertTrue(login.stream().noneMatch(ClientboundStageIndicesPayload.class::isInstance),
                "the login should not send the whole lock index");
        ClientboundIndexOfferPayload offer = only(helper, login, ClientboundIndexOfferPayload.class);

        // No copy with this hash in the game folder of the test server, so the client side asks.
        List<CustomPacketPayload> replies = new ArrayList<>();
        ClientboundIndexOfferPayload.handle(offer, context(joined, replies));
        ServerboundIndexRequestPayload request = only(helper, replies, ServerboundIndexRequestPayload.class);
        ServerboundIndexRequestPayload.handle(request, context(joined, replies));
        ServerboundIndexRequestPayload.handle(request, context(joined, replies));
        ClientboundStageIndicesPayload sent =
                only(helper, joined.drainWithoutAnswering(), ClientboundStageIndicesPayload.class);
        helper.assertTrue(EncodedLockIndex.hashOf(sent.encoded().bytes()).equals(offer.hash()),
                "the index should have the hash that was offered");
        helper.succeed();
    }

    private static <T> T only(GameTestHelper helper, List<CustomPacketPayload> payloads, Class<T> type) {
        List<T> found = payloads.stream().filter(type::isInstance).map(type::cast).toList();
        helper.assertTrue(found.size() == 1, "expected one " + type.getSimpleName() + ", found " + found.size());
        return found.get(0);
    }

    /** What the two handlers use: the player, and a reply that lands in {@code replies}. */
    private static IPayloadContext context(E2ePlayers.Joined joined, List<CustomPacketPayload> replies) {
        return (IPayloadContext) Proxy.newProxyInstance(
                IPayloadContext.class.getClassLoader(), new Class<?>[] {IPayloadContext.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "player":
                            return joined.player();
                        case "reply":
                            replies.add((CustomPacketPayload) args[0]);
                            return null;
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });
    }

    /** Own batch: a reload started by another test could change the locks. Every client already has this lock list. */
    @GameTest(template = "empty", batch = "chaptersreloadsync", timeoutTicks = 400)
    public static void reload_sendsNoUnchangedIndex(GameTestHelper helper) {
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
                helper.assertTrue(sent == 0, "a reload that changes no lock should send no index, sent " + sent);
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
        E2ePlayers.Joined joined = E2ePlayers.join(helper);
        joined.drainPayloads();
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
            helper.assertTrue(
                    only(helper, joined.drainPayloads(), ClientboundStageIndicesPayload.class).index().equals(
                            StageManager.get().book().index().forClients()),
                    "a reload that changes the locks should send the new index");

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
