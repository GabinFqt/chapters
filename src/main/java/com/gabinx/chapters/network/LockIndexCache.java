package com.gabinx.chapters.network;

import com.gabinx.chapters.Chapters;
import com.google.common.hash.HashCode;
import net.minecraft.util.Util;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Lock indices that this client has received, one file each, named after the hash of its bytes. A server offers a hash,
 * so a file that is stale is never asked for, and one that does not match its name any more is not used.
 * <p>
 * Only for what the client shows: the server checks every action itself.
 */
public final class LockIndexCache {
    /** A few servers and a few versions of each. A large pack takes some hundred kilobytes. */
    static final int KEPT_FILES = 8;

    private final Path directory;

    public LockIndexCache(Path directory) {
        this.directory = directory;
    }

    /** One for the whole game, so that two saves in a row wait for each other. */
    public static LockIndexCache inGameDirectory() {
        return InGameDirectory.CACHE;
    }

    private static final class InGameDirectory {
        private static final LockIndexCache CACHE =
                new LockIndexCache(FMLPaths.GAMEDIR.get().resolve("chapters").resolve("lock-index-cache"));
    }

    /** The index with this hash, or empty when it is missing or damaged. Never throws. */
    public Optional<EncodedLockIndex> load(HashCode hash) {
        Path file = fileOf(hash);
        try {
            if (!Files.isRegularFile(file)) {
                return Optional.empty();
            }
            byte[] bytes = Files.readAllBytes(file);
            if (!EncodedLockIndex.hashOf(bytes).equals(hash)) {
                Chapters.LOGGER.warn("The saved lock index {} is damaged. Asking the server for it again", file);
                return Optional.empty();
            }
            EncodedLockIndex index = EncodedLockIndex.decode(bytes);
            countAsNew(file);
            return Optional.of(index);
        } catch (IOException | RuntimeException e) {
            Chapters.LOGGER.warn("Could not read the saved lock index {}. Asking the server for it", file, e);
            return Optional.empty();
        }
    }

    /** The oldest files are deleted first. In a folder that cannot be written nothing is deleted, and the copy is good. */
    private static void countAsNew(Path file) {
        try {
            Files.setLastModifiedTime(file, FileTime.from(Instant.now()));
        } catch (IOException | RuntimeException e) {
            Chapters.LOGGER.debug("Could not mark the saved lock index {} as used", file, e);
        }
    }

    public void saveLater(EncodedLockIndex index) {
        Util.ioPool().execute(() -> save(index));
    }

    /** Never throws: without the file, the next login costs one full index again. */
    public synchronized void save(EncodedLockIndex index) {
        Path file = fileOf(index.hash());
        try {
            Files.createDirectories(directory);
            // Written beside it and moved, so that a crash leaves no half file under a good name.
            Path unfinished = Files.createTempFile(directory, "new", ".tmp");
            try {
                Files.write(unfinished, index.bytes());
                Files.move(unfinished, file, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                // Still there only after a failure. Left behind, it would count as the newest copy and push out a good one.
                Files.deleteIfExists(unfinished);
            }
            deleteOldest();
        } catch (IOException | RuntimeException e) {
            Chapters.LOGGER.warn("Could not save the lock index to {}", file, e);
        }
    }

    private void deleteOldest() throws IOException {
        List<Path> files;
        try (Stream<Path> listed = Files.list(directory)) {
            files = new ArrayList<>(listed.toList());
        }
        if (files.size() <= KEPT_FILES) {
            return;
        }
        files.sort(Comparator.comparingLong(file -> file.toFile().lastModified()));
        for (Path old : files.subList(0, files.size() - KEPT_FILES)) {
            Files.deleteIfExists(old);
        }
    }

    /** The name comes from the bytes of the hash, never from text that a server sent. */
    private Path fileOf(HashCode hash) {
        return directory.resolve(hash + ".bin");
    }
}
