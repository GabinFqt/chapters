# Chapters: store pages

This file holds what goes on the Modrinth and CurseForge pages: the [name and summary](#name-and-summary), the [Modrinth description](#modrinth) (markdown, tables, fenced code), the [CurseForge description](#curseforge) (headings, bold, lists; no tables, fenced code, or backticks), and the [settings of each page](#page-settings).

---

## Name and summary

The word "stages" must be in the name: it is what pack authors type in the search box.

- **Name (both sites):** Chapters: Game Stages for NeoForge
- **Summary (both sites, 252 characters):** Game stages for modpack progression. Lock items, recipes, blocks, machines, mobs, enchantments and dimensions behind stages, earned by quests, advancements or kills. Works with KubeJS, FTB Quests, FTB Teams, JEI, EMI and REI. Minecraft 1.21.1 and 26.1.

The slug stays `chapters` on both sites, so every existing link keeps working.

---

## Modrinth

**Game stages for Minecraft 1.21.1 and 26.1 on NeoForge.** Chapters locks items, recipes, blocks, machines, mobs, structures, enchantments, fluids, and dimensions behind **stages**, and unlocks them when a quest, an advancement, a kill, a command, or a script grants the stage. It is the progression gating that GameStages and ItemStages gave to older versions, in one mod.

**Guide, examples, and troubleshooting: [documentation](https://gabinfqt.github.io/chapters/)**

### Why this one

- **One jar, no addon.** FTB Quests stage rewards and tasks, FTB Teams, KubeJS, JEI, EMI, REI and Jade work as soon as they are installed. All are optional.
- **Machines follow their owner.** A furnace, a Crafter, a machine of Mekanism or Create, the Inscriber and the autocrafting of AE2, and the machines of other mods that ask the game for their recipe refuse a locked one for the player who placed them. A mod with its own list of recipes can still make it: `/chapters problems` names the recipe types that may stay open.
- **Teams own their stages.** With FTB Teams, a stage belongs to the party: a player who joins later has it too. A stage can also belong to the whole server.
- **No quest mod needed.** An advancement, a kill, a dimension or an item can give a stage.
- **It explains itself.** A refusal names the stage that is missing. A locked item has a padlock, and a recipe slot in JEI, EMI or REI shows the items the player has unlocked. `/chapters why` tells an author why something is locked, and `/chapters problems` lists every broken file and every lock that is off.
- **Built for large packs.** A lock check is one lookup, whatever the number of locked items. JEI, EMI and REI are timed with 20 000 locked items before each release, which stops when they are far above their limits.
- **Tested on a real server and a real client** before each release: more than 200 game tests, with Mekanism, Create, AE2, Curios, Accessories and others installed, on their newest and their oldest supported versions.
- **Minecraft 26.1** is supported today, next to 1.21.1.
- **Open source, MIT.**

### What you can lock

- **Items.** Hidden in JEI, EMI and REI. No pickup, no use, no wearing, no crafting. Thrown out of the inventory, of carried shulker boxes and backpacks, and of Curios and Accessories slots. One potion or one enchanted book can be locked alone.
- **Recipes.** One recipe id, every recipe of a mod, or a whole recipe type, on the crafting grid, the stations, furnaces, the Crafter and machines. The output item stays free unless you also lock the item.
- **Blocks.** No placing, breaking or clicking.
- **Screens.** The screen of a machine does not open, whatever mod it comes from.
- **Mobs.** No hurting, no right click, and no spawning near a player who lacks the stage.
- **Structures.** Nothing inside is broken, placed, clicked or opened. Players can still walk in, unless you turn `preventEnter` on.
- **Loot.** On request, a locked item leaves chests, mob drops, fishing and ores, or another item takes its place.
- **Trades.** Villagers, wandering traders and piglins do not trade a locked item with the player.
- **Enchantments.** The enchanting table does not offer a locked one, the anvil does not add it, and a book or an item that carries it is a locked item.
- **Fluids.** The player cannot place them or move them with buckets, bottles, cauldrons and tanks.
- **Dimensions.** Travel is cancelled (portals, `/tp`). Players already inside are sent back to the Overworld.
- **A whole mod.** `@create` locks every item and fluid of that mod in one line, `mod:@create` everything it adds, and `!create:wrench` leaves one out.
- **Mekanism chemicals**, on Minecraft 1.21.

Stages can come in order (`requires`), and one entry can ask for several stages at once.

Every lock can be softened with a flag: keep an item visible in JEI, let the player hold it but not use it, and so on. See [Restriction flags](https://gabinfqt.github.io/chapters/Restriction-flags).

### Example

A stage is an id you choose, like `mypack:iron_age`. Commands, KubeJS, and the FTB Quests Stage fields all use that same id. The jar ships no stage: you write them, in a KubeJS script or in a [datapack](https://gabinfqt.github.io/chapters/Stages-datapack).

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

Scripts can also react to a stage (`ChaptersEvents.stageAdded`) and ask what is locked. Mods get the same through a small API. See [KubeJS](https://gabinfqt.github.io/chapters/KubeJS) and [For mod developers](https://gabinfqt.github.io/chapters/For-mod-developers).

### What stays possible

Chapters says what it does not stop. The full list is on the [Limits](https://gabinfqt.github.io/chapters/Limits) page.

- **Machines with their own recipe list** can still craft a locked recipe, such as those of Immersive Engineering and Modern Industrialization. `/chapters problems` lists the recipe types where no machine was seen to ask, and names the machines that were. Lock the item as well, or the screen of the machine.
- **By-products.** In a machine of a mod that Chapters does not know, only the recipe and its main item are checked.
- **Pipes** and other automation still move locked fluids and chemicals. A player clicking a tank is blocked.
- **Open by default, with an option to close it:** a machine that nobody is known to have placed crafts everything, a machine also works for the last player who used it with another stage, a locked item stays in loot, a locked structure can be entered, and the server starts with a broken stage file.
- **Ores** are not disguised.

### Commands

`/chapters add`, `remove`, `list`, `info`, `check`, `why`, `problems`, `reload`. `add` and `remove` accept several players, such as `@a`, and players who are away.

`/chapters stage` builds a stage in the game, from the item in your hand or the block you look at. `/chapters import` translates the stages of Stagelock, History Stages and ProgressiveStages. See [Stages in game](https://gabinfqt.github.io/chapters/Stages-in-game) and [Coming from other stage mods](https://gabinfqt.github.io/chapters/Coming-from-other-stage-mods).

### Versions

| Minecraft | Jar | Differences |
| --- | --- | --- |
| **1.21.1** (NeoForge 21.1, Java 21) | `chapters-3.0+mc1.21.1` | Everything above |
| **26.1** (NeoForge 26.1, Java 25) | `chapters-3.0+mc26.1.2` | Listed on the wiki page [Minecraft versions](https://gabinfqt.github.io/chapters/Minecraft-versions) |

The client and the server need the same version of Chapters.

### Links

- **Documentation:** https://gabinfqt.github.io/chapters/
- **Source and issues:** https://github.com/GabinFqt/chapters
- **License:** MIT

---

## CurseForge

Copy from the next line through the end of this section.

**Game stages for Minecraft 1.21.1 and 26.1 on NeoForge.** Chapters locks items, recipes, blocks, machines, mobs, structures, enchantments, fluids, and dimensions behind **stages**, and unlocks them when a quest, an advancement, a kill, a command, or a script grants the stage. It is the progression gating that GameStages and ItemStages gave to older versions, in one mod.

**Guide, examples, and troubleshooting:** https://gabinfqt.github.io/chapters/

## Why this one

- **One jar, no addon.** FTB Quests stage rewards and tasks, FTB Teams, KubeJS, JEI, EMI, REI and Jade work as soon as they are installed. All are optional.
- **Machines follow their owner.** A furnace, a Crafter, a machine of Mekanism or Create, the Inscriber and the autocrafting of AE2, and the machines of other mods that ask the game for their recipe refuse a locked one for the player who placed them. A mod with its own list of recipes can still make it: /chapters problems names the recipe types that may stay open.
- **Teams own their stages.** With FTB Teams, a stage belongs to the party: a player who joins later has it too. A stage can also belong to the whole server.
- **No quest mod needed.** An advancement, a kill, a dimension or an item can give a stage.
- **It explains itself.** A refusal names the stage that is missing. A locked item has a padlock, and a recipe slot in JEI, EMI or REI shows the items the player has unlocked. /chapters why tells an author why something is locked, and /chapters problems lists every broken file and every lock that is off.
- **Built for large packs.** A lock check is one lookup, whatever the number of locked items. JEI, EMI and REI are timed with 20 000 locked items before each release, which stops when they are far above their limits.
- **Tested on a real server and a real client** before each release: more than 200 game tests, with Mekanism, Create, AE2, Curios, Accessories and others installed, on their newest and their oldest supported versions.
- **Minecraft 26.1** is supported today, next to 1.21.1.
- **Open source, MIT.**

## What you can lock

- **Items.** Hidden in JEI, EMI and REI. No pickup, no use, no wearing, no crafting. Thrown out of the inventory, of carried shulker boxes and backpacks, and of Curios and Accessories slots. One potion or one enchanted book can be locked alone.
- **Recipes.** One recipe id, every recipe of a mod, or a whole recipe type, on the crafting grid, the stations, furnaces, the Crafter and machines. The output item stays free unless you also lock the item.
- **Blocks.** No placing, breaking or clicking.
- **Screens.** The screen of a machine does not open, whatever mod it comes from.
- **Mobs.** No hurting, no right click, and no spawning near a player who lacks the stage.
- **Structures.** Nothing inside is broken, placed, clicked or opened. Players can still walk in, unless you turn preventEnter on.
- **Loot.** On request, a locked item leaves chests, mob drops, fishing and ores, or another item takes its place.
- **Trades.** Villagers, wandering traders and piglins do not trade a locked item with the player.
- **Enchantments.** The enchanting table does not offer a locked one, the anvil does not add it, and a book or an item that carries it is a locked item.
- **Fluids.** The player cannot place them or move them with buckets, bottles, cauldrons and tanks.
- **Dimensions.** Travel is cancelled (portals, /tp). Players already inside are sent back to the Overworld.
- **A whole mod.** @create locks every item and fluid of that mod in one line, mod:@create everything it adds, and !create:wrench leaves one out.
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

- **Machines with their own recipe list** can still craft a locked recipe, such as those of Immersive Engineering and Modern Industrialization. /chapters problems lists the recipe types where no machine was seen to ask, and names the machines that were. Lock the item as well, or the screen of the machine.
- **By-products.** In a machine of a mod that Chapters does not know, only the recipe and its main item are checked.
- **Pipes** and other automation still move locked fluids and chemicals. A player clicking a tank is blocked.
- **Open by default, with an option to close it:** a machine that nobody is known to have placed crafts everything, a machine also works for the last player who used it with another stage, a locked item stays in loot, a locked structure can be entered, and the server starts with a broken stage file.
- **Ores** are not disguised.

## Commands

/chapters add, remove, list, info, check, why, problems, reload. add and remove accept several players, such as @a, and players who are away.

/chapters stage builds a stage in the game, from the item in your hand or the block you look at. /chapters import translates the stages of Stagelock, History Stages and ProgressiveStages. Both are on the wiki, on the pages Stages in game and Coming from other stage mods.

## Versions

- **Minecraft 1.21.1** (NeoForge 21.1, Java 21): the file that ends with `+mc1.21.1`, everything above
- **Minecraft 26.1** (NeoForge 26.1, Java 25): the file that ends with `+mc26.1.2`. The wiki page Minecraft versions lists what differs

The client and the server need the same version of Chapters.

## Links

- **Documentation:** https://gabinfqt.github.io/chapters/
- **Source and issues:** https://github.com/GabinFqt/chapters
- **License:** MIT

---

## Page settings

| Setting | Modrinth | CurseForge |
| --- | --- | --- |
| Categories | Game Mechanics, Management, Utility (as today) | Utility & QoL, KubeJS (as today), plus Server Utility and API and Library |
| Issues link | https://github.com/GabinFqt/chapters/issues (set) | https://github.com/GabinFqt/chapters/issues (missing today) |
| Source link | https://github.com/GabinFqt/chapters (set) | https://github.com/GabinFqt/chapters (set) |
| Wiki link | https://gabinfqt.github.io/chapters/ (today: the GitHub Wiki, which sends readers there) | Same |
| Optional dependencies | KubeJS, JEI, EMI, REI, Jade, FTB Quests, FTB Teams, Mekanism, Create, Applied Energistics 2, Curios, Accessories, Sophisticated Backpacks | Same |
| Gallery | Three pictures, listed below | Same |

Gallery, in this order:

1. JEI before and after a stage: the same search with the locked mod hidden, then shown.
2. An FTB Quests Stage Reward with the stage id typed in.
3. A player stopped at a Nether portal, with the lock message.
