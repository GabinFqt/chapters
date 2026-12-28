package com.gabinx.chapters.message;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.StageDisplay;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** The stages that have a name of their own or are hidden. The others are not in it. */
public record ClientboundStageNamesPayload(Map<ResourceLocation, StageDisplay> displays) implements CustomPacketPayload {
    public static final Type<ClientboundStageNamesPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "stage_names"));

    private static final StreamCodec<RegistryFriendlyByteBuf, StageDisplay> DISPLAY = StreamCodec.composite(
            ComponentSerialization.TRUSTED_OPTIONAL_STREAM_CODEC, display -> Optional.ofNullable(display.name()),
            ByteBufCodecs.BOOL, StageDisplay::hidden,
            (name, hidden) -> new StageDisplay(name.orElse(null), hidden));

    public static final StreamCodec<RegistryFriendlyByteBuf, ClientboundStageNamesPayload> STREAM_CODEC =
            ByteBufCodecs.<RegistryFriendlyByteBuf, ResourceLocation, StageDisplay, Map<ResourceLocation, StageDisplay>>map(
                            HashMap::new, ResourceLocation.STREAM_CODEC, DISPLAY)
                    .map(ClientboundStageNamesPayload::new, ClientboundStageNamesPayload::displays);

    public ClientboundStageNamesPayload {
        displays = Map.copyOf(displays);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ClientboundStageNamesPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> StageNames.receive(payload.displays));
    }
}
