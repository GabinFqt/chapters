package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.event.LoadingProblems;
import com.gabinx.chapters.event.UnenforcedRecipes;
import com.gabinx.chapters.logic.UnknownOwner;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSource;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

//? if <26 {
import net.minecraft.world.item.ItemStack;
//?} else {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeMap;
*///?}

/**
 * What the log, {@code /chapters problems} and the login of an operator say about locked recipes that machines of other mods
 * may make. Each test has its own batch: it changes the recipes and the options of the whole server.
 */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class OpenMachinesGameTests {
    private static final String UNENFORCED = "chapters.problems.unenforced";

    /** Two recipe types that no machine asks for. They are in no registry, so the report takes the name of the class. */
    private static final RecipeType<SmeltingRecipe> CRUSHING = RecipeType.simple(id("crushing"));
    private static final RecipeType<SmeltingRecipe> GRINDING = RecipeType.simple(id("grinding"));

    private static class CrushingRecipe extends SmeltingRecipe {
        CrushingRecipe() {
            // Locked by the stage e2e_stations.
            //? if <26 {
            super("", CookingBookCategory.MISC, Ingredient.of(Items.DIRT), new ItemStack(Items.GREEN_DYE), 0, 200);
            //?} else {
            /*super(new Recipe.CommonInfo(true), new AbstractCookingRecipe.CookingBookInfo(CookingBookCategory.MISC, ""),
                    Ingredient.of(Items.DIRT), new ItemStackTemplate(Items.GREEN_DYE), 0, 200);
            *///?}
        }

        @Override
        //? if <26 {
        public RecipeType<?> getType() {
        //?} else {
        /*public RecipeType<SmeltingRecipe> getType() {
        *///?}
            return CRUSHING;
        }
    }

    private static final class GrindingRecipe extends CrushingRecipe {
        @Override
        //? if <26 {
        public RecipeType<?> getType() {
        //?} else {
        /*public RecipeType<SmeltingRecipe> getType() {
        *///?}
            return GRINDING;
        }
    }

    @GameTest(template = "empty", batch = "chaptersopenmachineson", timeoutTicks = 40)
    public static void openRecipeTypes_areOneWarning(GameTestHelper helper) throws CommandSyntaxException {
        E2eSupport.prepare(helper);
        MinecraftServer server = helper.getLevel().getServer();
        int before = problems(server).count;
        withOpenRecipes(server, () -> {
            for (UnknownOwner unknown : UnknownOwner.values()) {
                ChaptersConfig.MACHINES_WITHOUT_OWNER.set(unknown);
                Report report = problems(server);
                helper.assertTrue(report.count == before + 2 && report.says("CrushingRecipe") && report.says("GrindingRecipe"),
                        "both types are open with machinesWithoutOwner = " + unknown + ", said " + report.lines);
            }
            helper.assertTrue(toldAtLogin(helper).contains(UNENFORCED), "an operator should read it at login");
            // As if the recipes were new.
            List<RecipeHolder<?>> open = List.copyOf(server.getRecipeManager().getRecipes());
            //? if <26 {
            server.getRecipeManager().replaceRecipes(List.of());
            count(server);
            server.getRecipeManager().replaceRecipes(open);
            //?} else {
            /*E2eSupport.setRecipes(server.getRecipeManager(), RecipeMap.create(List.of()));
            count(server);
            E2eSupport.setRecipes(server.getRecipeManager(), RecipeMap.create(open));
            *///?}
            List<String> log = logOf(() -> count(server));
            helper.assertTrue(log.size() == 1 && log.getFirst().startsWith("WARN") && log.getFirst().contains("2 recipe types")
                    && log.getFirst().contains("CrushingRecipe (2)") && log.getFirst().contains("GrindingRecipe (1)"),
                    "one warning for all of them, logged " + log);
            helper.assertTrue(logOf(() -> count(server)).isEmpty(), "and only once");
        });
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chaptersopenmachinesoff", timeoutTicks = 40)
    public static void openRecipeTypes_areNoProblemWithoutMachineLocks(GameTestHelper helper) throws CommandSyntaxException {
        assertQuietWithout(helper, ChaptersConfig.LOCK_MACHINES_BY_OWNER, "lockMachinesByOwner");
    }

    @GameTest(template = "empty", batch = "chaptersopenmachinesother", timeoutTicks = 40)
    public static void openRecipeTypes_areNoProblemWithoutLocksOnOtherMods(GameTestHelper helper) throws CommandSyntaxException {
        assertQuietWithout(helper, ChaptersConfig.LOCK_MACHINES_OF_OTHER_MODS, "lockMachinesOfOtherMods");
    }

    private static void assertQuietWithout(GameTestHelper helper, ModConfigSpec.BooleanValue option, String name)
            throws CommandSyntaxException {
        E2eSupport.prepare(helper);
        MinecraftServer server = helper.getLevel().getServer();
        int before = problems(server).count;
        withOpenRecipes(server, () -> {
            option.set(false);
            Report report = problems(server);
            helper.assertTrue(report.count == before && !report.says("CrushingRecipe"), "a choice is no problem, said " + report.lines);
            helper.assertTrue(report.lines.stream().filter(line -> line.contains("because " + name + " is off")).count() == 1,
                    "the open list should say it once, said " + report.lines);
            helper.assertFalse(toldAtLogin(helper).contains(UNENFORCED), "nothing to read at login");
            List<String> log = logOf(() -> count(server));
            helper.assertTrue(log.size() == 1 && log.getFirst().startsWith("INFO") && log.getFirst().contains("because " + name + " is off"),
                    "one line and no warning, logged " + log);
            option.set(true);
            helper.assertTrue(problems(server).count == before + 2, "they are open problems again with the option");
            helper.assertTrue(logOf(() -> count(server)).stream().anyMatch(line -> line.startsWith("WARN")), "in the log too");
        });
        helper.succeed();
    }

    private interface Check {
        void run() throws CommandSyntaxException;
    }

    /** Puts the recipes and the options back, whatever happens. */
    private static void withOpenRecipes(MinecraftServer server, Check check) throws CommandSyntaxException {
        List<RecipeHolder<?>> usual = List.copyOf(server.getRecipeManager().getRecipes());
        try {
            List<RecipeHolder<?>> withOpen = new ArrayList<>(usual);
            withOpen.addAll(openRecipes());
            //? if <26 {
            server.getRecipeManager().replaceRecipes(withOpen);
            //?} else {
            /*E2eSupport.setRecipes(server.getRecipeManager(), RecipeMap.create(withOpen));
            *///?}
            count(server);
            check.run();
        } finally {
            ChaptersConfig.LOCK_MACHINES_BY_OWNER.set(true);
            ChaptersConfig.LOCK_MACHINES_OF_OTHER_MODS.set(true);
            ChaptersConfig.MACHINES_WITHOUT_OWNER.set(UnknownOwner.ALLOW);
            //? if <26 {
            server.getRecipeManager().replaceRecipes(usual);
            //?} else {
            /*E2eSupport.setRecipes(server.getRecipeManager(), RecipeMap.create(usual));
            *///?}
            count(server);
        }
    }

    private static List<RecipeHolder<?>> openRecipes() {
        //? if <26 {
        return List.of(new RecipeHolder<>(id("open_crushing_a"), new CrushingRecipe()),
                new RecipeHolder<>(id("open_crushing_b"), new CrushingRecipe()),
                new RecipeHolder<>(id("open_grinding"), new GrindingRecipe()));
        //?} else {
        /*return List.of(new RecipeHolder<>(key("open_crushing_a"), new CrushingRecipe()),
                new RecipeHolder<>(key("open_crushing_b"), new CrushingRecipe()),
                new RecipeHolder<>(key("open_grinding"), new GrindingRecipe()));
        *///?}
    }

    private static void count(MinecraftServer server) {
        UnenforcedRecipes.onServerStarted(new ServerStartedEvent(server));
    }

    /** What Chapters logs meanwhile, each line behind its level. */
    private static List<String> logOf(Runnable action) {
        List<String> lines = new CopyOnWriteArrayList<>();
        AbstractAppender tap = new AbstractAppender("ChaptersOpenMachines", null, null, true, Property.EMPTY_ARRAY) {
            @Override
            public void append(LogEvent event) {
                lines.add(event.getLevel() + " " + event.getMessage().getFormattedMessage());
            }
        };
        tap.start();
        Logger logger = (Logger) LogManager.getLogger("com.gabinx.chapters.Chapters");
        logger.addAppender(tap);
        try {
            action.run();
        } finally {
            logger.removeAppender(tap);
            tap.stop();
        }
        return lines;
    }

    /** The keys of what a new operator reads in chat. */
    private static List<String> toldAtLogin(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        E2ePlayers.Joined operator = E2ePlayers.join(helper);
        // Not op(): the test server gives its operators level 0.
        //? if <26 {
        server.getPlayerList().getOps().add(new ServerOpListEntry(operator.player().getGameProfile(), 2, false));
        //?} else {
        /*server.getPlayerList().getOps().add(new ServerOpListEntry(operator.player().nameAndId(), LevelBasedPermissionSet.GAMEMASTER, false));
        *///?}
        try {
            LoadingProblems.onLogin(new PlayerEvent.PlayerLoggedInEvent(operator.player()));
        } finally {
            //? if <26 {
            server.getPlayerList().deop(operator.player().getGameProfile());
            //?} else {
            /*server.getPlayerList().deop(operator.player().nameAndId());
            *///?}
        }
        operator.channel().runPendingTasks();
        List<String> keys = new ArrayList<>();
        Object message;
        while ((message = operator.channel().readOutbound()) != null) {
            if (message instanceof ClientboundSystemChatPacket chat
                    && chat.content().getContents() instanceof TranslatableContents contents) {
                keys.add(contents.getKey());
            }
        }
        return keys;
    }

    private record Report(int count, List<String> lines) {
        boolean says(String text) {
            return lines.stream().anyMatch(line -> line.contains(text));
        }
    }

    private static Report problems(MinecraftServer server) throws CommandSyntaxException {
        List<String> lines = new ArrayList<>();
        int count = server.getCommands().getDispatcher().execute("chapters problems",
                server.createCommandSourceStack().withSource(new CommandSource() {
                    @Override
                    public void sendSystemMessage(Component message) {
                        lines.add(message.getString());
                    }

                    @Override
                    public boolean acceptsSuccess() {
                        return true;
                    }

                    @Override
                    public boolean acceptsFailure() {
                        return true;
                    }

                    @Override
                    public boolean shouldInformAdmins() {
                        return false;
                    }
                }));
        return new Report(count, lines);
    }

    //? if >=26 {
    /*private static ResourceKey<Recipe<?>> key(String path) {
        return ResourceKey.create(Registries.RECIPE, id(path));
    }

    *///?}
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("chapters_e2e", path);
    }
}
