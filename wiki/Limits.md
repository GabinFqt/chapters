# Limits

What Chapters actually stops, and what it leaves alone, on Minecraft 1.21. What is different on 26: [[Minecraft-versions]]. Flag names are documented in [[Restriction-flags]].

## What is open unless you close it

Chapters leaves these open by default, because closing them can stop a machine or a server that the pack meant to run. Each has an option. `/chapters problems` ends with those that are open on your server.

| Open by default | What closes it |
| --- | --- |
| A machine that nobody is known to have placed crafts everything: from a schematic, a command, or older than Chapters in the world. See [below](#machines-without-a-known-owner) | `machinesWithoutOwner = "NEAREST_PLAYER"` |
| The server starts when a stage file or a script is broken, or when another mod keeps a lock from working. What they lock can then be open. Operators are told at login | `strictLoading = true` |
| A machine also makes what the last player who used it with another stage may make. See [the rule](#whose-stages-count-for-a-machine) | `machinesWorkForLastUser = false` |
| A locked item stays in loot. The player still cannot take it | `preventLoot: true` or a `lootReplacement`, in the entry or the stage. See [[Restriction-flags]] |
| A player can walk into a locked structure. They still cannot touch what is inside | `preventEnter: true`, in the entry or the stage |
| A mod in a version that Chapters does not support is left alone, and its locks are off. See [Versions of other mods](#versions-of-other-mods) | A version of the table |

These are closed by default, and an option opens them: `lockMachinesByOwner`, `lockMachinesOfOtherMods`, `fakePlayersFollowOwner` and `checkCarriedContainers` when `false`, `keepPartyStagesOnLeave` and `partyKeepsBroughtStages` when `true`. `/chapters problems` names them too when they are open.

With `lockMachinesByOwner` or `lockMachinesOfOtherMods` off, `/chapters problems` no longer counts the [recipe types](#machines-that-still-craft) that machines of other mods may craft, and nobody is told at login: one line of that list and one line in the log say that machines craft locked recipes because the option is off.

The options are in `config/chapters-common.toml`. No option closes the [machines that keep their own list of recipes](#machines-that-still-craft) or [pipes](#pipes-and-automation): lock the item, the block or the screen.

## Vanilla crafting grid

Chapters blocks locked recipe ids and craft-locked items on the **vanilla crafting grid** (the 2x2 inventory grid and the 3x3 table). The result stays empty and, from 1.10, a message above the hotbar says why once the grid has not changed for half a second.

The crafting terminals of **Applied Energistics 2**, wireless ones too, still show a locked result. Clicking it gives nothing and costs nothing.

The crafting grid of another mod can show a locked result. When Chapters can read that grid, it refuses the click before anything is crafted. Otherwise the player takes the result, and Chapters takes it out of their hands again and puts the ingredients back into the grid. What the recipe leaves, like the buckets of a cake, is taken back in exchange.

The ingredients only come back when Chapters has found the whole result and taken it. They are lost when:

- that mod hands the result over in a way that Chapters does not see, or throws it on the ground. The log names the screen, once
- that mod fills its grid from a network, or puts what the recipe leaves somewhere else than in the grid or the inventory

## Vanilla stations

The same locks also apply to these blocks, from 1.8.

| Block | Whose stages count |
| --- | --- |
| Smithing table, stonecutter | The player using it |
| Campfire | The player who puts the food on it |
| Furnace, blast furnace, smoker, Crafter, brewing stand | The player who **placed** it, or that player's FTB team. See [Whose stages count for a machine](#whose-stages-count-for-a-machine) |

The stonecutter still lists a locked recipe. Choosing it gives nothing. From 1.10, both say why above the hotbar, like the crafting grid. A result that was already on screen when the player lost the stage cannot be taken either.

A locked furnace does not burn fuel and does not consume its input. A locked Crafter clicks and keeps its ingredients. When the owner gains the stage, the furnace starts by itself, also with Lithium, which stops the ticks of a furnace that has nothing to do. The Crafter crafts at its next redstone pulse. They keep following the owner's stages while the owner is offline.

A potion has no recipe id, so a brewing stand only looks at what comes out: the item (a potion, a splash potion or a lingering potion), or one effect when the entry has `components`. A locked brew does not start, and one that was running stops. It starts by itself with the stage, like a furnace. Food that is already on a campfire finishes, and a machine that puts food on one is free.

A furnace, a brewing stand or a Crafter with **no known owner** is not locked, unless you [choose otherwise](#machines-without-a-known-owner):

- It was placed before you updated Chapters (1.10 for brewing stands). Existing bases keep working. Break it and place it again to give it an owner.
- It came with a structure, a command, or a block placer from another mod whose owner nobody knows.

To leave the stations open:

- For one entry or one stage: `preventStationCraft: false`. See [[Restriction-flags]].
- For every furnace, brewing stand and Crafter, and every machine of another mod: `lockMachinesByOwner = false` in `config/chapters-common.toml`. Smithing tables, stonecutters and campfires stay locked.

## Whose stages count for a machine

One rule, from 1.10, for the furnaces, the Crafter, the brewing stand, the machines of Mekanism and Create, the Inscriber and the Molecular Assembler of AE2, and the [machines of other mods](#machines-of-other-mods) that Chapters can stop:

1. A machine makes what the player who **placed** it may make, also while they are offline.
2. It also makes what the last player who **used it** with a stage that it lacked may make. Used means that its screen opened for them, or that something went from their hand into it: a click with a wrench, or a block put against it, does not count. A machine without a screen that takes nothing by hand, such as a Millstone or a Mechanical Mixer, therefore only works for who placed it. So in a base that two players share, the one with the stage opens the machine of the other one once, and it works from then on, for both. It forgets that player when it is broken, or when somebody else brings another stage.
3. When nobody knows who placed it, it makes everything, unless you [choose otherwise](#machines-without-a-known-owner).
4. A player takes out of its **result slot** only what they may make themselves. So a player without the stage can fill the furnace of a player who has it, and cannot take what it made.

With FTB Teams, "the player" is their whole team.

In a menu where the player crafts themselves, only that player counts: the crafting grid, the smithing table, the stonecutter, and the crafting terminals of AE2.

What rule 4 does not see:

- The slots of a brewing stand: what comes out lies where the bottle went in. Lock the potion as an item, so that nobody without the stage can take it out.
- The machines of other mods. They do not say which slot holds a result. Lock the item, so that nobody without the stage can take it out.
- A lock on a recipe alone, in a machine of Mekanism. A furnace knows which recipes it used, Mekanism does not. Lock the item to guard the slot.
- Hoppers and pipes, and the machines of Create, which put their results on a belt, in a depot or on the ground. A locked item is still refused at the pickup.

`machinesWorkForLastUser = false` under `[machines]` in `config/chapters-common.toml` turns rule 2 off: only who placed the machine counts then. `lockMachinesByOwner = false` turns the four of them off. `preventStationCraft: false` does it for one entry.

A block that a **machine** places, such as a furnace set by a Deployer, belongs to the owner of that machine when Chapters knows them: see [Machines that act as a player](#machines-that-act-as-a-player).

## Machines that act as a player

A Deployer, a block breaker or a block placer uses a player who does not exist (a "fake player"). From 1.10, every lock of their **owner** holds for them: items, blocks, fluids, pickup, crafting, entities and loot. The owner is:

- The player whose id the machine uses. A Deployer of Create does that, and so do many others.
- Otherwise, the owner of the machine, when the fake player stands in its block. This needs a machine that Chapters remembers: one that the [rule above](#whose-stages-count-for-a-machine) covers, any other block of a mod that ticks, unless `lockMachinesOfOtherMods` is off or the block is in `chapters:unchecked_machines`, and those that a mod declares with [`MachineGate`](For-mod-developers#lock-your-machines).

An unknown owner means that **no lock** applies, as before: nothing could ever open one for it. This is the case for a machine that uses the same nameless player for everybody and that Chapters does not remember, and for an owner whose stages Chapters does not know. Without FTB Teams, it knows those of a player who is online or has placed one of the machines above.

The owner's stages count, not their game mode. Set `fakePlayersFollowOwner = false` under `[machines]` in `config/chapters-common.toml` to free all of these machines, as in Chapters 1.9.

## Machines of Mekanism and Create

From 1.10, the machines of these two mods refuse a locked recipe too, whoever feeds them: a hopper, a pipe, a belt or a player. For whom they work is the [rule above](#whose-stages-count-for-a-machine). In the table below, "who placed it" also stands for the player who used it, unless `machinesWorkForLastUser` is off. `preventStationCraft: false` and `lockMachinesByOwner = false` leave these machines open too.

A recipe is refused when its id is locked, or when **one** of its outputs is: an item, a fluid or a chemical, by-products included.

**Mekanism**: every machine that works on recipes, the factories, the Thermal Evaporation Plant (whoever placed its controller), the Robit and the Formulaic Assemblicator.

- A refused machine stops as if redstone had turned it off. It uses no energy and keeps its input. It starts by itself within a second of the stage, and stops within a second when the stage is taken away.
- A tier installer makes the player who uses it the owner.
- A machine that Chapters did not see placed follows the owner that Mekanism shows in its security tab. So machines from before the update are locked too.
- A locked chemical is no longer made. The Rotary Condensentrator has one recipe for both ways, so a lock on the gas or on the fluid stops both.

**Create**: the block that does the work counts, not the one that holds the items.

| Machine | Whose stages count | A locked recipe |
| --- | --- | --- |
| Mechanical Mixer, Mechanical Press over a basin | Who placed the mixer or the press | Stays in the basin |
| Mechanical Press, Deployer, Spout over a belt or a depot | Who placed that block | The item passes unchanged |
| Mechanical Saw, Item Drain | Who placed it | The item passes unchanged |
| Millstone | Who placed it | Waits in the millstone |
| Crushing Wheels | Who placed the two wheels. Both need the stage | The item comes out whole |
| Mechanical Crafters | Who placed the last crafter of the chain | The ingredients are thrown out |
| Encased Fan: washing, haunting, smoking, blasting | Who placed the fan | The item stays as it is |
| A casing made by a click on a block, sandpaper in the hand | The player, or the owner of the Deployer | Nothing happens |

- Each step of a **sequenced assembly** is refused when the id of the sequence or the item it is for is locked. The scraps that it can give instead are not looked at.
- A mixer or a press over a basin looks again when the content of the basin or its own speed changes. After the stage, add an item or stop the machine for a moment. The same item under a fan or on a depot has to be put there again.
- Create machines that stood before the update have no owner, so they stay open. Break them and place them again, or use the option of [Machines without a known owner](#machines-without-a-known-owner).

These still work without the stage:

- A Create machine that no player placed by hand: from a schematic, a Symmetry Wand or a command. The same is true for Mekanism when it knows no owner either. An option changes that: see [Machines without a known owner](#machines-without-a-known-owner).
- Filling and emptying buckets, bottles and tanks in a Spout or an Item Drain, and by hand on a block of Create. Only their recipes are checked.
- What a machine of Mekanism turns into a chemical or into energy in its slot, such as redstone in a Metallurgic Infuser (`mekanism:chemical_conversion` and `mekanism:energy_conversion`).
- What Mekanism makes without a recipe: the SPS, the reactors, the Digital Miner, the flamethrower.
- Machines that add-ons bring with their own code. An add-on machine built on Mekanism's recipe system or on one of the Create blocks above is covered.

### Immersive Engineering

From 3.0, on Minecraft 1.21.1: the Crusher, the Metal Press, the Arc Furnace, the Mixer, the Squeezer, the Fermenter, the Refinery, the Bottling Machine, the Coke Oven, the Alloy Smelter, the Blast Furnaces, the Sawmill and the Garden Cloche. The owner is who **formed** the structure with the hammer, and a click on any of its blocks counts as using it.

- A locked recipe waits in the machine and goes on with the stage. In a machine with a queue, such as the Crusher, it also holds up what comes after it.
- The Sawmill lets the wood of a locked recipe through unchanged.
- A structure formed before the update has no owner, so it stays open. Form it again, or use the option of [Machines without a known owner](#machines-without-a-known-owner).
- The Engineer's Workbench is not covered.

If an update of one of these mods moves what Chapters hooks, the log and `/chapters problems` say which lock is off, and the recipe types are listed as open again.

## The Inscriber of AE2

From 1.10, the Inscriber refuses a recipe whose id or result is locked for whoever placed it, by the [rule above](#whose-stages-count-for-a-machine). It keeps its items and uses no energy, and starts by itself when the stage comes.

- It asks when it looks for a recipe, so an operation that is already running finishes after the stage is taken away.
- An Inscriber that stood before the update has no owner: see [below](#machines-without-a-known-owner).
- What it makes stays in its result slot for everybody. Lock the item to guard the slot.
- The other recipes of AE2, such as crystals in water and the Charger, are not covered.

## Autocrafting of AE2

A pattern for crafting, smithing or stonecutting holds a recipe. From 1.10, its id and its result are asked in three places:

| Where | Whose stages count | When it is locked |
| --- | --- | --- |
| Pattern encoding terminal | The player using it | No pattern is written, and a message says why |
| Pattern Provider, as a block or on a cable | Whoever placed it | The network does not know the pattern. A plan that needs it lists the item as missing, and takes nothing |
| Molecular Assembler | Whoever placed it, by the [rule above](#whose-stages-count-for-a-machine) | It takes no ingredients from the network, and does not start on a pattern of its own |

All three open by themselves when the stage comes.

- When the provider and the assembler belong to different players, a job can start and then wait at the assembler. The network keeps the ingredients in its crafting processor until the stage comes, or until somebody cancels the job.
- A Pattern Provider only works for whoever placed it, not for the last player who used it. One that AE2 knows no owner of offers everything.
- An assembler that is already crafting finishes after the stage is taken away.
- A **processing pattern** names no recipe. The machine that gets its ingredients is asked instead, when Chapters covers that machine.
- An add-on with an assembler of its own is not covered, unless it uses the provider or the assembler of AE2. A mod that adds a provider to a whole network without a block is not either.

## Machines of other mods

From 1.10, Chapters also stops machines of mods that it does not know. Most machines ask the game for a recipe while they tick. Chapters knows which block is ticking, and takes a locked recipe out of the answer when the block may not make it: for whom it works is the [rule above](#whose-stages-count-for-a-machine). The machine then sees nothing to do and keeps its input. It starts when it asks again after the stage. Ticks that an item or a block adds, such as the Watch of Flowing Time of ProjectE, count like its own.

When the first recipe that fits is locked, the machine gets the next one that fits and that it may make, as furnaces and the Crafter do. It looks for one when its items or the recipes change, not when only a fluid or the energy does.

This was tried with the Cooking Pot of **Farmer's Delight** and the machines of **Energized Power**. Other mods that work the same way need nothing more.

`/chapters problems` tells where you stand. It lists the recipe types that have locked recipes and that no machine was seen to ask for. Run each machine once. One that Chapters can stop is then named at the end of the report, under its recipe type. One that is not named finds its recipes in another way: see the next section. Two machines can use the same type and only one of them be held, so look for the name of each. The world remembers what was seen until you change a mod, or add or remove recipes of that type.

- Only the id of the recipe and its main item are looked at. A locked by-product, fluid or chemical does not stop the recipe.
- A machine that remembers its recipe can finish it, or go on with it, after the owner has lost the stage.
- A block that pushes items into a machine and picks the recipe for it is judged by its own owner.
- Blocks that stood before the update have no owner: see [below](#machines-without-a-known-owner).

To leave one machine alone, add its block to the block tag `chapters:unchecked_machines`. To leave them all, set `lockMachinesOfOtherMods = false` in `config/chapters-common.toml`: only the vanilla stations, Mekanism, Create and the mods that ask Chapters themselves are then stopped. `preventStationCraft: false` opens one entry.

## Machines without a known owner

A schematic, a command, or a machine that [acts as a player](#machines-that-act-as-a-player) nobody knows, places a machine for nobody. A machine of another mod that stood in the world before Chapters 1.10 has no known owner either, except those of Mekanism. By default such a machine crafts everything.

```toml
[machines]
	machinesWithoutOwner = "NEAREST_PLAYER"
```

With this, the **nearest player** within 64 blocks becomes the owner, for good: when the machine is placed, or when it first tries a locked recipe. While nobody is that near, it crafts everything. The nearest player also becomes the owner of such a machine when it acts as a player. Think of a shared base before you turn it on: the player who happens to stand there counts, not the one who built it.

With either value, a lock on the **screen** of the machine, such as `screen:mekanism:enrichment_chamber`, keeps a player without the stage from opening it, whoever placed it. That does not stop hoppers, pipes and belts from feeding it. Most machines of Create have no screen: lock their block, with `block:`, or the item that they make.

## Machines that still craft

These find their recipes without asking the game in their own tick, so Chapters does not see it:

- **Mods that keep their own list of recipes**: Immersive Engineering, Modern Industrialization, most machines of Industrial Foregoing, the Empowerer of Actually Additions, the Slicer of Ender IO. In Energized Power, the machines where the player picks the recipe, and the auto-crafters.
- **Machines that work on a click**, such as the Cutting Board of Farmer's Delight, and those that work in a random or scheduled tick, or as an entity.
- **Mods that share one answer between all their machines**: Iron Furnaces, the compacting of Sophisticated Storage, and two machines of Industrial Foregoing. A recipe hidden from one owner would be hidden from everybody, so these blocks are in `chapters:unchecked_machines`. Chapters cannot find such a mod by itself: the shared list is inside that mod, and looks the same from outside as one list for each machine. If a machine of yours refuses a recipe for a player who has the stage, or makes one for a player who does not, depending on who used the same machine elsewhere, add its block to that tag. The recipe caches of the game itself can be shared: Chapters asks them for everybody and then looks at each machine.
- A block that another one makes tick faster by calling it directly, during those extra ticks. A mod that replaces the recipe search of the game, such as FastSuite, can take the lock away from all of them.

When the stages load, Chapters writes one warning in the log with the recipe types that may stay open, such as `ae2:transform`, and the number of recipes of each, and tells the operators in chat at login. `/chapters problems` says more about each one. There is no warning when [an option](#what-is-open-unless-you-close-it) leaves these machines open. Set `preventStationCraft: false` on an entry to say that this is meant. A machine of another mod that uses the recipes of a vanilla block, such as an electric furnace, is not counted. Neither are the recipe types of Mekanism, Create and the Inscriber that the sections above cover, and those that a mod declares with [`MachineGate`](For-mod-developers#lock-your-machines). A type that a machine has asked for in its tick gives no warning: `/chapters problems` names the machines that were seen, and any other one can still be open.

JEI, EMI and REI can hide the recipe while such a machine still performs it. If the machine must stay closed, lock the **item** as well (so it is dropped from the inventory) or lock its **screen**: see [Screens](#screens).

A `recipe:` lock is that one recipe id. It does not rewrite every machine recipe that happens to output the same item. `recipe:@mod` and `recipe_type:` lock many ids at once, and reach the same places.

## Holding and using an item

A locked item cannot be used, worn, or used to hit or break, from the first click. The inventory drop runs when a locked item comes in and about once a second, and covers the inventory, the armour, the offhand, and the stack on the cursor. A player cannot take a locked stack out of a chest or a machine. They can throw it out with the drop key, so it does not block a machine.

An item that reaches the inventory without a pickup or a click (`/give`, a quest reward, an armor stand, a respawn with `keepInventory`, a login) is thrown out at the end of that tick, before the player can answer: they cannot use it, pay a villager with it, or fill a crafting grid with it, from the recipe book or from any recipe viewer. It can stay for up to a second in the first second after a login, and while a screen of another mod is open that does not show the inventory as slots of the player.

These are not checked:

- Slots added by other mods, except those of Curios and Accessories: see below
- Items already inside a machine or a crafting grid
- Blocks of a locked item that already stand in the world. Lock the **block** as well: see [Blocks](#blocks)
- Machines that act as a player and whose owner is not known: see [above](#machines-that-act-as-a-player)

### Curios and Accessories slots

With Curios or Accessories, a locked item does not go into one of their slots. One that is already there is taken off when the player loses the stage. An item that they may hold but not use goes back to the inventory.

### Containers the player carries

A locked item inside a shulker box, a bundle or a backpack counts as carried: it is thrown out like one in the inventory, and the container stays. This also covers containers inside containers, up to four deep, and a backpack worn in a slot of Curios or Accessories.

- **Shulker boxes and bundles** are opened when their content has changed, within a second.
- **Backpacks and other containers** do not say when they change. They are opened when the player closes a screen, picks one up, logs in or loses a stage, and when definitions reload. An upgrade that fills a backpack on its own, such as a magnet, is seen at the next of these moments. The pickup upgrade of Sophisticated Backpacks leaves a locked item on the ground.
- Nothing is thrown out while a screen is open.
- A container that gives nothing to other mods, a stack of several filled containers, and an ender chest are not checked.

To leave one container alone, such as a bag that opens a storage shared between players, add it to the item tag `chapters:unchecked_containers`. To turn all of this off, set `checkCarriedContainers = false` in `config/chapters-common.toml`.

### Items the lock throws out

They wait on the ground for their owner. This includes items a player already had when they lose a stage, or when a `/reload` locks something new. They do not despawn, and fire, lava and explosions do not destroy them. The owner can take them back once the item is unlocked. With FTB Teams and shared stages, the other members of the owner's team can take them too. Nobody else can, not even a player who has the stage.

Hoppers leave them, and so do the magnets and collectors that respect the pickup delay or the `PreventRemoteMovement` mark of an item. There are limits, for a machine or a script that gives a locked item again and again:

1. For each player, at most **128 stacks** wait on the ground, in all dimensions together. At most 128 lie around one place, whoever they wait for.
2. What comes after that, and what falls into the void, is not on the ground: the world keeps it, up to 128 stacks for each player. They get it back as soon as they may hold it.
3. When that is full too, the next stacks are ordinary drops that despawn after 5 minutes. A stack inside a shulker box, a bundle or a backpack stays there instead.

A stack that is picked up or destroyed makes room for another one. So does one that nobody has seen for a day of server time, once the limit is reached: its chunk may have been deleted. It counts again if its chunk loads. Stacks thrown out before 1.10 do not count.

They can still be lost: a machine that ignores both marks can collect them, and `/kill` or a mod that clears items on the ground deletes them.

## Blocks

A locked block (`block:` in KubeJS, `blocks` in a stage file) cannot be placed, broken or clicked by a player without the stage. The client refuses it too, so the block does not flash and no item is lost. A tool that makes a locked block out of another one, such as an axe on a log, or flint and steel, is refused before it is worn. For what other items place, such as the fire of a fire charge, only the server refuses: the block can show for a moment.

One entry covers the forms that share an item: `minecraft:torch` also locks the torch on a wall, and `minecraft:cauldron` the full ones. The block and its item are two things. The player can still pick up, hold and craft the item, and its tooltip says that the block is locked. Lock the item too if you want both.

Only what a **player** does is stopped. These still work:

- Explosions, pistons, endermen, and water that washes a torch away
- A block that falls off because the player broke the one that held it
- Dispensers, and block placers and breakers [whose owner is not known](#machines-that-act-as-a-player)
- Hoppers and pipes: they still fill and empty a locked chest
- Another player who has the stage. What they place stays, and stays locked for the others
- A bucket that places or takes a fluid. Lock the **fluid**
- A block that changes on its own, such as a sapling that grows

A mod that sets a block without telling NeoForge about it is not seen either.

An `@mod` line for items does not lock the blocks of that mod. Write `block:@create`, or `mod:@create` for everything.

## Screens

A locked screen (`screen:` in KubeJS, `screens` in a stage file) does not open for a player without the stage. It does not matter whether a block, an item, an entity, a key or a command opens it.

This is the way to lock a machine of another mod. For the Enrichment Chamber of Mekanism:

```json
{ "screens": ["mekanism:enrichment_chamber"] }
```

The id is that of the **menu type**, which is often the id of the block, but not always. Type `/chapters why screen` and a space: the game completes the ids of every mod.

- The machine itself still runs. A player without the stage can feed it with hoppers and pipes, and take out what it makes. Lock its **block** or its item as well, so that they cannot place one.
- One id can serve several blocks. `minecraft:generic_9x3` is the chest, the barrel, the ender chest and the chest minecart, and of many modded chests too. To close only one of them, lock the block.
- The inventory of the player and that of a horse have no id. Neither do screens that hold no items, such as a book, a sign, or the settings screen of some machines. Lock the block or the item.
- A tool that works on the machine without opening it, such as a wrench, is not stopped. A block lock stops it.

## Pipes and automation

A player placing or filling a vanilla bucket or a glass bottle, or using a bucket on a tank that relies on NeoForge's fluid helper, is blocked when `preventTransfer` is on (the default). Mekanism has its own ways: see [Mekanism](#mekanism) below.

What a fluid container gives to a machine from a slot of its screen is not checked. A filled bucket is stopped there anyway: it counts as a locked item.

A pipe, tube, or other insert that runs with no player attached still moves the fluid or chemical. So does a dispenser with a bucket, and a machine that acts as a player [without a known owner](#machines-that-act-as-a-player): it places and picks up a locked fluid in the world. The filled bucket stays locked for the player. Do not count on pipes to enforce a stage.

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

A few items disappear at once. In a pack that locks thousands of them, the items and then their recipes leave over the next client ticks, so that the game does not freeze, and come back the same way. [[Performance]] says how long it takes.

Some mods give JEI a recipe only when it is asked about one precise item, and not in the list of their category. When thousands of items are locked at once, as at login, such a recipe is hidden a little later than the others: Chapters asks those mods about each item once the rest is done. With 21 000 locked items this took 1.5 s more at the first login and 0.4 s at the next one ([[Performance]] has the details). A mod that is slow to answer makes it longer. Until then, a player can find that recipe from a stack of the locked item that they see elsewhere.

When the player gains a stage that lists the content, JEI shows it again. A recipe with several hidden outputs comes back when the last one is unlocked. Chapters only shows again what it hid itself: a recipe or an item removed from JEI by KubeJS or by another mod stays hidden. Chapters does not keep something hidden after that unlock, even if the stage was defined with `hideInViewers: false`.

While still locked, JEI hides the content if **at least one** of its stages has `hideInViewers: true`. A stage with `hideInViewers: false` leaves it on screen and can still block pickup or crafting.

A lock on **some stacks** of an item (`components`, `predicates`) hides them, and the recipes that make them, in JEI and in REI. EMI hides the stacks, and keeps the recipes that make them. The player still cannot pick them up, keep them or use them.

A **recipe slot** that accepts several items shows the one the player carries, or else turns through the unlocked ones, in JEI, EMI and REI. This is about items: a slot of fluids or chemicals is as the viewer draws it. In EMI, a click on the slot still opens everything it accepts. Before JEI 19.76, the locked items in the tooltip have their padlock but are not dark. Option `recipeSlotsShowUnlocked`.

If JEI shows a locked item, or the reverse, after a `/chapters reload`, reconnect, or toggle `/chapters add` and `remove` once. See [[Troubleshooting]].

With JEI and Mekanism together, chemical recipes are included in that hide.

## EMI

EMI works the same way, from EMI 1.1.13. It is optional too. The flag is the same one, `hideInViewers`: there is no separate flag for EMI.

A recipe is hidden when **any** of its outputs is locked, machine recipes included, or when its id is locked. A gained or lost stage shows in EMI at once. Chapters filters EMI's lists in place and does not reload EMI.

These can still show locked content:

- Favorites and history. EMI keeps what the player saved.
- Ingredient slots and tag pages. A visible recipe still shows its locked ingredients.
- The recipe tree. It can break a locked ingredient down with the default recipe EMI has for it.

With **JEI and EMI** together, EMI draws the lists and also shows the recipes of JEI plugins. Chapters hides them once, in EMI.

EMI has no official way to hide something while the game runs: its plugin API only does it while EMI loads. Chapters therefore changes EMI's own lists. It checks once, when the game starts, that this EMI version still has them. If not, or if a change fails later, Chapters writes one warning in the log and reloads EMI at each stage change instead. That hides the same content through the plugin API, but EMI is empty for a few seconds each time, longer in a big pack.

## REI

Roughly Enough Items works the same way, from Chapters 1.10 and REI 16.0.754. It is optional too, and follows the same flag, `hideInViewers`.

Locked items and fluids leave the list and the search. A recipe is hidden when **any** of its outputs is locked, or when its id is locked. With a lock on **some stacks** of an item, those stacks and the recipes that make them are hidden, and the others stay. A gained or lost stage shows at once, without a REI reload, and an unlocked item comes back to its place in the list.

Chapters uses only the official API of REI. What the player, the pack or another mod hides in REI stays hidden.

These can still show locked content:

- The list, while REI loads its recipes after a login or a `/reload`. Chapters hides the items when REI is done.
- Favorites. REI keeps what the player saved.
- Ingredient slots. A visible recipe still shows its locked ingredients.

With **JEI and REI** together, each draws its own list, and Chapters hides the content in both. The add-on REI Plugin Compatibilities, which shows JEI plugins in REI, has not been tested.

## Dimensions

Travel into a locked dimension is cancelled: portals, `/tp`, ender pearls, vehicles, and other vanilla teleports.

A bed or a respawn anchor in a locked dimension does not help: the player is sent to the Overworld spawn right after the respawn.

The exit portal of the End leads to the player's respawn point. When that point is in a locked dimension, the portal leads to the Overworld spawn instead.

A player who is already inside is sent to the **Overworld spawn** on login, on respawn, when they lose the stage, and when definitions reload.

If the Overworld is locked for them too, they are **not** moved. That avoids a loop. Unlock the Overworld, or do not lock it, if you still want the eject.

An item `@mod` line does not lock dimensions. Use `dimension:`, or `mod:@…` for everything of the mod.

## Entities

From 1.10. What each flag stops: [[Restriction-flags]]. An item `@mod` line does not lock the entities of the mod. Use `entity:`.

**Attacks.** These still work on a locked entity:

- Damage that no longer knows its player: poison and other effects, fire, lava, a fall, a trap, an arrow whose shooter has left.
- Golems, turrets, machines without a known owner, and a pet whose owner is not in the same dimension.
- Pushing it, or pulling it with a fishing rod.

**Right clicks.** A player who already rides the entity or trades with it when they lose the stage can finish. Dispensers and machines without a known owner still shear, milk and feed.

**Spawns.** One question is asked when the mob would appear: does the nearest player of that dimension have the stage? This covers natural spawns, spawners, trial spawners, patrols and raids. A raid leaves out the locked mobs. One that has none left ends by itself, without a reward. These still appear:

- Animals that come with new terrain, and mobs that come with a structure, such as villagers and guardians. They are made once: refused for the player who happens to be near, they would be missing for everybody, for good. `preventAttack` and `preventInteract` still protect them. To have none at all, change the structure or the biome with a datapack
- Spawn eggs, commands, and mods that spawn mobs themselves
- Phantoms, village cats, the wandering trader, and zombie sieges
- Chicken jockeys and other riders, which come with a mob that is free
- Everything, while no player is in that dimension

A mob that spawned next to a player who has the stage can walk to one who has not.

## Enchantments

From 1.10. A locked enchantment (`enchantment:` in KubeJS, `enchantments` in a stage file) is locked in three places:

- **Enchanting table**: it is never drawn, neither in the hint nor in the result. When nothing else fits the item, the button gives nothing and costs nothing.
- **Anvil**: a result that would add it, or raise its level, does not appear, and a message above the hotbar says why. An item that has it already can still be repaired and named.
- **What carries it**, a book or any item, is a locked item: no pickup, no use, no wearing, no trade, out of the inventory. The same flags as for an item soften that.

What it does not do:

- Take the enchantment off an item. The item is refused whole.
- Look at the level. Every level is locked.
- Change loot. A chest can still hold the book, which the player cannot take, unless you write `preventLoot: true`.
- Stop the table of another mod that has its own screen and its own draw. What comes out is still a locked item.
- Stop `/enchant`, or what mobs wear and hit with.

JEI, EMI and REI hide the books with the enchantment. Any other item that carries it has the padlock, also in a recipe slot. An `@mod` line for items does not lock the enchantments of the mod: write `enchantment:@mod`, or `mod:@mod` for everything.

## Earning a stage

What `grantedBy` does not see:

- Kills by machines and other fake players, also with a known owner.
- An item that stays out of the inventory: in a backpack, in a Curios slot, or on the cursor until it is put down.
- A dimension or a mob that the player visited or killed before the stage had its `grantedBy`.

## Loot

`preventLoot` works on what loot tables give, and only when a player caused it. It does not see:

- What a mob wore or picked up. Those drops come from no loot table
- What another mod adds to the loot after Chapters has looked. NeoForge calls the loot modifiers of all mods in no fixed order
- Gifts of villagers and cats, and quest rewards. Trades and piglin barter have [a flag of their own](Restriction-flags#what-preventtrade-does)
- An item inside another one, such as a filled shulker box or bundle

The other flags still refuse such an item: the player cannot pick it up or take it out of the chest.

A chest rolls its loot once, for the player who opens it **first**. What was taken out for them is gone for everybody.

To turn the removal off for some tables, override `data/chapters/loot_modifiers/remove_locked_items.json` in a datapack and write `conditions` in it, as in a loot table.

## Trades

From 1.10. `preventTrade` works on every trader that uses the trading screen of the game, those of other mods too. These still trade a locked item:

- Machines that trade with a villager without that screen
- A piglin that sees no player. The nearest one it sees counts, not the one who gave the gold

## Structures

From 1.10. A locked structure (`structure:` in KubeJS, `structures` in a stage file) protects what is **inside** it. Until the stage is there, a player cannot break, place or click blocks, open containers, use buckets, or take paintings, item frames and chest minecarts there. With `preventLoot: true`, its chests, pots and suspicious blocks give nothing.

Players can still walk in and fight the mobs, unless you keep them out.

### Keeping players out

`preventEnter: true` on a structure, or on the stage, puts a player who walks in back to where they last stood outside. It is off by default.

- Chapters looks once a second, and only when a stage uses this flag. A fast player can be inside for that long. They still cannot touch anything there.
- Who has no such place goes to the Overworld spawn: a player who logs in inside, one who was inside when they lost the stage, or one whose place has been built over. When the spawn is in a locked structure or the Overworld is locked, they stay.
- They leave the horse, boat or minecart they ride.
- Only the pieces count. A player can walk between the houses of a village.
- Players in creative and spectator mode go where they want.

### What the lock covers

- Inside means inside the box of one of its pieces. The box of a house also holds some air and ground around it.
- One structure can be generated many times. The lock counts for all of them, in every dimension.
- The client does not know where structures are. A block that is refused can vanish or show for a moment before the server puts it back.
- Explosions, pistons, machines and projectiles still work in it, and so does a hopper under a chest. Mobs can be fought.
- What players build inside is protected too. Think of a base in a village before you lock it, and lock it before the world is in use.
- An `@mod` line for items does not lock the structures of the mod. Write `structure:@mod`, or `mod:@mod` for everything.

## Ore disguise

A locked ore looks like itself. Other stage mods show it as stone: see [[Coming-from-other-stage-mods]]. Chapters will not do this. The server sends a chunk once to every player who sees it. To show it differently to each one, it would have to read and write again every section of every chunk for each player, then send all the chunks around them at each stage change. That cost grows with players and view distance, and maps and other client mods would read the disguise as the real world.

Use a block lock on the ore, so that it cannot be mined, and `preventLoot` or a `lootReplacement` on what it gives, for the ways around it:

```js
ChaptersEvents.defineStage('mypack:deep_ores', [
  'block:#c:ores/diamond',
  { id: 'minecraft:diamond', lootReplacement: 'minecraft:coal' }
])
```

## Mekanism

With Mekanism installed, `chemical:` entries gate player transfers, JEI, and EMI. Mekanism does not show its chemicals in REI. Without Mekanism, the lines are accepted and index nothing.

While a chemical is locked with `preventTransfer`, the player cannot:

- Put an item that holds it into the slot of a machine that would take it
- Put an item that becomes it into such a slot, like coal, which becomes carbon in a Metallurgic Infuser
- Put an empty container into the slot of a machine that holds it
- Fill or empty a Gauge Dropper with it

The Gauge Dropper refuses a locked **fluid** too, and so does a right click on a Mekanism fluid tank or dynamic tank with a bucket or another container.

These still work:

- **Tubes, and machines that use it.** A machine takes the chemical in, and moves it from and to the items already in its slots. From 1.10 it no longer makes it for an owner without the stage: see [above](#machines-of-mekanism-and-create). A container that the player put in while the tank was empty is filled later.
- **Destroying it.** The dump buttons, the dump of the Gauge Dropper on a gauge, and emptying the dropper in the hand. The player gains nothing.
- **Carrying it.** An item that holds a locked chemical is not a locked item. A chemical tank keeps its content when it is broken and placed again. Lock the tank item as well if that matters.
- **Burning it** in a jetpack, a flamethrower or a scuba tank that already holds it. Lock the item.
- The bucket mode of the fluid tank **item**, which takes and places fluids in the world. Lock the item.
- FramedBlocks camouflage, which takes a chemical out of the held item.

## Who needs the mod installed

Everybody: the **server** and **every client**, in the same version. **1.x** on Minecraft 1.21, **2.x** on Minecraft 26.

The server decides every lock (pickup, drop, use, craft, travel, player fluid transfer). The client jar hides the content in JEI, EMI and REI, and refuses a locked use at once instead of a moment later.

NeoForge refuses the connection when one side has Chapters and the other does not, or when the two versions do not talk the same way.

## Versions of other mods

On Minecraft **1.21**. Every mod but NeoForge is optional. The server tests of Chapters, and the client tests with one of JEI, EMI and REI, run on the oldest and on the newest version of this table before a change goes into the main branch. The client tests with Mekanism or with two recipe viewers only run on the newest.

| Mod | Oldest that works | Newest tested | Not from |
| --- | --- | --- | --- |
| NeoForge | 21.1.166 | 21.1.264 | |
| KubeJS | 2101.7.2 (build 193) | 2101.7.2 (build 286) | 2102 |
| JEI | 19.19 | 19.76.1 | 20 |
| EMI | 1.1.13 | 1.1.24 | 2 |
| REI | 16.0.754 | 16.0.799 | 17 |
| Jade | 15.10.0 | 15.10.6 | 16 |
| FTB Library | 2101.1.25 | 2101.1.31 | 2102 |
| FTB Teams | 2101.1.8 | 2101.1.10 | 2102 |
| FTB Quests | 2101.1.17 | 2101.1.24 | 2102 |
| Mekanism | 10.7.15 | 10.7.19 | 10.8 |
| Create | 6.0.8 | 6.0.10 | 6.1 |
| Applied Energistics 2 | 19.2.4 | 19.2.20 | 20 |
| Curios | 9.2.0 | 9.5.1 | 10 |
| Accessories | 1.1.0-beta.24 | 1.1.0-beta.54 | 1.2 |

A mod can need a newer NeoForge than Chapters does: Mekanism 10.7.15 needs 21.1.194, and Create 6.0.8 needs 21.1.200.

With a version outside the table, the game warns at startup and starts. Chapters then **leaves that mod alone**: JEI hides nothing, or the machines of Mekanism follow no lock. The locks of the game itself still work. The operators read it in chat at login, and in `/chapters problems`.

Chapters has no code for these mods, so it takes any version and gives no warning. The tests run with the first and the last of them: Farmer's Delight 1.2.8 and 1.3.4, Energized Power 2.15.18 and 3.0.17, Sophisticated Backpacks 3.23.5 and 3.26.27, Lithium 0.14.3 and 0.15.4.
