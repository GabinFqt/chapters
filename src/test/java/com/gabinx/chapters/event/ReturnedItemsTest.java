package com.gabinx.chapters.event;

import com.gabinx.chapters.Chapters;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What is held for a player must survive a restart, and must not grow for ever. */
class ReturnedItemsTest {
    private static final RegistryAccess REGISTRIES = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    private static final UUID OWNER = UUID.randomUUID();

    @Test
    void savedAndLoadedAgain() {
        ReturnedItems items = new ReturnedItems();
        assertTrue(items.hold(OWNER, new ItemStack(Items.QUARTZ, 40)));
        assertTrue(items.hold(OWNER, new ItemStack(Items.QUARTZ, 40)));
        CompoundTag saved = items.save(new CompoundTag(), REGISTRIES);
        assertEquals(2, saved.getList(OWNER.toString(), 10).size(), "80 quartz are one stack of 64 and one of 16");
        assertEquals(saved, ReturnedItems.load(saved, REGISTRIES).save(new CompoundTag(), REGISTRIES));
    }

    /** Its mod is gone. The owner will ask an operator, who has only the log. */
    @Test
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
