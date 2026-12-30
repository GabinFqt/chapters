package com.gabinx.chapters.stage;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Whether a place is inside a locked structure. Asked for a click, a broken or placed block, and once a second for where a
 * player stands when a pack uses {@code preventEnter}. Without a lock on a structure an answer costs two field reads.
 * <p>
 * It never waits for the disk where a player stands: the game keeps every chunk that a structure of a loaded chunk can
 * start in, at least up to its structures.
 */
public final class StructureLocks {
    /** A vein miner asks for many blocks of one chunk in a row, and a structure can start in a chunk that is not loaded. */
    private static final int KEPT_TICKS = 20;

    /** The last chunk with a structure in it that was asked for. */
    private static final ServerState.Part<AtomicReference<InChunk>> LAST = ServerState.part(AtomicReference::new);

    private record Found(ResourceLocation id, StructureStart start) {
    }

    /** @param index the locks it was made for: another one after a reload */
    private record InChunk(ServerLevel level, long chunk, LockIndex index, int madeAt, List<Found> structures) {
        boolean isFor(ServerLevel level, long chunk, LockIndex index, int now) {
            return this.level == level && this.chunk == chunk && this.index == index && now - madeAt < KEPT_TICKS;
        }
    }

    private StructureLocks() {
    }

    /**
     * The structure that keeps the player from doing this here, or {@code null}. Always {@code null} on a client, which
     * does not know where structures are.
     */
    @Nullable
    public static ResourceLocation lockedAt(@Nullable Player player, BlockPos pos, Restriction restriction) {
        StageBook book = StageManager.get().book();
        if (book.hasNoLocks(ContentKind.STRUCTURE)
                || !(player instanceof ServerPlayer serverPlayer)
                || LockResolver.isFree(serverPlayer)) {
            return null;
        }
        //? if <26 {
        return lockedAt(serverPlayer, serverPlayer.serverLevel(), pos, restriction);
        //?} else {
        /*return lockedAt(serverPlayer, serverPlayer.level(), pos, restriction);
        *///?}
    }

    /** In any world, for a player whom locks apply to. */
    @Nullable
    public static ResourceLocation lockedAt(
            ServerPlayer serverPlayer, ServerLevel level, BlockPos pos, Restriction restriction) {
        StageBook book = StageManager.get().book();
        //? if <26 {
        for (Found found : listedIn(level, new ChunkPos(pos), book)) {
        //?} else {
        /*for (Found found : listedIn(level, ChunkPos.containing(pos), book)) {
        *///?}
            // The stages first: a village has a hundred pieces to go through.
            if (LockResolver.isBlocked(serverPlayer, ContentKind.STRUCTURE, found.id, restriction)
                    && level.structureManager().structureHasPieceAt(pos, found.start)) {
                return found.id;
            }
        }
        return null;
    }

    private static List<Found> listedIn(ServerLevel level, ChunkPos chunk, StageBook book) {
        Map<Structure, LongSet> here = level.structureManager().getAllStructuresAt(chunk.getWorldPosition());
        if (here.isEmpty()) {
            return List.of();
        }
        AtomicReference<InChunk> last = LAST.get();
        int now = level.getServer().getTickCount();
        InChunk known = last.get();
        if (known == null || !known.isFor(level, chunk.toLong(), book.index(), now)) {
            known = new InChunk(level, chunk.toLong(), book.index(), now, find(level, here, book));
            last.set(known);
        }
        return known.structures;
    }

    private static List<Found> find(ServerLevel level, Map<Structure, LongSet> here, StageBook book) {
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<Found> found = new ArrayList<>();
        for (Map.Entry<Structure, LongSet> entry : here.entrySet()) {
            ResourceLocation id = registry.getKey(entry.getKey());
            if (book.isListed(ContentKind.STRUCTURE, id)) {
                level.structureManager().fillStartsForStructure(
                        entry.getKey(), entry.getValue(), start -> found.add(new Found(id, start)));
            }
        }
        return found;
    }
}
