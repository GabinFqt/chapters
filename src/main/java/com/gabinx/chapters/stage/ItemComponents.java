package com.gabinx.chapters.stage;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/** Reads the components of an entry as the game reads an item predicate, for instance that of an advancement. */
final class ItemComponents {
    private ItemComponents() {
    }

    /** @param registries of the server, or of the connection on a client: components can name enchantments */
    static DataResult<Predicate<ItemStack>> read(String components, HolderLookup.Provider registries) {
        try {
            //? if <26 {
            return ItemPredicate.CODEC
                    .parse(registries.createSerializationContext(JsonOps.INSTANCE), JsonParser.parseString(components))
                    .map(predicate -> predicate);
            //?} else {
            /*return ItemPredicate.CODEC
                    .parse(registries.createSerializationContext(JsonOps.INSTANCE), JsonParser.parseString(components))
                    .map(predicate -> predicate::test);
            *///?}
        } catch (JsonParseException e) {
            return DataResult.error(e::getMessage);
        }
    }
}
