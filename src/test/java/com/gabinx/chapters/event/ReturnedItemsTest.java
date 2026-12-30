package com.gabinx.chapters.event;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

//? if <26 {
import com.gabinx.chapters.Chapters;
import net.minecraft.nbt.ListTag;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
//?} else {
/*import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import org.junit.jupiter.api.BeforeAll;
*///?}

/** What is held for a player must survive a restart, and must not grow for ever. */
class ReturnedItemsTest {
    //? if <26 {
    private static final RegistryAccess REGISTRIES = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    private static final UUID OWNER = UUID.randomUUID();
    //?} else {
    /*private static final RegistryOps<Tag> OPS = RegistryAccess
            .fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)
            .createSerializationContext(NbtOps.INSTANCE);
    private static final UUID OWNER = UUID.randomUUID();

    /^* A server binds them when it loads its datapacks. ^/
    @BeforeAll
    static void bindComponents() {
        DataComponentMap components = DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build();
        Items.QUARTZ.builtInRegistryHolder().bindComponents(components);
        Items.STICK.builtInRegistryHolder().bindComponents(components);
    }
    *///?}

    @Test
    void savedAndLoadedAgain() {
        ReturnedItems items = new ReturnedItems();
        assertTrue(items.hold(OWNER, new ItemStack(Items.QUARTZ, 40)));
        assertTrue(items.hold(OWNER, new ItemStack(Items.QUARTZ, 40)));
        //? if <26 {
        CompoundTag saved = items.save(new CompoundTag(), REGISTRIES);
        assertEquals(2, saved.getList(OWNER.toString(), 10).size(), "80 quartz are one stack of 64 and one of 16");
        assertEquals(saved, ReturnedItems.load(saved, REGISTRIES).save(new CompoundTag(), REGISTRIES));
        //?} else {
        /*CompoundTag saved = save(items);
        assertEquals(2, saved.getListOrEmpty(OWNER.toString()).size(), "80 quartz are one stack of 64 and one of 16");
        assertEquals(saved, save(ReturnedItems.CODEC.parse(OPS, saved).getOrThrow()));
        *///?}
    }

    /** Its mod is gone. The owner will ask an operator, who has only the log. */
    @Test
    //? if <26 {
    void aStackThatCannotBeReadIsNamedInTheLog() {
        CompoundTag stack = new CompoundTag();
        stack.putString("id", "gone_mod:ruby_drill");
        stack.putInt("count", 1);
        ListTag stacks = new ListTag();
        stacks.add(stack);
        CompoundTag tag = new CompoundTag();
        tag.put(OWNER.toString(), stacks);

        List<String> lines = new ArrayList<>();
        AbstractAppender tap = new AbstractAppender("returned-items-test", null, null, true, Property.EMPTY_ARRAY) {
            @Override
            public void append(LogEvent event) {
                lines.add(event.getMessage().getFormattedMessage());
            }
        };
        tap.start();
        Logger log = (Logger) LogManager.getLogger(Chapters.class);
        log.addAppender(tap);
        try {
            ReturnedItems.load(tag, REGISTRIES);
        } finally {
            log.removeAppender(tap);
        }
        assertTrue(lines.stream().anyMatch(line -> line.contains(OWNER.toString()) && line.contains("gone_mod:ruby_drill")),
                lines.toString());
    //?} else {
    /*void theItemOfARemovedModCostsNothingElse() {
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
    *///?}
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
