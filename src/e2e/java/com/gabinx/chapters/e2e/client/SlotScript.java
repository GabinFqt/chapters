package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.compat.AcceptedItems;
import com.gabinx.chapters.hook.HookCheck;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import static com.gabinx.chapters.e2e.client.HarnessSteps.check;
import static com.gabinx.chapters.e2e.client.HarnessSteps.command;
import static com.gabinx.chapters.e2e.client.HarnessSteps.pause;
import static com.gabinx.chapters.e2e.client.HarnessSteps.settle;
import static com.gabinx.chapters.e2e.client.HarnessSteps.step;
import static com.gabinx.chapters.e2e.client.HarnessSteps.until;

/**
 * A recipe slot that accepts two locked items and two free ones, on the real recipe screen of a viewer. The recipe is
 * {@code e2e_slot_choice}: an amethyst shard and quartz are locked and stay visible, a stick and stone are free.
 */
final class SlotScript {
    static final Item OUTPUT = Items.SADDLE;
    /** Every one comes up within its turn, a second each. */
    private static final int ALL_TURNS = 130;

    /** The lowest JEI that Chapters supports has no place for it. */
    //? if <26 {
    private static final Set<String> NOT_IN_JEI_19_19 = Set.of("dark locked items in the tooltip of a slot of JEI");
    //?}

    private static final Set<Item> seen = new HashSet<>();

    /** What the script asks a viewer. */
    interface Viewer {
        void open();

        /** The middle of the slot on the screen, {@code null} while it is not there. */
        int[] slot();

        /** What the slot shows now, with the pointer on it. */
        Item shown();

        /** Whether the tooltip of the slot counts two of four, and lists the locked ones last when the viewer lets us read it. */
        boolean tooltipTells();
    }

    private SlotScript() {
    }

    static void build(String name, Supplier<Viewer> made) {
        Viewer viewer = made.get();
        //? if <26 {
        check(name + ".slot.hooks", () -> NOT_IN_JEI_19_19.containsAll(HookCheck.notShown()), "not shown: " + HookCheck.notShown());
        //?} else {
        /*check(name + ".slot.hooks", () -> HookCheck.notShown().isEmpty(), "not shown: " + HookCheck.notShown());
        *///?}
        command("clear @s");
        settle();
        step(viewer::open);
        until(name + ".slot.open", () -> viewer.slot() != null, 200, "the recipe screen should have the slot");
        step(() -> point(viewer.slot()));
        settle();
        collect(viewer);
        check(name + ".slot.free", () -> seen.equals(Set.of(Items.STICK, Items.STONE)), "the slot should turn through what is free");
        check(name + ".slot.tooltip", viewer::tooltipTells, "the tooltip should count what is free and list the rest last");
        //? if <26 {
        step(() -> Screenshot.grab(Minecraft.getInstance().gameDirectory, "slot-" + name + ".png",
                Minecraft.getInstance().getMainRenderTarget(), message -> { }));
        //?} else {
        /*step(() -> Screenshot.grab(Minecraft.getInstance().gameDirectory, "slot-" + name + ".png",
                Minecraft.getInstance().getMainRenderTarget(), 1, message -> { }));
        *///?}
        settle();
        command("give @s minecraft:stone");
        settle();
        settle();
        collect(viewer);
        check(name + ".slot.carried", () -> seen.equals(Set.of(Items.STONE)), "the slot should show what the player carries");
        command("clear @s");
        step(() -> {
            point(new int[] {1, 1});
            Minecraft.getInstance().setScreen(null);
        });
        settle();
    }

    private static void collect(Viewer viewer) {
        step(seen::clear);
        for (int i = 0; i < ALL_TURNS; i += 5) {
            step(() -> seen.add(viewer.shown()));
            pause(5);
        }
    }

    static boolean lockedLast(AcceptedItems grid) {
        List<Item> items = grid.items().stream().map(ItemStack::getItem).toList();
        return items.size() == 4 && Set.copyOf(items.subList(2, 4)).equals(Set.of(Items.AMETHYST_SHARD, Items.QUARTZ));
    }

    static boolean countsTwoOfFour(Object line) {
        return line instanceof Component text && text.getContents() instanceof TranslatableContents said
                && said.getKey().equals("chapters.tooltip.accepts")
                && said.getArgs()[0].equals(2) && said.getArgs()[1].equals(4);
    }

    static void point(int[] at) {
        Minecraft minecraft = Minecraft.getInstance();
        // Not the scale of the interface: on a dense screen, the window has fewer points than the picture has pixels.
        var window = minecraft.getWindow();
        write("xpos", (at[0] + 0.5) * window.getScreenWidth() / window.getGuiScaledWidth());
        write("ypos", (at[1] + 0.5) * window.getScreenHeight() / window.getGuiScaledHeight());
    }

    private static void write(String name, double value) {
        try {
            Field field = MouseHandler.class.getDeclaredField(name);
            field.setAccessible(true);
            field.setDouble(Minecraft.getInstance().mouseHandler, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
