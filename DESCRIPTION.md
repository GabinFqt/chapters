# Chapters: store pages

This file holds what goes on the Modrinth and CurseForge pages: the [name and summary](#name-and-summary), the [Modrinth description](#modrinth) (markdown, tables, fenced code), the [CurseForge description](#curseforge) (headings, bold, lists; no tables, fenced code, or backticks), and the [settings of each page](#page-settings).

---

## Name and summary

The word "stages" must be in the name: it is what pack authors type in the search box.

- **Name (both sites):** Chapters: Game Stages for NeoForge
- **Summary (both sites, 224 characters):** Game stages for modpack progression. Lock items, recipes, blocks, machines, mobs and dimensions behind stages until a quest unlocks them. Works with KubeJS, FTB Quests, FTB Teams, JEI, EMI and REI. Minecraft 1.21.1 and 26.1.

The slug stays `chapters` on both sites, so every existing link keeps working.

---

## Modrinth

**Game stages for Minecraft 1.21.1 and 26.1 on NeoForge.** Chapters locks items, recipes, blocks, machines, mobs, structures, fluids, and dimensions behind **stages**, and unlocks them when a quest, a command, or a script grants the stage. It is the progression gating that GameStages and ItemStages gave to older versions, in one mod.

**Guide, examples, and troubleshooting: [GitHub Wiki](https://github.com/GabinFqt/chapters/wiki)**

### Why this one

- **One jar, no addon.** FTB Quests stage rewards and tasks, FTB Teams, KubeJS, JEI, EMI, REI and Jade work as soon as they are installed. All are optional.
- **Machines follow their owner.** A furnace, a Crafter, a machine of Mekanism or Create, the autocrafting of AE2, and the machines of other mods that ask the game for their recipe refuse a locked one for the player who placed them. A mod with its own list of recipes can still make it: `/chapters problems` names the recipe types that may stay open.
- **Teams own their stages.** With FTB Teams, a stage belongs to the party: a player who joins later has it too.
- **It explains itself.** A refusal names the stage that is missing. `/chapters why` tells an author why something is locked, and `/chapters problems` lists every broken file and every lock that is off.
- **Built for large packs.** A lock check is one lookup, whatever the number of locked items. Each push is timed with 20 000 locked items in JEI, EMI and REI, and the build fails past a limit.
- **Tested on a real server and a real client** at every change: more than 200 game tests, with Mekanism, Create, AE2, Curios, Accessories and others installed, on their newest and their oldest supported versions.
- **Minecraft 26.1** is supported today, next to 1.21.1.
- **Open source, MIT.**

### What you can lock

- **Items.** Hidden in JEI, EMI and REI. No pickup, no use, no wearing, no crafting. Thrown out of the inventory, of carried shulker boxes and backpacks, and of Curios and Accessories slots. One potion or one enchanted book can be locked alone.
- **Recipes.** One recipe id, every recipe of a mod, or a whole recipe type, on the crafting grid, the stations, furnaces, the Crafter and machines. The output item stays free unless you also lock the item.
- **Blocks.** No placing, breaking or clicking.
- **Screens.** The screen of a machine does not open, whatever mod it comes from.
- **Mobs.** No hurting, no right click, and no spawning near a player who lacks the stage.
- **Structures.** Nothing inside is broken, placed, clicked or opened. Players can still walk in, unless you say otherwise.
- **Loot.** On request, a locked item leaves chests, mob drops, fishing and ores.
- **Fluids.** The player cannot place them or move them with buckets, bottles, cauldrons and tanks.
- **Dimensions.** Travel is cancelled (portals, `/tp`). Players already inside are sent back to the Overworld.
- **A whole mod.** `@create` locks every item and fluid of that mod in one line, and `!create:wrench` leaves one out.
- **Mekanism chemicals**, on Minecraft 1.21.

Stages can come in order (`requires`), and one entry can ask for several stages at once.

Every lock can be softened with a flag: keep an item visible in JEI, let the player hold it but not use it, and so on. See [Restriction flags](https://github.com/GabinFqt/chapters/wiki/Restriction-flags).

### Example

A stage is an id you choose, like `mypack:iron_age`. Commands, KubeJS, and the FTB Quests Stage fields all use that same id. The jar ships no stage: you write them, in a KubeJS script or in a [datapack](https://github.com/GabinFqt/chapters/wiki/Stages-datapack).

With KubeJS, put this in `kubejs/server_scripts/stages.js`:

```js
ChaptersEvents.defineStage('mypack:iron_age', [
  '@create',
  '#c:ingots/steel',
  'dimension:minecraft:the_nether'
])
```

Run `/reload`. Nothing from Create, no steel ingot, and no Nether until the stage is granted:

```
/chapters add Steve mypack:iron_age
```

With **FTB Quests**, add a Stage Reward and type `mypack:iron_age`. With **FTB Teams**, the whole party gets it.

Scripts can also react to a stage (`ChaptersEvents.stageAdded`) and ask what is locked. Mods get the same through a small API. See [KubeJS](https://github.com/GabinFqt/chapters/wiki/KubeJS) and [For mod developers](https://github.com/GabinFqt/chapters/wiki/For-mod-developers).

### What stays possible

Chapters says what it does not stop. The full list is on the [Limits](https://github.com/GabinFqt/chapters/wiki/Limits) page.

- A few machines keep their own recipe lists and can still craft a locked recipe. Chapters names them in the log and in `/chapters problems`. Lock the item as well, or the screen of the machine.
- Pipes and other automation can still move locked fluids and chemicals. A player clicking a tank is blocked.
- A locked structure can be entered unless you turn `preventEnter` on (Minecraft 1.21.1), and ores are not disguised.

### Commands

`/chapters add`, `remove`, `list`, `info`, `check`, `why`, `problems`, `reload`. `add` and `remove` accept several players, such as `@a`, and players who are away.

`/chapters stage` builds a stage in the game, from the item in your hand or the block you look at. `/chapters import` translates the stages of Stagelock, History Stages and ProgressiveStages. See [Stages in game](https://github.com/GabinFqt/chapters/wiki/Stages-in-game) and [Coming from other stage mods](https://github.com/GabinFqt/chapters/wiki/Coming-from-other-stage-mods).

### Versions

| Minecraft | Jar | Differences |
| --- | --- | --- |
| **1.21.1** (NeoForge 21.1, Java 21) | Chapters **1.x** | Everything above |
| **26.1** (NeoForge 26.1, Java 25) | Chapters **2.x** | Listed on the wiki page [Minecraft versions](https://github.com/GabinFqt/chapters/wiki/Minecraft-versions) |

The client and the server need the same version of Chapters.

### Links

- **Wiki:** https://github.com/GabinFqt/chapters/wiki
- **Source and issues:** https://github.com/GabinFqt/chapters
- **License:** MIT

---

## CurseForge

Copy from the next line through the end of this section.

**Game stages for Minecraft 1.21.1 and 26.1 on NeoForge.** Chapters locks items, recipes, blocks, machines, mobs, structures, fluids, and dimensions behind **stages**, and unlocks them when a quest, a command, or a script grants the stage. It is the progression gating that GameStages and ItemStages gave to older versions, in one mod.

**Guide, examples, and troubleshooting:** https://github.com/GabinFqt/chapters/wiki

## Why this one

- **One jar, no addon.** FTB Quests stage rewards and tasks, FTB Teams, KubeJS, JEI, EMI, REI and Jade work as soon as they are installed. All are optional.
- **Machines follow their owner.** A furnace, a Crafter, a machine of Mekanism or Create, the autocrafting of AE2, and the machines of other mods that ask the game for their recipe refuse a locked one for the player who placed them. A mod with its own list of recipes can still make it: `/chapters problems` names the recipe types that may stay open.
- **Teams own their stages.** With FTB Teams, a stage belongs to the party: a player who joins later has it too.
- **It explains itself.** A refusal names the stage that is missing. /chapters why tells an author why something is locked, and /chapters problems lists every broken file and every lock that is off.
- **Built for large packs.** A lock check is one lookup, whatever the number of locked items. Each push is timed with 20 000 locked items in JEI, EMI and REI, and the build fails past a limit.
- **Tested on a real server and a real client** at every change: more than 200 game tests, with Mekanism, Create, AE2, Curios, Accessories and others installed, on their newest and their oldest supported versions.
- **Minecraft 26.1** is supported today, next to 1.21.1.
- **Open source, MIT.**

## What you can lock

- **Items.** Hidden in JEI, EMI and REI. No pickup, no use, no wearing, no crafting. Thrown out of the inventory, of carried shulker boxes and backpacks, and of Curios and Accessories slots. One potion or one enchanted book can be locked alone.
- **Recipes.** One recipe id, every recipe of a mod, or a whole recipe type, on the crafting grid, the stations, furnaces, the Crafter and machines. The output item stays free unless you also lock the item.
- **Blocks.** No placing, breaking or clicking.
- **Screens.** The screen of a machine does not open, whatever mod it comes from.
- **Mobs.** No hurting, no right click, and no spawning near a player who lacks the stage.
- **Structures.** Nothing inside is broken, placed, clicked or opened. Players can still walk in, unless you say otherwise.
- **Loot.** On request, a locked item leaves chests, mob drops, fishing and ores.
- **Fluids.** The player cannot place them or move them with buckets, bottles, cauldrons and tanks.
- **Dimensions.** Travel is cancelled (portals, /tp). Players already inside are sent back to the Overworld.
- **A whole mod.** @create locks every item and fluid of that mod in one line, and !create:wrench leaves one out.
- **Mekanism chemicals,** on Minecraft 1.21.

Stages can come in order (requires), and one entry can ask for several stages at once.

Every lock can be softened with a flag: keep an item visible in JEI, let the player hold it but not use it, and so on. The wiki page Restriction flags shows how.

## Example

A stage is an id you choose, like mypack:iron_age. Commands, KubeJS, and the FTB Quests Stage fields all use that same id. The jar ships no stage: you write them, in a KubeJS script or in a datapack.

With KubeJS, put this line in kubejs/server_scripts/stages.js:

ChaptersEvents.defineStage('mypack:iron_age', ['@create', '#c:ingots/steel', 'dimension:minecraft:the_nether'])

Run /reload. Nothing from Create, no steel ingot, and no Nether until the stage is granted:

- /chapters add Steve mypack:iron_age

With **FTB Quests**, add a Stage Reward and type mypack:iron_age. With **FTB Teams**, the whole party gets it.

Scripts can also react to a stage (ChaptersEvents.stageAdded) and ask what is locked. Mods get the same through a small API. Both are on the wiki.

## What stays possible

Chapters says what it does not stop. The full list is on the wiki page Limits.

- A few machines keep their own recipe lists and can still craft a locked recipe. Chapters names them in the log and in /chapters problems. Lock the item as well, or the screen of the machine.
- Pipes and other automation can still move locked fluids and chemicals. A player clicking a tank is blocked.
- A locked structure can be entered unless you turn `preventEnter` on (Minecraft 1.21.1), and ores are not disguised.

## Commands

/chapters add, remove, list, info, check, why, problems, reload. add and remove accept several players, such as @a, and players who are away.

/chapters stage builds a stage in the game, from the item in your hand or the block you look at. /chapters import translates the stages of Stagelock, History Stages and ProgressiveStages. Both are on the wiki, on the pages Stages in game and Coming from other stage mods.

## Versions

- **Minecraft 1.21.1** (NeoForge 21.1, Java 21): Chapters **1.x**, everything above
- **Minecraft 26.1** (NeoForge 26.1, Java 25): Chapters **2.x**. The wiki page Minecraft versions lists what differs

The client and the server need the same version of Chapters.

## Links

- **Wiki:** https://github.com/GabinFqt/chapters/wiki
- **Source and issues:** https://github.com/GabinFqt/chapters
- **License:** MIT

---

## Page settings

| Setting | Modrinth | CurseForge |
| --- | --- | --- |
| Categories | Game Mechanics, Management, Utility (as today) | Utility & QoL, KubeJS (as today), plus Server Utility and API and Library |
| Issues link | https://github.com/GabinFqt/chapters/issues (set) | https://github.com/GabinFqt/chapters/issues (missing today) |
| Source link | https://github.com/GabinFqt/chapters (set) | https://github.com/GabinFqt/chapters (set) |
| Wiki link | https://github.com/GabinFqt/chapters/wiki (set) | https://github.com/GabinFqt/chapters/wiki (set) |
| Optional dependencies | KubeJS, JEI, EMI, REI, Jade, FTB Quests, FTB Teams, Mekanism, Create, Applied Energistics 2, Curios, Accessories, Sophisticated Backpacks | Same |
| Gallery | Three pictures, listed below | Same |

Gallery, in this order:

1. JEI before and after a stage: the same search with the locked mod hidden, then shown.
2. An FTB Quests Stage Reward with the stage id typed in.
3. A player stopped at a Nether portal, with the lock message.
