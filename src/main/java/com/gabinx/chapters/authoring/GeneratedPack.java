package com.gabinx.chapters.authoring;

import com.gabinx.chapters.logic.StageFile;
import com.google.common.hash.Hashing;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * The datapack of this world that the stage commands write: {@code datapacks/chapters_generated}. It remembers what it
 * wrote, so a file that a person made or edited is told apart from one that a command may replace.
 */
public final class GeneratedPack {
    public static final String NAME = "chapters_generated";
    /** Path of each written file and the hash of its text. */
    private static final String WRITTEN = "written_by_commands.json";

    private final Path root;

    public GeneratedPack(Path datapacks) {
        root = datapacks.resolve(NAME).toAbsolutePath().normalize();
    }

    public static GeneratedPack of(MinecraftServer server) {
        return new GeneratedPack(server.getWorldPath(LevelResource.DATAPACK_DIR));
    }

    /** Whether the stage has a file here, whoever wrote it. */
    public boolean has(ResourceLocation stage) {
        return Files.exists(fileOf(stage));
    }

    /** Whether writing this stage would lose the work of a person: its file was made or changed by hand. */
    public boolean isEditedByHand(ResourceLocation stage) throws IOException {
        Path file = fileOf(stage);
        return Files.exists(file) && !hashOf(Files.readString(file)).equals(written().get(nameOf(file)));
    }

    /** @throws JsonParseException when the file is not an object */
    public Optional<StageFile> read(ResourceLocation stage) throws IOException {
        Path file = fileOf(stage);
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        if (JsonParser.parseString(Files.readString(file)) instanceof JsonObject json) {
            return Optional.of(StageFile.of(json));
        }
        throw new JsonParseException("the file must be an object");
    }

    /** Replaces what is there. Ask {@link #isEditedByHand} first. */
    public Path write(ResourceLocation stage, StageFile content) throws IOException {
        Path file = fileOf(stage);
        String text = content.text();
        replace(file, text);
        TreeMap<String, String> written = written();
        written.put(nameOf(file), hashOf(text));
        JsonObject json = new JsonObject();
        written.forEach(json::addProperty);
        replace(root.resolve(WRITTEN), json + "\n");
        writeMeta();
        return file;
    }

    /** A text next to the stages, which the game does not read. */
    public Path writeReport(String name, String text) throws IOException {
        Path file = root.resolve(name);
        replace(file, text);
        writeMeta();
        return file;
    }

    /**
     * Puts the pack among those of the world, without a reload. The next {@code /reload} then reads it. A world that
     * starts again finds it by itself.
     */
    public static void enable(MinecraftServer server) {
        PackRepository packs = server.getPackRepository();
        String id = "file/" + NAME;
        if (packs.getSelectedIds().contains(id)) {
            return;
        }
        packs.reload();
        Set<String> selected = new LinkedHashSet<>(packs.getSelectedIds());
        selected.add(id);
        packs.setSelected(selected);
    }

    /** The path to tell a person: from the folder of the world on. */
    public String shown(Path file) {
        Path world = root.getParent().getParent();
        return world.getFileName() + "/" + world.relativize(file).toString().replace('\\', '/');
    }

    private Path fileOf(ResourceLocation stage) {
        Path stages = root.resolve("data").resolve(stage.getNamespace()).resolve("chapters/stages");
        Path file = stages.resolve(stage.getPath() + ".json");
        // Dots and slashes are allowed in an id, so "a:../../x" is one, and so is "..:x".
        if (!file.normalize().equals(file) || !file.startsWith(stages)) {
            throw new IllegalArgumentException("'" + stage + "' is not a file name");
        }
        return file;
    }

    private String nameOf(Path file) {
        return root.relativize(file).toString().replace('\\', '/');
    }

    private void writeMeta() throws IOException {
        Path meta = root.resolve("pack.mcmeta");
        if (Files.exists(meta)) {
            return;
        }
        JsonObject pack = new JsonObject();
        pack.addProperty("description", "Stages written with /chapters stage and /chapters import");
        //? if <26 {
        pack.addProperty("pack_format", SharedConstants.getCurrentVersion().getPackVersion(PackType.SERVER_DATA));
        //?} else {
        /*int format = SharedConstants.getCurrentVersion().packVersion(PackType.SERVER_DATA).major();
        pack.addProperty("min_format", format);
        pack.addProperty("max_format", format);
        *///?}
        JsonObject json = new JsonObject();
        json.add("pack", pack);
        replace(meta, json + "\n");
    }

    private TreeMap<String, String> written() throws IOException {
        TreeMap<String, String> hashes = new TreeMap<>();
        Path file = root.resolve(WRITTEN);
        if (Files.exists(file)) {
            try {
                JsonParser.parseString(Files.readString(file)).getAsJsonObject().asMap()
                        .forEach((name, hash) -> hashes.put(name, hash.getAsString()));
            } catch (JsonParseException | IllegalStateException e) {
                // Then every file counts as written by hand, which only asks for 'force'.
                hashes.clear();
            }
        }
        return hashes;
    }

    /** Line ends and spaces at the end do not make a file another one: git and editors change them. */
    private static String hashOf(String text) {
        byte[] bytes = text.replace("\r\n", "\n").strip().getBytes(StandardCharsets.UTF_8);
        return Hashing.sha256().hashBytes(bytes).toString();
    }

    /** In one step, so that a full disk or a crash leaves the old file. */
    private static void replace(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Path part = file.resolveSibling(file.getFileName() + ".part");
        Files.writeString(part, text);
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
