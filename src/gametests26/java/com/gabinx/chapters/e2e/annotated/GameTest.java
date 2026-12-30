package com.gabinx.chapters.e2e.annotated;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The annotation that Minecraft had until 26, with what the tests of Chapters write in it: one test source serves every
 * version. {@link AnnotatedGameTests} registers what carries it.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface GameTest {
    int timeoutTicks() default 100;

    /** The tests of one batch may run next to each other, and next to no other test. */
    String batch() default "defaultBatch";

    String template() default "";
}
