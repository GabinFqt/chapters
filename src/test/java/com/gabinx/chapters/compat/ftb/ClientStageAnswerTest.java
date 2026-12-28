package com.gabinx.chapters.compat.ftb;

import com.gabinx.chapters.stage.ClientStageCache;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A Stage Barrier of FTB Quests asks the client, where only the stages of the local player are known. */
class ClientStageAnswerTest {
    private static final Identifier STAGE = Identifier.parse("test:stage");

    @AfterEach
    void forget() {
        ClientStageCache.forgetServer();
    }

    @Test
    void theLocalPlayerHasTheStagesTheServerSent() {
        assertFalse(ClientStageAnswer.has(true, STAGE));
        ClientStageCache.add(STAGE);
        assertTrue(ClientStageAnswer.has(true, STAGE));
        assertFalse(ClientStageAnswer.has(false, STAGE), "nothing is known about another player");
        ClientStageCache.remove(STAGE);
        assertFalse(ClientStageAnswer.has(true, STAGE));
    }
}
