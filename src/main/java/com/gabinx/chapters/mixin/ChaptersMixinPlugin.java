package com.gabinx.chapters.mixin;

import com.gabinx.chapters.hook.HookCheck;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public final class ChaptersMixinPlugin implements IMixinConfigPlugin {
    private static final List<String> OPTIONAL_MODS = List.of("ae2", "create", "emi", "jei", "mekanism", "roughlyenoughitems");

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        // A mixin for another mod sits in compat.<mod id>.
        for (String mod : OPTIONAL_MODS) {
            if (mixinClassName.contains(".compat." + mod + ".")) {
                return LoadingModList.get().getModFileById(mod) != null;
            }
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        HookCheck.applied(mixinClassName, targetClass);
    }
}
