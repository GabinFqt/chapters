# Limits

What Chapters actually stops, and what it leaves alone. Flag names are documented in [[Restriction-flags]].

## Vanilla crafting grid

Chapters blocks locked recipe ids and craft-locked items on the **vanilla crafting grid** (the 2x2 inventory grid and the 3x3 table).

The crafting grid of another mod can show a locked result and let the player take it. Chapters then removes the output and puts the ingredients back into the grid. They are lost in two cases: the recipe gives something back, like the buckets of a cake, or that mod fills its grid from a network.

## Vanilla stations

The same locks also apply to these blocks, on **1.21** and on **26** (from 1.8 and 2.8).

| Block | Whose stages count |
| --- | --- |
| Smithing table, stonecutter | The player using it |
| Furnace, blast furnace, smoker, Crafter | The player who **placed** it, or that player's FTB team |

The stonecutter still lists a locked recipe. Choosing it gives nothing. A result that was already on screen when the player lost the stage cannot be taken either.

A locked furnace does not burn fuel and does not consume its input. A locked Crafter clicks and keeps its ingredients. Both start again as soon as the owner gains the stage. They keep following the owner's stages while the owner is offline.

A furnace or a Crafter with **no known owner** is never locked:

- It was placed before you updated Chapters. Existing bases keep working. Break it and place it again to give it an owner.
- It came with a structure, a command, or a block placer from another mod.

The result slot is not guarded. Another player can take what the owner's furnace smelted, and a player without the stage can use the furnace of a player who has it.

Without FTB Teams, two players who share a base do not share stages. A furnace placed by the one without the stage refuses the craft for both: the player with the stage must place it.

To leave the stations open:

- For one entry or one stage: `preventStationCraft: false`. See [[Restriction-flags]].
- For every furnace and Crafter: `lockMachinesByOwner = false` in `config/chapters-common.toml`. Smithing tables and stonecutters stay locked.

## Machines that still craft

- Campfires and brewing stands
- Create mechanical crafters and other mod crafters
- Machines from other mods. A modded furnace is covered only if it is built on the vanilla one and keeps its tick

These machines find their recipes in their own way, and many keep the answer in a cache shared by every machine of the server. Hiding a recipe from one player there could hide it from everybody.

JEI and EMI can hide the recipe while such a machine still performs it. If the machine must stay closed, lock the **item** as well (so it is dropped from the inventory) or keep the player out of the machine with a quest.

A `recipe:` lock is that one recipe id. It does not rewrite every machine recipe that happens to output the same item. `recipe:@mod` and `recipe_type:` lock many ids at once, and reach the same places: a type that only a modded machine uses is hidden in JEI and EMI, and the machine still performs it unless its mod asks Chapters (see [[For-mod-developers]]).

## Holding and using an item

A locked item cannot be used, worn, or used to hit or break, from the first click. The inventory drop runs about once a second and covers the inventory, the armour, the offhand, and the stack on the cursor. A player cannot take a locked stack out of a chest or a machine. They can throw it out with the drop key, so it does not block a machine.

An item that reaches the inventory without a pickup or a click (`/give`, a quest reward, an armor stand, a respawn with `keepInventory`, a login) can stay there for up to a second. The player cannot use it, pay a villager with it, or fill a crafting grid with it in the meantime, whether from the recipe book or with the "+" button of JEI or EMI. The recipe transfer of another recipe viewer is not covered.

These are not checked:

- Slots added by other mods, such as Curios or backpacks
- Items already inside a machine or a crafting grid
- Items inside a shulker box, a bundle, or another container the player carries. The container is free, and its content is locked when it comes out
- Blocks of a locked item that already stand in the world. Chapters locks the item, not the block
- Machines that act as a player (fake players). No lock applies to them, for items, fluids, pickup, or crafting. See [[Restriction-flags]]

### Items the lock throws out

