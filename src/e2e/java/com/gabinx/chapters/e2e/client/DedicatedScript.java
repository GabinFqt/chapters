package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.network.EncodedLockIndex;
import com.gabinx.chapters.stage.ClientStageIndices;
import com.google.common.hash.HashCode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.gui.ModMismatchDisconnectedScreen;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.network.registration.PayloadRegistration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Joins the dedicated server that {@code scripts/dedicated-e2e.sh} started: the lock index over a real connection, the
 * copy that the client keeps of it, and a second server with other locks. A single-player world skips all of this.
 * <p>
 * The locks are the datapacks of {@code src/e2e/dedicated}. Commands go to the console of the server, which reads the
 * pipe named by {@code chapters.e2e.console}.
 */
final class DedicatedScript {
    private static final String SERVER = System.getProperty("chapters.e2e.server");
    private static final Path CONSOLE = Path.of(System.getProperty("chapters.e2e.console", "console"));
    /** Not in the datapack of the first server: written while it runs. */
    private static final Path REEF =
            CONSOLE.resolveSibling("world-first/datapacks/first/data/chapters_dedi/chapters/stages/reef.json");
    private static final String PLAYER = "E2E";
    private static final String SEA = "chapters_dedi:sea";

    private static final String ASKED = "asking the server for it";
    private static final String RECEIVED = "Lock index received from the server";
    private static final String CHANGED = "Lock index changed by the server";
    private static final String OWN_COPY = "read from the copy of an earlier login";

    /** {@link #shownHash} with the locks of the first server. */
    private static HashCode firstShown;
    /** The copy of what the first server sent. */
    private static Path firstCopy;
    private static int ticksOnDisconnectScreen;

    private DedicatedScript() {
    }

    static boolean wanted() {
        return SERVER != null;
    }

