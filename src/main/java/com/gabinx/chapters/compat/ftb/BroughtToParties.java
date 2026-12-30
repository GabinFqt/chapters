/*!stonecutter-disabled
package com.gabinx.chapters.compat.ftb;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.BroughtStages;
import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/^*
 * Which stages of each party its members brought. Kept with the world: on Minecraft 26, FTB Teams has no place for data
 * of other mods in a team. A party to which nobody brought anything is not listed.
 ^/
final class BroughtToParties extends SavedData {
    private static final Codec<BroughtToParties> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, BroughtStages.CODEC)
            .xmap(BroughtToParties::new, saved -> saved.byParty);
    private static final SavedDataType<BroughtToParties> TYPE = new SavedDataType<>(
            ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "brought_to_parties"), BroughtToParties::new, CODEC);

    private final Map<UUID, BroughtStages> byParty;

    private BroughtToParties() {
        this(Map.of());
    }

    private BroughtToParties(Map<UUID, BroughtStages> saved) {
        byParty = new HashMap<>(saved);
    }

    static BroughtToParties get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    @Nullable
    BroughtStages of(UUID party) {
        return byParty.get(party);
    }

    void put(UUID party, BroughtStages brought) {
        if (brought.isEmpty()) {
            byParty.remove(party);
        } else {
            byParty.put(party, brought);
        }
        setDirty();
    }
}
*/
