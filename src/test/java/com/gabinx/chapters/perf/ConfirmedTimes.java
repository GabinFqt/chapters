package com.gabinx.chapters.perf;

import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.InvocationInterceptor;
import org.junit.jupiter.api.extension.ReflectiveInvocationContext;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs a benchmark a second time when one of its times is above twice its limit. Only a time that is there again fails the
 * test, so another program that woke up during the first measure does not.
 */
final class ConfirmedTimes implements InvocationInterceptor {
    private static final Map<String, Measure> MEASURES = new LinkedHashMap<>();
    /** The times of the running test that were too slow in its first run. {@code null} during that run. */
    private static Map<String, Measure> suspects;
    private static final Map<String, Measure> SLOW = new LinkedHashMap<>();

    static void add(Measure measure) {
        // The better of two runs: another program can only make one slower.
        MEASURES.merge(measure.name(), measure, (first, second) -> first.value() <= second.value() ? first : second);
        if (!measure.fails()) {
            return;
        }
        if (!measure.isTime()) {
            throw new AssertionError(measure);
        }
        if (suspects == null) {
            SLOW.put(measure.name(), measure);
        } else if (suspects.containsKey(measure.name())) {
            throw new AssertionError("Twice too slow. " + suspects.get(measure.name()) + ". Then " + measure);
        }
    }

    static List<Measure> measures() {
        return new ArrayList<>(MEASURES.values());
    }

    @Override
    public void interceptTestMethod(Invocation<Void> invocation, ReflectiveInvocationContext<Method> method,
            ExtensionContext context) throws Throwable {
        SLOW.clear();
        invocation.proceed();
        if (SLOW.isEmpty()) {
            return;
        }
        suspects = Map.copyOf(SLOW);
        try {
            method.getExecutable().setAccessible(true);
            method.getExecutable().invoke(method.getTarget().orElseThrow(), method.getArguments().toArray());
        } catch (InvocationTargetException e) {
            throw e.getCause();
        } finally {
            suspects = null;
        }
    }
}
