package com.gabinx.chapters.stage;

import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

//? if <26 {
import com.mojang.authlib.GameProfile;
//?} else {
/*import net.minecraft.server.players.NameAndId;
*///?}

/** For lines about players who may be away. */
public final class PlayerNames {
    private PlayerNames() {
    }

    /** The name the server last saw, or the id when it knows none. Asks nobody outside the server. */
    public static String of(@Nullable MinecraftServer server, UUID player) {
        var cache = server == null ? null : server.getProfileCache();
        //? if <26 {
        return cache == null ? player.toString() : cache.get(player).map(GameProfile::getName).orElse(player.toString());
        //?} else {
        /*return cache == null ? player.toString() : cache.get(player).map(NameAndId::name).orElse(player.toString());
        *///?}
    }
}
