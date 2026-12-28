package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.ChaptersRegistries;
import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.stage.StageManager;
import dev.ftb.mods.ftblibrary.config.FTBLibraryClientConfig;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;
import java.util.function.Consumer;

import static com.gabinx.chapters.e2e.client.HarnessSteps.check;
import static com.gabinx.chapters.e2e.client.HarnessSteps.command;
import static com.gabinx.chapters.e2e.client.HarnessSteps.settle;
import static com.gabinx.chapters.e2e.client.HarnessSteps.step;
import static com.gabinx.chapters.e2e.client.HarnessSteps.until;

/**
 * Takes the pictures of the store pages with the game's own screenshot code. The rows of the report say that the game
 * was in the right state for each picture. Only a person can say that the picture is good.
 * <p>
 * Without a GPU the client may run ten ticks per frame, so what must be on the picture is counted in frames, not ticks.
 */
final class GalleryScript {
    /** Same size as in {@code build.gradle.kts} and {@code gallery.yml}. */
    private static final int WIDTH = 1920;
    private static final int HEIGHT = 1080;
    /** Leaves 480x270 to the interface: large text, and seven or more columns of items next to a menu. */
    private static final int GUI_SCALE = 4;
    /** The message above the hotbar fades during its last 20 ticks. */
    private static final int MESSAGE_FADE = 20;

    private static final String STAGE = "mypack:iron_age";
    private static final String SEARCH = "iron";
    private static final BlockPos FURNACE = new BlockPos(3, -60, -3);
    private static final BlockPos TABLE = new BlockPos(4, -60, -3);
    private static final BlockPos ORE = new BlockPos(0, -58, -4);
    private static final BlockPos PORTAL = new BlockPos(59, -60, -5);

    private static int frames;
    private static int frameMark;
    private static int busyFrame;
    private static volatile boolean written;

    private GalleryScript() {
    }

    static void build(boolean emi) {
        NeoForge.EVENT_BUS.addListener(GalleryScript::beforeFrame);
        NeoForge.EVENT_BUS.addListener(GalleryScript::afterFrame);
        prepareClient();
        prepareWorld();
        buildWorkshop();
        if (emi) {
            viewerPicture("emi-locked", true, false);
            unlock();
            viewerPicture("emi-unlocked", true, true);
            return;
        }
        viewerPicture("jei-locked", false, false);
        furnacePicture("furnace-locked", false);
        closeMenu();
        itemPicture();
        buildPortal();
        portalPictures();
        standInWorkshop();
        unlock();
        viewerPicture("jei-unlocked", false, true);
        furnacePicture("furnace-unlocked", true);
    }

    private static void beforeFrame(RenderFrameEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.getToasts().clear();
        // Everything shown here is in the log too.
        minecraft.gui.getChat().clearMessages(false);
        if (minecraft.screen != null) {
            // Opening a menu puts the pointer in the middle, where it highlights a slot.
            write(MouseHandler.class, "xpos", minecraft.mouseHandler, 1.0);
            write(MouseHandler.class, "ypos", minecraft.mouseHandler, 1.0);
        }
    }

    private static void afterFrame(RenderFrameEvent.Post event) {
        frames++;
        if (!Minecraft.getInstance().levelRenderer.hasRenderedAllSections()) {
            busyFrame = frames;
        }
    }

