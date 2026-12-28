package com.gabinx.chapters.network;

import com.gabinx.chapters.Chapters;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The client has no copy of the lock index it was offered. Answered once per offer. */
public record ServerboundIndexRequestPayload() implements CustomPacketPayload {
    public static final ServerboundIndexRequestPayload INSTANCE = new ServerboundIndexRequestPayload();

    public static final Type<ServerboundIndexRequestPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "index_request"));

    public static final StreamCodec<ByteBuf, ServerboundIndexRequestPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ServerboundIndexRequestPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            StageSync.answerIndexRequest(player);
        }
    }
}
