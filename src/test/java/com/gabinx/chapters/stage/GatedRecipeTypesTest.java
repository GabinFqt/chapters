package com.gabinx.chapters.stage;

import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GatedRecipeTypesTest {
    private static final Identifier CRUSHING = id("crushing");
    private static final Identifier COOKING = id("cooking");
    private static final Identifier CRUSHER = id("crusher");
    private static final Identifier POT = id("pot");
    private static final Map<Identifier, Long> RECIPES = Map.of(CRUSHING, 1L, COOKING, 2L);

    @Test
    void whatWasSeenHoldsForTheSameModsOnly() {
        Tag saved = GatedRecipeTypes.codec("mods").encodeStart(NbtOps.INSTANCE, seen()).getOrThrow();
        GatedRecipeTypes same = load(saved, "mods");
        same.recipesAre(RECIPES);
        assertEquals(Set.of(CRUSHER), same.blocksOf(CRUSHING));
        assertEquals(Set.of(POT), same.blocksOf(COOKING));
        // An update can move a machine to a list of its own.
        assertEquals(Set.of(), load(saved, "other mods").blocksOf(CRUSHING));
    }

    /** While nothing locks a craft no recipe is read, and that alone says nothing. */
    @Test
    void otherRecipesForgetTheirTypeOnly() {
        GatedRecipeTypes seen = seen();
        seen.recipesAre(Map.of());
        assertEquals(Set.of(CRUSHER), seen.blocksOf(CRUSHING));
        seen.recipesAre(Map.of(CRUSHING, 3L, COOKING, 2L));
        assertEquals(Set.of(), seen.blocksOf(CRUSHING));
        assertEquals(Set.of(POT), seen.blocksOf(COOKING));
        seen.add(CRUSHING, CRUSHER);
        assertEquals(Set.of(CRUSHER), seen.blocksOf(CRUSHING), "and the machine is seen again");
    }

    private static GatedRecipeTypes load(Tag saved, String mods) {
        return GatedRecipeTypes.codec(mods).parse(NbtOps.INSTANCE, saved).getOrThrow();
    }

    private static GatedRecipeTypes seen() {
        GatedRecipeTypes seen = new GatedRecipeTypes("mods");
        seen.recipesAre(RECIPES);
        seen.add(CRUSHING, CRUSHER);
        seen.add(COOKING, POT);
        seen.add(null, POT);
        return seen;
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("test", path);
    }
}
