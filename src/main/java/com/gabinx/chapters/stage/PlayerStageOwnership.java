package com.gabinx.chapters.stage;

import com.gabinx.chapters.ChaptersRegistries;
import com.gabinx.chapters.api.extension.StageOwnership;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

/** Each player has their own stages, stored in the {@code player_stages} attachment. */
public class PlayerStageOwnership implements StageOwnership {
    @Override
    public Set<ResourceLocation> view(ServerPlayer player) {
        return player.getData(ChaptersRegistries.PLAYER_STAGES.get()).view();
    }

    @Override
    @Nullable
    public Set<ResourceLocation> view(MinecraftServer server, UUID playerId) {
        ServerPlayer online = server.getPlayerList().getPlayer(playerId);
        return online != null ? view(online) : OwnerStages.get(server).stagesOf(playerId);
    }

    @Override
    public boolean has(ServerPlayer player, ResourceLocation stage) {
        return player.getData(ChaptersRegistries.PLAYER_STAGES.get()).has(stage);
    }

    @Override
    public boolean add(ServerPlayer player, ResourceLocation stage) {
        PlayerStages stages = player.getData(ChaptersRegistries.PLAYER_STAGES.get());
        boolean changed = stages.add(stage);
        if (changed) {
            player.setData(ChaptersRegistries.PLAYER_STAGES.get(), stages);
        }
        return changed;
    }

    @Override
    public boolean remove(ServerPlayer player, ResourceLocation stage) {
        PlayerStages stages = player.getData(ChaptersRegistries.PLAYER_STAGES.get());
        boolean changed = stages.remove(stage);
        if (changed) {
            player.setData(ChaptersRegistries.PLAYER_STAGES.get(), stages);
        }
        return changed;
    }

    @Override
    @Nullable
    public Set<UUID> teamMembers(UUID teamId) {
        return null;
    }

    @Override
    public boolean addToTeam(UUID teamId, ResourceLocation stage) {
        return false;
    }

    @Override
    public boolean publishesChanges(ServerPlayer player) {
        return false;
    }

    @Override
    public boolean sharesStages(ServerPlayer player, UUID playerId) {
        return player.getUUID().equals(playerId);
    }

    @Override
    public boolean isSharedWithParty(ServerPlayer player) {
        return false;
    }
}
