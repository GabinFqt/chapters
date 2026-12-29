# Coming from GameStages, AStages or another stage mod

The idea is the same: a player has a set of stages, and content stays closed until the right one is there. What changes is where you write the locks, and a few things that Chapters does not do. Read [the second half](#what-chapters-does-not-do) first if your pack is large.

For three of these mods, [`/chapters import`](#import-your-stages) writes the stages for you. For the others you write them again. In both cases, players do not keep the stages that the other mod stored.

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

Chapters has no editor screen. An operator can build a stage with commands, from what they hold, look at or open: [[Stages-in-game]].

## Import your stages

From 1.10. The other mod does not have to be installed, only its files.

| Command | Reads | Format checked against |
| --- | --- | --- |
| `/chapters import stagelock` | `data/<namespace>/stagelock/stages/` and `restrictions/`, in every enabled datapack | The README and the source code of 0.1.4, commit `68de41b` |
| `/chapters import historystages` | `config/historystages/global/` and `individual/` | Its [documentation](https://historystages.github.io) and the source code of 6.4, commit `02f8963` |
| `/chapters import progressivestages` | `config/progressivestages/stages/`, and `data/<namespace>/progressivestages/stages/` in every enabled datapack | Its `DOCUMENTATION.md` and the source code of 3.1.0, commit `afcc006` |

1. Copy the config folder or the datapack of the other mod into your instance, and take the mod itself out.
2. Run the command. It writes one [stage file](Stages-datapack) for each stage in `<world>/datapacks/chapters_generated`, and the locks are in place at once.
3. Read the report next to them, `import-<mod>.md`. It lists every line that was not translated, or not exactly, with the name of its file.
4. Run `/chapters problems`, and test in survival.

A file that you made or edited yourself is not replaced. Add `force` at the end of the command to replace it.

What the import does with the differences:

- **Every lock counts there, any one stage opens here.** When two stages lock the same line, those mods ask for both. The import writes that with `withStages`. It only compares lines with the same text: an item that one stage locks by its id and another one by its tag opens with either stage.
- **How a stage is earned** becomes [`grantedBy`](Stages-datapack#a-stage-that-the-game-gives) when it is one advancement, kill, dimension or item, or any one of several. Research, costs, rewards, other triggers, several at once and higher counts are not imported: the report lists the triggers. Give these stages with an advancement, a quest or a script.
- **Stages of the whole server** become `global`: the `global` folder of History Stages, the scope `global` of Stagelock, and the scope `server` of ProgressiveStages.
- **Enchantments** become `enchantment:` entries. An entry with a lowest level is not imported, because Chapters locks every level.
- **Flags** are set so that each entry stops what it stopped before. Where one flag of Chapters covers several of theirs, it is on when one of them was, and the report says so.
- **Structures** of History Stages and ProgressiveStages become `structure:` entries, and the lock is not the same: those mods keep the player out, Chapters lets them in and protects what is inside, until you add `preventEnter: true`. The report says so.
- **Ids without a namespace** get the name of the mod: `iron_age` becomes `stagelock:iron_age`. Change the rewards of your quests to the full ids.

## The same thing, by another name

| You want | In Chapters |
| --- | --- |
| A stage | An id with a namespace, `mypack:iron_age`. Without a namespace it means `minecraft:iron_age`, which is nearly always a mistake |
| A list of known stages, such as `known_stages.json` in Game Stages Reborn | No list. A stage exists as soon as a script or a file defines it |
| `/gamestage add <player> <stage>` (GameStages README) | `/chapters add <player> mypack:iron_age`. There are `remove`, `check` and `list` too |
| An item, a tag, the items and fluids of a mod | `'minecraft:iron_ingot'`, `'#minecraft:swords'`, `'@create'` |
| Everything of a mod, its blocks, mobs and screens too | `'mod:@create'`, from 1.10 |
| A whole mod except one item | `'@create'` and `'!create:wrench'`, from 1.10 |
| One potion or one enchanted book | An entry with `components` or `predicates`, from 1.10: [[Stages-datapack]] |
| A stage that comes after another | `requires`, from 1.10: [[Stages-datapack]] |
| A recipe | `'recipe:minecraft:diamond_pickaxe'`, by recipe id, `'recipe:@create'` or `'recipe_type:create:crushing'`. The recipe stays in the game for the others |
| A dimension | `'dimension:minecraft:the_nether'` |
| A mob | `'entity:minecraft:villager'` |
| A block: placing, breaking, clicking | `'block:minecraft:anvil'`, from 1.10 |
| A menu: a machine or container screen | `'screen:minecraft:anvil'`, from 1.10 |
| What is inside a structure | `'structure:minecraft:desert_pyramid'`, from 1.10. Players can walk in |
| Keeping players out of a structure | `{ id: 'structure:minecraft:desert_pyramid', preventEnter: true }`, from 1.10. See [Limits](Limits#keeping-players-out) |
| An enchantment | `'enchantment:minecraft:mending'`, from 1.10 |
| A trigger that gives a stage | `grantedBy`, from 1.10: an advancement, a kill, a dimension or an item. See [[Stages-datapack]] |
| A stage for the whole server | `global: true`, from 1.10. See [[Stages-datapack]] |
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
- **Mobs** are locked with `'entity:…'`, from 1.10: attacks, right clicks, and spawns next to a player without the stage, from spawners, patrols and raids too. Those that come with new terrain or a structure stay.
- **Loot** keeps a locked item, which the player cannot take, unless you write `preventLoot: true`. A loot table can ask for a stage with the condition `chapters:has_stage`, from 1.10. See [[Stages-datapack]].
- **Players read the name of the stage** when something is refused, and in the tooltip. Set it with `name`, or keep it secret with `hidden`: [[Stages-datapack]].

## What Chapters does not do

The last column says which of the mods above have something for it. How far each one goes is different.

| Not in Chapters | Found in |
| --- | --- |
| Ores and blocks that look like another block | AStages, History Stages, ProgressiveStages, Decursio Stages, Another Stages, Stagelock |
| Stages that end after a time | AStages, History Stages |

Two more things:

- **Chapters gives a stage by itself only for one of four things**, with `grantedBy`: an advancement, a kill, a dimension or an item. For research, playtime, costs or counts, use an advancement, a quest or a script.
- **Pipes, and machines whose owner is not known, are not stopped.** See [[Limits]].

If the pack depends on one of these, keep the mod that does it, for that part only. Do not lock the same item in two mods: the player would need a stage in each.

## Move a pack

By hand, when there is no import for your mod:

1. List your stages, and choose one namespace for all of them.
2. Write one `defineStage` for each stage. Start with the `@mod` lines, then the exceptions.
3. Run `/reload`, then `/chapters problems`. It lists wrong ids, empty tags and keys that Chapters does not know.
4. Change the rewards of your quests to the full ids. A reward with a stage that nobody defined is listed by `/chapters problems` as soon as a player gets it, with the id you probably meant.
5. In survival, take a few items in hand and run `/chapters why`. See [[Troubleshooting]].
6. On a world in progress, give the stages again with `/chapters add`, from a function or a quest.