They wait on the ground for their owner. This includes items a player already had when they lose a stage, or when a `/reload` locks something new. They do not despawn, and fire, lava and explosions do not destroy them. The owner can take them back once the item is unlocked. With FTB Teams and shared stages, the other members of the owner's team can take them too. Nobody else can, not even a player who has the stage.

They can still be lost: a hopper or a machine can collect them, and the void destroys them. When 128 such stacks already lie around one place, the next ones are ordinary drops that despawn after 5 minutes. This is for a machine or a script that gives a locked item again and again.

## Pipes and automation

A player placing or filling a vanilla bucket or a glass bottle, or using a bucket on a tank that relies on NeoForge's fluid helper, is blocked when `preventTransfer` is on (the default). Mekanism has its own ways: see [Mekanism](#mekanism) below.

What a fluid container gives to a machine from a slot of its screen is not checked. A filled bucket is stopped there anyway: it counts as a locked item.

A pipe, tube, or other insert that runs with no player attached still moves the fluid or chemical. So does a machine that acts as a player, and a dispenser with a bucket: it places and picks up a locked fluid in the world. The filled bucket stays locked for the player. Do not count on pipes to enforce a stage.

These also get past a fluid lock:

- Water from melting ice, and a water bottle used on dirt to make mud
- A fluid held by an item that is not a bucket of that fluid, such as a tank or a jar from another mod, or the milk bucket. The inventory drop does not see it. Lock that **item** as well

## JEI

JEI is optional. Without it, the server locks still run. You only lose the hidden list.

With JEI installed, the client uses what the server sends to every player:

1. The stages this player has
2. The lock lists from the server (datapack + KubeJS)

Hidden when `hideInViewers` is on and the player has none of the stages that list the content:

- The item, fluid, or chemical
- The filled bucket of a hidden fluid, when Chapters can resolve that bucket
- Every recipe that shows a hidden item, fluid, or chemical as an output, in any JEI category. A by-product counts
- Any recipe whose id you locked

The items disappear at once. Their recipes follow over the next client ticks, so that the recipe search does not stop the game in a pack that locks thousands of items. [[Performance]] says how long it takes. When more than a thousand items are unlocked together, they also come back over some ticks.

Some mods give JEI a recipe only when it is asked about one precise item, and not in the list of their category. When thousands of items are locked at once, as at login, such a recipe is hidden later than the others: Chapters asks JEI about each item once the rest is done. With 20 000 locked items this must take less than 250 s at the first login and 60 s at the next ones, or the test run fails. Until then, a player can find that recipe from a stack of the locked item that they see elsewhere.

When the player gains a stage that lists the content, JEI shows it again. A recipe with several hidden outputs comes back when the last one is unlocked. Chapters only shows again what it hid itself: a recipe or an item removed from JEI by KubeJS or by another mod stays hidden. Chapters does not keep something hidden after that unlock, even if the stage was defined with `hideInViewers: false`.

While still locked, JEI hides the content if **at least one** of its stages has `hideInViewers: true`. A stage with `hideInViewers: false` leaves it on screen and can still block pickup or crafting.

A lock on **some stacks** of an item (`components`, `predicates`) does not hide them in JEI. EMI hides the stacks, and keeps the recipes that make them. The player still cannot pick them up, keep them or use them.

If JEI shows a locked item, or the reverse, after a `/chapters reload`, reconnect, or toggle `/chapters add` and `remove` once. See [[Troubleshooting]].

On **1.21**, with JEI, Chapters, and Mekanism together, chemical recipes are included in that hide. On **26**, chemical gating is not in the jar.

## EMI

EMI works the same way on Minecraft **1.21**, from EMI 1.1.13. It is optional too. The flag is the same one, `hideInViewers`: there is no separate flag for EMI.

A recipe is hidden when **any** of its outputs is locked, machine recipes included, or when its id is locked. A gained or lost stage shows in EMI at once. Chapters filters EMI's lists in place and does not reload EMI.

