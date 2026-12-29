package com.gabinx.chapters.hook;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * On every injector of a mixin: the lock that does not work when it finds no place in the game, as operators read it.
 * {@link HookCheck} reads it from the class file. {@code MixinRulesTest} fails on an injector without it.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.CLASS)
public @interface Guards {
    String OTHER_MACHINES = "locked recipes in machines of mods that Chapters does not know";

    String value();

    /** For a picture or a text of the client, not a lock: without it the player sees less, and nothing is open. */
    boolean display() default false;
}
