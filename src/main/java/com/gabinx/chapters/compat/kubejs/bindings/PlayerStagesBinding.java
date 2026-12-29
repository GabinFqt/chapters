package com.gabinx.chapters.compat.kubejs.bindings;

import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.api.TeamStageResult;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public final class PlayerStagesBinding {
    public StagesWrapper of(ServerPlayer player) {
        return new StagesWrapper(player);
    }

    /**
     * Gives a stage marked {@code global} to the server, for a script that has no player at hand.
     *
     * @return whether the server got it: not when it has it already, or the stage is not global
     */
    public boolean addToServer(MinecraftServer server, String stage) {
        ResourceLocation id = ResourceLocation.tryParse(stage);
        return id != null && ChaptersAPI.addServerStage(server, id) == TeamStageResult.ADDED;
    }

    public boolean removeFromServer(MinecraftServer server, String stage) {
        ResourceLocation id = ResourceLocation.tryParse(stage);
        return id != null && ChaptersAPI.removeServerStage(server, id);
    }

    /** The stages that the server has, and every player with it. */
    public List<String> ofServer() {
        return ChaptersAPI.getServerStages().stream().map(ResourceLocation::toString).sorted().toList();
    }
}
