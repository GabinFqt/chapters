# Datapack stages

Use this when the pack should not depend on KubeJS. The stage ids, the prefixes, and the flags are the same as [[KubeJS]]. A KubeJS `defineStage` with the **same id** replaces the JSON. It does not merge.

Most packs should use KubeJS. Start on [[Home]] if you can ship scripts.

## Where the file goes

```
data/<namespace>/chapters/stages/<name>.json
```

The stage id is `<namespace>:<name>`.

`data/mypack/chapters/stages/iron_age.json` is the stage `mypack:iron_age`.

Put the folder in the world's datapacks, enable it, then `/reload`. `/chapters reload` runs that same resource reload, so it picks up JSON edits too. It then says how many stages and problems it found, and names each broken file. A pack the world has never enabled still needs to be turned on first.

## The same example as the wiki home

This is the datapack form of the KubeJS iron-age stage: all of Create, and the Nether.

`data/mypack/chapters/stages/iron_age.json`

```json
{
  "items": ["@create"],
  "dimensions": ["minecraft:the_nether"]
}
```

`@create` inside `items` also locks that mod's fluids and, on 1.21, its Mekanism chemicals. Dimensions are only locked by `dimensions`. Check and grant:

```
/chapters check Steve mypack:iron_age
/chapters add Steve mypack:iron_age
```

Until then, Create content is fully locked and the Nether cannot be entered. Same player-facing result as the script on [[Home]].

## Keys

Omit any key you do not use.

