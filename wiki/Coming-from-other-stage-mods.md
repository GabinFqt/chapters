# Coming from GameStages, AStages or another stage mod

The idea is the same: a player has a set of stages, and content stays closed until the right one is there. What changes is where you write the locks, and a few things that Chapters does not do. Read [the second half](#what-chapters-does-not-do) first if your pack is large.

There is no importer. You write the stages again, and players do not keep the stages that another mod stored.

What this page says about another mod was read in its source code, not tried in game, for Minecraft 1.21.1 and in this version only:

| Mod | Version read |
| --- | --- |
| AStages, with its add-ons | 2.5.3 |
| History Stages | 6.4.0 |
| ProgressiveStages | 3.1.0 |
| Decursio Stages | 1.2.1 |
| Another Stages | commit `7f56fc2` |
| Stagelock | 0.1.4 |
| Game Stages Reborn, an unofficial port of GameStages | 15.1.1 |

GameStages itself was not read. The page only repeats its public [README](https://github.com/Darkhax-Minecraft/Game-Stages), and says so. A later version of any of them can be different.

## Where your locks are now

In Chapters, one stage holds everything it opens: `ChaptersEvents.defineStage('mypack:iron_age', [...])` in KubeJS, or one JSON file in a datapack. See [[KubeJS]] and [[Stages-datapack]].

| Mod | Where the locks are written |
| --- | --- |
| GameStages | Not in the mod. Its README says that it "does not alter game mechanics", and names ItemStages for recipes, blocks and items |
| Game Stages Reborn | Not in the mod either: it stores stages, and other mods or scripts lock |
| AStages | KubeJS, one `addRestrictionFor...` call for each restriction. Simple ones by command |
| History Stages | One JSON file for each stage in `config/historystages/`, or its editor in the game |
| ProgressiveStages | TOML stage files, in the config folder or a datapack, or its editor in the browser |
| Decursio Stages | JSON in a config folder, KubeJS, or its editor in the game |
| Another Stages | Datapack JSON in `data/<namespace>/load/`, KubeJS, or its generator in the game |
| Stagelock | Datapack JSON in `data/<namespace>/stagelock/restrictions/`, or KubeJS |

Chapters has no editor in the game.

## The same thing, by another name

| You want | In Chapters |
| --- | --- |
| A stage | An id with a namespace, `mypack:iron_age`. Without a namespace it means `minecraft:iron_age`, which is nearly always a mistake |
| A list of known stages, such as `known_stages.json` in Game Stages Reborn | No list. A stage exists as soon as a script or a file defines it |
| `/gamestage add <player> <stage>` (GameStages README) | `/chapters add <player> mypack:iron_age`. There are `remove`, `check` and `list` too |
| An item, a tag, a whole mod | `'minecraft:iron_ingot'`, `'#minecraft:swords'`, `'@create'` |
| A whole mod except one item | `'@create'` and `'!create:wrench'`, from 1.10 |
| One potion or one enchanted book | An entry with `components` or `predicates`, from 1.10: [[Stages-datapack]] |
| A stage that comes after another | `requires`, from 1.10: [[Stages-datapack]] |
| A recipe | `'recipe:minecraft:diamond_pickaxe'`, by recipe id. The recipe stays in the game for the others |
| A dimension | `'dimension:minecraft:the_nether'` |
| A mob | `'entity:minecraft:villager'` |
| A block | `'block:minecraft:anvil'` |
| A machine or container screen | `'screen:minecraft:anvil'` |
| What is inside a structure | `'structure:minecraft:desert_pyramid'`, from 1.10. Players can walk in |
| A fluid | `'fluid:minecraft:lava'`, and included in `'@create'` |
| Hidden in the recipe viewer | On by default, in JEI, EMI and, from 1.10, REI. `hideInViewers: false` shows it |
| Stages from FTB Quests | The Stage fields of FTB Quests, with the full id. See [[FTB-integration]] |
| Stages for a team | FTB Teams, built in: the party owns the stages, so a player who joins later has them too |
| Another mod that adds or reads stages | The API and its events: [[For-mod-developers]] |

## What works differently

- **A lock is complete by default.** The item is hidden, cannot be picked up, used or crafted, and leaves the inventory. History Stages lets the player keep a locked item in the main hand, and ProgressiveStages does not drop locked items unless you turn that on. For the same result, turn flags off for a stage or for one entry: [[Restriction-flags]].
- **Fluids are locked in the game too.** AStages and Decursio Stages only hide them in recipe viewers. In Chapters, a player cannot fill, place or move a locked fluid by hand either, unless you write `preventTransfer: false`.
- **Several stages on one item mean "any one of them"**, unless you ask for all of them. Another Stages and Stagelock can do that too. Here, write `withStages` on the entry, from 1.10: `{ id: 'minecraft:beacon', withStages: ['mypack:nether'] }`. See [[Stages-datapack]].
- **Machines follow the player who placed them.** Vanilla furnaces, the Crafter, the machines of Mekanism and Create and, from 1.10, most machines of other mods refuse a locked recipe for that player or their team. Some mods find their recipes in their own way and still craft: `/chapters problems` lists them, and there you lock the item as well. See [[Limits]].
- **Mobs** are locked with `'entity:…'`, from 1.10: attacks, right clicks, and spawns next to a player without the stage, from spawners and in new terrain too.
- **Loot** keeps a locked item, which the player cannot take, unless you write `preventLoot: true`. A loot table can ask for a stage with the condition `chapters:has_stage`, from 1.10. See [[Stages-datapack]].
- **Players read the name of the stage** when something is refused, and in the tooltip. Set it with `name`, or keep it secret with `hidden`: [[Stages-datapack]].

## What Chapters does not do

The last column says which of the mods above have something for it. How far each one goes is different.

| Not in Chapters | Found in |
| --- | --- |
| Ores and blocks that look like another block | AStages, History Stages, ProgressiveStages, Decursio Stages, Another Stages, Stagelock |
| Using or breaking a block that already stands in the world | All of them in part, except Game Stages Reborn |
| Keeping players out of a structure | AStages, History Stages, ProgressiveStages, Decursio Stages |
| Opening a menu | AStages, History Stages, ProgressiveStages, Another Stages |
| Enchantments | AStages, History Stages, ProgressiveStages, Stagelock |
| Stages for the whole server | AStages, History Stages, Another Stages, Stagelock |
| Stages that end after a time | AStages, History Stages |

Two more things:

- **Chapters does not decide when a stage is earned.** A quest, an advancement function, a script or a command does.
- **Pipes and fake players are not stopped.** See [[Limits]].

If the pack depends on one of these, keep the mod that does it, for that part only. Do not lock the same item in two mods: the player would need a stage in each.

## Move a pack

1. List your stages, and choose one namespace for all of them.
2. Write one `defineStage` for each stage. Start with the `@mod` lines, then the exceptions.
3. Run `/reload`, then `/chapters problems`. It lists wrong ids, empty tags and keys that Chapters does not know.
4. Change the rewards of your quests to the full ids. A reward with a stage that nobody defined is listed by `/chapters problems` as soon as a player gets it, with the id you probably meant.
5. In survival, take a few items in hand and run `/chapters why`. See [[Troubleshooting]].
6. On a world in progress, give the stages again with `/chapters add`, from a function or a quest.
