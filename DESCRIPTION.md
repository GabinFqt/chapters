# Chapters: store pages

This file holds what goes on the Modrinth and CurseForge pages: the [name and summary](#name-and-summary), the [Modrinth description](#modrinth) (markdown, tables, fenced code), the [CurseForge description](#curseforge) (headings, bold, lists; no tables, fenced code, or backticks), and the [settings of each page](#page-settings).

---

## Name and summary

The word "stages" must be in the name: it is what pack authors type in the search box.

- **Name (both sites):** Chapters: Game Stages for NeoForge
- **Summary (both sites, 203 characters):** Game stages for modpack progression. Lock items, recipes, fluids and dimensions behind stages until a quest unlocks them. Works with KubeJS, FTB Quests, FTB Teams, JEI and EMI. Minecraft 1.21.1 and 26.1.

The slug stays `chapters` on both sites, so every existing link keeps working.

---

## Modrinth

**Game stages for Minecraft 1.21.1 and 26.1 on NeoForge.** Chapters locks items, recipes, fluids, and dimensions behind **stages**, and unlocks them when a quest, a command, or a script grants the stage. It is the progression gating that GameStages and ItemStages gave to older versions, in one mod.

**Guide, examples, and troubleshooting: [GitHub Wiki](https://github.com/GabinFqt/chapters/wiki)**

### Why this one

- **One jar, no addon.** FTB Quests stage rewards and tasks, FTB Teams, KubeJS, JEI, and EMI work as soon as they are installed. All are optional.
- **Teams own their stages.** With FTB Teams, a stage belongs to the party: a player who joins later has it too.
- **Built for large packs.** A lock check is one lookup, whatever the number of locked items. Locking 20 000 items costs the server the same as locking 20.
- **Tested on a real server and a real client** at every change: 99 game tests, plus JEI and EMI runs.
- **Minecraft 26.1** is supported today, next to 1.21.1.
- **Open source, MIT.**

### What you can lock

- **Items.** Hidden in JEI and EMI. No pickup, no use, no wearing, no crafting. Dropped from the inventory, and cannot be taken out of a chest.
- **Recipes.** One recipe id, on the crafting grid, the smithing table, the stonecutter, furnaces, and the Crafter. The output item stays free unless you also lock the item.
- **Fluids.** The player cannot place them or move them with buckets, cauldrons, and tanks.
- **Dimensions.** Travel is cancelled (portals, `/tp`). Players already inside are sent back to the Overworld.
- **A whole mod.** `@create` locks every item and fluid of that mod in one line.
- **Mekanism chemicals**, on Minecraft 1.21.

A furnace or a Crafter follows the stages of the player who placed it, or of that player's team, so automation cannot craft ahead of its owner.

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

- Machines from other mods can still craft a locked recipe. Lock the item as well when they must stay closed.
- Pipes and other automation can still move locked fluids and chemicals. A player clicking a tank is blocked.
- Blocks, mobs, structures, and loot are not locked.

### Commands

`/chapters add`, `remove`, `list`, `check`, `reload`. `add` and `remove` accept several players, such as `@a`.

### Versions

| Minecraft | Jar | Differences |
| --- | --- | --- |
| **1.21.1** (NeoForge 21.1, Java 21) | Chapters **1.x** | Everything above |
| **26.1** (NeoForge 26.1, Java 25) | Chapters **2.x** | No Mekanism chemicals, no EMI |

The client and the server need the same version of Chapters.

### Links

- **Wiki:** https://github.com/GabinFqt/chapters/wiki
- **Source and issues:** https://github.com/GabinFqt/chapters
- **License:** MIT

---

## CurseForge

Copy from the next line through the end of this section.

**Game stages for Minecraft 1.21.1 and 26.1 on NeoForge.** Chapters locks items, recipes, fluids, and dimensions behind **stages**, and unlocks them when a quest, a command, or a script grants the stage. It is the progression gating that GameStages and ItemStages gave to older versions, in one mod.

**Guide, examples, and troubleshooting:** https://github.com/GabinFqt/chapters/wiki

## Why this one

- **One jar, no addon.** FTB Quests stage rewards and tasks, FTB Teams, KubeJS, JEI, and EMI work as soon as they are installed. All are optional.
- **Teams own their stages.** With FTB Teams, a stage belongs to the party: a player who joins later has it too.
- **Built for large packs.** A lock check is one lookup, whatever the number of locked items. Locking 20 000 items costs the server the same as locking 20.
- **Tested on a real server and a real client** at every change: 99 game tests, plus JEI and EMI runs.
- **Minecraft 26.1** is supported today, next to 1.21.1.
- **Open source, MIT.**

## What you can lock

- **Items.** Hidden in JEI and EMI. No pickup, no use, no wearing, no crafting. Dropped from the inventory, and cannot be taken out of a chest.
- **Recipes.** One recipe id, on the crafting grid, the smithing table, the stonecutter, furnaces, and the Crafter. The output item stays free unless you also lock the item.
- **Fluids.** The player cannot place them or move them with buckets, cauldrons, and tanks.
- **Dimensions.** Travel is cancelled (portals, /tp). Players already inside are sent back to the Overworld.
- **A whole mod.** @create locks every item and fluid of that mod in one line.
- **Mekanism chemicals,** on Minecraft 1.21.

A furnace or a Crafter follows the stages of the player who placed it, or of that player's team, so automation cannot craft ahead of its owner.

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

- Machines from other mods can still craft a locked recipe. Lock the item as well when they must stay closed.
- Pipes and other automation can still move locked fluids and chemicals. A player clicking a tank is blocked.
- Blocks, mobs, structures, and loot are not locked.

## Commands

/chapters add, remove, list, check, reload. Add and remove accept several players, such as @a.

## Versions

- **Minecraft 1.21.1** (NeoForge 21.1, Java 21): Chapters **1.x**, everything above
- **Minecraft 26.1** (NeoForge 26.1, Java 25): Chapters **2.x**, without Mekanism chemicals and without EMI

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
| Optional dependencies | KubeJS, JEI, EMI, FTB Quests, FTB Teams, Mekanism | Same |
| Gallery | Three pictures, listed below | Same |

Gallery, in this order:

1. JEI before and after a stage: the same search with the locked mod hidden, then shown.
2. An FTB Quests Stage Reward with the stage id typed in.
3. A player stopped at a Nether portal, with the lock message.
