package com.gabinx.chapters.network;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.logic.LockIndexChange;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.RestrictionFlags;
import com.gabinx.chapters.logic.StageGroups;
import com.gabinx.chapters.logic.VariantLock;
import com.google.common.hash.HashCode;
import com.google.common.hash.Hashing;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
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
     * What a client that has this index needs to make {@code next}: the content that changed, written like an index of
     * its own, then the ids that are gone.
     */
    byte[] changeTo(EncodedLockIndex next) {
        LockIndexChange change = LockIndexChange.between(index, next.index);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        write(buf, change.changed());
        buf.writeVarInt(change.removed().size());
        change.removed().forEach((kind, ids) -> {
            buf.writeUtf(kind.noun());
            buf.writeCollection(ids, FriendlyByteBuf::writeResourceLocation);
        });
        buf.writeCollection(change.removedVariants(), FriendlyByteBuf::writeResourceLocation);
        return Arrays.copyOf(buf.array(), buf.readableBytes());
    }

    /**
     * The index that {@link #changeTo} was asked for, if this one has the same locks as the one it was asked of. Only the
     * hash of the result tells.
     *
     * @throws RuntimeException when the bytes are not a change
     */
    EncodedLockIndex changedBy(byte[] change) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(change));
        LockIndex changed = read(buf);
        Map<ContentKind, Set<ResourceLocation>> removed = new HashMap<>();
        int kinds = buf.readVarInt();
        for (int i = 0; i < kinds; i++) {
            ContentKind kind = ContentKind.byNoun(buf.readUtf());
            Set<ResourceLocation> ids = buf.readCollection(HashSet::new, FriendlyByteBuf::readResourceLocation);
            if (kind != null) {
                removed.put(kind, ids);
            }
        }
        Set<ResourceLocation> removedVariants = buf.readCollection(HashSet::new, FriendlyByteBuf::readResourceLocation);
        return new EncodedLockIndex(new LockIndexChange(changed, removed, removedVariants).applyTo(index), null);
    }

    /**
     * Layout: stage id palette, one section per content kind that clients get, then the locks on some stacks of an
     * item. A kind that no stage locks has no section: equal locks give equal bytes whatever kinds other mods add. A
     * section has the name of its kind, so that a client without the mod that adds it can skip it, and groups ids by
     * namespace. Each defining stage is a palette index followed by one bit per client flag of the kind, so the
     * flag lists cost no extra ids. The few ids that need several stages together come before the others.
     */
    private static void write(FriendlyByteBuf buf, LockIndex index) {
        Set<ResourceLocation> stageIds = new TreeSet<>();
        List<ContentKind> kinds = Arrays.stream(ContentKind.values())
                .filter(kind -> kind.isSentToClients() && !index.stages(kind).isEmpty())
                .toList();
        for (ContentKind kind : kinds) {
            index.stages(kind).values().forEach(stages -> addNamedStages(stages, stageIds));
        }
        index.variants().values().forEach(locks -> locks.forEach(lock -> addNamedStages(lock.stages(), stageIds)));
        Map<ResourceLocation, Integer> palette = new LinkedHashMap<>();
        buf.writeVarInt(stageIds.size());
        for (ResourceLocation stage : stageIds) {
            palette.put(stage, palette.size());
            ResourceLocation.STREAM_CODEC.encode(buf, stage);
        }
        buf.writeVarInt(kinds.size());
        for (ContentKind kind : kinds) {
            buf.writeUtf(kind.noun());
            buf.writeVarInt(kind.clientFlags().size());
            writeSection(buf, palette, index, kind);
        }
        writeVariants(buf, palette, index.variants());
    }

    private static void addNamedStages(Set<ResourceLocation> stages, Set<ResourceLocation> out) {
        out.addAll(stages);
        if (stages instanceof StageGroups groups) {
            stages.forEach(stage -> out.addAll(groups.with(stage)));
        }
    }

    private static LockIndex read(FriendlyByteBuf buf) {
        int paletteSize = buf.readVarInt();
        List<ResourceLocation> palette = new ArrayList<>();
        for (int i = 0; i < paletteSize; i++) {
            palette.add(ResourceLocation.STREAM_CODEC.decode(buf));
        }
        LockIndex.Builder index = new LockIndex.Builder();
        int sections = buf.readVarInt();
        for (int i = 0; i < sections; i++) {
            ContentKind kind = ContentKind.byNoun(buf.readUtf());
            int flagBits = buf.readVarInt();
            Section section = readSection(buf, palette, flagBits);
            // Another mod adds the kind, and it is missing here or has another version.
            if (kind != null && kind.isSentToClients() && kind.clientFlags().size() == flagBits) {
                index.put(kind, section.all);
                for (int bit = 0; bit < flagBits; bit++) {
                    index.put(kind, kind.clientFlags().get(bit), section.flagged.get(bit));
                }
            }
        }
        return index.putVariants(readVariants(buf, palette)).build();
    }

    private static void writeSection(
            FriendlyByteBuf buf, Map<ResourceLocation, Integer> palette, LockIndex index, ContentKind kind) {
        Map<ResourceLocation, StageGroups> groups = new TreeMap<>(index.groups(kind));
        buf.writeVarInt(groups.size());
        groups.forEach((id, stages) -> {
            buf.writeResourceLocation(id);
            writeStages(buf, palette, stages);
        });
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

    /** @param flagged by client flag of the kind, in their order */
    private record Section(
            Map<ResourceLocation, Set<ResourceLocation>> all, List<Map<ResourceLocation, Set<ResourceLocation>>> flagged) {
    }

    private static Section readSection(FriendlyByteBuf buf, List<ResourceLocation> palette, int flagBits) {
        Map<ResourceLocation, Set<ResourceLocation>> groups = new HashMap<>();
        int groupCount = buf.readVarInt();
        for (int i = 0; i < groupCount; i++) {
            groups.put(buf.readResourceLocation(), readStages(buf, palette));
        }
        Map<ResourceLocation, Set<ResourceLocation>> all = new LinkedHashMap<>();
        List<Map<ResourceLocation, Set<ResourceLocation>>> flagged = new ArrayList<>(flagBits);
        for (int bit = 0; bit < flagBits; bit++) {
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
                Set<ResourceLocation> grouped = groups.get(id);
                Set<ResourceLocation> defining = grouped != null ? grouped : stagesWith(0, refs, palette, flagBits);
                all.put(id, defining);
                for (int bit = 0; bit < flagBits; bit++) {
                    int mask = 1 << bit;
                    // Nearly every stage leaves its flags on: those ids share one set.
                    Set<ResourceLocation> stages = (commonBits & mask) != 0
                            ? defining
                            : stagesWith(mask, refs, palette, flagBits);
                    if (!stages.isEmpty()) {
                        flagged.get(bit).put(id, stages);
                    }
                }
            }
        }
        return new Section(all, flagged);
    }

    private static void writeVariants(
            FriendlyByteBuf buf, Map<ResourceLocation, Integer> palette, Map<ResourceLocation, List<VariantLock>> variants) {
        buf.writeVarInt(variants.size());
        new TreeMap<>(variants).forEach((item, locks) -> {
            buf.writeResourceLocation(item);
            buf.writeVarInt(locks.size());
            for (VariantLock lock : locks) {
                buf.writeByteArray(lock.components().getBytes(StandardCharsets.UTF_8));
                buf.writeVarInt(lock.flags().bits());
                writeStages(buf, palette, lock.stages());
            }
        });
    }

    private static Map<ResourceLocation, List<VariantLock>> readVariants(
            FriendlyByteBuf buf, List<ResourceLocation> palette) {
        Map<ResourceLocation, List<VariantLock>> variants = new LinkedHashMap<>();
        int items = buf.readVarInt();
        for (int i = 0; i < items; i++) {
            ResourceLocation item = buf.readResourceLocation();
            int count = buf.readVarInt();
            List<VariantLock> locks = new ArrayList<>();
            for (int n = 0; n < count; n++) {
                String components = new String(buf.readByteArray(), StandardCharsets.UTF_8);
                RestrictionFlags flags = new RestrictionFlags(buf.readVarInt());
                locks.add(new VariantLock(components, readStages(buf, palette), flags));
            }
            variants.put(item, List.copyOf(locks));
        }
        return variants;
    }

    /** Stages with those that each needs next to it. */
    private static void writeStages(
            FriendlyByteBuf buf, Map<ResourceLocation, Integer> palette, Set<ResourceLocation> stages) {
        buf.writeVarInt(stages.size());
        for (ResourceLocation stage : new TreeSet<>(stages)) {
            buf.writeVarInt(palette.get(stage));
            Set<ResourceLocation> with = stages instanceof StageGroups groups ? groups.with(stage) : Set.of();
            buf.writeVarIntArray(with.stream().mapToInt(palette::get).sorted().toArray());
        }
    }

    private static Set<ResourceLocation> readStages(FriendlyByteBuf buf, List<ResourceLocation> palette) {
        Map<ResourceLocation, Set<ResourceLocation>> withOf = new LinkedHashMap<>();
        int count = buf.readVarInt();
        for (int i = 0; i < count; i++) {
            ResourceLocation stage = palette.get(buf.readVarInt());
            withOf.put(stage, stagesWith(0, buf.readVarIntArray(), palette, 0));
        }
        return StageGroups.of(withOf);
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
