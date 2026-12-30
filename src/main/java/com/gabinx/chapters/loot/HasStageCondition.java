package com.gabinx.chapters.loot;

import com.gabinx.chapters.message.UnknownGrants;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.LockResolver;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

//? if <26 {
import com.gabinx.chapters.ChaptersRegistries;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
//?}

/**
 * {@code {"condition": "chapters:has_stage", "stage": "mypack:iron_age"}}: whether the player who caused the loot has the
 * stage, alone or through their team. False without a player, and for a machine that acts as one. It asks about the stage and not about a lock, so a player
 * in creative needs the stage too.
 * <p>
 * It names no loot parameter as needed, because {@link LootPlayer} takes the one that is there. Every type of loot table
 * accepts it, and so do advancements, where it goes into the {@code player} of a criterion.
 */
public record HasStageCondition(ResourceLocation stage) implements LootItemCondition {
    public static final MapCodec<HasStageCondition> CODEC =
            ResourceLocation.CODEC.fieldOf("stage").xmap(HasStageCondition::new, HasStageCondition::stage);

    @Override
    //? if <26 {
    public LootItemConditionType getType() {
        return ChaptersRegistries.HAS_STAGE.get();
    //?} else {
    /*public MapCodec<HasStageCondition> codec() {
        return CODEC;
    *///?}
    }

    @Override
    public boolean test(LootContext context) {
        ServerPlayer player = LootPlayer.of(context);
        if (player == null || LockResolver.isMachine(player)) {
            return false;
        }
        if (EffectiveStages.has(player, stage)) {
            return true;
        }
        UnknownGrants.checkAsked("a chapters:has_stage condition of a loot table or an advancement", stage);
        return false;
    }
}