| Key | What you put in it |
| --- | --- |
| `name` | What players read for this stage: a text, a translation key, or a text component. See [below](#a-name-for-players) |
| `hidden` | `true`: players are never told which stage they need |
| `items` | Item ids (`minecraft:diamond`), item tags (`#minecraft:swords`), or a mod (`@create`). `@` also locks that mod's fluids and Mekanism chemicals |
| `fluids` | Fluid ids, `#` fluid tags, or `@` for every fluid from a mod |
| `chemicals` | Mekanism chemical ids, tags, or `@mod`. On **1.21**, indexed when Mekanism is installed. On **26**, accepted and ignored |
| `recipes` | Recipe ids (`minecraft:diamond_pickaxe`). No `#` and no `@`. Vanilla grid, vanilla stations and JEI. See [[Limits]] |
| `dimensions` | Dimension ids (`minecraft:the_nether`), `#` dimension tags, or `@` for every loaded dimension from a mod |
| `namespaces` | Mod ids. Same as writing `@mod` under items: items, fluids, and chemicals |
| `fluid_namespaces` | Extra mod ids, fluids only |
| `chemical_namespaces` | Extra mod ids, chemicals only |
| `restrictions` | Stage-wide flags. All `true` if you omit it. See [[Restriction-flags]] |

### Prefixes

| You write | Meaning |
| --- | --- |
| `minecraft:iron_ingot` | That id |
| `#minecraft:swords` | The tag, in whichever list you put it in |
| `@create` | Everything from that mod for that list. In `items`, fluids and chemicals too |

### One entry with different flags

```json
{
  "restrictions": {
    "hideInViewers": false
  },
  "items": [
    "minecraft:diamond",
    { "id": "minecraft:emerald", "dropFromInventory": false }
  ]
}
```

Both stay visible in JEI. Diamond is fully locked otherwise. Emerald is visible, stays in the inventory, and still cannot be picked up or crafted on the vanilla grid. Flag rules: [[Restriction-flags]].

## A name for players

When a lock refuses something, the player reads which stage is needed: `You cannot use this item yet: Iron Pickaxe (needs Iron Age)`. The tooltip of a locked item says it too, and Jade for a block.

```json
{
  "name": "The Age of Iron",
  "items": ["#minecraft:swords"]
}
```

- `"name": "The Age of Iron"` is shown as it is. If it is a translation key of a resource pack, players read the translation.
- `"name": {"text": "Iron", "color": "gold"}` is a text component.
- Without `name`, the key `chapters.stage.<namespace>.<path>` is used if a resource pack has it, such as `chapters.stage.mypack.iron_age`. Otherwise the id in plain words: `mypack:iron_age` is `Iron Age`.
- `"hidden": true` keeps the stage secret: the message has no name, and the tooltip only says `Locked`.

With KubeJS, write them with the flags: `ChaptersEvents.defineStage('mypack:iron_age', [...], { name: 'The Age of Iron' })`.

To turn names off for the whole pack, see [[Troubleshooting]].

## Completion in your editor

The repository has a [JSON schema](https://github.com/GabinFqt/chapters/blob/main/schema/chapters-stage.schema.json) of these files. An editor that knows it completes the keys, explains them, and underlines a mistake before the game starts.

VS Code, in `.vscode/settings.json` of the pack:

```json
{
  "json.schemas": [
    {
      "fileMatch": ["**/chapters/stages/*.json", "**/chapters/stages/**/*.json"],
      "url": "https://raw.githubusercontent.com/GabinFqt/chapters/main/schema/chapters-stage.schema.json"
    }
  ]
}
```

IntelliJ: Settings, Languages & Frameworks, Schemas and DTDs, JSON Schema Mappings, with the same address and the folder `chapters/stages`.

You can also name it in one file, with `"$schema"` and that address. Chapters ignores this key.

## Mistakes in the log

Every start and every `/reload` checks the stages and writes what it found in `logs/latest.log`. `/chapters problems` shows the same in chat:

- A file that is not valid JSON or not an object, or a key that should be a list and is not, is skipped as a whole. The other files still load. The line starts with `Skipped stage file` and names the file and the key. On a `/reload`, a stage that was already loaded keeps its previous definition until the file is fixed, so a typo does not open its locks. At a server start there is nothing to keep: the stage is missing and what it locks is open. Every operator is then told in chat at login, once, with the name of the file. To refuse to start instead, see [[Troubleshooting]].
- Everything else is listed once, stage by stage, under `Stage definitions: N problems`: an entry that is not a valid id, an item, fluid, recipe or dimension that does not exist, an empty tag, an `@mod` that matches nothing, a flag that is not `true` or `false`, a key that Chapters does not know, such as `hideInJEI`. The rest of the stage still locks.

To leave a note in a file, start the key with `_`, as in `"_comment"`: those keys are not listed.

An id from a mod that is not installed is listed too. You can ignore it. Chemical ids are only checked for their spelling. The list stops at 5 problems per stage and 20 stages.

## Same id in two files

If several stages list the same item, fluid, recipe, or dimension:

- Owning **any one** of them unlocks it completely.
- While the player has none, a behaviour is blocked if **any** listing has that flag on.

A second pack cannot soften the first by listing the same id with flags set to `false`. That listing is another unlock. Use your own stage ids, and leave an id out when you do not want to gate it.

Inside a **single** file, an explicit id overrides the flags that a tag or `@mod` in that same file expanded onto it.

## A wider file

```json
{
  "items": [
    "minecraft:netherite_ingot",
    "#minecraft:swords"
  ],
  "fluids": ["minecraft:lava"],
  "recipes": ["minecraft:diamond_pickaxe"],
  "dimensions": ["minecraft:the_nether", "minecraft:the_end"]
}
```

Add `"chemicals": ["mekanism:hydrogen"]` on 1.21 when you want it. Safe to leave in on 26: it indexes nothing there.

## Copy-paste pack

A `pack.mcmeta` plus several stages, including a flags example:

- [on `main` (1.21)](https://github.com/GabinFqt/chapters/tree/main/examples/datapack/tutorial)
- [on `26`](https://github.com/GabinFqt/chapters/tree/26/examples/datapack/tutorial)

Copy the `tutorial` folder into `saves/<world>/datapacks/`, enable it, `/reload`.

Stage ids from that pack include `tutorial:intro_nether`, `tutorial:intro_dims`, `tutorial:tier_early`, `tutorial:tier_mid`, `tutorial:tier_late`, `tutorial:fluides_base`, `tutorial:recipe_pickaxe`, and `tutorial:granular_emerald`.
