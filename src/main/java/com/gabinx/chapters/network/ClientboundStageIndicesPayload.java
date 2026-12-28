package com.gabinx.chapters.network;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.compat.RecipeViewerCompat;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.stage.ClientStageIndices;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server-to-client payload carrying the whole {@link LockIndex} of every kind that clients need. */
public record ClientboundStageIndicesPayload(EncodedLockIndex encoded) implements CustomPacketPayload {
    public static final Type<ClientboundStageIndicesPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "stage_indices"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ClientboundStageIndicesPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, payload) -> buf.writeByteArray(payload.encoded.bytes()),
                    buf -> new ClientboundStageIndicesPayload(EncodedLockIndex.decode(buf.readByteArray())));

    public ClientboundStageIndicesPayload(LockIndex index) {
        this(EncodedLockIndex.of(index));
    }

    public LockIndex index() {
        return encoded.index();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ClientboundStageIndicesPayload payload, IPayloadContext context) {
        // A single-player world hands over the index itself: nothing was sent, so there is nothing to save.
        if (!context.connection().isMemoryConnection()) {
            Chapters.LOGGER.debug("Lock index received from the server: {} bytes", payload.encoded.bytes().length);
            LockIndexCache.inGameDirectory().saveLater(payload.encoded);
        }
        context.enqueueWork(() -> apply(payload.index(), context));
    }

    /** On the client thread, where the local player exists: the server sends this after the login packet. */
    static void apply(LockIndex index, IPayloadContext context) {
        ClientStageIndices.replace(index, context.player().registryAccess());
        RecipeViewerCompat.refresh();
    }
}
