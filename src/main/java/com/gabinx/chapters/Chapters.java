package com.gabinx.chapters;

import com.gabinx.chapters.api.ChaptersExtensions;
import com.gabinx.chapters.authoring.StageDrafts;
import com.gabinx.chapters.command.ChaptersCommand;
import com.gabinx.chapters.compat.RecipeViewerBootstrap;
import com.gabinx.chapters.compat.RecipeViewerClientHooks;
import com.gabinx.chapters.compat.ae2.Ae2Compat;
import com.gabinx.chapters.compat.curios.CuriosCompat;
import com.gabinx.chapters.compat.ftb.FtbCompat;
import com.gabinx.chapters.compat.kubejs.ChaptersKubeJSBridge;
import com.gabinx.chapters.event.BlockLockHandler;
import com.gabinx.chapters.event.CarriedContainers;
import com.gabinx.chapters.event.CraftingHandler;
import com.gabinx.chapters.event.DimensionHandler;
import com.gabinx.chapters.event.EntityHandler;
import com.gabinx.chapters.event.InventoryAuditor;
import com.gabinx.chapters.event.ItemUseHandler;
import com.gabinx.chapters.event.LoadingProblems;
import com.gabinx.chapters.event.MachineOwnerHandler;
import com.gabinx.chapters.event.PickupHandler;
import com.gabinx.chapters.event.PlayerJoinHandler;
import com.gabinx.chapters.event.ReturnedItems;
import com.gabinx.chapters.event.ScreenLockHandler;
import com.gabinx.chapters.event.ServerStopHandler;
import com.gabinx.chapters.event.StageEffectsHandler;
import com.gabinx.chapters.event.StageTriggers;
import com.gabinx.chapters.event.StructureEntryHandler;
import com.gabinx.chapters.event.StructureLockHandler;
import com.gabinx.chapters.event.UnenforcedRecipes;
import com.gabinx.chapters.event.WaitingStacks;
import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.hook.InstalledMods;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.message.ChaptersMessages;
import com.gabinx.chapters.message.client.LockIcon;
import com.gabinx.chapters.message.client.LockTooltip;
import com.gabinx.chapters.stage.Extensions;
import com.gabinx.chapters.stage.GenericGate;
import com.gabinx.chapters.stage.OwnerRevision;
import com.gabinx.chapters.stage.PendingChanges;
import com.gabinx.chapters.stage.RefusedMachines;
import com.gabinx.chapters.stage.ServerStages;
import com.gabinx.chapters.stage.StageManager;
import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

//? if <26 {
import com.gabinx.chapters.compat.accessories.AccessoriesCompat;
import com.gabinx.chapters.compat.create.CreateCompat;
import com.gabinx.chapters.compat.mekanism.MekanismCompat;
import com.gabinx.chapters.event.CauldronHandler;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}

@Mod(Chapters.MOD_ID)
public final class Chapters {
    public static final String MOD_ID = "chapters";
    public static final Logger LOGGER = LogUtils.getLogger();
    //? if >=26 {
    /*public static final ResourceLocation STAGE_RELOAD_LISTENER_ID =
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "stages");
    *///?}

    public Chapters(IEventBus modBus, ModContainer container) {
        ChaptersRegistries.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, ChaptersConfig.SPEC);

        // The core knows none of the packages above it: this is where they are plugged in, and in the compat bootstraps below.
        ChaptersExtensions.registerEffects(new StageEffectsHandler());
        Extensions.addScripts(ChaptersKubeJSBridge::takeScheduled);

