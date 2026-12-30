package com.gabinx.chapters.compat.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.ids.AEComponents;
import appeng.api.networking.IGridNode;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.MachineOwners;
import com.gabinx.chapters.stage.OwnerRevision;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import com.gabinx.chapters.stage.StationGate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The crafts that a network makes by itself. A pattern keeps the id of its recipe, and AE2 reads the recipe by that id:
 * no search for a recipe that Chapters could filter.
 * <p>
 * A network does not get the locked patterns of a Pattern Provider, so it plans nothing with them and says what is
 * missing. A Molecular Assembler asks before it takes ingredients. Patterns for processing name no recipe: the machine that
 * gets the ingredients is asked instead.
 */
public final class Ae2Crafts {
    private static final ServerState.Part<Ae2Crafts> OF_THE_SERVER = ServerState.part(Ae2Crafts::new);

    /** What a provider offers, as its network was last told. Only providers with a pattern for a craft. */
    private final Map<IGridNode, Offer> offers = new HashMap<>();
    private final Set<MolecularAssemblerBlockEntity> refused = Collections.newSetFromMap(new WeakHashMap<>());

    /**
     * @param lockable the patterns whose recipe or output some stage locks
     * @param hidden   those that the owner of the provider may not craft
     */
    private record Offer(List<IPatternDetails> lockable, Set<IPatternDetails> hidden) {
    }

    /** The {@link OwnerRevision} and the locks at the last tick. */
    private int revision;
    @Nullable
    private Object locks;

    private Ae2Crafts() {
    }

    /** Compares two values, on a tick where nobody's stages have changed. */
    static void onServerTick() {
        Ae2Crafts crafts = OF_THE_SERVER.get();
        int now = OwnerRevision.now();
        Object locksNow = StageManager.get().book().index();
        if (now == crafts.revision && locksNow == crafts.locks) {
            return;
        }
        boolean locksChanged = locksNow != crafts.locks;
        crafts.revision = now;
        crafts.locks = locksNow;
        crafts.refresh(locksChanged);
        Ae2Machines.wakeRefused();
    }

    /** Takes out what the owner of the provider may not craft, before the network reads the list. */
    public static void hideLocked(IGridNode provider, List<IPatternDetails> patterns) {
        Ae2Crafts crafts = OF_THE_SERVER.get();
        List<IPatternDetails> withRecipe = patterns.stream().filter(pattern -> recipeOf(pattern) != null).toList();
        if (withRecipe.isEmpty()) {
            crafts.offers.remove(provider);
            return;
        }
        Offer offer = offer(provider, withRecipe);
        crafts.offers.put(provider, offer);
        patterns.removeIf(offer.hidden::contains);
    }

    public static void forget(IGridNode provider) {
        OF_THE_SERVER.get().offers.remove(provider);
    }

    private static Offer offer(IGridNode provider, List<IPatternDetails> withRecipe) {
        if (StageManager.get().book().hasNoCraftLocks()) {
            return new Offer(List.of(), Set.of());
        }
        List<IPatternDetails> lockable = withRecipe.stream()
                .filter(pattern -> StationGate.isLockedForSomebody(recipeOf(pattern), outputOf(pattern))).toList();
        return new Offer(lockable, hidden(provider, lockable));
    }

    /** Whoever placed the provider counts. AE2 keeps that player with the node, also for a provider on a cable. */
    private static Set<IPatternDetails> hidden(IGridNode provider, List<IPatternDetails> lockable) {
        UUID owner = lockable.isEmpty() ? null : provider.getOwningPlayerProfileId();
        if (owner == null) {
            return Set.of();
        }
        MinecraftServer server = provider.getLevel().getServer();
        MachineOwners.keepStagesOf(server, owner);
        Set<IPatternDetails> hidden = new HashSet<>();
        for (IPatternDetails pattern : lockable) {
            if (!StationGate.mayCraft(server, owner, recipeOf(pattern), outputOf(pattern))) {
                hidden.add(pattern);
            }
        }
        return hidden;
    }

