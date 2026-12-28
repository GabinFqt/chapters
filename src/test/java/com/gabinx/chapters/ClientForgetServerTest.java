package com.gabinx.chapters;

import com.gabinx.chapters.stage.ClientStageCache;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientForgetServerTest {
    /** The lock indices share the object that is replaced; the client harness checks them after a real disconnect. */
    @Test
    void stagesOfTheLastServerAreGone() {
        Identifier stage = Identifier.fromNamespaceAndPath("tutorial", "intro");
        ClientStageCache.set(Set.of(stage));
        assertEquals(Set.of(stage), ClientStageCache.snapshot());
        ClientStageCache.forgetServer();
        assertTrue(ClientStageCache.snapshot().isEmpty());
    }
}
