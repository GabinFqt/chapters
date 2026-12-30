# Minecraft 1.21 and 26

Chapters has one version number, and one file for each Minecraft. This page is the list of what differs. The other pages describe Minecraft **1.21.1** and do not repeat it.

| | Minecraft 1.21.1 | Minecraft 26.1.2 |
| --- | --- | --- |
| File, from 3.0 | `chapters-3.0+mc1.21.1.jar` | `chapters-3.0+mc26.1.2.jar` |
| Before 3.0 | **1.x** | **2.x** |
| NeoForge | 21.1.166 or later | 26.1.2.84 or later |
| Java | 21 | 25 |
| Where a page says "from 1.10" | 1.10 | 2.10. There is no 2.9: what came with 1.9 is in 2.10 |

## What exists where

| | 1.21.1 | 26.1.2 |
| --- | --- | --- |
| Items, fluids, recipes, dimensions, entities, blocks, screens, loot | Yes | Yes |
| `requires`, `withStages`, `components`, `predicates`, `!` | Yes | Yes |
| Vanilla grid and stations, campfire, brewing stand | Yes | Yes |
| KubeJS, datapacks, `/chapters why`, `problems`, `list`, `info` | Yes | Yes |
| [`/chapters stage`](Stages-in-game) and [`/chapters import`](Coming-from-other-stage-mods#import-your-stages) | Yes | Yes |
| FTB Teams and FTB Quests | Yes | Yes |
| JEI | Yes | Yes |
| EMI | Yes, from EMI 1.1.13 | No. EMI had no build for 26.1 when 3.0 was made |
| REI | Yes, from REI 16.0.754 | Yes, from REI 26.1.818 |
| `chemical:` entries | Yes, with Mekanism | Accepted, and lock nothing |
| [Machines of Mekanism and Create](Limits#machines-of-mekanism-and-create) refuse locked recipes | Yes | No. Neither mod had a build for 26.1.2 when 3.0 was made |
| [Machines of other mods](Limits#machines-of-other-mods) refuse locked recipes, `lockMachinesOfOtherMods`, `chapters:unchecked_machines` | Yes. Tried with Farmer's Delight and Energized Power | Yes. Tried with Energized Power. Farmer's Delight had no build for 26.1.2 when 3.0 was made |
| `machinesWithoutOwner` | Yes | Yes |
| A machine also works for the [player who used it](Limits#whose-stages-count-for-a-machine), `fakePlayersFollowOwner` | Yes | Yes |
| `/chapters add` and `remove` for [players who are away](Home#players-who-are-away) | Yes | Yes |
| `partyKeepsBroughtStages` | Yes | Yes |
| [Structures](Limits#structures) (`structure:`, `structures`) | Yes | Yes |
| `mod:@create`, `mods`, `lootReplacement`, `preventTrade`, `preventEnter`, the [Inscriber](Limits#the-inscriber-of-ae2) and the [autocrafting](Limits#autocrafting-of-ae2) of AE2 | Yes | Yes |
| `grantedBy`, `global` and `@server`, [enchantments](Limits#enchantments) (`enchantment:`, `enchantments`) | Yes | Yes |
| Stages of a [script that fails](KubeJS#define) kept with the world, `machinesWorkForLastUser` | Yes | Yes |
| [Recipe slots](Limits#jei) that show the unlocked items, `recipeSlotsShowUnlocked` | Yes | Yes, in JEI and REI |
| `preventSpawn` on spawners, trial spawners, patrols and raids | Yes | Yes |
| Crafting terminals of Applied Energistics 2 | Yes | Yes |
| Curios slots, pickup upgrade of Sophisticated Backpacks | Yes | Yes |
| Accessories slots | Yes | No. Accessories had no build for 26.1.2 when 3.0 was made |
| API for other mods | Yes | Yes, with `Identifier` in place of `ResourceLocation`, as in Minecraft itself |

## Versions of other mods

The same table as [the one for Minecraft 1.21](Limits#versions-of-other-mods), for Minecraft **26.1.2**. The server tests of Chapters, and the client tests with JEI or REI, run on the oldest and on the newest version before a change goes into `main`. The client tests with both recipe viewers only run on the newest.

| Mod | Oldest that works | Newest tested | Not from |
| --- | --- | --- | --- |
| NeoForge | 26.1.2.84 | 26.1.2.94 | |
| KubeJS | 26.1.2-8.0.3 | 26.1.2-8.0.4 | 26.2 |
| JEI | 29.21.0.63 | 29.21.0.66 | 30 |
| REI | 26.1.818 | 26.1.819 | 27 |
| Jade | 26.1.1 | 26.1.12 | 27 |
| FTB Library | 26.1.2.6 | 26.1.2.6 | 26.2 |
| FTB Teams | 26.1.2.4 | 26.1.2.4 | 26.2 |
| FTB Quests | 26.1.2.1 | 26.1.2.2 | 26.2 |
| Applied Energistics 2 | 26.1.10-beta | 26.1.15-beta | 27 |
| Curios | 15.0.0 | 15.0.1 | 16 |

The tests also run with Energized Power 2.15.21 and 3.0.17, with Lithium 0.24.1 and 0.24.7, and with Sophisticated Backpacks 3.26.31.

## Only on Minecraft 26

- **Dimension tags.** Prefer dimension ids for vanilla dimensions. Minecraft 26 reads dimension tags before the world has created its dimensions: a tag entry such as `minecraft:the_end` stops the world from loading unless it is written `{ "id": "minecraft:the_end", "required": false }`. Even then the tag stays empty until the first `/reload`, and the log says `dimension tag '#…' is empty or unknown`. On 1.21 dimension tags work from the first start.
- **Messages above the hotbar.** A script calls `player.sendOverlayMessage(text)` where the pages say `player.displayClientMessage(text, true)`, as Minecraft itself has renamed it.
- **Spears.** `preventUse` also stops stabbing with a locked spear.
- **Recipes without a result.** The check for [machines that still craft](Limits#machines-that-still-craft) reads the result that a recipe shows. A modded recipe that shows none is only counted when its id is locked.
- **Client crash with KubeJS.** On 26.1.2, an older KubeJS copy of Better Advanced Tooltips can crash the client. Chapters brings a fixed copy: update Chapters, or install a fixed build of that mod.
