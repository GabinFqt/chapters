# Coming from GameStages, AStages or another stage mod

The idea is the same: a player has a set of stages, and content stays closed until the right one is there. What changes is where you write the locks, and a few things that Chapters does not do. Read [the second half](#what-chapters-does-not-do) first if your pack is large.

There is no importer. You write the stages again, and players do not keep the stages that another mod stored.

## The same thing, by another name

| You had | In Chapters |
| --- | --- |
| A stage name, `iron_age` | An id with a namespace, `mypack:iron_age`. Without a namespace it means `minecraft:iron_age`, which is nearly always a mistake |
| A list of known stages in a config file | No list. A stage exists as soon as a script or a file defines it |
| `/gamestage add <player> iron_age` | `/chapters add <player> mypack:iron_age`. `remove`, `check` and `list` work the same way |
| One script line for each item and its stage | One stage with everything it opens: `ChaptersEvents.defineStage('mypack:iron_age', [...])`, or a JSON file. See [[KubeJS]] and [[Stages-datapack]] |
| ItemStages: an item | `'minecraft:iron_ingot'`, `'#minecraft:swords'` for a tag, `'@create'` for a whole mod |
| ItemStages: hidden in JEI | On by default, in JEI and EMI. `hideInViewers: false` shows the item |
| RecipeStages: a recipe | `'recipe:minecraft:diamond_pickaxe'`, by recipe id. You do not remove or replace the recipe |
| DimensionStages: a dimension | `'dimension:minecraft:the_nether'` |
| Fluids of a locked mod | `'fluid:minecraft:lava'`, and included in `'@create'` |
| An FTB Quests Stage Reward or Stage Task | The same field, with the full id. See [[FTB-integration]] |
| A team or party add-on | Built in with FTB Teams |
| A Java mod that adds or reads stages | The API and its events: [[For-mod-developers]] |

## What works differently

- **A lock is complete by default.** The item is hidden, cannot be picked up, used or crafted, and leaves the inventory. Turn off what you do not want, for a stage or for one entry: [[Restriction-flags]].
- **Several stages on one item mean "any one of them".** In some other mods they mean "all of them".
- **A recipe lock follows a player.** It works on the vanilla grid and stations. A machine of another mod has no player, so it still crafts. Lock the item too.
- **Players read the name of the stage** when something is refused, and in the tooltip. Set it with `name`, or keep it secret with `hidden`: [[Stages-datapack]].

## What Chapters does not do

- **Mobs**: no stage for spawning, attacking or trading.
- **Ores and blocks in the world**: a locked ore looks like itself. Chapters does not disguise or replace blocks, and does not change what they drop.
- **Structures, biomes, regions**: only whole dimensions.
- **Loot tables**: a locked item in a chest stays there, and the player cannot take it.
- **Screens and containers**: a menu opens. Lock the item of the block instead.
- **Unknown items under another name**: a locked item keeps its real name.
- **Skills, levels, time or conditions**: Chapters does not decide when a stage is earned. A quest, an advancement function, a script or a command does.
- **Automation**: pipes, machines and fake players are not stopped. See [[Limits]].

If the pack depends on one of these, keep the mod that does it, for that part only. Do not lock the same item in two mods: a player would need both, and only one of them explains why.

## Move a pack

1. List your stages, and choose one namespace for all of them.
2. Write one `defineStage` for each stage. Start with the `@mod` lines, then the exceptions.
3. Run `/reload`, then `/chapters problems`. It lists wrong ids, empty tags and keys that Chapters does not know.
4. Change the rewards of your quests to the full ids. A reward with a stage that nobody defined is listed by `/chapters problems` as soon as a player gets it, with the id you probably meant.
5. In survival, take a few items in hand and run `/chapters why`. See [[Troubleshooting]].
6. On a world in progress, give the stages again with `/chapters add`, from a function or a quest.
