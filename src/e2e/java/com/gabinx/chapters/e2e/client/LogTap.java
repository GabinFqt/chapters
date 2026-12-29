package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.compat.ViewerWork;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Appender;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Collects the JEI ingredient lines, the times of Chapters in the recipe viewer, what the login did with the lock index,
 * and the channels that a server refused.
 */
public final class LogTap extends AbstractAppender {
    /**
     * Loaded before the first line comes in. {@link #append} runs inside the class loading of other threads, which log
     * while they hold its locks: loading a class there can block the start of the game for good.
     */
    private static final Class<?> LOADED_FIRST = ViewerWork.class;

    private static LogTap instance;

    /** Written by the network thread too. */
    private final List<String> lines = new CopyOnWriteArrayList<>();
    private final Map<String, ViewerWork> works = new ConcurrentHashMap<>();
    private int mark;

    private LogTap() {
        super("ChaptersE2e", null, null, true, Property.EMPTY_ARRAY);
    }

    public static void install() {
        if (instance != null) {
            return;
        }
        LoggerContext context = (LoggerContext) LogManager.getContext(false);
        context.getConfiguration().getLoggerConfig("com.gabinx.chapters.Chapters").setLevel(Level.DEBUG);
        context.updateLoggers();
        LogTap tap = new LogTap();
        tap.start();
        context.getConfiguration().getRootLogger().addAppender(tap, Level.DEBUG, null);
        context.updateLoggers();
        instance = tap;
    }

    public static void mark() {
        if (instance != null) {
            instance.mark = instance.lines.size();
        }
    }

    public static List<String> sinceMark() {
        if (instance == null) {
            return List.of();
        }
        return List.copyOf(instance.lines.subList(instance.mark, instance.lines.size()));
    }

    /** The last {@link ViewerWork} that was logged under this name, or {@code null}. */
    @Nullable
    public static ViewerWork lastWork(String what) {
        return instance == null ? null : instance.works.get(what);
    }

    @Override
    public void append(LogEvent event) {
        String message = event.getMessage().getFormattedMessage();
        Object[] values = event.getMessage().getParameters();
        if (values != null && values.length == 2 && LOADED_FIRST.isInstance(values[1])) {
            works.put((String) values[0], (ViewerWork) values[1]);
        }
        if (message.contains("Ingredients are being") || message.contains("Recipe viewer refresh")
                || message.contains("ock index ") || message.contains("failed to connect: ")) {
            lines.add(message);
        }
    }

    @Override
    public boolean ignoreExceptions() {
        return true;
    }

    /** Present so the class keeps a reference the compiler cannot treat as unused. */
    public static Appender appender() {
        return instance;
    }
}
