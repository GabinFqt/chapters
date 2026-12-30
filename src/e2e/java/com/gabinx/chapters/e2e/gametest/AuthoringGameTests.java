package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.authoring.GeneratedPack;
import com.gabinx.chapters.authoring.StageDrafts;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStructures;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.e2e.StageSchema;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageGrants.Trigger;
import com.gabinx.chapters.stage.StageManager;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.apache.commons.io.FileUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

//? if >=26 {
/*import net.minecraft.server.permissions.LevelBasedPermissionSet;
*///?}

/** {@code /chapters stage} and {@code /chapters import}. Own batches: they change the locks of the server. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class AuthoringGameTests {
    private static final ResourceLocation BUILT = ResourceLocation.parse("e2eauthor:built");
    private static final ResourceLocation COPIED = ResourceLocation.parse("chapters:e2e_screens");

    /** One operator, the way they build a stage in a world, down to the lock and the file. */
    @GameTest(template = "empty", batch = "chaptersauthoring", timeoutTicks = 1200)
    public static void stage_isBuiltWithCommandsAlone(GameTestHelper helper) throws CommandSyntaxException, IOException {
        E2eSupport.prepare(helper);
        ServerPlayer player = operator(helper);
        MinecraftServer server = player.level().getServer();
        try {
            helper.assertTrue(refusal(player, "stage show").endsWith("none_open"), "a stage must be opened first");
            helper.assertTrue(refusal(player, "stage create built").endsWith("namespace"), "an id without a namespace is a mistake");
            run(player, "stage create " + BUILT);

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ARMADILLO_SCUTE));
            run(player, "stage add hand");
            ItemStack named = new ItemStack(Items.PAPER);
            helper.assertTrue(refusal(player, "stage add hand").endsWith("already"), "the same item twice");
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Pass"));
            player.setItemInHand(InteractionHand.MAIN_HAND, named);
            run(player, "stage add hand exact");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
            run(player, "stage add fluid hand");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            helper.assertTrue(refusal(player, "stage add hand").endsWith("empty_hand"), "nothing in the hand");
            run(player, "stage add #minecraft:swords");
            run(player, "stage add dimension here");

            BlockPos table = new BlockPos(2, 2, 4);
            helper.setBlock(table, Blocks.LOOM);
            look(helper, player, helper.absoluteVec(Vec3.atCenterOf(table)));
            run(player, "stage add block looking-at");
            helper.assertTrue(refusal(player, "stage add entity looking-at").endsWith("nothing"), "no creature there");
            Entity pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(5, 2, 4));
            look(helper, player, pig.getBoundingBox().getCenter());
            run(player, "stage add entity looking-at");

            BlockPos from = new BlockPos(1, 1, 1);
            BlockPos to = new BlockPos(3, 4, 5);
            helper.assertTrue(refusal(player, "stage add structure looking-at").endsWith("nothing"), "no structure there");
            E2eStructures.put(helper, "minecraft:desert_pyramid", from, to);
            try {
                helper.assertTrue(refusal(player, "stage add structure here").endsWith("nothing"), "the player stands outside");
                look(helper, player, helper.absoluteVec(Vec3.atCenterOf(table)));
                run(player, "stage add structure looking-at");
                player.moveTo(helper.absoluteVec(new Vec3(2.5, 2, 2.5)));
                helper.assertTrue(refusal(player, "stage add structure here").endsWith("already"), "it is the same structure");
            } finally {
                E2eStructures.clear(helper, from, to);
            }

            BlockPos stand = new BlockPos(4, 2, 2);
            helper.assertTrue(refusal(player, "stage add screen open").endsWith("no_screen"), "nothing was opened yet");
            helper.setBlock(stand, Blocks.BREWING_STAND);
            player.openMenu(helper.getBlockState(stand).getMenuProvider(helper.getLevel(), helper.absolutePos(stand)));
            player.closeContainer();
            run(player, "stage add screen open");

            run(player, "stage flag entity:minecraft:pig preventSpawn off");
            run(player, "stage flag * preventPickup off");
            run(player, "stage flag minecraft:armadillo_scute lootReplacement minecraft:dirt");
            helper.assertTrue(refusal(player, "stage flag * lootReplacement minecraft:nothing").endsWith("replacement_usage"),
                    "an unknown item cannot replace anything");
            run(player, "stage add mod:@chapters_no_such_mod");
            run(player, "stage requires add " + COPIED);
            run(player, "stage name Built Age");
            run(player, "stage granted-by add kills #minecraft:raiders");
            run(player, "stage granted-by add advancements minecraft:story/smelt_iron");
            helper.assertTrue(refusal(player, "stage granted-by add advancements #minecraft:story").endsWith("bad_grant"),
                    "advancements have no tags");
            run(player, "stage granted-by add items minecraft:stick");
            run(player, "stage granted-by remove items minecraft:stick");
            run(player, "stage global on");
            run(player, "stage add minecraft:stick");
            run(player, "stage remove minecraft:stick");
            run(player, "stage show");
            helper.assertTrue(StageManager.get().get(BUILT).isEmpty(), "nothing is locked before it is saved");
            run(player, "stage save");

            assertLocks(helper, player);
            JsonObject json = file(server, BUILT);
            List<String> problems = StageSchema.load().check(json);
            helper.assertTrue(problems.isEmpty(), "the file does not follow the schema: " + problems);
            json.addProperty("itmes", true);
            helper.assertTrue(!StageSchema.load().check(json).isEmpty(), "the schema check should see a key it does not know");

            // The same files, read by the game.
            server.reloadResources(server.getPackRepository().getSelectedIds()).join();
            assertLocks(helper, player);
        } finally {
            cleanUp(player);
        }
        helper.assertTrue(StageManager.get().get(BUILT).isEmpty(), "the stage should go with the datapack");
        helper.succeed();
    }

    private static void assertLocks(GameTestHelper helper, ServerPlayer player) {
        StageManager stages = StageManager.get();
        helper.assertTrue(stages.get(BUILT).isPresent(), "the stage should be loaded");
        StageDefinition built = stages.get(BUILT).orElseThrow();
        helper.assertTrue(built.global() && built.grants().entries().keySet().equals(Set.of(Trigger.ADVANCEMENTS, Trigger.KILLS))
                && stages.book().grants().givenBy(Trigger.KILLS, ResourceLocation.parse("minecraft:witch")).contains(BUILT),
                "the stage should be of the server, and given by raiders and iron");
        locked(helper, ContentKind.ITEM, "minecraft:armadillo_scute", true);
        locked(helper, ContentKind.ITEM, "minecraft:iron_sword", true);
        helper.assertTrue(ResourceLocation.parse("minecraft:dirt").equals(stages.book().lootReplacement(
                ContentKind.ITEM, ResourceLocation.parse("minecraft:armadillo_scute"))), "loot should give dirt for the scute");
        locked(helper, ContentKind.ITEM, "minecraft:stick", false);
        locked(helper, ContentKind.FLUID, "minecraft:lava", true);
        locked(helper, ContentKind.DIMENSION, player.level().dimension().location().toString(), true);
        locked(helper, ContentKind.BLOCK, "minecraft:loom", true);
        locked(helper, ContentKind.ENTITY, "minecraft:pig", true);
        locked(helper, ContentKind.SCREEN, "minecraft:brewing_stand", true);
        locked(helper, ContentKind.STRUCTURE, "minecraft:desert_pyramid", true);
        helper.assertTrue(!stages.book().index().stages(ContentKind.BLOCK, Restriction.INTERACT)
                .getOrDefault(ResourceLocation.parse("minecraft:loom"), Set.of()).isEmpty(), "the loom should not answer a click");

        // The lock itself, on a player: use is refused, and the pickup that the stage leaves free is not.
        helper.assertTrue(E2eSupport.offerPickup(helper, player, Items.ARMADILLO_SCUTE).isRemoved(),
                "the stage does not stop the pickup");
        E2eSupport.settle(player);
        helper.assertTrue(E2eSupport.count(player, Items.ARMADILLO_SCUTE) == 0, "a locked item should leave the inventory");
    }

    private static void locked(GameTestHelper helper, ContentKind kind, String id, boolean expected) {
        boolean byBuilt = StageManager.get().book().index().stages(kind)
                .getOrDefault(ResourceLocation.parse(id), Set.of()).contains(BUILT);
        helper.assertTrue(byBuilt == expected, kind.noun() + " " + id + (expected ? " should" : " should not") + " need the stage");
    }

    /** What a person wrote stays, in this datapack and in another one, until they say force. */
    @GameTest(template = "empty", batch = "chaptersauthoringfiles", timeoutTicks = 1200)
    public static void stage_neverReplacesTheWorkOfAPerson(GameTestHelper helper) throws CommandSyntaxException, IOException {
        E2eSupport.prepare(helper);
        ServerPlayer player = operator(helper);
        MinecraftServer server = player.level().getServer();
        try {
            helper.assertTrue(refusal(player, "stage create " + COPIED).endsWith("other_file"), "another datapack has it");
            helper.assertTrue(refusal(player, "stage open " + COPIED).endsWith("other_file"), "another datapack has it");
            run(player, "stage create " + COPIED + " force");
            run(player, "stage save");
            JsonObject copy = file(server, COPIED);
            copy.remove("$schema");
            helper.assertTrue(copy.has("screens"), "a forced copy should start from the other file, was " + copy);

            run(player, "stage create " + BUILT);
            run(player, "stage add minecraft:armadillo_scute");
            run(player, "stage save");
            helper.assertTrue(refusal(player, "stage create " + BUILT).endsWith("exists"), "it is there already");
            Path file = path(server, BUILT);
            String byHand = "{\"items\": [\"minecraft:heart_of_the_sea\"]}";
            Files.writeString(file, byHand);
            run(player, "stage add minecraft:conduit");
            helper.assertTrue(refusal(player, "stage save").endsWith("edited_by_hand"), "the file was edited meanwhile");
            helper.assertTrue(Files.readString(file).equals(byHand), "the file should be as the person left it");

            // Dropping the draft and opening it again goes on from the edited file.
            run(player, "stage discard");
            run(player, "stage open " + BUILT);
            run(player, "stage add minecraft:conduit");
            run(player, "stage save force");
            JsonArray items = file(server, BUILT).getAsJsonArray("items");
            helper.assertTrue(items.toString().equals("[\"minecraft:heart_of_the_sea\",\"minecraft:conduit\"]"), "was " + items);
            locked(helper, ContentKind.ITEM, "minecraft:armadillo_scute", false);
        } finally {
            cleanUp(player);
        }
        helper.succeed();
    }

    /** Every word of the commands is offered. */
    @GameTest(template = "empty", batch = "chaptersauthoringcompletion", timeoutTicks = 1200)
    public static void stageCommands_completeWhatIsTyped(GameTestHelper helper) throws CommandSyntaxException, IOException {
        E2eSupport.prepare(helper);
        ServerPlayer player = operator(helper);
        try {
            run(player, "stage create " + BUILT);
            run(player, "stage add minecraft:armadillo_scute");
            offers(helper, player, "stage ", "create", "add", "flag", "save");
            offers(helper, player, "stage open ", COPIED.toString());
            offers(helper, player, "stage add ", "hand", "block", "screen");
            offers(helper, player, "stage add armadillo_s", "minecraft:armadillo_scute");
            offers(helper, player, "stage add #minecraft:swor", "#minecraft:swords");
            offers(helper, player, "stage add @mine", "@minecraft");
            offers(helper, player, "stage add block ", "looking-at");
            offers(helper, player, "stage add entity minecraft:cree", "minecraft:creeper");
            offers(helper, player, "stage add recipe minecraft:iron_pick", "minecraft:iron_pickaxe");
            offers(helper, player, "stage add dimension ", "here", "minecraft:the_nether");
            offers(helper, player, "stage add structure ", "here", "looking-at", "minecraft:desert_pyramid");
            offers(helper, player, "stage add structure #minecraft:vil", "#minecraft:village");
            offers(helper, player, "stage remove ", "minecraft:armadillo_scute");
            offers(helper, player, "stage flag ", "*", "minecraft:armadillo_scute");
            offers(helper, player, "stage flag minecraft:armadillo_scute prev", "preventUse");
            offers(helper, player, "stage flag minecraft:armadillo_scute preventUse ", "on", "off");
            offers(helper, player, "stage requires add ", COPIED.toString());
            offers(helper, player, "import ", "stagelock", "historystages", "progressivestages");
            ServerPlayer visitor = E2ePlayers.join(helper).player();
            helper.assertTrue(suggestions(visitor, "stage ").isEmpty(), "other players should not see the commands");
        } finally {
            cleanUp(player);
        }
        helper.succeed();
    }

    /** The files of the other mod are in the config folder, and the mod is not there. */
    @GameTest(template = "empty", batch = "chaptersimport", timeoutTicks = 1200)
    public static void import_writesStagesThatLock(GameTestHelper helper) throws CommandSyntaxException, IOException {
        E2eSupport.prepare(helper);
        ServerPlayer player = operator(helper);
        MinecraftServer server = player.level().getServer();
        ResourceLocation bronze = ResourceLocation.parse("historystages:bronze_age");
        Path config = FMLPaths.CONFIGDIR.get().resolve("historystages");
        try {
            helper.assertTrue(!Files.exists(config), "the test should not touch files it did not make: " + config);
            helper.assertTrue(refusal(player, "import historystages").endsWith("nothing"), "there is nothing to import");
            Files.createDirectories(config.resolve("global"));
            Files.writeString(config.resolve("global/bronze_age.json"),
                    "{\"display_name\": \"Bronze Age\", \"items\": [\"minecraft:armadillo_scute\"], \"zones\": [\"a\"]}");
            helper.assertTrue(run(player, "import historystages") == 1, "one stage should be written");
            helper.assertTrue(StageManager.get().book().isLocked(
                    ContentKind.ITEM, ResourceLocation.parse("minecraft:armadillo_scute"), Set.of()), "it should lock at once");
            List<String> problems = StageSchema.load().check(file(server, bronze));
            helper.assertTrue(problems.isEmpty(), "the file does not follow the schema: " + problems);
            String report = Files.readString(pack(server).resolve("import-historystages.md"));
            helper.assertTrue(report.contains("\"zones\" is not translated"), "the report was " + report);

            Files.writeString(path(server, bronze), "{}");
            helper.assertTrue(run(player, "import historystages") == 0, "an edited file should stay");
            helper.assertTrue(run(player, "import historystages force") == 1, "force should replace it");
        } finally {
            if (Files.exists(config.resolve("global/bronze_age.json"))) {
                FileUtils.deleteDirectory(config.toFile());
            }
            cleanUp(player);
        }
        helper.succeed();
    }

    private static ServerPlayer operator(GameTestHelper helper) {
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        // Not op(): the test server gives its operators level 0.
        //? if <26 {
        player.level().getServer().getPlayerList().getOps().add(new ServerOpListEntry(player.getGameProfile(), 2, false));
        //?} else {
        /*player.level().getServer().getPlayerList().getOps().add(new ServerOpListEntry(player.nameAndId(), LevelBasedPermissionSet.GAMEMASTER, false));
        *///?}
        return player;
    }

    private static void look(GameTestHelper helper, ServerPlayer player, Vec3 at) {
        // The floor of the structure is at 1.
        player.moveTo(helper.absoluteVec(new Vec3(4.5, 2, 7.5)));
        player.lookAt(EntityAnchorArgument.Anchor.EYES, at);
    }

    private static int run(ServerPlayer player, String command) throws CommandSyntaxException {
        return player.level().getServer().getCommands().getDispatcher().execute("chapters " + command, player.createCommandSourceStack());
    }

    /** The key of the reason, or a failure when the command worked. */
    private static String refusal(ServerPlayer player, String command) {
        try {
            run(player, command);
        } catch (CommandSyntaxException refused) {
            return refused.getRawMessage() instanceof Component message
                    && message.getContents() instanceof TranslatableContents contents ? contents.getKey() : refused.getMessage();
        }
        throw new IllegalStateException("/chapters " + command + " should be refused");
    }

    private static List<String> suggestions(ServerPlayer player, String typed) {
        CommandDispatcher<CommandSourceStack> dispatcher = player.level().getServer().getCommands().getDispatcher();
        return dispatcher.getCompletionSuggestions(dispatcher.parse("chapters " + typed, player.createCommandSourceStack()))
                .join().getList().stream().map(Suggestion::getText).toList();
    }

    private static void offers(GameTestHelper helper, ServerPlayer player, String typed, String... expected) {
        List<String> offered = suggestions(player, typed);
        helper.assertTrue(offered.containsAll(List.of(expected)), "'" + typed + "' offers " + offered);
    }

    private static Path pack(MinecraftServer server) {
        return server.getWorldPath(LevelResource.DATAPACK_DIR).resolve(GeneratedPack.NAME);
    }

    private static Path path(MinecraftServer server, ResourceLocation stage) {
        return pack(server).resolve("data/" + stage.getNamespace() + "/chapters/stages/" + stage.getPath() + ".json");
    }

    private static JsonObject file(MinecraftServer server, ResourceLocation stage) throws IOException {
        return JsonParser.parseString(Files.readString(path(server, stage))).getAsJsonObject();
    }

    /** The other tests need the stages as they were. */
    private static void cleanUp(ServerPlayer player) throws IOException {
        MinecraftServer server = player.level().getServer();
        for (ResourceLocation stage : List.of(BUILT, COPIED)) {
            StageDrafts.get().drop(stage);
        }
        //? if <26 {
        server.getPlayerList().deop(player.getGameProfile());
        //?} else {
        /*server.getPlayerList().deop(player.nameAndId());
        *///?}
        FileUtils.deleteDirectory(pack(server).toFile());
        server.getPackRepository().reload();
        server.reloadResources(server.getPackRepository().getSelectedIds()).join();
    }
}