    static void build() {
        // 1. A client that has never been here gets the whole list.
        join("1.1-join");
        HarnessSteps.check("1.2-sent", () -> loggedOnce(ASKED) && loggedOnce(RECEIVED) && !logged(OWN_COPY),
                "a client without a copy should ask once and receive the index once");
        HarnessSteps.until("1.3-hidden", () -> !seaVisible() && tradeHidden(),
                "every locked item, fluid and recipe should be hidden in JEI");
        HarnessSteps.until("1.4-saved", DedicatedScript::savedCopyMatches,
                "the client should save the bytes it got, under their hash");
        HarnessSteps.step(() -> {
            firstShown = shownHash();
            firstCopy = copyOf(firstShown).orElseThrow();
        });

        // 2. A stage granted while the player is connected.
        HarnessSteps.step(() -> console("chapters add " + PLAYER + " " + SEA));
        HarnessSteps.until("2.1-granted", () -> seaVisible() && JeiProbes.itemListed(Items.PRISMARINE_SHARD),
                "the granted item should show");
        HarnessSteps.check("2.2-others", DedicatedScript::tradeHidden, "the locks of the other stage should stay");

        // A reload that locks one more item, then one that takes the lock away: only that item is sent.
        HarnessSteps.mark();
        HarnessSteps.step(() -> reloadWith("{\"items\": [\"minecraft:nautilus_shell\"]}"));
        HarnessSteps.until("2.3-reloaded", () -> !JeiProbes.itemVisible(Items.NAUTILUS_SHELL) && tradeHidden(),
                "the item that the reload locked should be hidden, and the others stay hidden");
        HarnessSteps.check("2.4-change-only", () -> loggedOnce(CHANGED) && !logged(ASKED) && !logged(RECEIVED),
                "the server should send what changed and not the whole index");
        HarnessSteps.until("2.5-saved", () -> !shownHash().equals(firstShown) && savedCopyMatches(),
                "the client should save the new index under the hash of the server");
        HarnessSteps.mark();
        HarnessSteps.step(() -> reloadWith(null));
        HarnessSteps.until("2.6-reloaded", () -> JeiProbes.itemVisible(Items.NAUTILUS_SHELL) && tradeHidden(),
                "the item should come back when its stage is gone");
        HarnessSteps.check("2.7-same", () -> loggedOnce(CHANGED) && !logged(ASKED) && !logged(RECEIVED)
                && shownHash().equals(firstShown), "the locks should be the same as before, from the change alone");

        // 3. Back again: only the hash is sent, and the client reads its own copy.
        leave("3.1-leave");
        join("3.2-join");
        HarnessSteps.check("3.3-hash-only", () -> loggedOnce(OWN_COPY) && !logged(ASKED) && !logged(RECEIVED),
                "the client should use its copy and the server should not send the index");
        HarnessSteps.check("3.4-same", () -> shownHash().equals(firstShown), "the locks should be the same as before");
        HarnessSteps.until("3.5-hidden", () -> seaVisible() && tradeHidden(),
                "the stage should still be owned, and the rest hidden");
        HarnessSteps.step(() -> console("chapters remove " + PLAYER + " " + SEA));
        HarnessSteps.until("3.6-removed", () -> !seaVisible(), "locks read from the copy should follow a lost stage");

        // 4. The copy was cut short, for example by a full disk. The stage comes back by name while nobody is there.
        leave("4.1-leave");
        HarnessSteps.until("4.1-gone", () -> serverLogged(PLAYER + " left the game"), "the server should see the player leave");
        HarnessSteps.step(() -> console("chapters add " + PLAYER + " " + SEA));
        // With FTB Teams the team takes the stage at once; without it the stage waits for the login.
        HarnessSteps.until("4.1-by-name", () -> serverLoggedAfterLeaving("Added stage '" + SEA + "' to " + PLAYER)
                        || serverLoggedAfterLeaving("'" + SEA + "' will be added to " + PLAYER + " at their next login"),
                "a command should find a player who is away by their name");
        HarnessSteps.step(DedicatedScript::truncateCopy);
        HarnessSteps.check("4.2-damaged", () -> !isGood(firstCopy), "the copy should be damaged by now");
        join("4.3-join");
        HarnessSteps.check("4.4-sent", () -> loggedOnce(ASKED) && loggedOnce(RECEIVED) && !logged(OWN_COPY),
                "a damaged copy should not be used, and the index should be sent once");
        HarnessSteps.check("4.5-same", () -> shownHash().equals(firstShown), "the locks should be the same as before");
        HarnessSteps.until("4.6-granted-away", () -> seaVisible() && tradeHidden(),
                "the stage added while the player was away should be theirs, and the rest hidden");
        HarnessSteps.until("4.7-repaired", DedicatedScript::savedCopyMatches, "the copy should be good again");

        // 5. The server stops, and another one with other locks starts at the same address.
        HarnessSteps.step(() -> console("stop"));
        HarnessSteps.until("5.1-stopped", () -> Minecraft.getInstance().player == null
                && Minecraft.getInstance().screen instanceof DisconnectedScreen, "the server should disconnect the client");
        WorldTrips.checkForgot("5.1");
        join("5.2-join");
        HarnessSteps.check("5.3-sent", () -> loggedOnce(ASKED) && loggedOnce(RECEIVED) && !logged(OWN_COPY),
                "the copy of the first server should not be used for the second");
        HarnessSteps.until("5.4-other-locks", () -> !JeiProbes.itemVisible(Items.GOLD_INGOT)
                        && seaVisible() && JeiProbes.itemVisible(Items.EMERALD) && JeiProbes.itemVisible(Items.OAK_PLANKS)
                        && JeiProbes.fluidVisible(Fluids.LAVA) && JeiProbes.spyglassRecipeVisible(),
                "only the locks of the second server should show");
        HarnessSteps.check("5.5-hash", () -> !shownHash().equals(firstShown), "other locks should have another hash");
        HarnessSteps.until("5.6-both-saved", () -> savedCopyMatches() && isGood(firstCopy),
                "the client should keep the copy of each server");

        // 6. A client with another version of Chapters is refused, and told which mod it is.
        leave("6.1-leave");
        HarnessSteps.step(DedicatedScript::pretendOtherVersion);
        HarnessSteps.mark();
        HarnessSteps.step(DedicatedScript::connect);
        HarnessSteps.until("6.2-refused", () -> Minecraft.getInstance().screen instanceof ModMismatchDisconnectedScreen,
                "a client with another version should get the mod mismatch screen");
        HarnessSteps.check("6.3-message", () -> LogTap.sinceMark().stream()
                        .anyMatch(line -> line.contains("[chapters:") && line.contains("mod \"Chapters\"")),
                "the message should name Chapters");
    }

    private static void join(String id) {
        HarnessSteps.mark();
        HarnessSteps.step(() -> {
            ticksOnDisconnectScreen = 0;
            connect();
        });
        // Long enough for the second server to start: until it listens, every try ends on the disconnect screen.
        HarnessSteps.until(id, DedicatedScript::joinedOrTriedAgain, 7200, "should join the server");
        HarnessSteps.until(id + "-index", () -> !ClientStageIndices.stages(ContentKind.ITEM).isEmpty(),
                "the locks should arrive with the login");
        // A payload too many would come now.
        HarnessSteps.settle();
    }

    private static void leave(String id) {
        HarnessSteps.step(() -> WorldTrips.quitToTitle(Minecraft.getInstance()));
        HarnessSteps.until(id, () -> Minecraft.getInstance().player == null
                && Minecraft.getInstance().screen instanceof TitleScreen, "should reach the title screen");
        WorldTrips.checkForgot(id);
    }

    private static boolean joinedOrTriedAgain() {
        if (Minecraft.getInstance().screen instanceof DisconnectedScreen && ++ticksOnDisconnectScreen % 100 == 0) {
            connect();
        }
        return WorldTrips.settledInWorld();
    }

