package com.gabinx.chapters.network;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.compat.RecipeViewerCompat;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.ClientStageIndices;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Server-to-client payload carrying the {@link LockIndex} of every kind that clients need. */
public record ClientboundStageIndicesPayload(LockIndex index) implements CustomPacketPayload {
    public ClientboundStageIndicesPayload {
        index = index.forClients();
    }

    public static final Type<ClientboundStageIndicesPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "stage_indices"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ClientboundStageIndicesPayload> STREAM_CODEC =
            StreamCodec.of(ClientboundStageIndicesPayload::write, ClientboundStageIndicesPayload::read);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * Wire layout: stage id palette, then one section per content kind that clients get. A section groups ids by
     * namespace. Each defining stage is a palette index followed by one bit per client flag of the kind, so the flag
     * lists cost no extra ids on the wire.
     */
    private static void write(RegistryFriendlyByteBuf buf, ClientboundStageIndicesPayload payload) {
        LockIndex index = payload.index;
        Map<ResourceLocation, Integer> palette = new LinkedHashMap<>();
        for (ContentKind kind : ContentKind.values()) {
            for (Set<ResourceLocation> stages : index.stages(kind).values()) {
                for (ResourceLocation stage : stages) {
                    palette.putIfAbsent(stage, palette.size());
                }
            }
        }
        buf.writeVarInt(palette.size());
        for (ResourceLocation stage : palette.keySet()) {
            ResourceLocation.STREAM_CODEC.encode(buf, stage);
        }
        for (ContentKind kind : ContentKind.values()) {
            if (kind.isSentToClients()) {
                writeSection(buf, palette, index, kind);
            }
        }
    }

    private static ClientboundStageIndicesPayload read(RegistryFriendlyByteBuf buf) {
        int paletteSize = buf.readVarInt();
        List<ResourceLocation> palette = new ArrayList<>(paletteSize);
        for (int i = 0; i < paletteSize; i++) {
            palette.add(ResourceLocation.STREAM_CODEC.decode(buf));
        }
        LockIndex.Builder index = new LockIndex.Builder();
        for (ContentKind kind : ContentKind.values()) {
            if (kind.isSentToClients()) {
                readSection(buf, palette, index, kind);
            }
        }
        return new ClientboundStageIndicesPayload(index.build());
    }

    private static void writeSection(
            RegistryFriendlyByteBuf buf, Map<ResourceLocation, Integer> palette, LockIndex index, ContentKind kind) {
        Map<String, List<Map.Entry<ResourceLocation, Set<ResourceLocation>>>> byNamespace = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, Set<ResourceLocation>> e : index.stages(kind).entrySet()) {
            byNamespace.computeIfAbsent(e.getKey().getNamespace(), k -> new ArrayList<>()).add(e);
        }
        List<Restriction> flags = kind.clientFlags();
        List<Set<ResourceLocation>> flagged = new ArrayList<>(flags.size());
        buf.writeVarInt(byNamespace.size());
        for (Map.Entry<String, List<Map.Entry<ResourceLocation, Set<ResourceLocation>>>> group : byNamespace.entrySet()) {
            buf.writeUtf(group.getKey());
            buf.writeVarInt(group.getValue().size());
            for (Map.Entry<ResourceLocation, Set<ResourceLocation>> e : group.getValue()) {
                ResourceLocation id = e.getKey();
                flagged.clear();
                for (Restriction flag : flags) {
                    flagged.add(index.stages(kind, flag).getOrDefault(id, Set.of()));
                }
                buf.writeUtf(id.getPath());
                buf.writeVarInt(e.getValue().size());
                for (ResourceLocation stage : e.getValue()) {
                    int ref = palette.get(stage) << flags.size();
                    for (int bit = 0; bit < flagged.size(); bit++) {
                        if (flagged.get(bit).contains(stage)) {
                            ref |= 1 << bit;
                        }
                    }
                    buf.writeVarInt(ref);
                }
            }
        }
    }

    private static void readSection(
            RegistryFriendlyByteBuf buf, List<ResourceLocation> palette, LockIndex.Builder index, ContentKind kind) {
        List<Restriction> flags = kind.clientFlags();
        Map<ResourceLocation, Set<ResourceLocation>> all = new LinkedHashMap<>();
        List<Map<ResourceLocation, Set<ResourceLocation>>> flagged = new ArrayList<>(flags.size());
        for (int bit = 0; bit < flags.size(); bit++) {
            flagged.add(new LinkedHashMap<>());
        }
        int namespaces = buf.readVarInt();
        for (int n = 0; n < namespaces; n++) {
            String namespace = buf.readUtf();
            int count = buf.readVarInt();
            for (int i = 0; i < count; i++) {
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(namespace, buf.readUtf());
                int[] refs = new int[buf.readVarInt()];
                int commonBits = -1;
                for (int j = 0; j < refs.length; j++) {
                    refs[j] = buf.readVarInt();
                    commonBits &= refs[j];
                }
                Set<ResourceLocation> defining = stagesWith(0, refs, palette, flags.size());
                all.put(id, defining);
                for (int bit = 0; bit < flags.size(); bit++) {
                    int mask = 1 << bit;
                    // Nearly every stage leaves its flags on: those ids share one set.
                    Set<ResourceLocation> stages = (commonBits & mask) != 0
                            ? defining
                            : stagesWith(mask, refs, palette, flags.size());
                    if (!stages.isEmpty()) {
                        flagged.get(bit).put(id, stages);
                    }
                }
            }
        }
        index.put(kind, all);
        for (int bit = 0; bit < flags.size(); bit++) {
            index.put(kind, flags.get(bit), flagged.get(bit));
        }
    }

    /** The stages whose reference has every bit of {@code mask}. */
    private static Set<ResourceLocation> stagesWith(
            int mask, int[] refs, List<ResourceLocation> palette, int flagBits) {
        List<ResourceLocation> stages = new ArrayList<>(refs.length);
        for (int ref : refs) {
            if ((ref & mask) == mask) {
                stages.add(palette.get(ref >>> flagBits));
            }
        }
        return Set.copyOf(stages);
    }

    public static void handle(ClientboundStageIndicesPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            ClientStageIndices.replace(payload.index);
            RecipeViewerCompat.refresh();
        });
    }
}
