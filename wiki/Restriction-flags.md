# Restriction flags

Flags choose **which** behaviours stay on while the player does not have the stage. If you omit them, every flag is `true` except `preventLoot` and `preventEnter`: the lock is full. That is what you want for almost every stage.

Set a flag to `false` to turn that one behaviour off. Flags do not imply each other, with one exception: `preventCraft: false` also opens the stations. `dropFromInventory: false` leaves pickup and crafting blocked.

KubeJS:

```js
ChaptersEvents.defineStage(stageId, entries, restrictions)
```

Datapack: a `"restrictions"` object, and the same keys on one entry. See [[Stages-datapack]].

---

## Two patterns that cover most packs

### Show it in JEI, keep it unusable

Quest teaser. No pickup, no use, no vanilla crafting, and the inventory drop stays on.

```js
ChaptersEvents.defineStage(
  'mypack:tease_netherite',
  ['minecraft:netherite_ingot'],
  { hideInViewers: false }
)
```

### Let them hold it, still no use and no crafting

`/give` and loot stay in the inventory. The player still cannot use it, and the vanilla grid still refuses it. JEI still shows it.

```js
ChaptersEvents.defineStage(
  'mypack:soft_copper',
  ['minecraft:copper_ingot'],
  {
    preventPickup: true,
    dropFromInventory: false,
    preventCraft: true,
    hideInViewers: false
  }
)
```

Turn `preventPickup` off too if ground loot should be pickable. Turn `preventUse` off too if the player may use the item they hold.

---

## Flag reference

