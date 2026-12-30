package com.gabinx.chapters.stage;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

//? if <26 {
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
//?} else {
/*import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
*///?}

class GatedRecipeTypesTest {
    private static final ResourceLocation CRUSHING = id("crushing");
    private static final ResourceLocation COOKING = id("cooking");
    private static final ResourceLocation CRUSHER = id("crusher");
    private static final ResourceLocation POT = id("pot");
    private static final Map<ResourceLocation, Long> RECIPES = Map.of(CRUSHING, 1L, COOKING, 2L);

    @Test
    void whatWasSeenHoldsForTheSameModsOnly() {
        //? if <26 {
        CompoundTag saved = seen().save(new CompoundTag(), RegistryAccess.EMPTY);
        GatedRecipeTypes same = GatedRecipeTypes.load(saved, "mods");
        //?} else {
        /*Tag saved = GatedRecipeTypes.codec("mods").encodeStart(NbtOps.INSTANCE, seen()).getOrThrow();
        GatedRecipeTypes same = load(saved, "mods");
        *///?}
        same.recipesAre(RECIPES);
        assertEquals(Set.of(CRUSHER), same.blocksOf(CRUSHING));
        assertEquals(Set.of(POT), same.blocksOf(COOKING));
        // An update can move a machine to a list of its own.
        //? if <26 {
        assertEquals(Set.of(), GatedRecipeTypes.load(saved, "other mods").blocksOf(CRUSHING));
        //?} else {
        /*assertEquals(Set.of(), load(saved, "other mods").blocksOf(CRUSHING));
        *///?}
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
    //? if >=26 {
    /*}

    private static GatedRecipeTypes load(Tag saved, String mods) {
        return GatedRecipeTypes.codec(mods).parse(NbtOps.INSTANCE, saved).getOrThrow();
    *///?}
    }

    private static GatedRecipeTypes seen() {
        GatedRecipeTypes seen = new GatedRecipeTypes("mods");
        seen.recipesAre(RECIPES);
        seen.add(CRUSHING, CRUSHER);
        seen.add(COOKING, POT);
        seen.add(null, POT);
        return seen;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("test", path);
    }
}
