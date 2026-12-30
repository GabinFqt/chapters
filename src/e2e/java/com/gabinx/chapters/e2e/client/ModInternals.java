package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.compat.jei.ChaptersJeiModPlugin;
import com.gabinx.chapters.compat.rei.ChaptersReiView;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

//? if <26 {
import com.gabinx.chapters.compat.emi.ChaptersEmiView;
//?}

/**
 * What the mod keeps to itself and the harness has to know: whether a recipe viewer is done, and the slower way of EMI.
 * Read by reflection, so that the published classes have nothing that only a test calls. A name that is gone fails the run.
 */
final class ModInternals {
    private ModInternals() {
    }

    /** True while JEI does not match the locks yet. */
    static boolean jeiBusy() {
        Object locks = read(ChaptersJeiModPlugin.class, null, "current");
        return locks != null && ask(locks, "isBusy");
    }

    /** True while recipes that no JEI category lists may still have to be hidden. */
    static boolean jeiChecking() {
        Object locks = read(ChaptersJeiModPlugin.class, null, "current");
        return locks != null && ask(read(locks.getClass(), locks, "recipes"), "isChecking");
    }

    /** True while the list of REI matches the locks. */
    static boolean reiSettled() {
        return !(boolean) read(ChaptersReiView.class, null, "loading")
                && read(ChaptersReiView.class, null, "shownFor") == read(ChaptersReiView.class, null, "hidden");
    }

    //? if <26 {
    static void reloadEmiFromNowOn() {
        try {
            Method method = ChaptersEmiView.class.getDeclaredMethod("useFullReload");
            method.setAccessible(true);
            method.invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    //?}
    private static boolean ask(Object owner, String question) {
        try {
            Method method = owner.getClass().getDeclaredMethod(question);
            method.setAccessible(true);
            return (boolean) method.invoke(owner);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object read(Class<?> type, Object owner, String name) {
        try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(owner);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