| Flag | Applies to | While locked and `true` |
| --- | --- | --- |
| `preventPickup` | Items | No picking the item up off the ground, including an arrow or a trident stuck in a block |
| `dropFromInventory` | Items, and filled buckets of a locked fluid | Dropped from the inventory, about once a second, and again when the stage is removed. The stack on the cursor and the content of carried containers count too, and a locked stack cannot be moved in a menu |
| `preventUse` | Items | The player cannot use it, place it, hit or break with it, wear it, or keep it in the offhand |
| `preventCraft` | Items, recipe ids | The vanilla crafting grid and the terminals of AE2 will not produce it |
| `preventStationCraft` | Items, recipe ids, fluids, chemicals | The smithing table, stonecutter, furnaces, campfire, brewing stand, Crafter, the [machines of Mekanism and Create](Limits#machines-of-mekanism-and-create), and most [machines of other mods](Limits#machines-of-other-mods) will not produce it. Only while `preventCraft` is on too |
| `hideInViewers` | Items, fluids, chemicals, recipes | Hidden in the recipe viewers: JEI, EMI and REI. Its first name, `hideInJei`, still works |
| `preventTransfer` | Fluids, chemicals | The player cannot place, fill, or transfer it (buckets, glass bottles, cauldrons, and tanks) |
| `preventTravel` | Dimensions | Travel is cancelled, and a player already inside is sent back to the Overworld |
| `preventAttack` | Entities | The player deals no damage to it: by hand, with a projectile or an explosion of theirs, or through their pet |
| `preventInteract` | Entities, blocks, structures | No right click on it. Entities: no trading, taming, riding, feeding, shearing, or milking. Blocks: no answer to a click, so no screen, and no tool or other item works on it. Another block can still be put against it. Structures: the same for each block inside |
| `preventSpawn` | Entities | It does not spawn while the nearest player lacks the stage: naturally, from a spawner, or with a patrol or a raid |
| `preventLoot` | Items, filled buckets of a locked fluid, structures | **Off by default.** Taken out of the loot the player causes: chests, mob drops, fishing, ores. On a structure: its chests, pots and suspicious blocks give nothing |
| `lootReplacement` | Items, filled buckets of a locked fluid | Not a flag but an item id: loot gives this item in its place. Turns `preventLoot` on for the entry. See [below](#something-else-instead) |
| `preventTrade` | Items, filled buckets of a locked fluid | A villager or a wandering trader does not offer a trade that sells it or costs it, and a piglin does not give it for gold. See [below](#what-preventtrade-does) |
| `preventPlace` | Blocks, structures | The player cannot place the block, from either hand, or make it with a tool. Structures: no block and no bucket inside |
| `preventBreak` | Blocks, structures | The player cannot break it, by hand or with a tool. Structures: nothing inside |
| `preventOpen` | Screens, structures | The screen does not open, whatever opens it. One that is open closes when the player loses the stage. Structures: no container inside opens by a click |
| `preventEnter` | Structures | **Off by default.** A player who walks into one of its pieces is put back to where they last stood outside. See [Limits](Limits#keeping-players-out) |

Who a furnace or a Crafter answers to, other machines, and pipes: [[Limits]].

### What `preventUse` stops

Added after the other flags, and `true` by default like them. A stage that lets the player hold an item (`dropFromInventory: false`) refuses its use until you also write `preventUse: false`.

- **Right click**: in the air, on a block, on an entity. Only the item in the acting hand counts. A chest, a lever, or a door still answers a player who holds a locked item. An entity does not answer that hand, but it can answer an empty offhand.
- **Left click**: hitting an entity and breaking a block with the locked item in the main hand.
- **Wearing**: a locked armour piece, or a locked item in the offhand, goes back to the inventory at once. It is dropped when the inventory is full, or when `dropFromInventory` is on.
- A locked totem of undying does not save the player.

A filled bucket of a locked **fluid** is not covered here: `preventTransfer` on the fluid decides whether it can be poured.

### Picked up, then dropped

`preventPickup: false` with `dropFromInventory: true` lets the player pick the item up, and the inventory drop throws it out again. It then stays on the ground, for this player or their FTB team and without despawning, until they have the stage. If the player should keep it, set `dropFromInventory: false` too.

### What `preventSpawn` looks at

One player decides: the one **nearest** to the place. Their stages count, and with FTB Teams those of their team. A player with the stage who stands further away changes nothing. In creative, the nearest player lets everything spawn.

It is asked once, when the mob would appear: naturally, from a spawner, or with a patrol or a raid. A mob that already stands there stays, and so does one that comes with new terrain or a structure: it is made only once. Spawn eggs, commands, and the other ways a mob appears are free: see [[Limits]].

### What `preventLoot` does

A locked item that lies in a chest or falls from a mob is already refused: the player cannot take it, and it waits there for them or for somebody else. With `preventLoot: true` it is not in the loot at all. It is **lost**, also for a player who gets the stage later. That is why this flag is off until you write it, on a stage or on one entry, and why updating Chapters changes no loot.

```js
ChaptersEvents.defineStage('mypack:nether_loot', [
  { id: 'minecraft:netherite_scrap', preventLoot: true }
])
```

- The player who counts opens the chest, kills the mob (also with an arrow or a pet), holds the fishing rod, or breaks the ore.
- Loot without a player stays whole: a hopper that opens a chest, a mob killed by a fall, a machine.
- A block that drops **itself** keeps its drop, so breaking a locked machine or shulker box does not destroy it.

### Something else instead

`lootReplacement` names an item that loot gives in place of the locked one, as many of it:

```js
ChaptersEvents.defineStage('mypack:deep_mining', [
  { id: 'minecraft:diamond', lootReplacement: 'minecraft:coal' },
  { id: 'minecraft:emerald', lootReplacement: 'minecraft:coal' }
])
```

- It turns `preventLoot` on by itself, so chests, mob drops, fishing and ores all follow it. In an ore, the diamond becomes coal.
- As a third argument, `{ lootReplacement: 'minecraft:coal' }`, or in the `restrictions` of a stage file, it counts for every item and fluid of the stage. An entry with `preventLoot: false` keeps its own loot. Structures do not follow it: their chests stay full unless you write `preventLoot`.
- When the replacement is locked for the player too, its own replacement counts. If it has none, the loot is lost.
- When several stages lock the item, the first one with a replacement decides, in the [order of the stages](KubeJS#define).
- For other changes, such as a chance or a different amount, see the loot condition in [[Stages-datapack]].

### What `preventTrade` does

On by default. The player does not see the trades of a villager or a wandering trader that sell a locked item or ask for one. The trader keeps all of them: another player with the stage sees them, and this one does as soon as the stage comes, also with the screen open. A trader with nothing else to offer opens an empty list.

A piglin throws its goods to the nearest player it sees. What is locked for that player is left out, or becomes its `lootReplacement`. With nobody in sight, it gives everything.

To stop all trades with a mob, lock the mob: `'entity:minecraft:villager'`.

### Creative, spectator, and machines

| Player | Locks |
| --- | --- |
| Survival, adventure | All of them |
| Creative, spectator | None |
| Fake player (a machine that acts as a player) | Those of its owner. None when nobody knows the owner |

A player in creative builds and tests the pack: they can hold, use, craft, and move everything, and enter every dimension. Back in survival, every lock holds again, and what they may not hold is thrown out within a second. To test a lock, use survival.

Two things follow the stages and not the game mode. JEI, EMI and REI still hide locked content in creative. A machine that a builder placed follows the stages of that builder.

A fake player owns no stage, so Chapters looks at the stages of its **owner**, for every kind of lock. When nobody knows the owner, no lock applies: it would still stop the machine after everybody has unlocked the content. Pipes are free for the same reason. [[Limits]] says who the owner is, and how to turn this off with `fakePlayersFollowOwner`. To keep a player away from such a machine, lock the machine's item.

---

## Read this once

A lock is a list of stages that mention a given item, fluid, recipe, dimension, entity, block, screen, structure, or enchantment.

While the player has **none** of those stages, a behaviour is blocked if **any** of the stages has that flag on.

As soon as the player has **any one** of those stages, the content is fully open. Every flag stops applying, including JEI.

So:

- One stage is enough to unlock.
- While still locked, one stage with the flag on is enough to block.
- A second stage that lists the same id with flags set to `false` does **not** soften the first stage. It adds another key that unlocks everything.

```js
// Anyone who receives mypack:docs unlocks diamond,
// including packs that locked it for real.
ChaptersEvents.defineStage(
  'mypack:docs',
  ['minecraft:diamond'],
  {
    preventPickup: false,
    dropFromInventory: false,
    preventCraft: false,
    preventStationCraft: false,
    preventTrade: false,
    hideInViewers: false,
    preventTransfer: false,
    preventTravel: false,
    preventUse: false
  }
)
```

Leave the id out if you do not want it to be an unlock. Use a different stage id per pack when two packs gate the same item on purpose.

---

## Which flags actually run

Every entry accepts every flag name. Handlers ignore the ones that are not theirs.

| Entry | Flags that do something |
| --- | --- |
| Item (`'minecraft:…'`, `'#tag'`, `'@mod'`) | `preventPickup`, `dropFromInventory`, `preventUse`, `preventCraft`, `preventStationCraft`, `hideInViewers`, `preventLoot`, `lootReplacement`, `preventTrade` |
| Fluid (`'fluid:…'`) | `preventTransfer`, `preventStationCraft`, `hideInViewers`, `preventLoot`, `lootReplacement`, `preventTrade`. Filled buckets follow the fluid for the inventory drop, for loot, for trades and for JEI |
| Chemical (`'chemical:…'`, with Mekanism) | `preventTransfer`, `preventStationCraft`, `hideInViewers` |
| Recipe (`'recipe:…'`) | `preventCraft`, `preventStationCraft`, `hideInViewers` |
| Dimension (`'dimension:…'`) | `preventTravel` |
| Entity (`'entity:…'`) | `preventAttack`, `preventInteract`, `preventSpawn` |
| Block (`'block:…'`) | `preventPlace`, `preventBreak`, `preventInteract` |
| Screen (`'screen:…'`) | `preventOpen` |
| Structure (`'structure:…'`) | `preventBreak`, `preventPlace`, `preventInteract`, `preventOpen`, `preventLoot`, `preventEnter` |
| Enchantment (`'enchantment:…'`) | Those of an item, for every item and book that carries it. `preventStationCraft` is also the enchanting table and the anvil. `hideInViewers` hides the books |

`preventTravel` on an item does nothing. `preventPickup` on a dimension does nothing. A dimension with `preventTravel: false` is still an unlock key, and travel stays allowed.

---

## Stage defaults and one-off entries

String entries inherit the third argument. An object starts from those defaults and overrides the keys you set.

```js
ChaptersEvents.defineStage(
  'mypack:copper_era',
  [
    'minecraft:copper_ingot',
    { id: 'minecraft:raw_copper', preventPickup: false }
  ],
  { hideInViewers: false, dropFromInventory: false }
)
```

Copper ingots: visible, stay in the inventory, cannot be picked up, used, or crafted on the vanilla grid. Raw copper: same, and it **can** be picked up.

Inside **one** stage, tags and `@mod` expand first. An explicit id written after them replaces the flags for that id:

```js
ChaptersEvents.defineStage('mypack:planks', [
  '#minecraft:planks',
  { id: 'minecraft:oak_planks', preventPickup: false }
])
```

Oak planks can be picked up. The inventory drop is still on for them, so they do not stay: see [Picked up, then dropped](#picked-up-then-dropped). The other planks keep the stage defaults (all on, here).

Across **different** stages, flags still combine while locked, and owning either stage unlocks the id completely.

---

## Recipe id and item craft

```js
// The diamond item cannot be crafted on the vanilla grid, nor smelted in a furnace.
ChaptersEvents.defineStage('mypack:no_diamond', ['minecraft:diamond'])

// This recipe id cannot craft. The pickaxe item is free if obtained another way.
ChaptersEvents.defineStage('mypack:no_pick_recipe', ['recipe:minecraft:diamond_pickaxe'])
```

`preventCraft: false` leaves the vanilla grid and the stations alone. `preventStationCraft: false` keeps the grid locked and leaves the stations alone. JEI can still hide the entry when `hideInViewers` is true.

---

## Fluids

```js
ChaptersEvents.defineStage('mypack:fluids', [
  'fluid:minecraft:lava',
  { id: 'fluid:minecraft:water', preventTransfer: false, hideInViewers: true }
])
```

Lava, with the defaults: the player cannot place it or move it, and JEI hides it. Water, here: JEI hides it, and Chapters does not block buckets or tanks. Both are still unlock keys.

Pipes are outside this flag. See [[Limits]].

---

## Blocks, screens and structures

```js
ChaptersEvents.defineStage('mypack:enchanting', [
  // Nobody without the stage places, breaks or opens it. The item stays free.
  'block:minecraft:enchanting_table',
  // It can be mined and moved, and does not work until then.
  { id: 'block:minecraft:anvil', preventPlace: false, preventBreak: false },
  // The machine stands there and runs, and the player cannot open it.
  'screen:mekanism:enrichment_chamber'
])
```

A structure is locked by its id. Nobody is kept from walking in, unless you write `preventEnter: true`:

```js
ChaptersEvents.defineStage('mypack:temples', [
  // Nothing inside is broken, placed or opened, and its chests give nothing.
  { id: 'structure:minecraft:desert_pyramid', preventLoot: true },
  'structure:#minecraft:village',
  // Nobody without the stage gets in.
  { id: 'structure:minecraft:ancient_city', preventEnter: true }
])
```

A block lock and an item lock do not include each other. To close both, write both lines. What they leave alone: [[Limits]].

---

## Where this is stored

Flags live in the stage definition (KubeJS or datapack). They are unrelated to `syncWithFtbTeams` in `config/chapters-common.toml`, which only chooses player storage or team storage for **who has the stage**.
