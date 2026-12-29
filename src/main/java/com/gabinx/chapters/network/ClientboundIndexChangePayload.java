package com.gabinx.chapters.network;

import com.gabinx.chapters.Chapters;
import io.netty.util.Attribute;
import io.netty.util.AttributeKey;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Sent after a reload instead of the lock index: only what is different from the index that the client has. A client whose
 * result does not have the right hash answers with {@link ServerboundIndexRequestPayload} and gets the whole index.
 */
public record ClientboundIndexChangePayload(EncodedIndexChange change) implements CustomPacketPayload {
    public static final Type<ClientboundIndexChangePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "index_change"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ClientboundIndexChangePayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        ClientboundIndexOfferPayload.writeHash(buf, payload.change.result());
                        buf.writeByteArray(payload.change.bytes());
                    },
                    buf -> new ClientboundIndexChangePayload(EncodedIndexChange.received(
                            ClientboundIndexOfferPayload.readHash(buf), buf.readByteArray())));

    /**
     * The index that the server last sent or offered to this client, and that it has. Kept with the connection, and only
     * read and written on its network thread, so each change finds the result of the one before.
     */
    private static final AttributeKey<EncodedLockIndex> CURRENT = AttributeKey.valueOf(Chapters.MOD_ID + ":lock_index");

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void setCurrent(IPayloadContext context, EncodedLockIndex index) {
        current(context).set(index);
    }

    private static Attribute<EncodedLockIndex> current(IPayloadContext context) {
        return context.connection().channel().attr(CURRENT);
    }

    /** Runs on the network thread: the new index of a large pack takes some milliseconds, which no frame waits for. */
    public static void handle(ClientboundIndexChangePayload payload, IPayloadContext context) {
        EncodedLockIndex next = payload.change.appliedTo(current(context).get());
        if (next == null) {
            Chapters.LOGGER.debug("The change does not lead to lock index {}: asking the server for it", payload.change.result());
            context.reply(ServerboundIndexRequestPayload.INSTANCE);
            return;
        }
        Chapters.LOGGER.debug("Lock index changed by the server: {} bytes", payload.change.bytes().length);
        ClientboundStageIndicesPayload.receive(next, context);
    }
}
