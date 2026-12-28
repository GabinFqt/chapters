package com.gabinx.chapters.event;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Another mod with other classes than expected must not stop the game, and the operators must hear about it. */
class LoadingProblemsTest {
    @AfterEach
    void forget() throws ReflectiveOperationException {
        var field = LoadingProblems.class.getDeclaredField("NOT_CONNECTED");
        field.setAccessible(true);
        ((List<?>) field.get(null)).clear();
    }

    @Test
    void aFailedConnectionIsReported() {
        assertTrue(LoadingProblems.connect("Good Mod", () -> { }));
        assertDoesNotThrow(LoadingProblems::requireNone);

        assertFalse(LoadingProblems.connect("Changed Mod (its feature)", () -> {
            throw new NoSuchMethodError("moved");
        }));
        var refused = assertThrows(IllegalStateException.class, LoadingProblems::requireNone, "strictLoading counts it too");
        assertTrue(refused.getMessage().contains("Changed Mod (its feature)"));
        assertFalse(refused.getMessage().contains("Good Mod"));
        assertTrue(LoadingProblems.lines().toString().contains("Changed Mod (its feature)"), "operators read it at login");
    }
}
