package com.gabinx.chapters;

import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.InventoryPlan;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.RestrictionFlags;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageDefinition;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.ClickType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.gabinx.chapters.TutorialFixtures.DIAMOND;
import static com.gabinx.chapters.TutorialFixtures.EMERALD;
import static com.gabinx.chapters.TutorialFixtures.WATER;
import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RestrictionFlagsTest {
    private static final ResourceLocation OAK_PLANKS = id("minecraft:oak_planks");
    private static final ResourceLocation BIRCH_PLANKS = id("minecraft:birch_planks");

    @Test
    void stringOnlyJsonKeepsAllFlags() {
        ResourceLocation stage = id("tutorial:flags_default");
        JsonObject json = new JsonObject();
        JsonArray items = new JsonArray();
        items.add(DIAMOND.toString());
        json.add("items", items);

        StageDefinition def = StageDefinition.fromJson(stage, json);
        assertEquals(RestrictionFlags.ALL, def.entries(ContentKind.ITEM).ids().get(DIAMOND));
    }

    @Test
    void entryOverrideDisablesJeiButKeepsLock() {
        ResourceLocation stage = id("tutorial:flags_jei");
        JsonObject json = new JsonObject();
        JsonArray items = new JsonArray();
        JsonObject entry = new JsonObject();
        entry.addProperty("id", EMERALD.toString());
        entry.addProperty("hideInJei", false);
        items.add(entry);
        json.add("items", items);

        StageBook book = new StageBook(TutorialFixtures.tutorialCatalog());
        book.replaceDatapack(Map.of(stage, StageDefinition.fromJson(stage, json)));

        assertTrue(book.isLocked(ContentKind.ITEM, EMERALD, Set.of()));
        assertFalse(book.isRestricted(ContentKind.ITEM, EMERALD, Set.of(), Restriction.JEI));
        assertTrue(book.isRestricted(ContentKind.ITEM, EMERALD, Set.of(), Restriction.PICKUP));
        assertFalse(book.index().stages(ContentKind.ITEM, Restriction.JEI).containsKey(EMERALD));
        assertTrue(book.index().stages(ContentKind.ITEM).containsKey(EMERALD));
    }

    @Test
    void dropFromInventoryFalseSkipsSlotsToDrop() {
        ResourceLocation stage = id("tutorial:flags_inv");
        JsonObject json = new JsonObject();
        JsonObject restrictions = new JsonObject();
        restrictions.addProperty("dropFromInventory", false);
        json.add("restrictions", restrictions);
        JsonArray items = new JsonArray();
        items.add(DIAMOND.toString());
        json.add("items", items);

        StageBook book = new StageBook(TutorialFixtures.tutorialCatalog());
        book.replaceDatapack(Map.of(stage, StageDefinition.fromJson(stage, json)));

        assertTrue(book.isLocked(ContentKind.ITEM, DIAMOND, Set.of()));
        List<Integer> slots = InventoryPlan.slotsToDrop(List.of(DIAMOND), book, Set.of(), TutorialFixtures::bucketFluid);
        assertEquals(List.of(), slots);
    }

    @Test
    void holdableItemStaysUnusableUnlessTheEntrySaysSo() {
        ResourceLocation stage = id("tutorial:flags_use");
        JsonObject json = new JsonObject();
        JsonObject restrictions = new JsonObject();
        restrictions.addProperty("dropFromInventory", false);
        json.add("restrictions", restrictions);
        JsonArray items = new JsonArray();
        items.add(DIAMOND.toString());
        JsonObject usable = new JsonObject();
        usable.addProperty("id", EMERALD.toString());
        usable.addProperty("preventUse", false);
        items.add(usable);
        json.add("items", items);

        StageBook book = new StageBook(TutorialFixtures.tutorialCatalog());
        book.replaceDatapack(Map.of(stage, StageDefinition.fromJson(stage, json)));

        assertTrue(book.isRestricted(ContentKind.ITEM, DIAMOND, Set.of(), Restriction.USE));
        assertFalse(book.isRestricted(ContentKind.ITEM, DIAMOND, Set.of(stage), Restriction.USE));
        assertFalse(book.isRestricted(ContentKind.ITEM, EMERALD, Set.of(), Restriction.USE));
        assertEquals(Set.of(DIAMOND), book.index().stages(ContentKind.ITEM, Restriction.USE).keySet());
    }

    @Test
    void clicksMoveNoLockedStackButCanThrowItOut() {
        String locked = "locked";
        assertEquals(locked, InventoryPlan.lockedStackMoved(ClickType.PICKUP, true, locked, null, null));
        assertEquals(locked, InventoryPlan.lockedStackMoved(ClickType.PICKUP, true, null, locked, null));
        assertEquals(locked, InventoryPlan.lockedStackMoved(ClickType.QUICK_MOVE, true, locked, null, null));
        assertEquals(locked, InventoryPlan.lockedStackMoved(ClickType.SWAP, true, null, null, locked));
        assertEquals(locked, InventoryPlan.lockedStackMoved(ClickType.QUICK_CRAFT, false, null, locked, null));
        assertEquals(locked, InventoryPlan.lockedStackMoved(ClickType.PICKUP_ALL, true, null, locked, null));

        assertNull(InventoryPlan.lockedStackMoved(ClickType.THROW, true, locked, null, null));
        assertNull(InventoryPlan.lockedStackMoved(ClickType.PICKUP, false, null, locked, null));
        assertNull(InventoryPlan.lockedStackMoved(ClickType.PICKUP, true, null, null, null));
    }

    @Test
    void multiStageJeiOrKeepsHideWhileLocked() {
        ResourceLocation stageA = id("tutorial:a_jei");
        ResourceLocation stageB = id("tutorial:b_nojei");

        JsonObject withJei = new JsonObject();
        JsonArray itemsA = new JsonArray();
        itemsA.add(DIAMOND.toString());
        withJei.add("items", itemsA);

        JsonObject noJei = new JsonObject();
        JsonObject restrictions = new JsonObject();
        restrictions.addProperty("hideInJei", false);
        noJei.add("restrictions", restrictions);
        JsonArray itemsB = new JsonArray();
        itemsB.add(DIAMOND.toString());
        noJei.add("items", itemsB);

        StageBook book = new StageBook(TutorialFixtures.tutorialCatalog());
        book.replaceDatapack(Map.of(
                stageA, StageDefinition.fromJson(stageA, withJei),
                stageB, StageDefinition.fromJson(stageB, noJei)
        ));

        assertTrue(book.isRestricted(ContentKind.ITEM, DIAMOND, Set.of(), Restriction.JEI));
        assertTrue(book.index().stages(ContentKind.ITEM, Restriction.JEI).get(DIAMOND).contains(stageA));
        assertFalse(book.index().stages(ContentKind.ITEM, Restriction.JEI).get(DIAMOND).contains(stageB));
    }

    @Test
    void owningHideInJeiFalseStageUnlocksGameplayAndJeiHide() {
        ResourceLocation stageA = id("tutorial:a_jei");
        ResourceLocation stageB = id("tutorial:b_nojei");

        JsonObject withJei = new JsonObject();
        JsonArray itemsA = new JsonArray();
        itemsA.add(DIAMOND.toString());
        withJei.add("items", itemsA);

        JsonObject noJei = new JsonObject();
        JsonObject restrictions = new JsonObject();
        restrictions.addProperty("hideInJei", false);
        noJei.add("restrictions", restrictions);
        JsonArray itemsB = new JsonArray();
        itemsB.add(DIAMOND.toString());
        noJei.add("items", itemsB);

        StageBook book = new StageBook(TutorialFixtures.tutorialCatalog());
        book.replaceDatapack(Map.of(
                stageA, StageDefinition.fromJson(stageA, withJei),
                stageB, StageDefinition.fromJson(stageB, noJei)
        ));

        Set<ResourceLocation> ownedB = Set.of(stageB);
        assertFalse(book.isLocked(ContentKind.ITEM, DIAMOND, ownedB));
        assertFalse(book.isRestricted(ContentKind.ITEM, DIAMOND, ownedB, Restriction.JEI));
        assertFalse(book.isRestricted(ContentKind.ITEM, DIAMOND, ownedB, Restriction.PICKUP));

        Set<ResourceLocation> jeiHidden = ClientStageView.computeFlagRestricted(
                book.index().stages(ContentKind.ITEM), book.index().stages(ContentKind.ITEM, Restriction.JEI), ownedB);
        assertFalse(jeiHidden.contains(DIAMOND));
    }

    @Test
    void multiStageFlagOrWhileLockedUnlocksAllWhenOwningOne() {
        ResourceLocation stageA = id("tutorial:pickup_only");
        ResourceLocation stageB = id("tutorial:inventory_only");

        JsonObject pickupOnly = stageRestrictions(true, false, false, false, false, false);
        JsonArray itemsA = new JsonArray();
        itemsA.add(DIAMOND.toString());
        pickupOnly.add("items", itemsA);

        JsonObject inventoryOnly = stageRestrictions(false, true, false, false, false, false);
        JsonArray itemsB = new JsonArray();
        itemsB.add(DIAMOND.toString());
        inventoryOnly.add("items", itemsB);

        StageBook book = new StageBook(TutorialFixtures.tutorialCatalog());
        book.replaceDatapack(Map.of(
                stageA, StageDefinition.fromJson(stageA, pickupOnly),
                stageB, StageDefinition.fromJson(stageB, inventoryOnly)
        ));

        assertTrue(book.isRestricted(ContentKind.ITEM, DIAMOND, Set.of(), Restriction.PICKUP));
        assertTrue(book.isRestricted(ContentKind.ITEM, DIAMOND, Set.of(), Restriction.INVENTORY));
        assertFalse(book.isRestricted(ContentKind.ITEM, DIAMOND, Set.of(stageA), Restriction.PICKUP));
        assertFalse(book.isRestricted(ContentKind.ITEM, DIAMOND, Set.of(stageA), Restriction.INVENTORY));
    }

    @Test
    void explicitEntryOverridesTagFlagsInSameStage() {
        ResourceLocation stage = id("tutorial:tag_override");
        JsonObject json = new JsonObject();
        JsonArray items = new JsonArray();
        items.add("#minecraft:planks");
        JsonObject override = new JsonObject();
        override.addProperty("id", OAK_PLANKS.toString());
        override.addProperty("preventPickup", false);
        items.add(override);
        json.add("items", items);

        StageBook book = new StageBook(TutorialFixtures.tutorialCatalog());
        book.replaceDatapack(Map.of(stage, StageDefinition.fromJson(stage, json)));

        assertFalse(book.isRestricted(ContentKind.ITEM, OAK_PLANKS, Set.of(), Restriction.PICKUP));
        assertTrue(book.isRestricted(ContentKind.ITEM, BIRCH_PLANKS, Set.of(), Restriction.PICKUP));
        assertTrue(book.isLocked(ContentKind.ITEM, OAK_PLANKS, Set.of()));
    }

    @Test
    void preventTransferFalseKeepsFluidInLockIndexButNotTransferIndex() {
        ResourceLocation stage = id("tutorial:no_transfer");
        JsonObject json = new JsonObject();
        JsonObject restrictions = new JsonObject();
        restrictions.addProperty("preventTransfer", false);
        json.add("restrictions", restrictions);
        JsonArray fluids = new JsonArray();
        fluids.add(WATER.toString());
        json.add("fluids", fluids);

        StageBook book = new StageBook(TutorialFixtures.tutorialCatalog());
        book.replaceDatapack(Map.of(stage, StageDefinition.fromJson(stage, json)));

        assertTrue(book.isLocked(ContentKind.FLUID, WATER, Set.of()));
        assertFalse(book.isRestricted(ContentKind.FLUID, WATER, Set.of(), Restriction.TRANSFER));
        assertFalse(book.index().stages(ContentKind.FLUID, Restriction.TRANSFER).containsKey(WATER));
    }

    @Test
    void preventTravelFalseAllowsDimensionTravelWhileStillLocked() {
        ResourceLocation stage = id("tutorial:no_travel");
        ResourceLocation nether = id("minecraft:the_nether");
        JsonObject json = new JsonObject();
        JsonObject restrictions = new JsonObject();
        restrictions.addProperty("preventTravel", false);
        json.add("restrictions", restrictions);
        JsonArray dimensions = new JsonArray();
        dimensions.add(nether.toString());
        json.add("dimensions", dimensions);

        StageBook book = new StageBook(TutorialFixtures.tutorialCatalog());
        book.replaceDatapack(Map.of(stage, StageDefinition.fromJson(stage, json)));

        assertTrue(book.isLocked(ContentKind.DIMENSION, nether, Set.of()));
        assertFalse(book.isRestricted(ContentKind.DIMENSION, nether, Set.of(), Restriction.TRAVEL));
    }

    @Test
    void allFlagsFalseStillDefinesUnlockKey() {
        ResourceLocation soft = id("tutorial:soft");
        ResourceLocation hard = id("tutorial:hard");

        JsonObject softJson = stageRestrictions(false, false, false, false, false, false);
        JsonArray softItems = new JsonArray();
        softItems.add(DIAMOND.toString());
        softJson.add("items", softItems);

        JsonObject hardJson = new JsonObject();
        JsonArray hardItems = new JsonArray();
        hardItems.add(DIAMOND.toString());
        hardJson.add("items", hardItems);

        StageBook softOnly = new StageBook(TutorialFixtures.tutorialCatalog());
        softOnly.replaceDatapack(Map.of(soft, StageDefinition.fromJson(soft, softJson)));
        assertTrue(softOnly.isLocked(ContentKind.ITEM, DIAMOND, Set.of()));
        assertFalse(softOnly.isRestricted(ContentKind.ITEM, DIAMOND, Set.of(), Restriction.PICKUP));
        assertFalse(softOnly.index().stages(ContentKind.ITEM, Restriction.JEI).containsKey(DIAMOND));

        StageBook book = new StageBook(TutorialFixtures.tutorialCatalog());
        book.replaceDatapack(Map.of(
                soft, StageDefinition.fromJson(soft, softJson),
                hard, StageDefinition.fromJson(hard, hardJson)
        ));

        assertTrue(book.isLocked(ContentKind.ITEM, DIAMOND, Set.of()));
        assertTrue(book.isRestricted(ContentKind.ITEM, DIAMOND, Set.of(), Restriction.PICKUP));
        assertTrue(book.index().stages(ContentKind.ITEM).get(DIAMOND).contains(soft));
        assertTrue(book.index().stages(ContentKind.ITEM, Restriction.JEI).get(DIAMOND).contains(hard));
        assertFalse(book.index().stages(ContentKind.ITEM, Restriction.JEI).get(DIAMOND).contains(soft));

        assertFalse(book.isLocked(ContentKind.ITEM, DIAMOND, Set.of(soft)));
        assertFalse(book.isRestricted(ContentKind.ITEM, DIAMOND, Set.of(soft), Restriction.PICKUP));
    }

    @Test
    void stageDefaultsApplyToStringEntries() {
        ResourceLocation stage = id("tutorial:defaults");
        JsonObject json = new JsonObject();
        JsonObject restrictions = new JsonObject();
        restrictions.addProperty("preventPickup", false);
        restrictions.addProperty("preventCraft", false);
        json.add("restrictions", restrictions);
        JsonArray items = new JsonArray();
        items.add(DIAMOND.toString());
        json.add("items", items);

        StageDefinition def = StageDefinition.fromJson(stage, json);
        RestrictionFlags flags = def.entries(ContentKind.ITEM).ids().get(DIAMOND);
        assertFalse(flags.allows(Restriction.PICKUP));
        assertFalse(flags.allows(Restriction.CRAFT));
        assertTrue(flags.allows(Restriction.INVENTORY));
        assertTrue(flags.allows(Restriction.JEI));
    }


    @Test
    void stationFlagNarrowsCraftFlag() {
        assertTrue(RestrictionFlags.ALL.allows(Restriction.STATION));

        // Packs written before the station flag: a lock that leaves the grid open must leave furnaces open too.
        JsonObject gridOpen = new JsonObject();
        gridOpen.addProperty("preventCraft", false);
        RestrictionFlags open = RestrictionFlags.fromJson(gridOpen);
        assertFalse(open.allows(Restriction.STATION));

        JsonObject gridOnly = new JsonObject();
        gridOnly.addProperty("preventStationCraft", false);
        RestrictionFlags grid = RestrictionFlags.fromJson(gridOnly);
        assertTrue(grid.allows(Restriction.CRAFT));
        assertFalse(grid.allows(Restriction.STATION));

        // Neither side locks stations, so a tag and a namespace merged together must not either.
        assertFalse(open.or(grid).allows(Restriction.STATION));
        assertTrue(open.or(RestrictionFlags.ALL).allows(Restriction.STATION));
    }

    private static JsonObject stageRestrictions(
            boolean preventPickup,
            boolean dropFromInventory,
            boolean preventCraft,
            boolean hideInJei,
            boolean preventTransfer,
            boolean preventTravel
    ) {
        JsonObject json = new JsonObject();
        JsonObject restrictions = new JsonObject();
        restrictions.addProperty("preventPickup", preventPickup);
        restrictions.addProperty("dropFromInventory", dropFromInventory);
        restrictions.addProperty("preventCraft", preventCraft);
        restrictions.addProperty("hideInJei", hideInJei);
        restrictions.addProperty("preventTransfer", preventTransfer);
        restrictions.addProperty("preventTravel", preventTravel);
        json.add("restrictions", restrictions);
        return json;
    }
}
