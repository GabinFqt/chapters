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
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;

/**
 * Joins the dedicated server that {@code scripts/dedicated-e2e.sh} started: the lock index over a real connection, the
 * copy that the client keeps of it, and a second server with other locks. A single-player world skips all of this.
 * <p>
 * The locks are the datapacks of {@code src/e2e/dedicated}. Commands go to the console of the server, which reads the
 * pipe named by {@code chapters.e2e.console}.
 */
final class DedicatedScript {
    private static final String SERVER = System.getProperty("chapters.e2e.server");
    private static final String SEA = "chapters_dedi:sea";

    private static final String ASKED = "asking the server for it";
    private static final String RECEIVED = "Lock index received from the server";
    private static final String OWN_COPY = "read from the copy of an earlier login";

    /** Hash of the locks that the first server sent. */
    private static HashCode firstHash;
    private static int ticksOnDisconnectScreen;

    private DedicatedScript() {
    }

    static boolean wanted() {
        return SERVER != null;
    }

    static void build() {
        // 1. A client that has never been here gets the whole list.
        join("1.1-join");
        E2eClientHarness.check("1.2-sent", () -> loggedOnce(ASKED) && loggedOnce(RECEIVED) && !logged(OWN_COPY),
                "a client without a copy should ask once and receive the index once");
        E2eClientHarness.until("1.3-hidden", () -> !seaVisible() && tradeHidden(),
                "every locked item, fluid and recipe should be hidden in JEI");
        E2eClientHarness.until("1.4-saved", DedicatedScript::savedCopyMatches,
                "the client should save the bytes it got, under their hash");
        E2eClientHarness.step(() -> firstHash = shownHash());

        // 2. A stage granted while the player is connected.
        E2eClientHarness.step(() -> console("chapters add E2E " + SEA));
        E2eClientHarness.until("2.1-granted", () -> seaVisible() && JeiProbes.itemListed(Items.PRISMARINE_SHARD),
                "the granted item should show");
        E2eClientHarness.check("2.2-others", DedicatedScript::tradeHidden, "the locks of the other stage should stay");

        // 3. Back again: only the hash is sent, and the client reads its own copy.
        leave("3.1-leave");
        join("3.2-join");
        E2eClientHarness.check("3.3-hash-only", () -> loggedOnce(OWN_COPY) && !logged(ASKED) && !logged(RECEIVED),
                "the client should use its copy and the server should not send the index");
        E2eClientHarness.check("3.4-same", () -> shownHash().equals(firstHash), "the locks should be the same as before");
        E2eClientHarness.until("3.5-hidden", () -> seaVisible() && tradeHidden(),
                "the stage should still be owned, and the rest hidden");
        E2eClientHarness.step(() -> console("chapters remove E2E " + SEA));
        E2eClientHarness.until("3.6-removed", () -> !seaVisible(), "locks read from the copy should follow a lost stage");

        // 4. The copy was cut short, for example by a full disk.
        leave("4.1-leave");
        E2eClientHarness.step(DedicatedScript::truncateCopy);
        E2eClientHarness.check("4.2-damaged", () -> !fileMatches(firstHash), "the copy should be damaged by now");
        join("4.3-join");
        E2eClientHarness.check("4.4-sent", () -> loggedOnce(ASKED) && loggedOnce(RECEIVED) && !logged(OWN_COPY),
                "a damaged copy should not be used, and the index should be sent once");
        E2eClientHarness.check("4.5-same", () -> shownHash().equals(firstHash), "the locks should be the same as before");
        E2eClientHarness.until("4.6-hidden", () -> !seaVisible() && tradeHidden(), "locked content should be hidden");
        E2eClientHarness.until("4.7-repaired", DedicatedScript::savedCopyMatches, "the copy should be good again");

        // 5. The server stops, and another one with other locks starts at the same address.
        E2eClientHarness.step(() -> console("stop"));
        E2eClientHarness.until("5.1-stopped", () -> Minecraft.getInstance().player == null
                && Minecraft.getInstance().screen instanceof DisconnectedScreen, "the server should disconnect the client");
        E2eClientHarness.checkForgot("5.1");
        join("5.2-join");
        E2eClientHarness.check("5.3-sent", () -> loggedOnce(ASKED) && loggedOnce(RECEIVED) && !logged(OWN_COPY),
                "the copy of the first server should not be used for the second");
        E2eClientHarness.until("5.4-other-locks", () -> !JeiProbes.itemVisible(Items.GOLD_INGOT)
                        && seaVisible() && JeiProbes.itemVisible(Items.EMERALD) && JeiProbes.itemVisible(Items.OAK_PLANKS)
                        && JeiProbes.fluidVisible(Fluids.LAVA) && JeiProbes.spyglassRecipeVisible(),
                "only the locks of the second server should show");
        E2eClientHarness.check("5.5-hash", () -> !shownHash().equals(firstHash), "other locks should have another hash");
        E2eClientHarness.until("5.6-both-saved", () -> savedCopyMatches() && fileMatches(firstHash),
                "the client should keep the copy of each server");

        // 6. A client with another version of Chapters is refused, and told which mod it is.
        leave("6.1-leave");
        E2eClientHarness.step(DedicatedScript::pretendOtherVersion);
        E2eClientHarness.mark();
        E2eClientHarness.step(DedicatedScript::connect);
        E2eClientHarness.until("6.2-refused", () -> Minecraft.getInstance().screen instanceof ModMismatchDisconnectedScreen,
                "a client with another version should get the mod mismatch screen");
        E2eClientHarness.check("6.3-message", () -> LogTap.sinceMark().stream()
                        .anyMatch(line -> line.contains("[chapters:") && line.contains("mod \"Chapters\"")),
                "the message should name Chapters");
    }

