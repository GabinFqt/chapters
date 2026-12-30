package com.gabinx.chapters.hook;

import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.language.IModInfo.DependencyType;

import java.util.ArrayList;
import java.util.List;

//? if >=26 {
/*import net.neoforged.fml.loading.FMLLoader;
*///?}

/**
 * Which of the optional mods Chapters works with: those that are installed, in a version it was tested with.
 * <p>
 * {@code neoforge.mods.toml} is the only place with version ranges. There, a {@code discouraged} entry names the versions
 * that Chapters does not support. The game then shows a warning and starts, and the code that touches the mod must not
 * load, so it asks {@link #isUsable} instead of the mod list.
 * <p>
 * Not in the mixin package and free of any game class: the mixin plugin asks before the game is there.
 */
public final class InstalledMods {
    private static final String OWN_ID = "chapters";

    /** A mod that is installed and left alone. */
    public record LeftOut(String mod, String version, String reason) {
    }

    private InstalledMods() {
    }

    /** Whether the mod is installed in a version that Chapters supports. */
    public static boolean isUsable(String modId) {
        //? if <26 {
        return LoadingModList.get().getModFileById(modId) != null
                && leftOut().stream().noneMatch(left -> left.mod().equals(modId));
        //?} else {
        /*return modList().getModFileById(modId) != null
                && leftOut().stream().noneMatch(left -> left.mod().equals(modId));
        *///?}
    }

    /** The installed mods in a version that Chapters does not support. */
    public static List<LeftOut> leftOut() {
        return Found.LEFT_OUT;
    }

    /** Read once, at the first question: the mod list is complete before any mixin is applied, and never changes. */
    private static final class Found {
        private static final List<LeftOut> LEFT_OUT = read();
    }

    //? if <26 {
    private static List<LeftOut> read() {
        ModFileInfo own = LoadingModList.get().getModFileById(OWN_ID);
    //?} else {
    /*private static LoadingModList modList() {
        return FMLLoader.getCurrent().getLoadingModList();
    }

    private static List<LeftOut> read() {
        ModFileInfo own = modList().getModFileById(OWN_ID);
    *///?}
        if (own == null) {
            return List.of();
        }
        List<LeftOut> found = new ArrayList<>();
        for (IModInfo.ModVersion dependency : own.getMods().getFirst().getDependencies()) {
            if (dependency.getType() != DependencyType.DISCOURAGED) {
                continue;
            }
            //? if <26 {
            LoadingModList.get().getMods().stream()
                    .filter(mod -> mod.getModId().equals(dependency.getModId()))
                    .filter(mod -> dependency.getVersionRange().containsVersion(mod.getVersion()))
                    .forEach(mod -> found.add(new LeftOut(
                            mod.getModId(), mod.getVersion().toString(), dependency.getReason().orElse(""))));
            //?} else {
            /*modList().getMods().stream()
                    .filter(mod -> mod.getModId().equals(dependency.getModId()))
                    .filter(mod -> dependency.getVersionRange().containsVersion(mod.getVersion()))
                    .forEach(mod -> found.add(new LeftOut(
                            mod.getModId(), mod.getVersion().toString(), dependency.getReason().orElse(""))));
            *///?}
        }
        return List.copyOf(found);
    }
}
