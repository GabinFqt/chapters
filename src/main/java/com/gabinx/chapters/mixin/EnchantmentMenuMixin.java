package com.gabinx.chapters.mixin;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.stage.EnchantmentGate;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.stream.Stream;

/** The clue in the screen and the enchantment itself come out of the same draw, so both leave locked ones out. */
@Mixin(EnchantmentMenu.class)
public abstract class EnchantmentMenuMixin {
    /** The menu knows it only while it is built. */
    @Unique
    private Player chapters$player;

    @Guards("locked enchantments in the enchanting table")
    @Inject(
            method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
            at = @At("RETURN"))
    private void chapters$rememberPlayer(int id, Inventory inventory, ContainerLevelAccess access, CallbackInfo ci) {
        this.chapters$player = inventory.player;
    }

    @Guards("locked enchantments in the enchanting table")
    @ModifyArg(
            method = "getEnchantmentList",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;selectEnchantment(Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/item/ItemStack;ILjava/util/stream/Stream;)Ljava/util/List;"),
            index = 3)
    private Stream<Holder<Enchantment>> chapters$leaveOutLocked(Stream<Holder<Enchantment>> enchantments) {
        return EnchantmentGate.offered(this.chapters$player, enchantments);
    }
}
