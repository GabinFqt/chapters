package com.gabinx.chapters.event;

import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.jetbrains.annotations.Nullable;

/**
 * The offers of a villager or a wandering trader without those that sell or cost a locked item ({@code preventTrade}).
 * The trader keeps them all, so another player sees them, and this one after the stage. Runs when a trading screen opens
 * and when a stack in it changes, never on a tick.
 */
public final class MerchantTrades {
    /** What the mixin on the trading screen adds to it, for who is trading while their stages change. */
    public interface Screen {
        void chapters$sendAgain(ServerPlayer player);
    }

    private MerchantTrades() {
    }

    /** The same list when nothing in it is locked, or when it is not on a server. The offers themselves are never copied. */
    public static MerchantOffers offeredTo(@Nullable Player player, MerchantOffers offers) {
        if (!(player instanceof ServerPlayer customer)
                || offers == null
                || StageManager.get().book().leavesTradesAlone()
                || LockResolver.isFree(customer)) {
            return offers;
        }
        MerchantOffers open = null;
        for (int i = 0; i < offers.size(); i++) {
            MerchantOffer offer = offers.get(i);
            if (!isLocked(customer, offer)) {
                if (open != null) {
                    open.add(offer);
                }
            } else if (open == null) {
                open = new MerchantOffers();
                open.addAll(offers.subList(0, i));
            }
        }
        return open == null ? offers : open;
    }

    private static boolean isLocked(ServerPlayer player, MerchantOffer offer) {
        return LockResolver.isRestricted(player, offer.getResult(), Restriction.TRADE)
                || LockResolver.isRestricted(player, offer.getBaseCostA(), Restriction.TRADE)
                || LockResolver.isRestricted(player, offer.getCostB(), Restriction.TRADE);
    }

    /** After a change of the stages or of the locks. */
    static void sendAgain(ServerPlayer player) {
        if (player.containerMenu instanceof Screen screen) {
            screen.chapters$sendAgain(player);
        }
    }

    public static void send(ServerPlayer player, MerchantMenu menu, Merchant trader) {
        //? if <26 {
        int level = trader instanceof VillagerDataHolder villager ? villager.getVillagerData().getLevel() : 1;
        //?} else {
        /*int level = trader instanceof VillagerDataHolder villager ? villager.getVillagerData().level() : 1;
        *///?}
        player.sendMerchantOffers(
                menu.containerId, trader.getOffers(), level, trader.getVillagerXp(), trader.showProgressBar(), trader.canRestock());
        // The result that lies there may be locked by now, or open.
        menu.slotsChanged(menu.getSlot(0).container);
    }
}
