package com.gabinx.chapters.network;

import com.gabinx.chapters.Chapters;
import com.google.common.hash.HashCode;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Sent at login instead of the lock index: the hash of its bytes. A client that saved those bytes reads its own copy,
 * and any other answers with {@link ServerboundIndexRequestPayload}.
 */
public record ClientboundIndexOfferPayload(HashCode hash) implements CustomPacketPayload {
    private static final int HASH_BYTES = 32;

    public static final Type<ClientboundIndexOfferPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "index_offer"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ClientboundIndexOfferPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, payload) -> writeHash(buf, payload.hash), buf -> new ClientboundIndexOfferPayload(readHash(buf)));

    static void writeHash(RegistryFriendlyByteBuf buf, HashCode hash) {
        buf.writeBytes(hash.asBytes());
    }

    static HashCode readHash(RegistryFriendlyByteBuf buf) {
        byte[] hash = new byte[HASH_BYTES];
        buf.readBytes(hash);
        return HashCode.fromBytes(hash);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * Runs on the network thread, like the decoding of a sent index: the file is read before the next payload is
     * handled, so an index that a reload sends right after cannot be overwritten by this older one.
     */
    public static void handle(ClientboundIndexOfferPayload payload, IPayloadContext context) {
        LockIndexCache.inGameDirectory().load(payload.hash).ifPresentOrElse(
                saved -> {
                    Chapters.LOGGER.debug("Lock index {} read from the copy of an earlier login", payload.hash);
                    ClientboundIndexChangePayload.setCurrent(context, saved);
                    context.enqueueWork(() -> ClientboundStageIndicesPayload.apply(saved.index(), context));
                },
                () -> {
                    Chapters.LOGGER.debug("No good copy of lock index {}: asking the server for it", payload.hash);
                    context.reply(ServerboundIndexRequestPayload.INSTANCE);
                });
    }
}
