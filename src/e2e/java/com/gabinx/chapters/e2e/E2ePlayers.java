package com.gabinx.chapters.e2e;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.network.ClientboundIndexChangePayload;
import com.gabinx.chapters.network.ClientboundIndexOfferPayload;
import com.gabinx.chapters.network.ClientboundStageDeltaPayload;
import com.gabinx.chapters.network.ClientboundStageIndicesPayload;
import com.gabinx.chapters.network.ClientboundStagesPayload;
import com.gabinx.chapters.network.StageSync;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

//? if >=26 {
/*import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import java.util.LinkedHashMap;
import java.util.Optional;
*///?}

/**
 * A real {@link ServerPlayer} joined through {@code placeNewPlayer}, so login, respawn, and
 * {@code StageSync.sendAll} run. The embedded channel keeps the outbound packets.
 */
public final class E2ePlayers {
    private E2ePlayers() {
    }

    public record Joined(ServerPlayer player, EmbeddedChannel channel) {
        /** Answers a lock index offer like a client that has no copy of it, so the index is among the payloads. */
        public List<CustomPacketPayload> drainPayloads() {
            List<CustomPacketPayload> payloads = drainWithoutAnswering();
            if (payloads.stream().anyMatch(ClientboundIndexOfferPayload.class::isInstance)) {
                StageSync.answerIndexRequest(player);
                payloads.addAll(drainWithoutAnswering());
            }
            return payloads;
        }

        public List<CustomPacketPayload> drainWithoutAnswering() {
            channel.runPendingTasks();
            List<CustomPacketPayload> payloads = new ArrayList<>();
            Object message;
            while ((message = channel.readOutbound()) != null) {
                if (message instanceof ClientboundCustomPayloadPacket packet) {
                    payloads.add(packet.payload());
                }
            }
            return payloads;
        }

        /** The key of each message above the hotbar. One that names a stage holds the refusal as its first argument. */
        public List<String> drainActionBar() {
            channel.runPendingTasks();
            List<String> keys = new ArrayList<>();
            Object message;
            while ((message = channel.readOutbound()) != null) {
                if (message instanceof ClientboundSystemChatPacket packet && packet.overlay()
                        && packet.content().getContents() instanceof TranslatableContents said) {
                    boolean named = said.getKey().equals("chapters.refused.needs");
                    keys.add(named && said.getArgs()[0] instanceof Component refused
                            && refused.getContents() instanceof TranslatableContents inner ? inner.getKey() : said.getKey());
                }
            }
            return keys;
        }

        public boolean drainedStagesContain(net.minecraft.resources.ResourceLocation stage) {
            for (CustomPacketPayload payload : drainPayloads()) {
                if (payload instanceof ClientboundStagesPayload stages && stages.stages().contains(stage)) {
                    return true;
                }
                if (payload instanceof ClientboundStageDeltaPayload delta && delta.added() && stage.equals(delta.stage())) {
                    return true;
                }
            }
            return false;
        }

        public boolean drainedIndicesContainItem(net.minecraft.resources.ResourceLocation itemId) {
            for (CustomPacketPayload payload : drainPayloads()) {
                if (payload instanceof ClientboundStageIndicesPayload indices && indices.index().stages(ContentKind.ITEM).containsKey(itemId)) {
                    return true;
                }
            }
            return false;
        }
    }

    /** Whether the payload has locks in it: all of them, or those that a reload changed. */
    public static boolean bringsLocks(CustomPacketPayload payload) {
        return payload instanceof ClientboundStageIndicesPayload || payload instanceof ClientboundIndexChangePayload;
    }

