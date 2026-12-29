package com.gabinx.chapters;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.RestrictionFlags;
import com.gabinx.chapters.logic.StageGroups;
import com.gabinx.chapters.logic.VariantLock;
import com.gabinx.chapters.network.ClientboundIndexChangePayload;
import com.gabinx.chapters.network.EncodedIndexChange;
import com.gabinx.chapters.network.EncodedLockIndex;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a reload sends: a client ends with the bytes of the server, or knows that it does not. */
class LockIndexChangeTest {
    private static final List<ContentKind> KINDS = List.of(ContentKind.ITEM, ContentKind.FLUID, ContentKind.RECIPE);

    /** Entries that appear, go, and change their stages, flags, {@code withStages} or components, in small packs. */
    @Test
    void anyChange_leadsToTheIndexOfTheServer() {
        Random random = new Random(7);
        int outOfStep = 0;
        for (int round = 0; round < 500; round++) {
            Map<String, Integer> locks = randomLocks(random);
            EncodedLockIndex before = index(locks);
            Map<String, Integer> edited = new LinkedHashMap<>(locks);
            for (int edit = random.nextInt(4); edit >= 0; edit--) {
                String entry = entry(random);
                if (random.nextBoolean()) {
                    edited.put(entry, random.nextInt(1_000));
                } else {
                    edited.remove(entry);
                }
            }
            EncodedLockIndex after = index(edited);
            EncodedIndexChange sent = overTheNetwork(EncodedIndexChange.between(before, after));

            EncodedLockIndex client = sent.appliedTo(EncodedLockIndex.decode(before.bytes()));
            assertNotNull(client, () -> "from " + locks + " to " + edited);
            assertEquals(after.index(), client.index());
            assertArrayEquals(after.bytes(), client.bytes());

            EncodedLockIndex wrong = sent.appliedTo(index(randomLocks(random)));
            if (wrong == null) {
                outOfStep++;
            } else {
                assertEquals(after.index(), wrong.index());
            }
        }
        assertTrue(outOfStep > 400, "a client with other locks should notice, did " + outOfStep + " times");
    }

    @Test
    void clientWithoutAnIndexOrWithDamagedBytes_getsNothing() {
        EncodedLockIndex before = index(Map.of("item/a:0", 1));
        EncodedIndexChange change =
                EncodedIndexChange.between(before, index(Map.of("item/a:0", 1, "item/a:1", 2)));
        assertNull(change.appliedTo(null));
        assertNotNull(change.appliedTo(before));
        assertNull(EncodedIndexChange.received(change.result(), new byte[] {0, 5, 1, 2}).appliedTo(before));
    }

    /** Another pack at the same address, or every lock taken out: the difference would be larger than the index. */
    @Test
    void indexWithNothingInCommon_isSentWhole() {
        EncodedLockIndex before = index(randomLocks(new Random(1)));
        EncodedLockIndex after = index(Map.of("item/c:0", 1));
        EncodedIndexChange change = overTheNetwork(EncodedIndexChange.between(before, after));
        assertEquals(after.bytes().length + 1, change.bytes().length);
        assertArrayEquals(after.bytes(), change.appliedTo(null).bytes());
    }

    private static EncodedIndexChange overTheNetwork(EncodedIndexChange change) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        ClientboundIndexChangePayload.STREAM_CODEC.encode(buf, new ClientboundIndexChangePayload(change));
        EncodedIndexChange read = ClientboundIndexChangePayload.STREAM_CODEC.decode(buf).change();
        assertEquals(0, buf.readableBytes());
        return read;
    }

    /** Entry → a number that says which stages list it and how. */
    private static Map<String, Integer> randomLocks(Random random) {
        Map<String, Integer> locks = new LinkedHashMap<>();
        for (int i = 0; i < 20; i++) {
            locks.put(entry(random), random.nextInt(1_000));
        }
        return locks;
    }

    private static String entry(Random random) {
        int kind = random.nextInt(KINDS.size() + 1);
        return (kind == KINDS.size() ? "variant" : KINDS.get(kind).noun())
                + "/" + (random.nextBoolean() ? "a:" : "b:") + random.nextInt(10);
    }

    private static EncodedLockIndex index(Map<String, Integer> locks) {
        LockIndex.Builder index = new LockIndex.Builder();
        for (ContentKind kind : KINDS) {
            Map<ResourceLocation, Set<ResourceLocation>> all = new LinkedHashMap<>();
            Map<Restriction, Map<ResourceLocation, Set<ResourceLocation>>> flagged = new LinkedHashMap<>();
            kind.clientFlags().forEach(flag -> flagged.put(flag, new LinkedHashMap<>()));
            locks.forEach((entry, how) -> {
                if (!entry.startsWith(kind.noun() + "/")) {
                    return;
                }
                ResourceLocation id = id(entry.substring(entry.indexOf('/') + 1));
                Set<ResourceLocation> stages = stages(how);
                all.put(id, stages);
                for (Restriction flag : kind.clientFlags()) {
                    Set<ResourceLocation> enabled = new HashSet<>(stages);
                    if (new Random(how + flag.ordinal()).nextInt(3) == 0) {
                        enabled.remove(stages.iterator().next());
                    }
                    if (!enabled.isEmpty()) {
                        flagged.get(flag).put(id, enabled);
                    }
                }
            });
            index.put(kind, all);
            flagged.forEach((flag, stages) -> index.put(kind, flag, stages));
        }
        Map<ResourceLocation, List<VariantLock>> variants = new LinkedHashMap<>();
        locks.forEach((entry, how) -> {
            if (entry.startsWith("variant/")) {
                variants.put(id(entry.substring(entry.indexOf('/') + 1)),
                        List.of(new VariantLock("{\"x\":" + how % 3 + "}", stages(how), new RestrictionFlags(how % 8))));
            }
        });
        return EncodedLockIndex.of(index.putVariants(variants).build());
    }

    /** One to three of five stages. Every fourth time one of them needs another one next to it. */
    private static Set<ResourceLocation> stages(int how) {
        Random random = new Random(how);
        Map<ResourceLocation, Set<ResourceLocation>> withOf = new LinkedHashMap<>();
        for (int i = random.nextInt(3); i >= 0; i--) {
            withOf.put(id("s:" + random.nextInt(5)), how % 4 == 0 ? Set.of(id("s:with")) : Set.of());
        }
        return StageGroups.of(withOf);
    }
}
