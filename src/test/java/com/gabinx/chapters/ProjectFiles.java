package com.gabinx.chapters;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Finds the sources from a test, which runs in a folder under {@code versions/<minecraft>/}. */
public final class ProjectFiles {
    /** What Stonecutter puts at the top of a file that the version does not have. */
    private static final String LEFT_OUT = "/*!stonecutter-disabled";

    /** The code of another version inside a file, which Stonecutter has made a comment of. */
    private static final Pattern OTHER_VERSION = Pattern.compile("(?s)(//\\?[^\n]*\\{\\s*)/\\*.*?\\*/(?=//\\?})");

    private ProjectFiles() {
    }

    /** The file of this version of Minecraft when it has its own, or else the one that all of them share. */
    public static Path find(String relative) {
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            Path candidate = dir.resolve(relative);
            if (Files.exists(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Cannot find " + relative + " above " + Path.of("").toAbsolutePath());
    }

    /** Below the project itself, also when the version has a folder of the same name. */
    public static Path shared(String relative) {
        return find("settings.gradle.kts").resolveSibling(relative);
    }

    /**
     * The classes of the mod as this version of Minecraft compiles them, without the ones that only another version has.
     *
     * @param packagePath below {@code com/gabinx/chapters}, or empty for all of them
     */
    public static List<Path> sources(String packagePath) throws IOException {
        Path dir = Path.of(System.getProperty("chapters.sources"), "com/gabinx/chapters", packagePath);
        try (Stream<Path> files = Files.walk(dir)) {
            List<Path> found = files.filter(file -> file.toString().endsWith(".java") && isCompiled(file)).toList();
            if (found.isEmpty()) {
                throw new IllegalStateException("No source in " + dir);
            }
            return found;
        }
    }

    /** The text of a source file, without the code of the other versions. */
    public static String read(Path source) throws IOException {
        return OTHER_VERSION.matcher(Files.readString(source)).replaceAll("$1");
    }

    private static boolean isCompiled(Path file) {
        try (Stream<String> lines = Files.lines(file)) {
            return !lines.findFirst().orElse("").startsWith(LEFT_OUT);
        } catch (IOException e) {
            throw new IllegalStateException(file.toString(), e);
        }
    }
}
