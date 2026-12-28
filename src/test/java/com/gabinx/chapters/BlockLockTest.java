package com.gabinx.chapters;

import com.gabinx.chapters.logic.BlockLock;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.network.EncodedLockIndex;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockLockTest {
    private static final ResourceLocation STAGE = id("test:stage");

    private static StageBook book(String json) {
        FixedContentCatalog catalog = new FixedContentCatalog();
        BuiltInRegistries.BLOCK.keySet().forEach(block -> catalog.add(ContentKind.BLOCK, block));
        StageBook book = new StageBook(catalog);
        book.replaceDatapack(Map.of(STAGE, StageDefinition.fromJson(STAGE, JsonParser.parseString(json).getAsJsonObject())));
        return book;
    }

    private static boolean locked(StageBook book, Block block, Restriction restriction) {
        return BlockLock.isRestricted(book, block, Set::of, restriction);
    }

    @Test
    void aBlockFollowsTheOneItsItemStandsFor() {
        StageBook book = book("{'blocks': ['minecraft:torch', 'minecraft:cauldron']}");
        for (Block block : new Block[] {Blocks.TORCH, Blocks.WALL_TORCH, Blocks.CAULDRON, Blocks.WATER_CAULDRON}) {
            assertTrue(locked(book, block, Restriction.BREAK), block.toString());
            assertFalse(BlockLock.isRestricted(book, block, () -> Set.of(STAGE), Restriction.BREAK), block.toString());
        }
        assertFalse(locked(book, Blocks.REDSTONE_WALL_TORCH, Restriction.BREAK));
    }

    @Test
    void theOtherFormCanBeLockedAlone() {
        StageBook book = book("{'blocks': ['minecraft:lava_cauldron']}");
        assertTrue(locked(book, Blocks.LAVA_CAULDRON, Restriction.INTERACT));
        assertFalse(locked(book, Blocks.CAULDRON, Restriction.INTERACT));
        assertFalse(locked(book, Blocks.WATER_CAULDRON, Restriction.INTERACT));
    }

    @Test
    void modsExclusionsAndFlagsWork() {
        StageBook book = book("{'blocks': ['@minecraft', '!minecraft:dirt'], 'restrictions': {'preventInteract': false}}");
        assertTrue(locked(book, Blocks.STONE, Restriction.PLACE));
        assertFalse(locked(book, Blocks.STONE, Restriction.INTERACT));
        assertFalse(locked(book, Blocks.DIRT, Restriction.BREAK));
    }

    /** A client refuses a click from this list alone, before the server answers. */
    @Test
    void clientsGetEveryFlagTheyPredict() {
        StageBook book = book("{'blocks': ['minecraft:torch', {'id': 'minecraft:chest', 'preventBreak': false}]}");
        LockIndex sent = EncodedLockIndex.decode(EncodedLockIndex.of(book.index()).bytes()).index();
        Set<ResourceLocation> both = Set.of(id("minecraft:torch"), id("minecraft:chest"));
        assertEquals(both, sent.stages(ContentKind.BLOCK, Restriction.PLACE).keySet());
        assertEquals(both, sent.stages(ContentKind.BLOCK, Restriction.INTERACT).keySet());
        assertEquals(Set.of(id("minecraft:torch")), sent.stages(ContentKind.BLOCK, Restriction.BREAK).keySet());
    }

    @Test
    void aBlockWithoutAnItemIsItsOwnForm() {
        assertSame(Blocks.FIRE, BlockLock.itemForm(Blocks.FIRE));
        assertSame(Blocks.STONE, BlockLock.itemForm(Blocks.STONE));
    }
}
