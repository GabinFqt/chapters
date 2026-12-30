package com.gabinx.chapters;

import java.nio.file.Files;
import java.nio.file.Path;

/** Finds the sources from a test, which runs in a folder under {@code build/}. */
//? if <26 {
final class ProjectFiles {
//?} else {
/*public final class ProjectFiles {
*///?}
    private ProjectFiles() {
    }

    //? if <26 {
    static Path find(String relative) {
    //?} else {
    /*public static Path find(String relative) {
    *///?}
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            Path candidate = dir.resolve(relative);
            if (Files.exists(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Cannot find " + relative + " above " + Path.of("").toAbsolutePath());
    }
}
