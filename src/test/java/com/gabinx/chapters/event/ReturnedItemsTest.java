package com.gabinx.chapters.event;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What is held for a player must survive a restart, and must not grow for ever. */
class ReturnedItemsTest {
    private static final RegistryOps<Tag> OPS = RegistryAccess
            .fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)
            .createSerializationContext(NbtOps.INSTANCE);
    private static final UUID OWNER = UUID.randomUUID();

    /** A server binds them when it loads its datapacks. */
    @BeforeAll
    static void bindComponents() {
        DataComponentMap components = DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build();
        Items.QUARTZ.builtInRegistryHolder().bindComponents(components);
        Items.STICK.builtInRegistryHolder().bindComponents(components);
    }

    @Test
    void savedAndLoadedAgain() {
        ReturnedItems items = new ReturnedItems();
        assertTrue(items.hold(OWNER, new ItemStack(Items.QUARTZ, 40)));
        assertTrue(items.hold(OWNER, new ItemStack(Items.QUARTZ, 40)));
        CompoundTag saved = save(items);
        assertEquals(2, saved.getListOrEmpty(OWNER.toString()).size(), "80 quartz are one stack of 64 and one of 16");
        assertEquals(saved, save(ReturnedItems.CODEC.parse(OPS, saved).getOrThrow()));
    }

    @Test
    void theItemOfARemovedModCostsNothingElse() {
        ReturnedItems items = new ReturnedItems();
        assertTrue(items.hold(OWNER, new ItemStack(Items.QUARTZ, 40)));
        assertTrue(items.hold(OWNER, new ItemStack(Items.STICK)));
        CompoundTag saved = save(items);
        saved.getListOrEmpty(OWNER.toString()).getCompoundOrEmpty(1).putString("id", "gone:item");
        // The game writes this line. The owner will ask an operator, who has only the log.
        List<String> log = new ArrayList<>();
        ReturnedItems loaded = ReturnedItems.CODEC.parse(OPS, saved).resultOrPartial(log::add).orElseThrow();
        assertTrue(log.toString().contains(OWNER.toString()) && log.toString().contains("gone:item"), log.toString());
        assertEquals(1, save(loaded).getListOrEmpty(OWNER.toString()).size());
    }

    private static CompoundTag save(ReturnedItems items) {
        return (CompoundTag) ReturnedItems.CODEC.encodeStart(OPS, items).getOrThrow();
    }

    @Test
    void aFullStoreTakesNoneOfTheStack() {
        ReturnedItems items = new ReturnedItems();
        for (int i = 0; i < ReturnedItems.MAX_STACKS - 1; i++) {
            assertTrue(items.hold(OWNER, new ItemStack(Items.QUARTZ, 64)));
        }
        assertTrue(items.hold(OWNER, new ItemStack(Items.QUARTZ, 60)));
        assertFalse(items.hold(OWNER, new ItemStack(Items.QUARTZ, 5)), "only four more fit, and a part would be lost");
        assertTrue(items.hold(OWNER, new ItemStack(Items.QUARTZ, 4)));
        assertFalse(items.hold(OWNER, new ItemStack(Items.STICK)));
        assertTrue(items.hold(UUID.randomUUID(), new ItemStack(Items.STICK)), "each player has their own room");
    }
}