        modBus.addListener(this::onCommonSetup);
        // Options decide whose stages count for a machine.
        modBus.addListener((ModConfigEvent.Reloading event) -> {
            OwnerRevision.next();
            RefusedMachines.rulesHaveChanged();
        });
        NeoForge.EVENT_BUS.addListener(this::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(this::onAddReloadListener);
        //? if <26 {
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent event) -> StageManager.get().onTagsUpdated(event));
        //?} else {
        /*NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent.ServerDataLoad event) -> StageManager.get().onTagsUpdated(event));
        *///?}
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> StageManager.get().onServerStarted(event));
        NeoForge.EVENT_BUS.addListener(ServerStages::onServerStarted);
        NeoForge.EVENT_BUS.addListener(UnenforcedRecipes::onServerStarted);
        //? if <26 {
        NeoForge.EVENT_BUS.addListener(CauldronHandler::onUseOnBlock);
        //?}
        PickupHandler.register(NeoForge.EVENT_BUS);
        ItemUseHandler.register(NeoForge.EVENT_BUS);
        EntityHandler.register(NeoForge.EVENT_BUS);
        StageTriggers.register(NeoForge.EVENT_BUS);
        BlockLockHandler.register(NeoForge.EVENT_BUS);
        StructureLockHandler.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(StructureEntryHandler::onTick);
        NeoForge.EVENT_BUS.addListener(ScreenLockHandler::onOpened);
        NeoForge.EVENT_BUS.addListener(StageDrafts::onMenuOpened);
        NeoForge.EVENT_BUS.addListener(CraftingHandler::onCrafted);
        NeoForge.EVENT_BUS.addListener(CraftingHandler::onServerTick);
        NeoForge.EVENT_BUS.addListener(LoadingProblems::onServerAboutToStart);
        NeoForge.EVENT_BUS.addListener(LoadingProblems::onServerStarted);
        NeoForge.EVENT_BUS.addListener(LoadingProblems::onLogin);
        NeoForge.EVENT_BUS.addListener(MachineOwnerHandler::onPlaced);
        // Cancelled too: that is how a locked item in hand lets the block answer.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, MachineOwnerHandler::onClick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, MachineOwnerHandler::onOpened);
        NeoForge.EVENT_BUS.addListener(MachineOwnerHandler::onServerTick);
        NeoForge.EVENT_BUS.addListener(MachineOwnerHandler::onPlayerSaved);
        NeoForge.EVENT_BUS.addListener(InventoryAuditor::onTick);
        NeoForge.EVENT_BUS.addListener(InventoryAuditor::onGameModeChange);
        NeoForge.EVENT_BUS.addListener(CarriedContainers::onMenuClosed);
        NeoForge.EVENT_BUS.addListener(CarriedContainers::onPickedUp);
        NeoForge.EVENT_BUS.addListener(ReturnedItems::onLeaveLevel);
        NeoForge.EVENT_BUS.addListener(WaitingStacks::onLeaveLevel);
        // Last, when no other mod has refused the entity.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, WaitingStacks::onJoinLevel);
        NeoForge.EVENT_BUS.addListener(DimensionHandler::onTravel);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> StageManager.get().onServerTick(event));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre event) -> GenericGate.refresh());
        // Before any other mod does something at the end of the tick, which would pass for the machine that ticked last.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (LevelTickEvent.Post event) -> {
            // In singleplayer the client ticks its own level at the same time, on its thread.
            if (!event.getLevel().isClientSide()) {
                GenericGate.endOfTick();
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerStopHandler::onServerStopped);
        NeoForge.EVENT_BUS.addListener(PlayerJoinHandler::onLogin);
        NeoForge.EVENT_BUS.addListener(PendingChanges::onStageAdded);
        NeoForge.EVENT_BUS.addListener(PendingChanges::onStageRemoved);
        NeoForge.EVENT_BUS.addListener(PlayerJoinHandler::onLogout);
        NeoForge.EVENT_BUS.addListener(PlayerJoinHandler::onRespawn);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            RecipeViewerClientHooks.register();
            LockTooltip.register(NeoForge.EVENT_BUS);
            LockIcon.register(modBus);
        }

        ChaptersMessages.register(modBus, NeoForge.EVENT_BUS);

        LoadingProblems.reportLeftOut(InstalledMods.leftOut());
        FtbCompat.bootstrap();
        //? if <26 {
        MekanismCompat.bootstrap();
        CuriosCompat.bootstrap();
        AccessoriesCompat.bootstrap();
        CreateCompat.bootstrap();
        //?} else {
        /*CuriosCompat.bootstrap();
        *///?}
        Ae2Compat.bootstrap();

        RecipeViewerBootstrap.logDetectedRecipeViewers();
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        HookCheck.reportMissing(InstalledMods::isUsable);
        //? if <26 {
        MekanismCompat.declareCovered();
        CreateCompat.declareCovered();
        //?}
        Ae2Compat.declareCovered();
        // Every mod is constructed. What comes later now always fails, and not only sometimes.
        ContentKind.values();
        Extensions.close();
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        ChaptersCommand.register(event.getDispatcher());
    }

    private void onAddReloadListener(AddReloadListenerEvent event) {
        //? if <26 {
        event.addListener(StageManager.get());
        //?} else {
        /*event.addListener(STAGE_RELOAD_LISTENER_ID, StageManager.get());
        *///?}
    }
}
