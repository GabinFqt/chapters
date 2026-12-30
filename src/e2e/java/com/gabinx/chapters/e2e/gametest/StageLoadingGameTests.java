package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.event.LoadingProblems;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.network.ClientboundIndexChangePayload;
import com.gabinx.chapters.network.ClientboundIndexOfferPayload;
import com.gabinx.chapters.network.ClientboundStageIndicesPayload;
import com.gabinx.chapters.network.EncodedLockIndex;
import com.gabinx.chapters.network.ServerboundIndexRequestPayload;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.apache.commons.io.FileUtils;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

//? if >=26 {
/*import net.minecraft.server.permissions.LevelBasedPermissionSet;
import java.io.UncheckedIOException;
*///?}

/** What a reload sends to players, and what the stage commands answer. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class StageLoadingGameTests {
    /** The login offers a hash, and the index follows once, only when the client asks. Both handlers run for real. */
    @GameTest(template = "empty", batch = "chaptersindexoffer", timeoutTicks = 40)
    public static void login_sendsTheIndexOnlyWhenAsked(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        // A lock of this test alone. The order of the tests changes, and another one saves a copy of the usual locks.
        lockOneMore("[\"minecraft:structure_void\"]");
        try {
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
        } finally {
            lockOneMore("[]");
        }
        helper.succeed();
    }

    /** A reload with one more stage sends that stage alone. A client that has another list asks, and gets all of it once. */
    @GameTest(template = "empty", batch = "chaptersindexchange", timeoutTicks = 40)
    public static void changedLocks_areSentWithoutTheOthers(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined joined = E2ePlayers.join(helper);
        List<CustomPacketPayload> replies = new ArrayList<>();
        IPayloadContext client = context(joined, replies);
        EncodedLockIndex first = only(helper, joined.drainPayloads(), ClientboundStageIndicesPayload.class).encoded();
        try {
            lockOneMore("[\"minecraft:barrier\"]");
            ClientboundIndexChangePayload added =
                    only(helper, joined.drainWithoutAnswering(), ClientboundIndexChangePayload.class);
            helper.assertTrue(E2ePlayers.bytesOf(added) < 200, "one lock should be small, took " + E2ePlayers.bytesOf(added));
            EncodedLockIndex second = added.change().appliedTo(first);
            helper.assertTrue(second != null && second.index().equals(StageManager.get().book().index().forClients()),
                    "the client should have the locks of the server");

            // This client says that it has nothing. It asks twice, and the index is sent once.
            ClientboundIndexChangePayload.handle(added, client);
            ServerboundIndexRequestPayload request = only(helper, replies, ServerboundIndexRequestPayload.class);
            ServerboundIndexRequestPayload.handle(request, client);
            ServerboundIndexRequestPayload.handle(request, client);
            ClientboundStageIndicesPayload whole =
                    only(helper, joined.drainWithoutAnswering(), ClientboundStageIndicesPayload.class);
            helper.assertTrue(whole.encoded().hash().equals(added.change().result()), "the whole index should be the one of the change");

            // From here on the handlers keep what they got, and the next change is made from it.
            ClientboundStageIndicesPayload.handle(whole, client);
            replies.clear();
            lockOneMore("[]");
            ClientboundIndexChangePayload removed =
                    only(helper, joined.drainWithoutAnswering(), ClientboundIndexChangePayload.class);
            ClientboundIndexChangePayload.handle(removed, client);
            helper.assertTrue(replies.isEmpty(), "a client in step should not ask");
            helper.assertTrue(removed.change().result().equals(first.hash()), "the locks should be those of the login again");
        } finally {
            lockOneMore("[]");
        }
        helper.succeed();
    }

    private static void lockOneMore(String items) {
        StageManager.get().updateFiles(Map.of(id("e2e_changed"),
                JsonParser.parseString("{\"items\": " + items + "}").getAsJsonObject()));
    }

    private static <T> T only(GameTestHelper helper, List<CustomPacketPayload> payloads, Class<T> type) {
        List<T> found = payloads.stream().filter(type::isInstance).map(type::cast).toList();
        helper.assertTrue(found.size() == 1, "expected one " + type.getSimpleName() + ", found " + found.size());
        return found.get(0);
    }

    /** What the handlers use: the player, their connection, and a reply that lands in {@code replies}. */
    private static IPayloadContext context(E2ePlayers.Joined joined, List<CustomPacketPayload> replies) {
        return (IPayloadContext) Proxy.newProxyInstance(
                IPayloadContext.class.getClassLoader(), new Class<?>[] {IPayloadContext.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "player":
                            return joined.player();
                        case "connection":
                            return joined.player().connection.getConnection();
                        case "enqueueWork":
                            // For the screen of a client, which a server does not have.
                            return null;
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
        //? if <26 {
        MinecraftServer server = joined.player().server;
        //?} else {
        /*MinecraftServer server = joined.player().level().getServer();
        *///?}
        server.reloadResources(server.getPackRepository().getSelectedIds()).whenCompleteAsync((ignored, error) -> {
            try {
                helper.assertTrue(error == null, "reload failed: " + error);
                long sent = joined.drainPayloads().stream()
                        .filter(E2ePlayers::bringsLocks)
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
    //? if <26 {
    public static void brokenFile_keepsItsStageOnReload(GameTestHelper helper) throws IOException {
    //?} else {
    /*public static void brokenFile_keepsItsStageOnReload(GameTestHelper helper) {
    *///?}
        E2eSupport.prepare(helper);
        E2ePlayers.Joined joined = E2ePlayers.join(helper);
        EncodedLockIndex login = only(helper, joined.drainPayloads(), ClientboundStageIndicesPayload.class).encoded();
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
            EncodedLockIndex changed =
                    only(helper, joined.drainPayloads(), ClientboundIndexChangePayload.class).change().appliedTo(login);
            helper.assertTrue(
                    changed != null && changed.index().equals(StageManager.get().book().index().forClients()),
                    "a reload that changes the locks should bring the client up to date");

            Files.writeString(stages.resolve("e2e_bad_syntax.json"), "{\"items\": [");
            Files.writeString(stages.resolve("e2e_bad_shape.json"), "{\"items\": \"minecraft:barrier\"}");
            Files.delete(stages.resolve("e2e_deleted.json"));
            // Twice: the kept definition must survive the next reload too.
            reload(server, true);
            reload(server, true);
            helper.assertTrue(
                    stagesOfBarrier().equals(Set.of(id("e2e_bad_syntax"), id("e2e_bad_shape"))),
                    "broken files should keep their stage and a deleted file should not, found " + stagesOfBarrier());
        //? if <26 {
        } finally {
            FileUtils.deleteDirectory(pack.toFile());
        //?} else {
        /*} catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            FileUtils.deleteQuietly(pack.toFile());
        *///?}
            reload(server, false);
        }
        helper.assertTrue(stagesOfBarrier().isEmpty(), "the stages should go with the datapack");
        helper.succeed();
    }

    /**
     * Own batch, for the same reason. A server that starts has empty stages, and only the world knows what a broken file
     * locked before. The start itself is in {@code scripts/dedicated-e2e.sh}.
     */
    @GameTest(template = "empty", batch = "chaptersknownstages", timeoutTicks = 1200)
    public static void brokenFile_keepsItsStageInANewServer(GameTestHelper helper) throws Exception {
        E2eSupport.prepare(helper);
        MinecraftServer server = helper.getLevel().getServer();
        E2ePlayers.Joined operator = E2ePlayers.join(helper);
        //? if <26 {
        server.getPlayerList().getOps().add(new ServerOpListEntry(operator.player().getGameProfile(), 2, false));
        //?} else {
        /*server.getPlayerList().getOps().add(new ServerOpListEntry(
                operator.player().nameAndId(), LevelBasedPermissionSet.GAMEMASTER, false));
        *///?}
        Path pack = server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("chapters_e2e_broken");
        Path stages = pack.resolve("data/chapters/chapters/stages");
        Field current = ServerState.class.getDeclaredField("current");
        current.setAccessible(true);
        Object state = current.get(null);
        try {
            Files.createDirectories(stages);
            Files.writeString(pack.resolve("pack.mcmeta"),
                    "{\"pack\": {\"description\": \"Chapters e2e\", \"pack_format\": 48}}");
            Files.writeString(stages.resolve("e2e_known.json"), "{\"items\": [\"minecraft:barrier\"]}");
            reload(server, true);
            Files.writeString(stages.resolve("e2e_known.json"), "{\"items\": [");
            ServerState.drop();
            reload(server, true);
            helper.assertTrue(stagesOfBarrier().equals(Set.of(id("e2e_known"))), "found " + stagesOfBarrier());

            readChat(operator);
            LoadingProblems.onLogin(new PlayerEvent.PlayerLoggedInEvent(operator.player()));
            List<String> told = readChat(operator);
            helper.assertTrue(told.equals(List.of("chapters.problems.file_kept")), "the operator should be told, read " + told);
        } finally {
            current.set(null, state);
            //? if <26 {
            server.getPlayerList().deop(operator.player().getGameProfile());
            //?} else {
            /*server.getPlayerList().deop(operator.player().nameAndId());
            *///?}
            FileUtils.deleteDirectory(pack.toFile());
            reload(server, false);
        }
        helper.succeed();
    }

    /** Own batch, for the same reason. A file that never loaded leaves its locks open, and nobody reads the log. */
    @GameTest(template = "empty", batch = "chaptersbrokenreport", timeoutTicks = 1200)
    //? if <26 {
    public static void brokenFile_isReported(GameTestHelper helper) throws IOException, CommandSyntaxException {
    //?} else {
    /*public static void brokenFile_isReported(GameTestHelper helper) {
    *///?}
        E2eSupport.prepare(helper);
        MinecraftServer server = helper.getLevel().getServer();
        LoadingProblems.requireNone();
        Path pack = server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("chapters_e2e_broken");
        Path stages = pack.resolve("data/chapters/chapters/stages");
        E2ePlayers.Joined operator = E2ePlayers.join(helper);
        E2ePlayers.Joined visitor = E2ePlayers.join(helper);
        // Not op(): the test server gives its operators level 0.
        //? if <26 {
        server.getPlayerList().getOps().add(new ServerOpListEntry(operator.player().getGameProfile(), 2, false));
        //?} else {
        /*server.getPlayerList().getOps().add(new ServerOpListEntry(
                operator.player().nameAndId(), LevelBasedPermissionSet.GAMEMASTER, false));
        *///?}
        try {
            Files.createDirectories(stages);
            Files.writeString(pack.resolve("pack.mcmeta"),
                    "{\"pack\": {\"description\": \"Chapters e2e\", \"pack_format\": 48}}");
            Files.writeString(stages.resolve("e2e_never_loaded.json"), "{\"items\": [");
            reload(server, true);

            List<String> answers = reloadCommand(server);
            helper.assertTrue(
                    answers.contains("commands.chapters.reload.skipped") && answers.contains("commands.chapters.reload.problems"),
                    "/chapters reload should report the broken file, said " + answers);

            readChat(operator);
            readChat(visitor);
            for (E2ePlayers.Joined joined : List.of(operator, visitor, operator)) {
                LoadingProblems.onLogin(new PlayerEvent.PlayerLoggedInEvent(joined.player()));
            }
            helper.assertTrue(readChat(operator).equals(List.of("chapters.problems.file", "chapters.problems.file")),
                    "an operator should be told at every login");
            helper.assertTrue(readChat(visitor).isEmpty(), "other players should not be told");
            try {
                LoadingProblems.requireNone();
                helper.fail("strictLoading should refuse to start");
            } catch (IllegalStateException refused) {
                helper.assertTrue(refused.getMessage().contains("e2e_never_loaded.json"), refused.getMessage());
            }
        //? if <26 {
        } finally {
            server.getPlayerList().deop(operator.player().getGameProfile());
            FileUtils.deleteDirectory(pack.toFile());
        //?} else {
        /*} catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            server.getPlayerList().deop(operator.player().nameAndId());
            FileUtils.deleteQuietly(pack.toFile());
        *///?}
            reload(server, false);
        }
        List<String> answers = reloadCommand(server);
        helper.assertTrue(
                answers.stream().noneMatch(key -> key.endsWith(".skipped") || key.endsWith(".kept") || key.endsWith(".failed")),
                "a clean reload should report no file, said " + answers);
        helper.succeed();
    }

    /** Own batch, for the same reason. Another mod's reload listener that fails makes the game give the reload up. */
    @GameTest(template = "empty", batch = "chaptersfailedreload", timeoutTicks = 1200)
    //? if <26 {
    public static void failedReload_isReported(GameTestHelper helper) throws CommandSyntaxException {
    //?} else {
    /*public static void failedReload_isReported(GameTestHelper helper) {
    *///?}
        E2eSupport.prepare(helper);
        MinecraftServer server = helper.getLevel().getServer();
        Set<ResourceLocation> before = Set.copyOf(StageManager.get().stageIds());
        //? if <26 {
        Consumer<AddReloadListenerEvent> failing = event -> event.addListener(
                (barrier, resources, prepareProfiler, applyProfiler, background, game) ->
                        CompletableFuture.failedFuture(new IllegalStateException("e2e: this listener fails")));
        //?} else {
        /*Consumer<AddReloadListenerEvent> failing = event -> event.addListener(
                id("e2e_failing"), (state, background, barrier, game) ->
                        CompletableFuture.failedFuture(new IllegalStateException("e2e: this listener fails")));
        *///?}
        NeoForge.EVENT_BUS.addListener(failing);
        try {
            List<String> answers = reloadCommand(server);
            helper.assertTrue(
                    answers.equals(List.of("commands.chapters.reload.started", "commands.chapters.reload.failed")),
                    "a failed reload should not be called a success, said " + answers);
            helper.assertTrue(StageManager.get().stageIds().equals(before), "the stages should stay");
        } finally {
            NeoForge.EVENT_BUS.unregister(failing);
            reload(server, false);
        }
        helper.succeed();
    }

    /** The translation keys of what the command answers. */
    //? if <26 {
    private static List<String> reloadCommand(MinecraftServer server) throws CommandSyntaxException {
    //?} else {
    /*private static List<String> reloadCommand(MinecraftServer server) {
    *///?}
        List<String> answers = new ArrayList<>();
        CommandSource source = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                answers.add(keyOf(message));
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        //? if <26 {
        server.getCommands().getDispatcher().execute("chapters reload", server.createCommandSourceStack().withSource(source));
        //?} else {
        /*try {
            server.getCommands().getDispatcher().execute("chapters reload", server.createCommandSourceStack().withSource(source));
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        *///?}
        return answers;
    }

    /** The keys of our own messages. */
    private static List<String> readChat(E2ePlayers.Joined joined) {
        joined.channel().runPendingTasks();
        List<String> keys = new ArrayList<>();
        Object message;
        while ((message = joined.channel().readOutbound()) != null) {
            if (message instanceof ClientboundSystemChatPacket chat && keyOf(chat.content()).startsWith("chapters.")) {
                keys.add(keyOf(chat.content()));
            }
        }
        return keys;
    }

    /** A failure wraps the message to colour it. */
    private static String keyOf(Component message) {
        if (message.getContents() instanceof TranslatableContents contents) {
            return contents.getKey();
        }
        return message.getSiblings().isEmpty() ? "" : keyOf(message.getSiblings().getFirst());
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
        return StageManager.get().book().index().stages(ContentKind.ITEM).getOrDefault(BuiltInRegistries.ITEM.getKey(Items.BARRIER), Set.of());
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("chapters", path);
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    //? if <26 {
    public static void commands_reportWhatChanged(GameTestHelper helper) throws CommandSyntaxException {
    //?} else {
    /*public static void commands_reportWhatChanged(GameTestHelper helper) {
    *///?}
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        helper.assertTrue(run(player, "add") == 1, "the first add should succeed");
        helper.assertTrue(run(player, "add") == 0, "adding an owned stage should fail");
        helper.assertTrue(run(player, "remove") == 1, "removing an owned stage should succeed");
        helper.assertTrue(run(player, "remove") == 0, "removing a stage the player lacks should fail");
        helper.succeed();
    }

    //? if <26 {
    private static int run(ServerPlayer player, String action) throws CommandSyntaxException {
        MinecraftServer server = player.level().getServer();
        return server.getCommands().getDispatcher().execute(
                "chapters " + action + " " + player.getGameProfile().getName() + " " + E2eStages.PLANKS,
                server.createCommandSourceStack());
    //?} else {
    /*private static int run(ServerPlayer player, String action) {
        MinecraftServer server = player.level().getServer();
        try {
            return server.getCommands().getDispatcher().execute(
                    "chapters " + action + " " + player.getGameProfile().getName() + " " + E2eStages.PLANKS,
                    server.createCommandSourceStack());
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    *///?}
    }
}