    /**
     * After the stages of somebody have changed, or the locks. Only the providers whose answer is another one are read
     * again by their network.
     */
    private void refresh(boolean locksChanged) {
        List<IGridNode> changed = new ArrayList<>();
        offers.forEach((provider, known) -> {
            if (locksChanged || !hidden(provider, known.lockable).equals(known.hidden)) {
                changed.add(provider);
            }
        });
        // Each one comes back to hideLocked.
        changed.forEach(provider -> provider.getGrid().getCraftingService().refreshNodeCraftingProvider(provider));

        List<MolecularAssemblerBlockEntity> asleep = List.copyOf(refused);
        refused.clear();
        for (MolecularAssemblerBlockEntity assembler : asleep) {
            IGridNode node = assembler.isRemoved() ? null : assembler.getMainNode().getNode();
            if (node != null) {
                // What AE2 asks when the machine joins a network: it looks at its grid again, and wakes up if it can craft.
                assembler.getTickingRequest(node);
            }
        }
    }

    /** By the rule for every machine. One from before Chapters remembered them has the owner that AE2 knows. */
    public static boolean refuses(MolecularAssemblerBlockEntity assembler, @Nullable IPatternDetails pattern) {
        if (pattern == null
                || StageManager.get().book().hasNoCraftLocks()
                || !(assembler.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        ResourceLocation recipe = recipeOf(pattern);
        if (recipe == null || !StationGate.isLockedForSomebody(recipe, outputOf(pattern))) {
            return false;
        }
        UUID owner = MachineOwners.ownerOf(assembler);
        if (owner == null && assembler.getMainNode().getNode() != null) {
            owner = assembler.getMainNode().getNode().getOwningPlayerProfileId();
        }
        if (owner == null) {
            owner = MachineOwners.resolve(assembler);
        }
        if (owner == null) {
            return false;
        }
        MachineOwners.keepStagesOf(level.getServer(), owner);
        if (StationGate.mayCraft(level.getServer(), assembler, owner, recipe, outputOf(pattern))) {
            return false;
        }
        OF_THE_SERVER.get().refused.add(assembler);
        return true;
    }

    /** Whether the player may not craft what the pattern is for. Tells them why. */
    public static boolean refusesToEncode(ServerPlayer player, @Nullable ItemStack encoded) {
        IPatternDetails pattern = encoded == null || StageManager.get().book().hasNoCraftLocks()
                ? null : PatternDetailsHelper.decodePattern(encoded, player.level());
        ResourceLocation recipe = pattern == null ? null : recipeOf(pattern);
        if (recipe == null) {
            return false;
        }
        ItemStack output = outputOf(pattern);
        if (StationGate.mayCraft(player, recipe, output)) {
            return false;
        }
        if (LockResolver.isRestricted(player, output, Restriction.STATION)) {
            LockMessages.craft(player, output);
        } else {
            LockMessages.recipe(player, output, recipe);
        }
        return true;
    }

    /** {@code null} for a pattern that names no recipe. */
    @Nullable
    private static ResourceLocation recipeOf(IPatternDetails pattern) {
        AEItemKey item = pattern.getDefinition();
        var crafting = item.get(AEComponents.ENCODED_CRAFTING_PATTERN);
        if (crafting != null) {
            //? if <26 {
            return crafting.recipeId();
            //?} else {
            /*return crafting.recipeId().identifier();
            *///?}
        }
        var smithing = item.get(AEComponents.ENCODED_SMITHING_TABLE_PATTERN);
        if (smithing != null) {
            //? if <26 {
            return smithing.recipeId();
            //?} else {
            /*return smithing.recipeId().identifier();
            *///?}
        }
        var stonecutting = item.get(AEComponents.ENCODED_STONECUTTING_PATTERN);
        //? if <26 {
        return stonecutting == null ? null : stonecutting.recipeId();
        //?} else {
        /*return stonecutting == null ? null : stonecutting.recipeId().identifier();
        *///?}
    }

    private static ItemStack outputOf(IPatternDetails pattern) {
        return pattern.getPrimaryOutput().what() instanceof AEItemKey item ? item.toStack() : ItemStack.EMPTY;
    }
}
