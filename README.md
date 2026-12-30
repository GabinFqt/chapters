# Chapters (NeoForge 1.21.1 and 26.1)

<p align="center">
  <img src="src/main/resources/chapters_logo.png" alt="Chapters logo" width="384">
</p>

Chapters locks items, fluids, recipes, dimensions, entities, blocks, screens, structures, and enchantments behind **stages** until you grant them.

A stage is an id you choose, like `mypack:iron_age`. The `/chapters` commands, KubeJS, and the FTB Quests Stage fields all use that same id.

The jar ships **no** stages. You write them.

**Guide, recipes, and troubleshooting: [documentation](https://gabinfqt.github.io/chapters/)**

| Minecraft | NeoForge | Java | File |
| --- | --- | --- | --- |
| **1.21.1** | 21.1.166 or later | 21 | `chapters-3.0+mc1.21.1.jar` |
| **26.1.2** | 26.1.2.84 or later | 25 | `chapters-3.0+mc26.1.2.jar` |

Both have the same version number and the same features, except [what needs a mod that Minecraft 26 does not have](https://gabinfqt.github.io/chapters/Minecraft-versions). Up to 3.0, Chapters was **1.x** on Minecraft 1.21 and **2.x** on Minecraft 26.

## What you can lock

- **Items.** Hidden in JEI, EMI and REI, no ground pickup, dropped from the inventory (about once a second), no use, no wearing, no crafting: on the vanilla grid and stations, in the terminals of Applied Energistics 2, or in the machines of Mekanism and Create.
- **Fluids.** The player cannot place them or move them with buckets and tanks. JEI, EMI and REI hide them.
- **One recipe.** That recipe id will not craft in any of these places, and JEI, EMI and REI hide it. `recipe:@create` and `recipe_type:` lock a whole mod or type. The output item stays free unless you also lock the item.
- **Dimensions.** Travel is cancelled (portals, `/tp`). Players already inside are sent back to the Overworld.
- **Entities.** The player cannot hurt them or right click them, and they do not spawn next to a player without the stage.
- **Blocks.** The player cannot place, break, or use them. Their items are a separate line.
- **Screens.** A container screen does not open, whatever opens it. This closes a machine of any mod.
- **Structures.** Nothing inside is broken, placed, or opened. Players can still walk in, unless `preventEnter` keeps them out.
- **Enchantments.** Not in the enchanting table, not added on an anvil, and a book or an item that carries one is locked.
- **Trades.** Villagers, wandering traders and piglins do not offer a locked item, or ask for one.
- **Machines.** A furnace, a machine of Mekanism or Create, the autocrafting of AE2, and the machines of other mods that ask the game for their recipe refuse a locked one for the player who placed them.
- **Loot.** `preventLoot` takes a locked item out of chests, mob drops, and fishing, and `lootReplacement` gives something else. Off by default. Loot tables can also ask for a stage.
- **A whole mod.** `@create` locks that mod's items, fluids, and Mekanism chemicals. It does not lock dimensions, entities, blocks, screens, structures, or enchantments. `mod:@create` locks everything the mod has.
- **Mekanism chemicals**, when Mekanism is installed. The player cannot move them by hand. JEI and EMI hide them. This exists on Minecraft 1.21.1 only.

A quest, a script or a command grants a stage. Without any of them, `grantedBy` gives it for an advancement, a kill, a dimension or an item, and `global` gives it to the whole server.

You can soften a lock (keep it visible in JEI, EMI and REI, or let the player hold the item). See [Restriction flags](https://gabinfqt.github.io/chapters/Restriction-flags). Most packs should leave the defaults: fully locked until the stage is granted.

The server and every client need the same version of Chapters.

Chapters runs on its own. KubeJS is how the example below is written. A [datapack](https://gabinfqt.github.io/chapters/Stages-datapack) works if you do not want scripts, and you can [build it with commands](https://gabinfqt.github.io/chapters/Stages-in-game) from the items in your hand. JEI, EMI, REI, FTB Quests, FTB Teams, Mekanism, Create, AE2, Curios, and Accessories are optional: see the [versions that work](https://gabinfqt.github.io/chapters/Limits#versions-of-other-mods).

## Example

Install KubeJS. Put this in `kubejs/server_scripts/stages.js`:

```js
ChaptersEvents.defineStage('mypack:iron_age', [
  'mod:@create',
  'dimension:minecraft:the_nether'
])
```

Run `/reload` (or `/chapters reload`, which is the same thing). It re-reads datapack JSON and runs the server scripts again. Do not wrap `defineStage` in `ServerEvents.loaded`: KubeJS fires that event only when the server starts, so an edit would wait for a restart.

```
/chapters check Steve mypack:iron_age
/chapters add Steve mypack:iron_age
```

Nothing from Create, and no Nether, until that stage is granted.

With **FTB Quests**, add a Stage Reward and type `mypack:iron_age`. No extra plugin. With **FTB Teams**, the whole party gets the stage. Details: [FTB](https://gabinfqt.github.io/chapters/FTB-integration).

Copy-paste recipes: [Examples](https://gabinfqt.github.io/chapters/Examples). Sample scripts in this repo: [`examples/kubejs`](examples/kubejs/).

## What stays possible

- The machines of Mekanism and Create and the autocrafting of AE2 refuse a locked recipe for whoever placed them. So do the machines of other mods that ask the game for their recipe. Those with a list of their own can still craft it: `/chapters problems` lists the recipe types concerned. Lock the item as well when those must stay closed.
- Pipes and other automation can still move locked fluids and chemicals. A player clicking a tank is blocked.
- Mekanism chemicals need Mekanism, and they exist on Minecraft 1.21.1 only. On Minecraft 26 Chapters ignores them.

Full list: [Limits](https://gabinfqt.github.io/chapters/Limits).

## Commands

| Command | What it does |
| --- | --- |
| `/chapters add <players> <stage>` | Grants the stage. `@a` works, and so does the name or UUID of a player who is away: it is then added at their next login, or at once to their FTB team. Fails if every player already has it |
| `/chapters remove <players> <stage>` | Revokes it, for the same players. Fails if no player has it |
| `/chapters why` | Why the item in your hand is locked. Also `why item <id> [player]`, and `fluid`, `chemical`, `recipe`, `dimension`, `entity`, `block`, `screen` |
| `/chapters problems` | What is wrong with the stages: broken files, wrong ids, locks that do not work. Click to copy |
| `/chapters list` | Every stage, and how many online players have it |
| `/chapters list <player>` | Stages that player has |
| `/chapters info <stage>` | Where the stage comes from, what it requires, how much it locks, and who has it online |
| `/chapters check <player> <stage>` | `true` or `false` |
| `/chapters stage …` | Builds a stage in the game and writes its file. See [Build a stage in the game](https://gabinfqt.github.io/chapters/Stages-in-game) |
| `/chapters import <mod>` | Writes the stages of Stagelock, History Stages or ProgressiveStages as stage files. See [Coming from another stage mod](https://gabinfqt.github.io/chapters/Coming-from-other-stage-mods) |
| `/chapters reload` | Re-reads datapack JSON and server scripts (same as `/reload`), then reports broken files and problems |

## Wiki

| Page | Use it when |
| --- | --- |
| [Home](https://gabinfqt.github.io/chapters/) | You are wiring Chapters into a pack |
| [Examples](https://gabinfqt.github.io/chapters/Examples) | You want a script for one case |
| [KubeJS](https://gabinfqt.github.io/chapters/KubeJS) | You need a prefix or a method |
| [Restriction flags](https://gabinfqt.github.io/chapters/Restriction-flags) | You want to soften a lock |
| [FTB](https://gabinfqt.github.io/chapters/FTB-integration) | You use Quests or Teams |
| [Limits](https://gabinfqt.github.io/chapters/Limits) | You need to know what is still unguarded |
| [Datapack](https://gabinfqt.github.io/chapters/Stages-datapack) | You do not want KubeJS |
| [Build a stage in the game](https://gabinfqt.github.io/chapters/Stages-in-game) | You want to build a stage from what you hold or look at |
| [Coming from another stage mod](https://gabinfqt.github.io/chapters/Coming-from-other-stage-mods) | Your pack used one |
| [Performance](https://gabinfqt.github.io/chapters/Performance) | You want to know what Chapters costs on a large pack |
| [Troubleshooting](https://gabinfqt.github.io/chapters/Troubleshooting) | A lock does not do what you expected |
| [For mod developers](https://gabinfqt.github.io/chapters/For-mod-developers) | Your mod grants stages, or reacts to them |
| [Minecraft 1.21 and 26](https://gabinfqt.github.io/chapters/Minecraft-versions) | You want to know what is different on Minecraft 26 |

## For mod developers

Depend on the jar from Modrinth Maven (`https://api.modrinth.com/maven`): `maven.modrinth:chapters:<version>`, where the version names the Minecraft too: `3.0+mc1.21.1`. From 1.10, GitHub Packages has it with its sources and Javadoc: `com.gabinx.chapters:chapters:<version>`.

`ChaptersAPI` grants stages and tells what is locked for a player. `StageEvent` on the NeoForge event bus tells when a player gains or loses a stage. Only the `com.gabinx.chapters.api` packages are stable. Details: [For mod developers](https://gabinfqt.github.io/chapters/For-mod-developers).

## For contributors

`./gradlew build` makes the jar of each Minecraft, from one source tree. How to run the tests, the rules for mixins and tests, and how a release is made: [CONTRIBUTING.md](CONTRIBUTING.md).

## License

MIT. See [LICENSE](LICENSE).
