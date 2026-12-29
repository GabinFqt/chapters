# Chapters

Chapters locks items, fluids, recipes, dimensions, entities, blocks, screens, structures, and enchantments behind **stages** until you grant them.

A stage is an id you choose, like `mypack:iron_age`. `/chapters`, KubeJS, and the FTB Quests Stage fields all use that same id.

| Minecraft | Jar | Java |
| --- | --- | --- |
| **1.21.1** (NeoForge 21.1.166 or later) | **1.x** | 21 |
| **26.1.2** (NeoForge 26.1.2.84 or later) | **2.x** | 25 |

The pages describe 1.21. What is different on 26 is in one table: [[Minecraft-versions]].

The jar ships **no** stages. You write them.

Put the same version on the server and on every client: NeoForge refuses a player without it.

- **[Releases](https://github.com/GabinFqt/chapters/releases)** (pick the jar for your Minecraft version)
- **[Open an issue](https://github.com/GabinFqt/chapters/issues)** if a page is wrong or missing

## Ten minutes

KubeJS is the way to define stages. Install it next to Chapters. A datapack works if you do not want scripts: [[Stages-datapack]]. You can also write that datapack with commands, from the items in your hand: [[Stages-in-game]].

### 1. Define the stage

`kubejs/server_scripts/stages.js`:

```js
ChaptersEvents.defineStage('mypack:iron_age', [
  'mod:@create',
  'dimension:minecraft:the_nether'
])
```

`mod:@create` locks **everything** of that mod: items, fluids, recipes, blocks, entities, screens, and whatever else it has. A shorter `@create` locks its items, fluids, and Mekanism chemicals only. The Nether is not part of Create, so it is a separate line.

### 2. Look at the lock

Run `/reload` (or `/chapters reload`, which is the same thing). It re-reads datapack JSON and runs the server scripts again. Do not wrap `defineStage` in `ServerEvents.loaded`: KubeJS fires that event only when the server starts, so an edit would wait for a restart.

```
/chapters check Steve mypack:iron_age
```

Steve does not have the stage, so:

- Create items are hidden in JEI, EMI and REI, cannot be picked up, and are dropped from the inventory (about once a second). Until then they cannot be used, worn, or placed
- Create fluids cannot be placed or moved by the player with buckets and tanks
- Create blocks that stand in the world cannot be used or broken, and their screens do not open
- The Nether cannot be entered. A player already inside is sent back to the Overworld

### 3. Grant it

```
/chapters add Steve mypack:iron_age
```

Or let the game give it, without a quest mod: here with the first iron ingot that the player holds.

```js
ChaptersEvents.defineStage('mypack:iron_age', ['mod:@create'], { grantedBy: { items: ['minecraft:iron_ingot'] } })
```

An advancement, a kill and a dimension work too: [[Stages-datapack]].

From a script, when you have a player (quest reward, advancement, custom command):

```js
PlayerStages.of(player).add('mypack:iron_age')
```

With **FTB Quests**, add a Stage Reward and type `mypack:iron_age`. No extra script. With **FTB Teams**, the whole party gets it. See [[FTB-integration]].

### 4. Leave the defaults alone unless you mean to soften

Every lock is full until the stage is granted: hidden in JEI, EMI and REI, no pickup, dropped from the inventory, no use, no crafting. To keep an item visible, or let the player hold or use it, see [[Restriction-flags]].

## What a line means

| You write | It locks |
| --- | --- |
| `'minecraft:netherite_ingot'` | That item |
| `'#minecraft:swords'` | Every item in the tag |
| `'mod:@create'` | Everything of that mod, whatever its kind |
| `'@create'` | That mod's items, fluids, and Mekanism chemicals |
| `'fluid:minecraft:lava'` | That fluid only |
| `'recipe:minecraft:diamond_pickaxe'` | That recipe id: the crafting grid, the vanilla stations, the terminals and the autocrafting of AE2, the machines of Mekanism and Create, and the recipe viewers |
| `'dimension:minecraft:the_nether'` | Travel into that dimension |
| `'entity:minecraft:villager'` | Attacks and right clicks on that mob, and its spawns |
| `'block:minecraft:anvil'` | Placing, breaking and using that block |
| `'screen:mekanism:enrichment_chamber'` | Opening that machine |
| `'structure:minecraft:desert_pyramid'` | Breaking, placing and opening anything inside it |
| `'enchantment:minecraft:mending'` | That enchantment: in the enchanting table, on the anvil, and every item or book that carries it |
| `'chemical:mekanism:hydrogen'` | That Mekanism chemical, when Mekanism is installed |

Full prefix list: [[KubeJS]]. More scripts: [[Examples]].

## What stays possible

- The machines of Mekanism and Create and the autocrafting of AE2 refuse a locked recipe for whoever placed them. So do the machines of other mods that ask the game for their recipe. Those with a list of their own can still craft it: `/chapters problems` lists the recipe types concerned. Lock the item as well when those must stay closed.
- Pipes and other automation can still move locked fluids and chemicals. A player clicking a tank is blocked.

Details: [[Limits]].

## Commands

Ops, as usual.

| Command | What it does |
| --- | --- |
| `/chapters add <players> <stage>` | Grants the stage. `@a` works. So does the name or the UUID of a player who is [away](#players-who-are-away) |
| `/chapters remove <players> <stage>` | Revokes it, for the same players. Also works for a stage the player still has after you deleted it from the datapack or scripts |
| `/chapters why` | Why the item in your hand is locked. Also `why item <id> [player]`, and `fluid`, `chemical`, `recipe`, `dimension`, `entity`, `block`, `screen`, `structure`, `enchantment`. Operators also read what gives the stage |
| `/chapters problems` | What is wrong with the stages: broken files, wrong ids, locks that do not work. Click to copy |
| `/chapters add @server <stage>`, `remove @server <stage>` | The same for a stage of the [whole server](Stages-datapack#a-stage-for-the-whole-server) |
| `/chapters list @server` | The stages that the server has |
| `/chapters list` | Every stage, and how many online players have it |
| `/chapters list <player>` | Stages that player has |
| `/chapters info <stage>` | Where the stage comes from, what it requires, what gives it, how much it locks, and who has it online |
| `/chapters check <player> <stage>` | `true` or `false` |
| `/chapters stage …` | Builds a stage in the game and writes its file: [[Stages-in-game]] |
| `/chapters import <mod>` | Writes the stages of Stagelock, History Stages or ProgressiveStages as stage files: [[Coming-from-other-stage-mods]] |
| `/chapters reload` | Re-reads datapack JSON and server scripts (same as `/reload`). Does not take stages away from players |

### Players who are away

`/chapters add` and `remove` take the name or the UUID of a player who has been on this server and is not online now. A selector such as `@a` only finds players who are online.

- **Without FTB Teams**, the change waits for their next login, in the order of the commands. `requires` is checked at that moment. A stage that is refused then is not lost: operators are told, `/chapters problems` lists it, and Chapters tries again at each login. `/chapters remove` cancels it. Until then, their machines follow the stages they had.
- **With FTB Teams** and shared stages, their team gets it at once, with the other members who are online.

## Pages

| Page | Use it when |
| --- | --- |
| [[Examples]] | You want a script for one case |
| [[KubeJS]] | You need a prefix or a method |
| [[Restriction-flags]] | You want to soften a lock |
| [[FTB-integration]] | You use Quests or Teams |
| [[Limits]] | You need to know what is still unguarded |
| [[Stages-datapack]] | You do not want KubeJS |
| [[Stages-in-game]] | You want to build a stage from what you hold or look at |
| [[Performance]] | You want to know what Chapters costs on a large pack |
| [[Coming-from-other-stage-mods]] | Your pack used GameStages, AStages or another stage mod |
| [[Troubleshooting]] | A lock does not do what you expected |
| [[For-mod-developers]] | Your mod grants stages, or reacts to them |
| [[Minecraft-versions]] | You play on Minecraft 26, or on both |

### Samples in the repo

- KubeJS: [on `main` (1.21)](https://github.com/GabinFqt/chapters/tree/main/examples/kubejs) · [on `26`](https://github.com/GabinFqt/chapters/tree/26/examples/kubejs)
- Datapack: [on `main`](https://github.com/GabinFqt/chapters/tree/main/examples/datapack) · [on `26`](https://github.com/GabinFqt/chapters/tree/26/examples/datapack)