    private static void connect() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.tell(() -> ConnectScreen.startConnecting(new TitleScreen(), minecraft, ServerAddress.parseString(SERVER),
                new ServerData("Chapters e2e", SERVER, ServerData.Type.OTHER), false, null));
    }

    /** One line for the console of the server. */
    private static void console(String command) {
        try {
            Files.writeString(CONSOLE, command + "\n", StandardOpenOption.WRITE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** @param stage the file of the stage, or {@code null} for none */
    private static void reloadWith(String stage) {
        try {
            if (stage == null) {
                Files.delete(REEF);
            } else {
                Files.writeString(REEF, stage);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        console("reload");
    }

    /** Whether the first server has written this since the player last left. */
    private static boolean serverLoggedAfterLeaving(String part) {
        String log = new String(read(CONSOLE.resolveSibling("first.log")), StandardCharsets.UTF_8);
        int left = log.lastIndexOf(PLAYER + " left the game");
        return left >= 0 && log.indexOf(part, left) >= 0;
    }

    /** Whether the first server has written this since it started. Its log lies next to its console. */
    private static boolean serverLogged(String part) {
        return new String(read(CONSOLE.resolveSibling("first.log")), StandardCharsets.UTF_8).contains(part);
    }

    private static boolean seaVisible() {
        return JeiProbes.itemVisible(Items.PRISMARINE_SHARD);
    }

    /** One of each kind that a client gets, so a kind lost on the way shows. */
    private static boolean tradeHidden() {
        return !JeiProbes.itemVisible(Items.EMERALD)
                && !JeiProbes.itemVisible(Items.OAK_PLANKS)
                && !JeiProbes.fluidVisible(Fluids.LAVA)
                && !JeiProbes.spyglassRecipeVisible();
    }

    private static boolean logged(String part) {
        return LogTap.sinceMark().stream().anyMatch(line -> line.contains(part));
    }

    private static boolean loggedOnce(String part) {
        return LogTap.sinceMark().stream().filter(line -> line.contains(part)).count() == 1;
    }

    /**
     * Hash of the locks that the client applies now, encoded again from its memory. Not the hash that the server sent:
     * the test mod adds a kind of content on the client only.
     */
    private static HashCode shownHash() {
        LockIndex.Builder shown = new LockIndex.Builder();
        for (ContentKind kind : ContentKind.values()) {
            shown.put(kind, ClientStageIndices.stages(kind));
            for (Restriction flag : kind.clientFlags()) {
                shown.put(kind, flag, ClientStageIndices.stages(kind, flag));
            }
        }
        return EncodedLockIndex.of(shown.build()).hash();
    }

    private static boolean savedCopyMatches() {
        return copyOf(shownHash()).isPresent();
    }

    /** The good copy that holds these locks. */
    private static Optional<Path> copyOf(HashCode shown) {
        Path directory = Minecraft.getInstance().gameDirectory.toPath().resolve("chapters/lock-index-cache");
        if (!Files.isDirectory(directory)) {
            return Optional.empty();
        }
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(DedicatedScript::isGood)
                    .filter(file -> EncodedLockIndex.of(EncodedLockIndex.decode(read(file)).index()).hash().equals(shown))
                    .findFirst();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Named after the hash of its bytes, which is what the server offers. */
    private static boolean isGood(Path file) {
        return file.getFileName().toString().equals(EncodedLockIndex.hashOf(read(file)) + ".bin");
    }

    private static byte[] read(Path file) {
        try {
            return Files.readAllBytes(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void truncateCopy() {
        byte[] good = read(firstCopy);
        try {
            Files.write(firstCopy, java.util.Arrays.copyOf(good, good.length / 2));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** What a client with an older jar would answer when the server asks for its channels. */
    @SuppressWarnings("unchecked")
    private static void pretendOtherVersion() {
        try {
            Field field = NetworkRegistry.class.getDeclaredField("PAYLOAD_REGISTRATIONS");
            field.setAccessible(true);
            var all = (Map<ConnectionProtocol, Map<ResourceLocation, PayloadRegistration<?>>>) field.get(null);
            all.get(ConnectionProtocol.PLAY).replaceAll((id, now) ->
                    id.getNamespace().equals(Chapters.MOD_ID) ? withVersion(now, "0") : now);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not change the version of the Chapters channels", e);
        }
    }

    private static <T extends net.minecraft.network.protocol.common.custom.CustomPacketPayload> PayloadRegistration<T> withVersion(
            PayloadRegistration<T> now, String version) {
        //? if <26 {
        return new PayloadRegistration<>(
                now.type(), now.codec(), now.handler(), now.protocols(), now.flow(), version, now.optional());
        //?} else {
        /*return new PayloadRegistration<>(
                now.type(), now.codec(), now.protocols(), now.flow(), version, now.optional());
        *///?}
    }
}
