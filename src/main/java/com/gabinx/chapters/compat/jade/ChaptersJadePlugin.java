package com.gabinx.chapters.compat.jade;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.hook.InstalledMods;
import com.gabinx.chapters.message.LockLine;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/** The line of a locked block in Jade. Jade finds this class by its annotation, so without Jade nothing loads it. */
@WailaPlugin
public final class ChaptersJadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        if (InstalledMods.isUsable("jade")) {
            registration.registerBlockComponent(LockedBlock.INSTANCE, Block.class);
        }
    }

    private enum LockedBlock implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "locked");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            Component line = LockLine.of(accessor.getBlock());
            if (line != null) {
                tooltip.add(line);
            }
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }
}
