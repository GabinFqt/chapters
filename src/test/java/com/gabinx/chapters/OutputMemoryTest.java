package com.gabinx.chapters;

import com.gabinx.chapters.logic.OutputMemory;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OutputMemoryTest {
    private final OutputMemory<String, Integer, String> memory = new OutputMemory<>();

    @Test
    void theNextStartFindsARecipeWithTheSameContent() {
        memory.remember("crush", 1, "gravel");
        memory.forgetUnused();
        assertEquals(Optional.of("gravel"), memory.find("crush", 1));
        assertEquals(Optional.empty(), memory.find("crush", 2), "the recipe was changed under the same id");
        assertEquals(Optional.empty(), memory.find("press", 1));
    }

    @Test
    void whatOneStartDidNotUseIsForgotten() {
        memory.remember("crush", 1, "gravel");
        memory.remember("press", 1, "plate");
        memory.forgetUnused();
        memory.find("crush", 1);
        memory.forgetUnused();
        assertEquals(1, memory.size());
        assertEquals(Optional.of("gravel"), memory.find("crush", 1));
        assertEquals(Optional.empty(), memory.find("press", 1));
    }

    /** The player leaves before the first pass is over. */
    @Test
    void aStartThatWasCutShortKeepsWhatItLearned() {
        memory.remember("crush", 1, "gravel");
        assertEquals(Optional.of("gravel"), memory.find("crush", 1));
    }
}
