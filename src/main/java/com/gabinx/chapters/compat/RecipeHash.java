package com.gabinx.chapters.compat;

import com.google.common.hash.HashCode;
import com.google.common.hash.Hashing;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.jetbrains.annotations.Nullable;

/**
 * Tells whether a recipe is still the one seen at the last login. The client gets new recipe objects each time, and
 * most of them cannot be compared. Make one for each login: it remembers the ids and tags of that server.
 */
public final class RecipeHash {
    private final RegistryAccess registries;
    @Nullable
    private Long registryHash;

    public RecipeHash(RegistryAccess registries) {
        this.registries = registries;
    }

    /**
     * A hash of what the server sends for this recipe, or {@code null} when it cannot be sent. Faster than a layout, and
     * a recipe that a {@code /reload} or another server changed gets another one.
     */
    @Nullable
    public HashCode of(Recipe<?> recipe) {
        ByteBuf bytes = Unpooled.buffer();
        try {
            bytes.writeLong(registryHash());
            Recipe.STREAM_CODEC.encode(new RegistryFriendlyByteBuf(bytes, registries, ConnectionType.NEOFORGE), recipe);
            return Hashing.murmur3_128().hashBytes(bytes.array(), bytes.arrayOffset(), bytes.readableBytes());
        } catch (RuntimeException | LinkageError e) {
            return null;
        } finally {
            bytes.release();
        }
    }

    /** The bytes of a recipe hold numeric ids, and some recipes output "the first item of a tag". Both can change. */
    private long registryHash() {
        if (registryHash == null) {
            long hash = 0;
            for (Registry<?> registry : BuiltInRegistries.REGISTRY) {
                hash += mix(registry.key().location().hashCode(), hashOf(registry));
            }
            registryHash = hash;
        }
        return registryHash;
    }

    /** Neither the ids nor the tags come in a fixed order, so the parts are added up. */
    private static <T> long hashOf(Registry<T> registry) {
        long ids = 0;
        for (ResourceLocation id : registry.keySet()) {
            //? if <26 {
            ids += mix(id.hashCode(), registry.getId(registry.get(id)));
            //?} else {
            /*ids += mix(id.hashCode(), registry.getId(registry.getValue(id)));
            *///?}
        }
        long tags = registry.getTags().mapToLong(tag -> {
            long members = 0;
            //? if <26 {
            for (Holder<T> entry : tag.getSecond()) {
            //?} else {
            /*for (Holder<T> entry : tag) {
            *///?}
                members = 31 * members + registry.getId(entry.value());
            }
            //? if <26 {
            return mix(tag.getFirst().location().hashCode(), members);
            //?} else {
            /*return mix(tag.key().location().hashCode(), members);
            *///?}
        }).sum();
        return mix(ids, tags);
    }

    public static long mix(long first, long second) {
        long mixed = (first * 0x9E3779B97F4A7C15L) ^ second;
        return (mixed ^ (mixed >>> 32)) * 0xD6E8FEB86659FD93L;
    }
}