These can still show locked content:

- Favorites and history. EMI keeps what the player saved.
- Ingredient slots and tag pages. A visible recipe still shows its locked ingredients.
- The recipe tree. It can break a locked ingredient down with the default recipe EMI has for it.

With **JEI and EMI** together, EMI draws the lists and also shows the recipes of JEI plugins. Chapters hides them once, in EMI.

EMI has no official way to hide something while the game runs: its plugin API only does it while EMI loads. Chapters therefore changes EMI's own lists. It checks once, when the game starts, that this EMI version still has them. If not, or if a change fails later, Chapters writes one warning in the log and reloads EMI at each stage change instead. That hides the same content through the plugin API, but EMI is empty for a few seconds each time, longer in a big pack.

## Dimensions

Travel into a locked dimension is cancelled: portals, `/tp`, ender pearls, vehicles, and other vanilla teleports.

A bed or a respawn anchor in a locked dimension does not help: the player is sent to the Overworld spawn right after the respawn.

It can also close the way out of the End. The exit portal leads to the player's respawn point, so when that point is in a locked dimension, the portal should do nothing for a player who has already seen the credits. Setting another respawn point or dying gets them out. This comes from reading the game code and was not tested.

A player who is already inside is sent to the **Overworld spawn** on login, on respawn, when they lose the stage, and when definitions reload.

If the Overworld is locked for them too, they are **not** moved. That avoids a loop. Unlock the Overworld, or do not lock it, if you still want the eject.

An item `@mod` line does not lock dimensions. Use `dimension:`.

On **26**, prefer dimension ids over dimension tags for vanilla dimensions. Minecraft 26 reads dimension tags before the world has created its dimensions: a tag entry such as `minecraft:the_end` stops the world from loading unless it is written `{ "id": "minecraft:the_end", "required": false }`, and even then the tag stays empty until the first `/reload`. On **1.21** dimension tags work from the first start.

## Mekanism

On Minecraft **1.21** (Chapters **1.x**), with Mekanism installed, `chemical:` entries gate player transfers, JEI, and EMI. Without Mekanism, the lines are accepted and index nothing.

While a chemical is locked with `preventTransfer`, the player cannot:

- Put an item that holds it into the slot of a machine that would take it
- Put an item that becomes it into such a slot, like coal, which becomes carbon in a Metallurgic Infuser
- Put an empty container into the slot of a machine that holds it
- Fill or empty a Gauge Dropper with it

The Gauge Dropper refuses a locked **fluid** too, and so does a right click on a Mekanism fluid tank or dynamic tank with a bucket or another container.

These still work:

- **Tubes and machines.** A machine makes the chemical, uses it, and moves it from and to the items already in its slots. A container that the player put in while the tank was empty is filled later.
- **Destroying it.** The dump buttons, the dump of the Gauge Dropper on a gauge, and emptying the dropper in the hand. The player gains nothing.
- **Carrying it.** An item that holds a locked chemical is not a locked item. A chemical tank keeps its content when it is broken and placed again. Lock the tank item as well if that matters.
- **Burning it** in a jetpack, a flamethrower or a scuba tank that already holds it. Lock the item.
- The bucket mode of the fluid tank **item**, which takes and places fluids in the world. Lock the item.
- FramedBlocks camouflage, which takes a chemical out of the held item.

On Minecraft **26** (Chapters **2.x**), chemical gating is not compiled in. `chemical:` entries do nothing. Items, fluids, recipes, and dimensions still lock.

## Who needs the mod installed

Everybody: the **server** and **every client**, in the same version. **1.x** on Minecraft 1.21, **2.x** on Minecraft 26.

The server decides every lock (pickup, drop, use, craft, travel, player fluid transfer). The client jar hides the content in JEI and EMI, and refuses a locked use at once instead of a moment later.

NeoForge refuses the connection when one side has Chapters and the other does not, or when the two versions do not talk the same way.
