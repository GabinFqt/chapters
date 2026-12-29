package com.gabinx.chapters;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.RestrictionFlags;
import com.gabinx.chapters.logic.ScriptStage;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageDisplay;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/** {@code name} and {@code hidden} of a stage file, and the second name of {@code hideInViewers}. */
class StageDisplayTest {
    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static StageDisplay display(String text) {
        return StageDefinition.fromJson(id("test:stage"), json(text)).display();
    }

    @Test
    void aNameIsATextOrAComponent() {
        assertEquals(StageDisplay.DEFAULT, display("{'items': []}"));
        assertEquals("Iron Age", display("{'name': 'Iron Age'}").name().getString());
        assertEquals(Component.literal("Iron Age"), display("{'name': {'text': 'Iron Age'}}").name());
        assertTrue(display("{'hidden': true}").hidden());
    }

    @Test
    void wrongValuesAreReportedAndIgnored() {
        String text = "{'name': 3, 'hidden': 'yes', 'items': ['a:b']}";
        assertEquals(StageDisplay.DEFAULT, display(text));
        List<String> problems = new ArrayList<>();
        StageJsonCheck.check(json(text), problems::add);
        assertEquals(List.of(
                "\"name\" must be a text, a translation key or a text component, found 3, so it is ignored",
                "\"hidden\" must be true or false, found \"yes\", so it is ignored"), problems);
    }

    /** A script writes them among the flags, which must not be reported as unknown. */
    @Test
    void aScriptMixesThemWithTheFlags() {
        JsonObject options = json("{'name': 'Iron Age', 'hidden': true, 'preventUse': false}");
        assertEquals(json("{'name': 'Iron Age', 'hidden': true, 'restrictions': {'preventUse': false}}"),
                ScriptStage.toFile(List.of(), options, problem -> fail(problem)));
    }

    @Test
    void hideInViewersHasTwoNames() {
        assertFalse(RestrictionFlags.fromJson(json("{'hideInJei': false}")).allows(Restriction.JEI));
        assertFalse(RestrictionFlags.fromJson(json("{'hideInViewers': false}")).allows(Restriction.JEI));
        assertTrue(RestrictionFlags.fromJson(json("{'hideInJei': false, 'hideInViewers': true}")).allows(Restriction.JEI));
        StageDefinition stage = StageDefinition.fromJson(
                id("test:stage"), json("{'items': [{'id': 'a:b', 'hideInViewers': false}]}"));
        assertFalse(stage.entries(ContentKind.ITEM).ids().get(id("a:b")).allows(Restriction.JEI));
    }
}
