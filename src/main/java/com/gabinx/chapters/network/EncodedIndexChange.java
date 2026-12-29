package com.gabinx.chapters.network;

import com.gabinx.chapters.Chapters;
import com.google.common.hash.HashCode;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * What a client that has one lock index needs to get another one, with the hash of the result. Like the bytes of an
 * {@link EncodedLockIndex} it is made once, when a connection first needs it: the server thread waits for none of it.
 */
public final class EncodedIndexChange {
    /** What follows is made by {@link EncodedLockIndex#changeTo}. */
    private static final byte DIFFERENCE = 0;
    /** What follows is the new index itself, because nearly everything in it is new. */
    private static final byte WHOLE = 1;

    /** Both {@code null} on the client, which gets the bytes. */
    @Nullable
    private final EncodedLockIndex from;
    @Nullable
    private final EncodedLockIndex to;

    private final HashCode received;
    private byte[] bytes;

    private EncodedIndexChange(
            @Nullable EncodedLockIndex from, @Nullable EncodedLockIndex to, @Nullable HashCode received, byte[] bytes) {
        this.from = from;
        this.to = to;
        this.received = received;
        this.bytes = bytes;
    }

    public static EncodedIndexChange between(EncodedLockIndex from, EncodedLockIndex to) {
        return new EncodedIndexChange(from, to, null, null);
    }

    public static EncodedIndexChange received(HashCode result, byte[] bytes) {
        return new EncodedIndexChange(null, null, result, bytes);
    }

    /** Of the index that the change leads to. */
    public HashCode result() {
        return to == null ? received : to.hash();
    }

    /** Shared, not to be changed. */
    public synchronized byte[] bytes() {
        if (bytes == null) {
            byte[] difference = from.changeTo(to);
            bytes = difference.length < to.bytes().length
                    ? withFirst(DIFFERENCE, difference)
                    : withFirst(WHOLE, to.bytes());
        }
        return bytes;
    }

    private static byte[] withFirst(byte first, byte[] rest) {
        byte[] all = new byte[rest.length + 1];
        all[0] = first;
        System.arraycopy(rest, 0, all, 1, rest.length);
        return all;
    }

    /** @return the new index, or {@code null} when the change was made for another index than {@code current} */
    @Nullable
    public EncodedLockIndex appliedTo(@Nullable EncodedLockIndex current) {
        byte[] change = bytes();
        try {
            byte[] rest = Arrays.copyOfRange(change, 1, change.length);
            EncodedLockIndex next;
            if (change[0] == WHOLE) {
                next = EncodedLockIndex.decode(rest);
            } else if (current != null) {
                next = current.changedBy(rest);
            } else {
                return null;
            }
            return next.hash().equals(result()) ? next : null;
        } catch (RuntimeException e) {
            Chapters.LOGGER.warn("Could not read a change of the lock index", e);
            return null;
        }
    }
}
