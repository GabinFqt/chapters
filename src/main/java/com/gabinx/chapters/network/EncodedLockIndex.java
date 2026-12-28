package com.gabinx.chapters.network;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.logic.Restriction;
import com.google.common.hash.HashCode;
import com.google.common.hash.Hashing;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The part of a {@link LockIndex} that clients get, with its bytes and their hash. Both are made once, when a
 * connection first needs them, so every player gets the same array and a single-player world never makes any.
 * <p>
 * Everything is written in order: equal locks give equal bytes, also after a server restart.
 */
public final class EncodedLockIndex {
    private static final Comparator<Map.Entry<ResourceLocation, Set<ResourceLocation>>> BY_PATH =
            Comparator.comparing(entry -> entry.getKey().getPath());

    private final LockIndex index;
    private byte[] bytes;
    private HashCode hash;

    private EncodedLockIndex(LockIndex index, byte[] bytes) {
        this.index = index;
        this.bytes = bytes;
    }

    public static EncodedLockIndex of(LockIndex index) {
        return new EncodedLockIndex(index.forClients(), null);
    }

    /** @throws RuntimeException when the bytes are not an index */
    public static EncodedLockIndex decode(byte[] bytes) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes));
        LockIndex index = read(buf);
        if (buf.isReadable()) {
            throw new IllegalArgumentException(buf.readableBytes() + " bytes left after the lock index");
        }
        return new EncodedLockIndex(index, bytes);
    }

    public static HashCode hashOf(byte[] bytes) {
        return Hashing.sha256().hashBytes(bytes);
    }

    public LockIndex index() {
        return index;
    }

    /** Shared, not to be changed. */
    public synchronized byte[] bytes() {
        if (bytes == null) {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            write(buf, index);
            bytes = Arrays.copyOf(buf.array(), buf.readableBytes());
        }
        return bytes;
    }

    public synchronized HashCode hash() {
        if (hash == null) {
            hash = hashOf(bytes());
        }
        return hash;
    }

    /**
     * Layout: stage id palette, then one section per content kind that clients get. A section groups ids by
     * namespace. Each defining stage is a palette index followed by one bit per client flag of the kind, so the flag
     * lists cost no extra ids.
     */
    private static void write(FriendlyByteBuf buf, LockIndex index) {
        Set<ResourceLocation> stageIds = new TreeSet<>();
        for (ContentKind kind : ContentKind.values()) {
            index.stages(kind).values().forEach(stageIds::addAll);
        }
        Map<ResourceLocation, Integer> palette = new LinkedHashMap<>();
        buf.writeVarInt(stageIds.size());
        for (ResourceLocation stage : stageIds) {
            palette.put(stage, palette.size());
            ResourceLocation.STREAM_CODEC.encode(buf, stage);
        }
        for (ContentKind kind : ContentKind.values()) {
            if (kind.isSentToClients()) {
                writeSection(buf, palette, index, kind);
            }
        }
    }

    private static LockIndex read(FriendlyByteBuf buf) {
        int paletteSize = buf.readVarInt();
        List<ResourceLocation> palette = new ArrayList<>();
        for (int i = 0; i < paletteSize; i++) {
            palette.add(ResourceLocation.STREAM_CODEC.decode(buf));
        }
        LockIndex.Builder index = new LockIndex.Builder();
        for (ContentKind kind : ContentKind.values()) {
            if (kind.isSentToClients()) {
                readSection(buf, palette, index, kind);
            }
        }
        return index.build();
    }

    private static void writeSection(
            FriendlyByteBuf buf, Map<ResourceLocation, Integer> palette, LockIndex index, ContentKind kind) {
        Map<String, List<Map.Entry<ResourceLocation, Set<ResourceLocation>>>> byNamespace = new TreeMap<>();
        for (Map.Entry<ResourceLocation, Set<ResourceLocation>> e : index.stages(kind).entrySet()) {
            byNamespace.computeIfAbsent(e.getKey().getNamespace(), k -> new ArrayList<>()).add(e);
        }
        List<Restriction> flags = kind.clientFlags();
        List<Set<ResourceLocation>> flagged = new ArrayList<>(flags.size());
        buf.writeVarInt(byNamespace.size());
        byNamespace.forEach((namespace, entries) -> {
            entries.sort(BY_PATH);
            buf.writeUtf(namespace);
            buf.writeVarInt(entries.size());
            for (Map.Entry<ResourceLocation, Set<ResourceLocation>> e : entries) {
                ResourceLocation id = e.getKey();
                flagged.clear();
                for (Restriction flag : flags) {
                    flagged.add(index.stages(kind, flag).getOrDefault(id, Set.of()));
                }
                int[] refs = new int[e.getValue().size()];
                int next = 0;
                for (ResourceLocation stage : e.getValue()) {
                    int ref = palette.get(stage) << flags.size();
                    for (int bit = 0; bit < flagged.size(); bit++) {
                        if (flagged.get(bit).contains(stage)) {
                            ref |= 1 << bit;
                        }
                    }
                    refs[next++] = ref;
                }
                Arrays.sort(refs);
                buf.writeUtf(id.getPath());
                buf.writeVarIntArray(refs);
            }
        });
    }

    private static void readSection(
            FriendlyByteBuf buf, List<ResourceLocation> palette, LockIndex.Builder index, ContentKind kind) {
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
                int[] refs = buf.readVarIntArray();
                int commonBits = -1;
                for (int ref : refs) {
                    commonBits &= ref;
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
}
