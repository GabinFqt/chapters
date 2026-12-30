package com.gabinx.chapters.e2e;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Says that a structure is somewhere, as its generation would, without building anything. */
public final class E2eStructures {
    private E2eStructures() {
    }

    /** One piece from corner to corner, in a chunk that forgets it with {@link #clear}. */
    public static void put(GameTestHelper helper, String id, BlockPos from, BlockPos to) {
        ServerLevel level = helper.getLevel();
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .getOptional(ResourceLocation.parse(id)).orElseThrow();
        BoundingBox box = BoundingBox.fromCorners(helper.absolutePos(from), helper.absolutePos(to));
        LevelChunk home = level.getChunkAt(helper.absolutePos(from));
        StructureStart start = new StructureStart(structure, home.getPos(), 0, new PiecesContainer(List.of(new Piece(box))));
        home.setStartForStructure(structure, start);
        //? if <26 {
        ChunkPos.rangeClosed(new ChunkPos(helper.absolutePos(from)), new ChunkPos(helper.absolutePos(to)))
                .forEach(chunk -> level.getChunk(chunk.x, chunk.z).addReferenceForStructure(structure, home.getPos().toLong()));
        //?} else {
        /*ChunkPos.rangeClosed(ChunkPos.containing(helper.absolutePos(from)), ChunkPos.containing(helper.absolutePos(to)))
                .forEach(chunk -> level.getChunk(chunk.x(), chunk.z()).addReferenceForStructure(structure, home.getPos().pack()));
        *///?}
    }

    public static void clear(GameTestHelper helper, BlockPos from, BlockPos to) {
        //? if <26 {
        ChunkPos.rangeClosed(new ChunkPos(helper.absolutePos(from)), new ChunkPos(helper.absolutePos(to))).forEach(chunk -> {
            LevelChunk loaded = helper.getLevel().getChunk(chunk.x, chunk.z);
            loaded.setAllStarts(new HashMap<>());
            loaded.setAllReferences(new HashMap<>(Map.of()));
        });
        //?} else {
        /*ChunkPos.rangeClosed(ChunkPos.containing(helper.absolutePos(from)), ChunkPos.containing(helper.absolutePos(to))).forEach(chunk -> {
            LevelChunk loaded = helper.getLevel().getChunk(chunk.x(), chunk.z());
            loaded.setAllStarts(new HashMap<>());
            loaded.setAllReferences(new HashMap<>(Map.of()));
        });
        *///?}
    }

    private static final class Piece extends StructurePiece {
        private Piece(BoundingBox box) {
            super(StructurePieceType.BURIED_TREASURE_PIECE, 0, box);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                BoundingBox box, ChunkPos chunk, BlockPos pos) {
        }

        @Override
        public Direction getOrientation() {
            return null;
        }
    }
}
