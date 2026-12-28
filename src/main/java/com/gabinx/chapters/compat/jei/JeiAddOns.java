package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.Chapters;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IAdvancedRegistration;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.ModFileScanData;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Type;

/** What the JEI plugins of the other mods do. */
final class JeiAddOns {
    private static final Type JEI_PLUGIN = Type.getType(JeiPlugin.class);

    @Nullable
    private static Boolean mayHaveUnlistedRecipes;

    private JeiAddOns() {
    }

    /**
     * Whether a mod may give JEI recipes for one ingredient that are not in the list of their category. The only way is
     * a recipe manager plugin, and the only place to add one is {@link IModPlugin#registerAdvanced}. The plugins of JEI
     * itself add some too, for fireworks, and list what they give.
     */
    static synchronized boolean mayHaveUnlistedRecipes() {
        if (mayHaveUnlistedRecipes == null) {
            mayHaveUnlistedRecipes = search();
        }
        return mayHaveUnlistedRecipes;
    }

    private static boolean search() {
        for (ModFileScanData scan : ModList.get().getAllScanData()) {
            for (ModFileScanData.AnnotationData annotation : scan.getAnnotations()) {
                String plugin = annotation.memberName();
                if (JEI_PLUGIN.equals(annotation.annotationType()) && !plugin.startsWith("mezz.jei.") && isAdvanced(plugin)) {
                    Chapters.LOGGER.debug("{} may give JEI recipes that are in no category", plugin);
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isAdvanced(String plugin) {
        try {
            return Class.forName(plugin, false, JeiAddOns.class.getClassLoader())
                    .getMethod("registerAdvanced", IAdvancedRegistration.class)
                    .getDeclaringClass() != IModPlugin.class;
        } catch (ReflectiveOperationException | LinkageError e) {
            // JEI could not start it either, or we cannot tell: then look.
            return true;
        }
    }
}
