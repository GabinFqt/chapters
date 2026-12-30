package com.gabinx.chapters.event;

import com.gabinx.chapters.api.ChaptersExtensions;
import com.gabinx.chapters.hook.InstalledMods;
import com.gabinx.chapters.stage.Extensions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Another mod with other classes than expected must not stop the game, and the operators must hear about it. */
class LoadingProblemsTest {
    @AfterEach
    void forget() throws ReflectiveOperationException {
        for (String name : List.of("NOT_CONNECTED", "SLOWER")) {
            var field = LoadingProblems.class.getDeclaredField(name);
            field.setAccessible(true);
            ((Collection<?>) field.get(null)).clear();
        }
        Extensions.notEnforced().clear();
    }

    @Test
    void aSlowerWayIsNoLockThatIsOff() {
        assertTrue(LoadingProblems.worksSlower("a viewer"));
        assertFalse(LoadingProblems.worksSlower("a viewer"), "said once");
        assertDoesNotThrow(LoadingProblems::requireNone);
        assertTrue(LoadingProblems.slower().contains("a viewer"));
    }

    @Test
    void aModInAnotherVersionIsReported() {
        LoadingProblems.reportLeftOut(List.of(new InstalledMods.LeftOut("jei", "20.1", "Chapters works with JEI 19.")));
        assertThrows(IllegalStateException.class, LoadingProblems::requireNone);
        assertTrue(LoadingProblems.lines().toString().contains("jei 20.1. Chapters works with JEI 19."));
    }

    @Test
    void whatAnotherModReportsCountsToo() {
        ChaptersExtensions.reportNotEnforced("the ovens of My Machines");
        assertThrows(IllegalStateException.class, LoadingProblems::requireNone);
        assertTrue(LoadingProblems.lines().toString().contains("the ovens of My Machines"));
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
