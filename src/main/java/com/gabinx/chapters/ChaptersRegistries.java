package com.gabinx.chapters;

import com.gabinx.chapters.loot.HasStageCondition;
import com.gabinx.chapters.loot.LockedLootModifier;
import com.gabinx.chapters.network.ClientboundIndexChangePayload;
import com.gabinx.chapters.network.ClientboundIndexOfferPayload;
import com.gabinx.chapters.network.ClientboundStageDeltaPayload;
import com.gabinx.chapters.network.ClientboundStageIndicesPayload;
import com.gabinx.chapters.network.ClientboundStagesPayload;
import com.gabinx.chapters.network.ServerboundIndexRequestPayload;
import com.gabinx.chapters.stage.PlayerStages;
import com.mojang.serialization.MapCodec;
import net.minecraft.Util;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.HandlerThread;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.UUID;
import java.util.function.Supplier;

//? if <26 {
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
//?} else {
/*import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
*///?}

public final class ChaptersRegistries {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Chapters.MOD_ID);

    //? if <26 {
    public static final Supplier<AttachmentType<PlayerStages>> PLAYER_STAGES = ATTACHMENTS.register(
            "player_stages",
            () -> AttachmentType.builder(PlayerStages::empty)
                    .serialize(PlayerStages.CODEC)
                    .copyOnDeath()
                    .build()
    );
    //?} else {
    /*public static final Supplier<AttachmentType<PlayerStages>> PLAYER_STAGES = ATTACHMENTS.register(
            "player_stages",
            () -> AttachmentType.builder(PlayerStages::empty)
                    .serialize(PlayerStages.MAP_CODEC)
                    .copyOnDeath()
                    .build()
    );
    *///?}

    /** What {@code grantedBy} has given to the player, or keeps for them: see {@code StageTriggers}. Not what they have. */
    //? if <26 {
    public static final Supplier<AttachmentType<PlayerStages>> EARNED_STAGES = ATTACHMENTS.register(
            "earned_stages",
            () -> AttachmentType.builder(PlayerStages::empty)
                    .serialize(PlayerStages.CODEC)
                    .copyOnDeath()
                    .build()
    );
    //?} else {
    /*public static final Supplier<AttachmentType<PlayerStages>> EARNED_STAGES = ATTACHMENTS.register(
            "earned_stages",
            () -> AttachmentType.builder(PlayerStages::empty)
                    .serialize(PlayerStages.MAP_CODEC)
                    .copyOnDeath()
                    .build()
    );
    *///?}

    /** Player who placed a machine: see {@code MachineOwners}. Absent when nobody knows, and then no lock stops it. */
    //? if <26 {
    public static final Supplier<AttachmentType<UUID>> MACHINE_OWNER = ATTACHMENTS.register(
            "machine_owner",
            () -> AttachmentType.builder(() -> Util.NIL_UUID)
                    .serialize(UUIDUtil.CODEC)
                    .build()
    );
    //?} else {
    /*public static final Supplier<AttachmentType<UUID>> MACHINE_OWNER = ATTACHMENTS.register(
            "machine_owner",
            () -> AttachmentType.builder(() -> Util.NIL_UUID)
                    .serialize(UUIDUtil.CODEC.fieldOf("player"))
                    .build()
    );
    *///?}

    /** Last player who used the machine by hand with a stage that it lacked. Absent on almost every machine. */
    //? if <26 {
    public static final Supplier<AttachmentType<UUID>> MACHINE_USER = ATTACHMENTS.register(
            "machine_user",
            () -> AttachmentType.builder(() -> Util.NIL_UUID)
                    .serialize(UUIDUtil.CODEC)
                    .build()
    );
    //?} else {
    /*public static final Supplier<AttachmentType<UUID>> MACHINE_USER = ATTACHMENTS.register(
            "machine_user",
            () -> AttachmentType.builder(() -> Util.NIL_UUID)
                    .serialize(UUIDUtil.CODEC.fieldOf("player"))
                    .build()
    );
    *///?}

    //? if <26 {
    private static final DeferredRegister<LootItemConditionType> LOOT_CONDITIONS =
            DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, Chapters.MOD_ID);
    //?} else {
    /*private static final DeferredRegister<MapCodec<? extends LootItemCondition>> LOOT_CONDITIONS =
            DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, Chapters.MOD_ID);
    *///?}

    //? if <26 {
    public static final Supplier<LootItemConditionType> HAS_STAGE =
            LOOT_CONDITIONS.register("has_stage", () -> new LootItemConditionType(HasStageCondition.CODEC));
    //?} else {
    /*public static final Supplier<MapCodec<HasStageCondition>> HAS_STAGE =
            LOOT_CONDITIONS.register("has_stage", () -> HasStageCondition.CODEC);
    *///?}

    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Chapters.MOD_ID);

    static {
        LOOT_MODIFIERS.register("remove_locked_items", () -> LockedLootModifier.CODEC);
    }

    private ChaptersRegistries() {
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        LOOT_CONDITIONS.register(modBus);
        LOOT_MODIFIERS.register(modBus);
        modBus.addListener(ChaptersRegistries::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("6");
        registrar.playToClient(ClientboundStagesPayload.TYPE, ClientboundStagesPayload.STREAM_CODEC, ClientboundStagesPayload::handle);
        registrar.playToClient(ClientboundStageDeltaPayload.TYPE, ClientboundStageDeltaPayload.STREAM_CODEC, ClientboundStageDeltaPayload::handle);
        registrar.playToServer(
                ServerboundIndexRequestPayload.TYPE,
                ServerboundIndexRequestPayload.STREAM_CODEC,
                ServerboundIndexRequestPayload::handle
        );
        // The three that bring the lock index, in the order the server sent them.
        PayloadRegistrar onNetworkThread = registrar.executesOn(HandlerThread.NETWORK);
        onNetworkThread.playToClient(
                ClientboundIndexOfferPayload.TYPE,
                ClientboundIndexOfferPayload.STREAM_CODEC,
                ClientboundIndexOfferPayload::handle
        );
        onNetworkThread.playToClient(
                ClientboundStageIndicesPayload.TYPE,
                ClientboundStageIndicesPayload.STREAM_CODEC,
                ClientboundStageIndicesPayload::handle
        );
        onNetworkThread.playToClient(
                ClientboundIndexChangePayload.TYPE,
                ClientboundIndexChangePayload.STREAM_CODEC,
                ClientboundIndexChangePayload::handle
        );
    }
}
