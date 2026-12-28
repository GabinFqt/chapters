package com.gabinx.chapters;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.network.EncodedLockIndex;
import com.gabinx.chapters.network.LockIndexCache;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Whatever happened to the client's copy, the answer is the right index or nothing, and nothing asks the server. */
class LockIndexCacheTest {
    @TempDir
    Path directory;

    @Test
    void sameLocksInAnotherOrder_haveTheSameHash() {
        assertEquals(locks("a:one", "a:two", "b:one").hash(), locks("b:one", "a:two", "a:one").hash());
    }

    /** A mod on one side only may add a kind. As long as nothing locks it, both sides must find the same hash. */
    @Test
    void kindWithoutLocks_leavesNoTraceInTheBytes() {
        String bytes = new String(locks("a:one").bytes(), StandardCharsets.ISO_8859_1);
        assertTrue(bytes.contains(ContentKind.ITEM.noun()));
        for (ContentKind kind : ContentKind.values()) {
            assertTrue(kind == ContentKind.ITEM || !bytes.contains(kind.noun()), kind.noun());
        }
    }

    @Test
    void anyChange_changesTheHash() {
        EncodedLockIndex index = locks("a:one");
        assertNotEquals(index.hash(), locks("a:two").hash());
        Map<ResourceLocation, Set<ResourceLocation>> items = Map.of(id("a:one"), Set.of(id("s:1"), id("s:2")));
        LockIndex withoutFlags = new LockIndex.Builder().put(ContentKind.ITEM, items).build();
        assertNotEquals(index.hash(), EncodedLockIndex.of(withoutFlags).hash());
    }

    @Test
    void savedIndex_isFoundByItsHashOnly() {
        LockIndexCache cache = new LockIndexCache(directory.resolve("not/there/yet"));
        EncodedLockIndex index = locks("a:one");
        assertEquals(Optional.empty(), cache.load(index.hash()));
        cache.save(index);
        EncodedLockIndex loaded = cache.load(index.hash()).orElseThrow();
        assertEquals(index.index(), loaded.index());
        assertArrayEquals(index.bytes(), loaded.bytes());
        assertEquals(Optional.empty(), cache.load(locks("a:two").hash()));
    }

    @Test
    void damagedFile_isNotUsedAndTheNextSaveRepairsIt() throws IOException {
        LockIndexCache cache = new LockIndexCache(directory);
        EncodedLockIndex index = locks("a:one", "a:two");
        cache.save(index);
        Path file = onlyFile();
        byte[] good = Files.readAllBytes(file);

        byte[] flipped = good.clone();
        flipped[flipped.length / 2] ^= 1;
        for (byte[] bad : List.of(flipped, new byte[0], java.util.Arrays.copyOf(good, good.length - 1))) {
            Files.write(file, bad);
            assertEquals(Optional.empty(), cache.load(index.hash()));
        }
        cache.save(index);
        assertEquals(index.index(), cache.load(index.hash()).orElseThrow().index());
    }

    /** The hash is right and the content is not an index: nothing may reach the network code as an exception. */
    @Test
    void fileWithTheRightHashAndNoIndex_isNotUsed() throws IOException {
        byte[] notAnIndex = {5, 1, 2};
        assertThrows(RuntimeException.class, () -> EncodedLockIndex.decode(notAnIndex));
        var hash = EncodedLockIndex.hashOf(notAnIndex);
        Files.write(directory.resolve(hash + ".bin"), notAnIndex);
        assertEquals(Optional.empty(), new LockIndexCache(directory).load(hash));
    }

    @Test
    void folderThatCannotBeWritten_costsOnlyTheCopy() throws IOException {
        Path file = Files.writeString(directory.resolve("file"), "");
        LockIndexCache cache = new LockIndexCache(file);
        cache.save(locks("a:one"));
        assertEquals(Optional.empty(), cache.load(locks("a:one").hash()));
    }

    /** A zip that cannot be written stands in for a read-only disk: the copy is good, only its date cannot change. */
    @Test
    void copyOnAReadOnlyDisk_isStillUsed() throws IOException {
        EncodedLockIndex index = locks("a:one");
        Path zip = directory.resolve("disk.zip");
        try (FileSystem disk = FileSystems.newFileSystem(zip, Map.of("create", "true"))) {
            Files.write(disk.getPath("/" + index.hash() + ".bin"), index.bytes());
        }
        assumeTrue(zip.toFile().setReadOnly() && !Files.isWritable(zip), "root can write anything");
        try (FileSystem disk = FileSystems.newFileSystem(zip, Map.of())) {
            assertTrue(disk.isReadOnly());
            assertEquals(index.index(), new LockIndexCache(disk.getPath("/")).load(index.hash()).orElseThrow().index());
        }
    }

    @Test
    void failedSave_leavesNoFileBehind() throws IOException {
        EncodedLockIndex index = locks("a:one");
        // A folder with something in it cannot be replaced by the finished file.
        Files.createDirectories(directory.resolve(index.hash() + ".bin").resolve("in the way"));
        new LockIndexCache(directory).save(index);
        assertEquals(index.hash() + ".bin", onlyFile().getFileName().toString());
    }

    @Test
    void onlyTheLatestFilesStay() throws IOException {
        LockIndexCache cache = new LockIndexCache(directory);
        for (int i = 0; i < 12; i++) {
            EncodedLockIndex index = locks("a:item_" + i);
            cache.save(index);
            Files.setLastModifiedTime(directory.resolve(index.hash() + ".bin"), FileTime.fromMillis(1_000L * (i + 1)));
        }
        try (Stream<Path> files = Files.list(directory)) {
            assertEquals(8, files.count());
        }
        assertEquals(Optional.empty(), cache.load(locks("a:item_0").hash()));
        assertEquals(locks("a:item_11").index(), cache.load(locks("a:item_11").hash()).orElseThrow().index());
    }

    private Path onlyFile() throws IOException {
        try (Stream<Path> files = Files.list(directory)) {
            List<Path> found = files.toList();
            assertEquals(1, found.size(), found.toString());
            return found.get(0);
        }
    }

    private static EncodedLockIndex locks(String... items) {
        Map<ResourceLocation, Set<ResourceLocation>> stages = new LinkedHashMap<>();
        for (String item : items) {
            stages.put(id(item), new LinkedHashSet<>(List.of(id("s:1"), id("s:2"))));
        }
        return EncodedLockIndex.of(new LockIndex.Builder()
                .put(ContentKind.ITEM, stages)
                .put(ContentKind.ITEM, Restriction.JEI, stages)
                .put(ContentKind.ITEM, Restriction.USE, stages)
                .build());
    }
}
