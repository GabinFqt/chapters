package com.gabinx.chapters.event;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import org.jetbrains.annotations.Nullable;

/** Locked container screens, by menu type, whichever block, item or entity opens them. Server only. */
public final class ScreenLockHandler {
    private ScreenLockHandler() {
    }

    /**
     * From the hook in {@link ServerPlayer}, when the menu exists and the client knows nothing of it yet.
     *
     * @return {@code null} to open nothing
     */
    @Nullable
    public static AbstractContainerMenu refuseLocked(
            ServerPlayer player, MenuProvider provider, AbstractContainerMenu menu) {
        ResourceLocation locked = lockedType(player, menu);
        if (locked == null) {
            return menu;
        }
        // A chest counts who looks into it and a villager remembers its customer from the moment the menu is made.
        menu.removed(player);
        if (!provider.shouldTriggerClientSideContainerClosingOnOpen()) {
            // The screen before this one is closed here, and the client was left to replace it.
            player.connection.send(new ClientboundContainerClosePacket(player.containerMenu.containerId));
        }
        LockMessages.screen(player, locked, provider.getDisplayName());
        return null;
    }

    /** For a mod that opens its menu in its own way. */
    public static void onOpened(PlayerContainerEvent.Open event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            closeIfLocked(player);
        }
    }

    /** Closes the screen the player looks at, for example after the stage is lost. */
    static void closeIfLocked(ServerPlayer player) {
        if (player.containerMenu == player.inventoryMenu) {
            return;
        }
        ResourceLocation locked = lockedType(player, player.containerMenu);
        if (locked != null) {
            player.closeContainer();
            LockMessages.screen(player, locked, Component.literal(locked.toString()));
        }
    }

    /** The type of the menu when it is locked for the player, else {@code null}. */
    @Nullable
    private static ResourceLocation lockedType(ServerPlayer player, AbstractContainerMenu menu) {
        if (StageManager.get().book().index().stages(ContentKind.SCREEN).isEmpty()) {
            return null;
        }
        ResourceLocation type;
        try {
            type = BuiltInRegistries.MENU.getKey(menu.getType());
        } catch (UnsupportedOperationException e) {
            // The inventory of a horse, for one, has no type, and the game says so with this.
            return null;
        }
        return type != null && LockResolver.isBlocked(player, ContentKind.SCREEN, type, Restriction.OPEN) ? type : null;
    }
}
