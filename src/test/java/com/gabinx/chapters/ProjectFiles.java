package com.gabinx.chapters;

import java.nio.file.Files;
import java.nio.file.Path;

/** Finds the sources from a test, which runs in a folder under {@code build/}. */
public final class ProjectFiles {
    private ProjectFiles() {
    }

    public static Path find(String relative) {
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            Path candidate = dir.resolve(relative);
            if (Files.exists(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Cannot find " + relative + " above " + Path.of("").toAbsolutePath());
    }
}
