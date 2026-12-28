package com.gabinx.chapters.command;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.authoring.GeneratedPack;
import com.gabinx.chapters.authoring.importer.ImportSource;
import com.gabinx.chapters.authoring.importer.StageImport;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageFile;
import com.gabinx.chapters.stage.StageManager;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.neoforged.fml.loading.FMLPaths;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * {@code /chapters import <mod>}: writes the stages of another stage mod as stage files, with a report of what Chapters
 * does not do. That mod does not have to be installed, only its files.
 */
final class ImportCommand {
    private ImportCommand() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> imports() {
        LiteralArgumentBuilder<CommandSourceStack> command =
                Commands.literal("import").requires(ChaptersCommand.OPERATOR);
        for (ImportSource from : ImportSource.values()) {
            command.then(Commands.literal(from.id())
                    .executes(ctx -> run(ctx.getSource(), from, false))
                    .then(Commands.literal("force").executes(ctx -> run(ctx.getSource(), from, true))));
        }
        return command;
    }

    private static int run(CommandSourceStack source, ImportSource from, boolean force) throws CommandSyntaxException {
        MinecraftServer server = source.getServer();
        try {
            Map<String, String> files = filesOf(server, from);
            StageImport read = from.read(files, BuiltInRegistries.BLOCK::containsKey);
            if (read.stages().isEmpty()) {
                throw StageEditCommand.error("commands.chapters.import.nothing", from.title(), placesOf(from));
            }
            GeneratedPack pack = GeneratedPack.of(server);
            Map<ResourceLocation, JsonObject> written = new LinkedHashMap<>();
            List<String> kept = new ArrayList<>();
            for (Map.Entry<ResourceLocation, StageFile> stage : read.stages().entrySet()) {
                if (!force && isOfAPerson(pack, stage.getKey())) {
                    kept.add(stage.getKey().toString());
                } else {
                    pack.write(stage.getKey(), stage.getValue());
                    written.put(stage.getKey(), stage.getValue().json());
                }
            }
            Path report = pack.writeReport("import-" + from.id() + ".md", read.report(from.title(), kept));
            GeneratedPack.enable(server);
            StageManager.get().updateFiles(written);
            source.sendSuccess(() -> Component.translatable(
                    "commands.chapters.import.done", written.size(), from.title(), read.notes().size()), true);
            if (!kept.isEmpty()) {
                source.sendSuccess(() -> Component.translatable("commands.chapters.import.kept", kept.size()), false);
            }
            source.sendSuccess(() -> Component.translatable("commands.chapters.import.report", pack.shown(report)), false);
            return written.size();
        } catch (IOException | JsonParseException | IllegalArgumentException e) {
            Chapters.LOGGER.error("Could not import the stages of {}", from.title(), e);
            throw StageEditCommand.error("commands.chapters.import.failed", from.title());
        }
    }

    /** A file made by hand, here or in another datapack, or a script. */
    private static boolean isOfAPerson(GeneratedPack pack, ResourceLocation stage) throws IOException {
        StageBook book = StageManager.get().book();
        return pack.isEditedByHand(stage) || !pack.has(stage) && book.get(stage).isPresent();
    }

    private static Map<String, String> filesOf(MinecraftServer server, ImportSource from) throws IOException {
        Map<String, String> files = new TreeMap<>();
        if (from.dataFolder() != null) {
            Map<ResourceLocation, Resource> found =
                    server.getResourceManager().listResources(from.dataFolder(), path -> true);
            for (Map.Entry<ResourceLocation, Resource> file : found.entrySet()) {
                try (BufferedReader reader = file.getValue().openAsReader()) {
                    files.put("data/" + file.getKey().getNamespace() + "/" + file.getKey().getPath(),
                            reader.lines().collect(Collectors.joining("\n")));
                }
            }
        }
        Path config = from.configFolder() == null ? null : FMLPaths.CONFIGDIR.get().resolve(from.configFolder());
        if (config != null && Files.isDirectory(config)) {
            try (Stream<Path> paths = Files.walk(config)) {
                for (Path path : paths.filter(ImportCommand::isStageText).toList()) {
                    files.put(config.relativize(path).toString().replace('\\', '/'), Files.readString(path));
                }
            }
        }
        return files;
    }

    /** Logs and pictures can lie next to the stages. */
    private static boolean isStageText(Path path) {
        return Files.isRegularFile(path) && path.toString().matches(".*\\.(json|toml)");
    }

    private static String placesOf(ImportSource from) {
        List<String> places = new ArrayList<>();
        if (from.dataFolder() != null) {
            places.add("data/<namespace>/" + from.dataFolder() + "/");
        }
        if (from.configFolder() != null) {
            places.add("config/" + from.configFolder() + "/");
        }
        return String.join(", ", places);
    }
}
