package com.gabinx.chapters.stage;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.NameAndId;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** For lines about players who may be away. */
public final class PlayerNames {
    private PlayerNames() {
    }

    /** The name the server last saw, or the id when it knows none. Asks nobody outside the server. */
    public static String of(@Nullable MinecraftServer server, UUID player) {
        var cache = server == null ? null : server.services().nameToIdCache();
        return cache == null ? player.toString() : cache.get(player).map(NameAndId::name).orElse(player.toString());
    }
}