    private static void join(String id) {
        E2eClientHarness.mark();
        E2eClientHarness.step(() -> {
            ticksOnDisconnectScreen = 0;
            connect();
        });
        // Long enough for the second server to start: until it listens, every try ends on the disconnect screen.
        E2eClientHarness.until(id, DedicatedScript::joinedOrTriedAgain, 7200, "should join the server");
        E2eClientHarness.until(id + "-index", () -> !ClientStageIndices.stages(ContentKind.ITEM).isEmpty(),
                "the locks should arrive with the login");
        // A payload too many would come now.
        E2eClientHarness.settle();
    }

    private static void leave(String id) {
        E2eClientHarness.step(() -> E2eClientHarness.quitToTitle(Minecraft.getInstance()));
        E2eClientHarness.until(id, () -> Minecraft.getInstance().player == null
                && Minecraft.getInstance().screen instanceof TitleScreen, "should reach the title screen");
        E2eClientHarness.checkForgot(id);
    }

    private static boolean joinedOrTriedAgain() {
        if (Minecraft.getInstance().screen instanceof DisconnectedScreen && ++ticksOnDisconnectScreen % 100 == 0) {
            connect();
        }
        return E2eClientHarness.settledInWorld();
    }

    private static void connect() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.tell(() -> ConnectScreen.startConnecting(new TitleScreen(), minecraft, ServerAddress.parseString(SERVER),
                new ServerData("Chapters e2e", SERVER, ServerData.Type.OTHER), false, null));
    }

    /** One line for the console of the server. */
    private static void console(String command) {
        try {
            Files.writeString(Path.of(System.getProperty("chapters.e2e.console")), command + "\n", StandardOpenOption.WRITE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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

    /** Hash of the locks that the client applies now, encoded again from its memory. */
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
        return fileMatches(shownHash());
    }

    private static boolean fileMatches(HashCode hash) {
        try {
            Path file = copyOf(hash);
            return Files.exists(file) && EncodedLockIndex.hashOf(Files.readAllBytes(file)).equals(hash);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void truncateCopy() {
        try {
            byte[] good = Files.readAllBytes(copyOf(firstHash));
            Files.write(copyOf(firstHash), java.util.Arrays.copyOf(good, good.length / 2));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Path copyOf(HashCode hash) {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("chapters/lock-index-cache").resolve(hash + ".bin");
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
        return new PayloadRegistration<>(
                now.type(), now.codec(), now.handler(), now.protocols(), now.flow(), version, now.optional());
    }
}