    private static void prepareClient() {
        step(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.getWindow().getWidth() < WIDTH || minecraft.getWindow().getHeight() < HEIGHT) {
                minecraft.getWindow().setWindowed(WIDTH, HEIGHT);
            }
            minecraft.options.renderDistance().set(8);
            minecraft.options.bobView().set(false);
            minecraft.options.tutorialStep = TutorialSteps.NONE;
            minecraft.getTutorial().setStep(TutorialSteps.NONE);
            if (ModList.get().isLoaded("ftblibrary")) {
                hideFtbButtons();
            }
        });
        pause(2);
        step(() -> {
            // After the window has its size: a scale too large for the window is lowered.
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.options.guiScale().set(GUI_SCALE);
            minecraft.resizeDisplay();
        });
        check("window", () -> {
            var window = Minecraft.getInstance().getWindow();
            // Larger on a screen with a pixel ratio above 1.
            return window.getWidth() >= WIDTH && window.getHeight() >= HEIGHT && window.getGuiScale() >= GUI_SCALE;
        }, "the window should be at least " + WIDTH + "x" + HEIGHT + " with GUI scale " + GUI_SCALE);
    }

    /** FTB Library puts its buttons over the top left corner of every menu. */
    private static void hideFtbButtons() {
        FTBLibraryClientConfig.SIDEBAR_ENABLED.set(false);
    }

    private static void prepareWorld() {
        command("gamerule sendCommandFeedback false");
        command("gamerule announceAdvancements false");
        command("gamerule doMobSpawning false");
        command("gamerule doDaylightCycle false");
        command("gamerule doWeatherCycle false");
        command("weather clear");
        command("time set 3000");
        command("difficulty peaceful");
        // The test stages come with this mod. Owning them leaves STAGE as the only lock on what the pictures show.
        // Except e2e_use: it shares the iron helmet with STAGE, and one of the two stages is enough to unlock it.
        step(() -> onServer(player -> {
            for (ResourceLocation stage : StageManager.get().stageIds()) {
                if (stage.getNamespace().equals(Chapters.MOD_ID) && !stage.getPath().equals("e2e_use")) {
                    ChaptersAPI.addStage(player, stage);
                }
            }
        }));
        command("gamemode survival");
        command("clear @s");
        command("item replace entity @s hotbar.0 with minecraft:stone_pickaxe");
        command("item replace entity @s hotbar.1 with minecraft:stone_axe");
        command("item replace entity @s hotbar.2 with minecraft:torch 32");
        command("item replace entity @s hotbar.3 with minecraft:bread 12");
        command("item replace entity @s hotbar.4 with minecraft:cobblestone 64");
        command("item replace entity @s inventory.0 with minecraft:raw_iron 23");
        command("item replace entity @s inventory.1 with minecraft:coal 41");
        command("item replace entity @s inventory.2 with minecraft:oak_log 18");
        command("item replace entity @s inventory.3 with minecraft:raw_copper 14");
    }

    /** A small camp in front of a rock face with ore. The player looks north at it. */
    private static void buildWorkshop() {
        standInWorkshop();
        waitForGround("workshop.ground", -14, 14);
        command("fill -14 -60 -12 14 -57 -4 minecraft:stone");
        command("fill -14 -56 -12 14 -56 -4 minecraft:grass_block");
        command("fill -9 -60 -4 -7 -59 -4 minecraft:andesite");
        command("fill 8 -59 -4 10 -58 -4 minecraft:andesite");
        command("setblock -2 -59 -4 minecraft:iron_ore");
        command("setblock -1 -59 -4 minecraft:iron_ore");
        command("setblock -1 -58 -4 minecraft:iron_ore");
        command("setblock 0 -58 -4 minecraft:iron_ore");
        command("setblock 1 -59 -4 minecraft:iron_ore");
        command("setblock -5 -58 -4 minecraft:coal_ore");
        command("setblock -5 -57 -4 minecraft:coal_ore");
        command("setblock -6 -58 -4 minecraft:coal_ore");
        command("setblock 5 -58 -4 minecraft:copper_ore");
        command("setblock 6 -58 -4 minecraft:copper_ore");
        command("setblock 6 -57 -4 minecraft:copper_ore");
        command("fill -5 -61 -3 5 -61 0 minecraft:spruce_planks");
        command("setblock -4 -60 -3 minecraft:barrel[facing=up]");
        command("setblock -4 -59 -3 minecraft:lantern");
        command("setblock -3 -60 -3 minecraft:chest[facing=south]");
        command("setblock 3 -60 -3 minecraft:furnace[facing=south]");
        command("setblock 4 -60 -3 minecraft:crafting_table");
        command("setblock 4 -59 -3 minecraft:lantern");
        command("setblock -7 -60 -2 minecraft:poppy");
        command("setblock -8 -60 -1 minecraft:short_grass");
        command("setblock 7 -60 -2 minecraft:short_grass");
        command("setblock 8 -60 -1 minecraft:dandelion");
        // A tree that finds no room is only a tree less.
        command("place feature minecraft:oak -8 -55 -7");
        command("place feature minecraft:birch 6 -55 -8");
        command("place feature minecraft:oak 11 -55 -6");
        command("place feature minecraft:oak -11 -60 1");
        // A furnace set by a command has no owner. The mod writes this one when a player places it. It must be there
        // before the coal: without an owner nothing is locked, and the furnace would light.
        waitForBlock("workshop.furnace", FURNACE, Blocks.FURNACE);
        step(() -> onServer(player -> player.serverLevel().getBlockEntity(FURNACE)
                .setData(ChaptersRegistries.MACHINE_OWNER, player.getUUID())));
        settle();
        command("item replace block 3 -60 -3 container.0 with minecraft:raw_iron 8");
        command("item replace block 3 -60 -3 container.1 with minecraft:coal 8");
        waitForBlock("workshop.built", ORE, Blocks.IRON_ORE);
        waitForChunks("workshop.drawn");
    }

    private static void standInWorkshop() {
        command("tp @s 0.5 -60 3.5 180 4");
    }

    private static void buildPortal() {
        command("tp @s 60 -60 0.5 180 0");
        waitForGround("portal.ground", 48, 72);
        command("fill 48 -60 -14 72 -58 -9 minecraft:stone");
        command("fill 48 -57 -14 72 -57 -9 minecraft:grass_block");
        command("fill 56 -61 -7 63 -61 -3 minecraft:netherrack");
        command("fill 57 -61 -6 58 -61 -5 minecraft:blackstone");
        command("setblock 62 -61 -4 minecraft:magma_block");
        command("setblock 57 -61 -3 minecraft:magma_block");
        command("setblock 63 -60 -6 minecraft:blackstone");
        command("setblock 56 -60 -6 minecraft:blackstone");
        command("fill 58 -61 -5 61 -57 -5 minecraft:obsidian");
        command("fill 59 -60 -5 60 -58 -5 minecraft:air");
        command("place feature minecraft:oak 53 -56 -11");
        command("place feature minecraft:birch 67 -56 -11");
        command("place feature minecraft:oak 70 -60 -3");
        command("setblock 59 -60 -5 minecraft:fire");
        waitForBlock("portal.lit", PORTAL, Blocks.NETHER_PORTAL);
        waitForChunks("portal.drawn");
    }

    private static void unlock() {
        command("chapters add @s " + STAGE);
    }

    /** The same search in the same menu before and after the stage, so the two files can stand side by side. */
    private static void viewerPicture(String name, boolean emi, boolean unlocked) {
        openMenu(name, TABLE);
        step(() -> {
            if (emi) {
                EmiProbes.search(SEARCH);
            } else {
                JeiProbes.search(SEARCH);
            }
        });
        // Dirt tells whether the search has run. Iron ore is in no stage.
        until(name + ".list", () -> !listed(emi, Items.DIRT)
                        && listed(emi, Items.IRON_ORE)
                        && listed(emi, Items.IRON_INGOT) == unlocked
                        && listed(emi, Items.IRON_HELMET) == unlocked,
                "the search should show iron ore, and ingots and armour only with the stage");
        settle();
        picture(name);
    }

    private static boolean listed(boolean emi, Item item) {
        return emi ? EmiProbes.itemListed(item) : JeiProbes.itemListed(item);
    }

    private static void furnacePicture(String name, boolean unlocked) {
        openMenu(name, FURNACE);
        if (unlocked) {
            until(name + ".burning", () -> furnaceMenu().isLit() && furnaceMenu().getBurnProgress() > 0.4F,
                    "the furnace should smelt once its owner has the stage");
        } else {
            pause(3);
            check(name + ".idle", () -> !furnaceMenu().isLit() && furnaceMenu().getSlot(0).hasItem(),
                    "the furnace should hold its raw iron and not burn");
        }
        picture(name);
    }

    private static AbstractFurnaceMenu furnaceMenu() {
        return (AbstractFurnaceMenu) Minecraft.getInstance().player.containerMenu;
    }

    /** The pickaxe is the one item of the stage with {@code dropFromInventory: false}, so it stays in the hand. */
    private static void itemPicture() {
        command("item replace entity @s hotbar.0 with minecraft:iron_pickaxe");
        // The name of a new item in the hand shows for two seconds, right under the message.
        pause(4);
        messagePicture("item-locked", "chapters.refused.use", () -> {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
        });
        command("item replace entity @s hotbar.0 with minecraft:stone_pickaxe");
    }

    /**
     * The trip is a {@code /tp} from in front of the portal. The mod refuses it in the same event as the portal, and the
     * purple overlay that covers the screen of a player who stands inside stays out of the picture.
     */
    private static void portalPictures() {
        Runnable travel = () -> Minecraft.getInstance().player.connection
                .sendCommand("execute in minecraft:the_nether run tp @s 0.5 80 0.5");
        messagePicture("nether-locked", "chapters.refused.travel", travel);
        command("tp @s 62.5 -60 -1.0 175 8");
        step(() -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        waitForChunks("portal.behind");
        messagePicture("nether-locked-behind", "chapters.refused.travel", travel);
        step(() -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
    }

    /** Opened by the server, as after a right click, so the player does not have to aim at the block. */
    private static void openMenu(String name, BlockPos pos) {
        closeMenu();
        step(() -> onServer(player -> player.openMenu(
                player.serverLevel().getBlockState(pos).getMenuProvider(player.serverLevel(), pos))));
        until(name + ".menu", () -> Minecraft.getInstance().screen != null, "the menu should open");
        settle();
    }

    private static void closeMenu() {
        step(() -> Minecraft.getInstance().player.closeContainer());
        settle();
    }

    /** Repeats the action until its message has been on screen, not fading, for two whole frames. */
    private static void messagePicture(String name, String messageKey, Runnable action) {
        int[] lastFrameWithout = {0};
        int[] ticksToNextTry = {0};
        step(() -> {
            // An older message with the same key would pass for this one.
            Minecraft.getInstance().gui.setOverlayMessage(Component.empty(), false);
            lastFrameWithout[0] = frames;
        });
        until(name + ".message", () -> {
            if (messageShown(messageKey)) {
                return frames >= lastFrameWithout[0] + 2;
            }
            lastFrameWithout[0] = frames;
            if (--ticksToNextTry[0] <= 0) {
                ticksToNextTry[0] = 60;
                action.run();
            }
            return false;
        }, "the message should show above the hotbar");
        save(name);
    }

    private static boolean messageShown(String messageKey) {
        Gui gui = Minecraft.getInstance().gui;
        return read(Gui.class, "overlayMessageString", gui) instanceof Component message
                && message.getContents() instanceof TranslatableContents contents
                && says(contents, messageKey)
                && (int) read(Gui.class, "overlayMessageTime", gui) > MESSAGE_FADE;
    }

    /** The message itself, or inside the one that adds the stage to get. */
    private static boolean says(TranslatableContents message, String key) {
        return message.getKey().equals(key) || Arrays.stream(message.getArgs()).anyMatch(
                arg -> arg instanceof Component part && part.getContents() instanceof TranslatableContents inner
                        && inner.getKey().equals(key));
    }

    private static void picture(String name) {
        step(() -> frameMark = frames);
        until(name + ".frames", () -> frames >= frameMark + 3, "the game should draw frames");
        save(name);
    }

    /** Saves the last frame that was drawn to {@code screenshots/<name>.png}. */
    private static void save(String name) {
        Path file = Minecraft.getInstance().gameDirectory.toPath().resolve(Screenshot.SCREENSHOT_DIR).resolve(name + ".png");
        step(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            written = false;
            try {
                // A file left by an earlier run would pass for this one.
                Files.deleteIfExists(file);
            } catch (IOException e) {
                throw new IllegalStateException("Could not replace " + file, e);
            }
            Screenshot.grab(minecraft.gameDirectory, file.getFileName().toString(), minecraft.getMainRenderTarget(),
                    message -> written = true);
        });
        // Written on another thread. The run must not end before that.
        until(name + ".written", () -> written, "the game should answer after writing the file");
        check(name, () -> file.toFile().length() > 0, "no picture in " + file);
    }

    private static void waitForGround(String id, int west, int east) {
        until(id, () -> isBlock(new BlockPos(west, -61, -14), Blocks.GRASS_BLOCK)
                && isBlock(new BlockPos(east, -61, -14), Blocks.GRASS_BLOCK)
                && isBlock(new BlockPos(west, -61, 4), Blocks.GRASS_BLOCK)
                && isBlock(new BlockPos(east, -61, 4), Blocks.GRASS_BLOCK), "the ground should load");
        settle();
    }

    private static void waitForBlock(String id, BlockPos pos, Block block) {
        until(id, () -> isBlock(pos, block), "the scene should be built");
    }

    private static boolean isBlock(BlockPos pos, Block block) {
        return Minecraft.getInstance().level.getBlockState(pos).is(block);
    }

    /** Waits until the terrain around the player has been built for ten frames in a row. */
    private static void waitForChunks(String id) {
        pause(5);
        step(() -> busyFrame = frames);
        until(id, () -> frames >= busyFrame + 10, "the terrain should be drawn");
    }

    private static void pause(int seconds) {
        for (int i = 0; i < seconds; i++) {
            settle();
        }
    }

    private static void onServer(Consumer<ServerPlayer> action) {
        Minecraft minecraft = Minecraft.getInstance();
        var server = minecraft.getSingleplayerServer();
        UUID uuid = minecraft.player.getUUID();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(uuid)));
    }

    private static Object read(Class<?> owner, String name, Object target) {
        try {
            return field(owner, name).get(target);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void write(Class<?> owner, String name, Object target, double value) {
        try {
            field(owner, name).setDouble(target, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Field field(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(owner.getSimpleName() + " has no field " + name, e);
        }
    }
}
