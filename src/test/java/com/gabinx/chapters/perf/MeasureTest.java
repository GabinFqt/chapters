package com.gabinx.chapters.perf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeasureTest {
    @Test
    void aTimeFailsOnlyAboveTwiceItsLimit() {
        double limit = 10 * MachineSpeed.factor();
        assertFalse(Measure.time("a", limit, "ms", 10).overLimit());
        Measure slow = Measure.time("a", 1.9 * limit, "ms", 10);
        assertTrue(slow.overLimit());
        assertFalse(slow.fails());
        assertTrue(Measure.time("a", 2.1 * limit, "ms", 10).fails());
    }

    @Test
    void aSizeFailsAboveItsLimitOnAnyMachine() {
        assertFalse(Measure.exact("a", 100, "bytes", 100).fails());
        assertTrue(Measure.exact("a", 101, "bytes", 100).fails());
        assertTrue(Measure.exact("a", 1, "payloads", 0).fails());
    }

    @Test
    void theLineHasNoLimitForANumberThatIsOnlyShown() {
        assertEquals("reload_ms\t3.00000\tms\t\t", Measure.shown("reload_ms", 3, "ms").line());
        assertEquals("a\t1.00000\tKiB\t2.00000\t2.00000", Measure.exact("a", 1, "KiB", 2).line());
    }
}
