package com.gabinx.chapters.e2e.client;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.impl.WailaClientRegistration;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

/** What Jade writes about a block because of Chapters, without looking at one: its own registry gives the providers. */
final class JadeProbes {
    private JadeProbes() {
    }

    static boolean saysLocked(Block block) {
        List<Object> lines = new ArrayList<>();
        ITooltip tooltip = (ITooltip) Proxy.newProxyInstance(ITooltip.class.getClassLoader(), new Class<?>[] {ITooltip.class},
                (proxy, method, arguments) -> {
                    if (method.getName().equals("add")) {
                        lines.add(arguments[0]);
                    }
                    return null;
                });
        BlockAccessor accessor = (BlockAccessor) Proxy.newProxyInstance(
                BlockAccessor.class.getClassLoader(), new Class<?>[] {BlockAccessor.class},
                (proxy, method, arguments) -> method.getName().equals("getBlock") ? block : null);
        for (IComponentProvider<BlockAccessor> provider : WailaClientRegistration.instance().getBlockProviders(block, any -> true)) {
            if (provider.getUid().getNamespace().equals("chapters")) {
                provider.appendTooltip(tooltip, accessor, null);
            }
        }
        return lines.stream().anyMatch(line -> line instanceof Component text
                && text.getContents() instanceof TranslatableContents contents
                && contents.getKey().startsWith("chapters.tooltip.locked"));
    }
}
