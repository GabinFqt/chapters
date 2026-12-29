package com.gabinx.chapters.mixin;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.logic.CraftGate;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockedGrids;
import com.gabinx.chapters.stage.LockResolver;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The 3x3 table and the 2x2 inventory grid both call this method
 * ({@code InventoryMenu.slotsChanged} delegates here).
 */
@Mixin(CraftingMenu.class)
public abstract class CraftingMenuMixin {
    /**
     * Runs right after vanilla has stored the result, and reads it back from the container: other mods change the
     * local variables of this method, so none is captured.
     */
    @Guards("hiding a locked result in the crafting grids (taking it has its own check)")
    @Inject(
        method = "slotChangedCraftingGrid",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/ResultContainer;setItem(ILnet/minecraft/world/item/ItemStack;)V",
            shift = At.Shift.AFTER
        ),
        cancellable = true
    )
    private static void chapters$hideLockedResult(
        AbstractContainerMenu menu,
        Level level,
        Player player,
        CraftingContainer craftSlots,
        ResultContainer resultSlots,
        @Nullable RecipeHolder<CraftingRecipe> recipe,
        CallbackInfo ci
    ) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        LockedGrids.changed(serverPlayer);
        ItemStack result = resultSlots.getItem(0);
        if (result.isEmpty() || LockResolver.isFree(player)) {
            return;
        }

        boolean outputLocked = LockResolver.isRestricted(serverPlayer, result, Restriction.CRAFT);
        // A non-empty result means vanilla just stored the matched recipe via setRecipeUsed.
        RecipeHolder<?> used = resultSlots.getRecipeUsed();
        boolean recipeLocked = !outputLocked
                && used != null
                && LockResolver.isRecipeRestricted(serverPlayer, used.id(), Restriction.CRAFT);
        if (!CraftGate.shouldBlock(outputLocked, recipeLocked)) {
            return;
        }

        LockedGrids.refused(serverPlayer, menu, result, outputLocked ? null : used.id());
        resultSlots.setItem(0, ItemStack.EMPTY);
        serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(menu.containerId, menu.incrementStateId(), 0, ItemStack.EMPTY));
        ci.cancel();
    }
}
