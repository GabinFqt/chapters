package com.gabinx.chapters.e2e.bare;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.stage.StageManager;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Datapack stages on a server with no optional mod. KubeJS binds tags early, so its presence hides a lock index that
 * was built too soon. No stage of this pack may use a dimension tag or namespace: that forces a second rebuild after
 * the server start, which hides the same defect.
 */
@GameTestHolder("chapters_bare")
@PrefixGameTestTemplate(false)
public class BareGameTests {
    private static final ResourceLocation TAGS = id("tags");

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tags_lockFromFirstStart(GameTestHelper helper) {
        helper.assertFalse(ModList.get().isLoaded("kubejs"), "this run must not load KubeJS");
        helper.assertFalse(StageManager.get().book().needsRunningServer(), "a dimension tag would hide the defect");
        helper.assertTrue(
                StageManager.get().book().index().stages(ContentKind.ITEM)
                        .getOrDefault(BuiltInRegistries.ITEM.getKey(Items.OAK_PLANKS), Set.of()).contains(TAGS),
                "oak planks should be locked through #minecraft:planks");
        helper.assertTrue(
                StageManager.get().book().index().stages(ContentKind.FLUID)
                        .getOrDefault(BuiltInRegistries.FLUID.getKey(Fluids.LAVA), Set.of()).contains(TAGS),
                "lava should be locked through #minecraft:lava");
        helper.succeed();
    }

    /** {@code bad_shape.json} has a string where a list belongs. It used to stop the whole server load. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void badStageFile_isSkippedAlone(GameTestHelper helper) {
        helper.assertTrue(StageManager.get().get(id("bad_shape")).isEmpty(), "the bad file should define no stage");
        helper.assertTrue(StageManager.get().get(id("mistakes")).isPresent(), "a file with bad entries should still load");
        helper.assertTrue(
                StageManager.get().book().index().stages(ContentKind.ITEM).containsKey(BuiltInRegistries.ITEM.getKey(Items.EMERALD)),
                "the good entry of that file should still lock");
        helper.assertTrue(
                StageManager.get().filesWithoutStage().equals(List.of("data/chapters_bare/chapters/stages/bad_shape.json")),
                "the start should remember which file is broken, found " + StageManager.get().filesWithoutStage());
        helper.succeed();
    }

    /** Nobody is online yet, so the log is the only place where the owner of the server can see it. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void brokenFile_isToldOnceTheServerRuns(GameTestHelper helper) throws IOException {
        List<String> log = Files.readAllLines(FMLPaths.GAMEDIR.get().resolve("logs/latest.log"));
        List<String> told = log.stream().filter(line -> line.contains("LOCKS ARE OPEN")).toList();
        helper.assertTrue(told.size() == 1, "one warning should sum it up, found " + told);
        helper.assertTrue(
                log.subList(log.indexOf(told.getFirst()), log.size()).stream()
                        .limit(5).anyMatch(line -> line.contains("chapters_bare/chapters/stages/bad_shape.json")),
                "it should name the broken file");
        helper.succeed();
    }

    /** The two bad files again, as an operator reads them: the reason, and every mistake that the load counted. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void problemsCommand_tellsWhatTheLoadFound(GameTestHelper helper) throws CommandSyntaxException {
        List<String> lines = new ArrayList<>();
        MinecraftServer server = helper.getLevel().getServer();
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
        helper.assertTrue(count == StageManager.get().problemCount() + 1, "every problem should count, said " + lines);
        helper.assertTrue(lines.stream().anyMatch(line -> line.contains("bad_shape.json") && line.contains("must be a list")),
                "the broken file should come with its reason, said " + lines);
        helper.assertTrue(lines.stream().anyMatch(line -> line.contains("unknown item 'minecraft:emerlad'")
                && line.contains("hideInJei")), "the mistakes should be listed, said " + lines);
        helper.assertTrue(lines.stream().noneMatch(line -> line.contains("server log")), "nothing is left out, said " + lines);
        helper.succeed();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("chapters_bare", path);
    }
}