    /** What the payload weighs on the network, before the game compresses it. */
    @SuppressWarnings("unchecked")
    public static int bytesOf(CustomPacketPayload payload) {
        var codec = (StreamCodec<FriendlyByteBuf, CustomPacketPayload>) NetworkRegistry.getCodec(
                payload.type().id(), ConnectionProtocol.PLAY, PacketFlow.CLIENTBOUND);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            codec.encode(buf, payload);
            return buf.readableBytes();
        } finally {
            buf.release();
        }
    }

    /** In survival: no lock stops a creative player. */
    public static Joined join(GameTestHelper helper) {
        return join(helper, false);
    }

    public static Joined join(GameTestHelper helper, boolean creative) {
        UUID uuid = UUID.randomUUID();
        String name = ("e" + uuid.toString().replace("-", "")).substring(0, 16);
        //? if <26 {
        Joined joined = connect(helper.getLevel(), new GameProfile(uuid, name), creative);
        //?} else {
        /*Joined joined = connect(helper.getLevel(), new GameProfile(uuid, name), creative, Optional.empty());
        *///?}
        Vec3 feet = helper.absoluteVec(new Vec3(2.5, 1.0, 2.5));
        joined.player().teleportTo(feet.x, feet.y, feet.z);
        return joined;
    }

    /** Logs a player who left back in from their player file. They stay where the login puts them. */
    public static Joined rejoin(GameTestHelper helper, ServerPlayer left) {
        //? if <26 {
        return connect(helper.getLevel(), left.getGameProfile(), left.isCreative());
        //?} else {
        /*MinecraftServer server = helper.getLevel().getServer();
        CompoundTag tag = server.getPlayerList().loadPlayerData(left.nameAndId()).orElseThrow(
                () -> new IllegalStateException("no player file for " + left.getScoreboardName()));
        ValueInput file = TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), tag);
        ServerLevel level = file.read(ServerPlayer.SavedPosition.MAP_CODEC)
                .flatMap(ServerPlayer.SavedPosition::dimension)
                .map(server::getLevel)
                .orElseThrow(() -> new IllegalStateException("no dimension in the player file"));
        return connect(level, left.getGameProfile(), left.isCreative(), Optional.of(file));
        *///?}
    }

    /** Logs a player out and in again as a builder. */
    public static ServerPlayer rejoinInCreative(GameTestHelper helper, ServerPlayer player) {
        player.level().getServer().getPlayerList().remove(player);
        //? if <26 {
        return connect(helper.getLevel(), player.getGameProfile(), true).player();
        //?} else {
        /*return connect(helper.getLevel(), player.getGameProfile(), true, Optional.empty()).player();
        *///?}
    }

    //? if <26 {
    private static Joined connect(ServerLevel level, GameProfile profile, boolean creative) {
    //?} else {
    /*private static Joined connect(ServerLevel level, GameProfile profile, boolean creative, Optional<ValueInput> file) {
    *///?}
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            //? if <26 {
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return creative;
            //?} else {
            /*public GameType gameMode() {
                return creative ? GameType.CREATIVE : GameType.SURVIVAL;
            *///?}
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        // The mock client never negotiates channels. Without this, KubeJS and Chapters payloads throw
        // "may not be sent to the client" during login.
        acceptModPayloads(connection);
        // Respawn builds a plain ServerPlayer on this connection. NeoForge refuses to tick a
        // plain player whose connection never went through the configuration sync task.
        //? if <26 {
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        //?} else {
        /*markConfigSynced(connection);
        file.ifPresent(player::load);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        // The server ignores what a player does with their hands until their client says that the world is on screen.
        player.connection.markClientLoaded();
        *///?}
        player.setGameMode(creative ? GameType.CREATIVE : GameType.SURVIVAL);
        return new Joined(player, channel);
    }

    @SuppressWarnings("unchecked")
    private static void acceptModPayloads(Connection connection) {
        Set<ResourceLocation> adhoc = ChannelAttributes.getOrCreateAdHocChannels(connection);
        try {
            Field field = NetworkRegistry.class.getDeclaredField("PAYLOAD_REGISTRATIONS");
            field.setAccessible(true);
            Map<ConnectionProtocol, Map<ResourceLocation, ?>> registrations =
                    (Map<ConnectionProtocol, Map<ResourceLocation, ?>>) field.get(null);
            Map<ResourceLocation, ?> play = registrations.get(ConnectionProtocol.PLAY);
            if (play != null) {
                adhoc.addAll(play.keySet());
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not open the mock connection to mod payloads", e);
        }
    }

    //? if >=26 {
    /*@SuppressWarnings("unchecked")
    private static void markConfigSynced(Connection connection) {
        try {
            Class<?> sync = Class.forName("net.neoforged.neoforge.network.ConfigSync");
            Field lockField = sync.getDeclaredField("lock");
            lockField.setAccessible(true);
            Field mapField = sync.getDeclaredField("configsToSync");
            mapField.setAccessible(true);
            Object lock = lockField.get(null);
            Map<Connection, Map<String, byte[]>> configs = (Map<Connection, Map<String, byte[]>>) mapField.get(null);
            synchronized (lock) {
                configs.put(connection, new LinkedHashMap<>());
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not register the mock connection for config sync", e);
        }
    }
    *///?}
}
