# Datapack stages

Use this when the pack should not depend on KubeJS. The stage ids, the prefixes, and the flags are the same as [[KubeJS]]. A KubeJS `defineStage` with the **same id** replaces the JSON. It does not merge, and `/chapters problems` names the stage.

Most packs should use KubeJS. Start on [[Home]] if you can ship scripts. To write these files from inside the game, see [[Stages-in-game]].

## Where the file goes

```
data/<namespace>/chapters/stages/<name>.json
```

The stage id is `<namespace>:<name>`. Use the name of your pack as the namespace. An id written without one, in a script, a quest or `requires`, means `minecraft:<name>`: `/chapters problems` and the log then give the id that is really used.

`data/mypack/chapters/stages/iron_age.json` is the stage `mypack:iron_age`.

Put the folder in the world's datapacks, enable it, then `/reload`. `/chapters reload` runs that same resource reload, so it picks up JSON edits too. It then says how many stages and problems it found, and names each broken file. A pack the world has never enabled still needs to be turned on first.

## The same example as the wiki home

This is the datapack form of the KubeJS iron-age stage: all of Create, and the Nether.

`data/mypack/chapters/stages/iron_age.json`

```json
{
  "mods": ["create"],
  "dimensions": ["minecraft:the_nether"]
}
```

`mods` locks everything of a mod, whatever its kind. `"@create"` inside `items` is less: the items, the fluids and the Mekanism chemicals of that mod. Check and grant:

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
| `mods` | Mod ids. Everything of these mods, of every kind in this table. A `!` in the list of a kind leaves something out. Same as `mod:@create` in a script. From 1.10 |
| `fluids` | Fluid ids, `#` fluid tags, or `@` for every fluid from a mod |
| `chemicals` | Mekanism chemical ids, tags, or `@mod`. Accepted and ignored when Mekanism is not installed |
| `recipes` | Recipe ids (`minecraft:diamond_pickaxe`), or `@` for every recipe id of a mod: the crafting grid, the vanilla stations, the terminals and the autocrafting of AE2, the machines of Mekanism and Create, and the recipe viewers. See [[Limits]] |
| `recipe_types` | Recipe types (`minecraft:smelting`, `create:crushing`): every recipe of that type, whatever mod adds it |
| `dimensions` | Dimension ids (`minecraft:the_nether`), `#` dimension tags, or `@` for every loaded dimension from a mod |
| `entities` | Entity types (`minecraft:villager`), `#` entity tags (`#minecraft:raiders`), or `@` for every entity of a mod. From 1.10. See [[Restriction-flags]] |
| `blocks` | Block ids (`minecraft:anvil`), `#` block tags, or `@` for every block of a mod: no placing, breaking or clicking them. Their items stay free. See [[Limits]] |
| `screens` | Menu type ids (`minecraft:anvil`, `mekanism:enrichment_chamber`), or `@` for every container screen of a mod. See [[Limits]] |
| `structures` | Structure ids (`minecraft:desert_pyramid`), `#` structure tags (`#minecraft:village`), or `@` for every structure of a mod: nothing inside is broken, placed, clicked or opened. See [[Limits]] |
| `enchantments` | Enchantment ids (`minecraft:mending`), `#` enchantment tags (`#minecraft:curse`), or `@` for every enchantment of a mod: not in the enchanting table, not added on an anvil, and what carries one is a locked item. From 1.10. See [[Limits]] |
| `namespaces` | Mod ids. Same as writing `@mod` under items: items, fluids, and chemicals |
| `fluid_namespaces` | Extra mod ids, fluids only |
| `chemical_namespaces` | Extra mod ids, chemicals only |
| `requires` | Stage ids a player must have before this stage can be given. See [below](#a-stage-that-requires-others) |
| `grantedBy` | What gives the stage: an advancement, a kill, a dimension or an item. See [below](#a-stage-that-the-game-gives) |
| `global` | `true`: the stage belongs to the whole server. See [below](#a-stage-for-the-whole-server) |
| `restrictions` | Stage-wide flags. All `true` if you omit it, except `preventLoot` and `preventEnter`. Also `lootReplacement`, for the item that loot gives in place of the locked ones. See [[Restriction-flags]] |

### Prefixes

| You write | Meaning |
| --- | --- |
| `minecraft:iron_ingot` | That id |
| `#minecraft:swords` | The tag, in whichever list you put it in |
| `@create` | Everything from that mod for that list. In `items`, fluids and chemicals too |
| `!create:wrench` | Not this one. Works with `!#tag` and `!@mod` too. See [below](#leave-something-out) |

### Leave something out

`!` takes content out of the `#` and `@` entries of the **same list** in the **same stage**. The order does not matter.

```json
{
  "items": ["@create", "!create:wrench", "!#create:casings"]
}
```

- It does not touch an id you list by itself: `["create:wrench", "!create:wrench"]` still locks the wrench, and the log says so.
- It does not touch other stages. If another one lists the wrench, the wrench is locked there.
- `"@create"` in `items` also locks fluids and chemicals. To leave a fluid out, write `"!create:honey"` in `fluids`.
- With `"mods": ["create"]`, write the exclusion in the list of its kind: `"!create:wrench"` in `items`, `"!@create"` in `entities` for all its entities.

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

Both stay visible in JEI, EMI and REI. Diamond is fully locked otherwise. Emerald is visible, stays in the inventory, and still cannot be picked up or crafted on the vanilla grid. Flag rules: [[Restriction-flags]].

### Some stacks of an item

From 1.10. Add `components` or `predicates` to an entry, and it locks only the stacks that match: one potion, one enchanted book. Other stacks of the item stay free.

```json
{
  "items": [
    {
      "id": "minecraft:potion",
      "components": { "minecraft:potion_contents": { "potion": "minecraft:strength" } }
    },
    {
      "id": "minecraft:enchanted_book",
      "predicates": { "minecraft:stored_enchantments": [{ "enchantments": "minecraft:mending" }] }
    }
  ]
}
```

Both are written as in the item predicate of a vanilla advancement or loot table. `components` asks for exactly that value. `predicates` asks for a part of it, such as one enchantment at any level. With both, a stack must match both. The `id` can be a `#tag` or an `@mod`.

An entry without them, in any stage, still locks the whole item. JEI, EMI and REI hide these stacks only: see [[Limits]].

### Several stages together

From 1.10. Normally **any one** stage that lists an item unlocks it. With `withStages`, this stage unlocks the item only next to the stages you name:

```json
{
  "items": [{ "id": "minecraft:beacon", "withStages": ["mypack:nether", "mypack:ocean"] }]
}
```

In the file `mypack:sky`, this means that the player needs `sky`, `nether` **and** `ocean`. `nether` and `ocean` do not have to list the beacon. If another stage lists it without `withStages`, that stage alone still unlocks it. Works in every list.

## A stage that requires others

From 1.10.

```json
{
  "requires": ["mypack:stone_age"],
  "items": ["#c:ingots/iron"]
}
```

While the player lacks one of these stages, this one is **refused**: `/chapters add`, a script, an FTB Quests reward and another mod get "no", and the log names what is missing. It is not kept for later, so give it again once the player has the others. Only a stage that [the game gives](#a-stage-that-the-game-gives) waits.

- With FTB Teams, the stages of the team count.
- The rule is only read when a stage is given. A player who loses `stone_age` later keeps this stage, and so do players who had it before you wrote the rule. A player who joins a party brings all their stages.
- An FTB Quests Stage Reward set as a **team** reward follows the rule too: Chapters takes the stage out of the team again at once. The quest reward itself is spent, so make the quest depend on the one that gives `stone_age`.

## A stage that the game gives

From 1.10. With `grantedBy`, a player gets the stage without a quest, a script or a command:

```json
{
  "grantedBy": {
    "advancements": ["minecraft:nether/summon_wither"],
    "kills": ["minecraft:wither", "#c:bosses"],
    "dimensions": ["minecraft:the_end"],
    "items": ["minecraft:nether_star"]
  },
  "items": ["minecraft:beacon"]
}
```

**Any one** of them is enough. Leave out the lists that you do not need.

| List | The player gets the stage when |
| --- | --- |
| `advancements` | They finish one of these advancements, also one without a picture. Ids only |
| `kills` | They kill one of these entities. The game decides who did it, as in the death message: arrows, pets, and a push off a cliff count. Machines do not |
| `dimensions` | They enter one of these dimensions |
| `items` | One of these items comes into their inventory: crafted, picked up, out of a chest, given |

The last three also take `#tags` and `@mod`.

- **Several things at once, or ten of something**: write an advancement with these criteria, and name it in `advancements`. It needs no `display`.
- **With FTB Teams** the whole party gets the stage, as with a Stage Reward.
- **`requires` is respected, and nothing is lost.** When the player lacks a required stage, this one waits, also through a restart. They get it as soon as they have the last of the stages that it requires.
- **For players who are ahead.** An advancement that a player already has, the dimension they are in and the items they hold count at their next login, or at once after a `/reload`. What they killed or visited before does not.
- **After `/chapters remove`**, a new kill, another visit or the advancement done again gives the stage back. An item, and what counts at a login, gives a stage once for each player: the stage does not come back because the item is still in a pocket.
- A stage that locks the item, mob or dimension that gives it can never be earned that way. `/chapters problems` says so.

`/chapters info <stage>` shows what gives a stage, and so does `/chapters why` to operators.

## A stage for the whole server

From 1.10.

```json
{
  "global": true,
  "grantedBy": { "kills": ["minecraft:ender_dragon"] },
  "dimensions": ["minecraft:the_end"]
}
```

The server owns this stage. Once somebody gets it, by `grantedBy`, a quest, a script or a command, **every** player and team has it, and so has whoever joins later. It is stored with the world, in `<world>/data/chapters_server_stages.dat`.

- `/chapters add @server <stage>` gives it without a player, `remove @server` takes it away, and `list @server` shows them. `/chapters add Steve <stage>` does the same as `@server` for such a stage. Removing it from one player removes it for everybody.
- Its `requires` counts the stages of the player who brings it. With `@server`, only stages of the server count.
- Making a stage `global` later: the players who have it keep it, and the server gets it when it is given again. Taking `global` out later: the server keeps a stage that it had, until `remove @server`.

## A stage in a loot table

From 1.10. The condition `chapters:has_stage` is true when the player who caused the loot has the stage, alone or through their team. It works in every loot table, and in every place that takes a loot condition:

```json
{
  "rolls": 1,
  "conditions": [{ "condition": "chapters:has_stage", "stage": "mypack:iron_age" }],
  "entries": [{ "type": "minecraft:item", "name": "minecraft:iron_ingot" }]
}
```

- The player is the one who opened the chest, killed the mob, fished, or broke the block. Without a player, or for a machine that acts as one, it is **false**.
- It asks about the stage, not about a lock. A player in creative needs the stage too.
- For the reverse, put it in `minecraft:inverted`. For several stages, in `minecraft:all_of` or `minecraft:any_of`.
- In an advancement, put it in the `player` of a criterion: `"conditions": { "player": [{ "condition": "chapters:has_stage", "stage": "mypack:iron_age" }] }`.
- A stage that nobody defined is reported in the log and by `/chapters problems`, the first time a player without it meets the condition.

To take locked items out of all loot instead of editing tables, see `preventLoot` in [[Restriction-flags]].

## A name for players

When a lock refuses something, the player reads which stage is needed: `You cannot use this item yet: Iron Pickaxe (needs Iron Age)`. The tooltip of a locked item says it too, and Jade for a block. Stages that only work together are named together: `(needs Nether and Ocean)`.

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

You can also name it in one file, with `"$schema"` and that address. Chapters ignores this key. The files that `/chapters stage` and `/chapters import` write have it.

## Mistakes in the log

Every start and every `/reload` checks the stages and writes what it found in `logs/latest.log`. `/chapters problems` shows the same in chat:

- A file that is not valid JSON or not an object, or a key that should be a list and is not, is skipped as a whole. The other files still load. The line starts with `Skipped stage file` and names the file and the key. The stage keeps the last definition that worked in this world until the file is fixed, on a `/reload` and after a restart, so a typo does not open its locks. The world remembers it in `<world>/data/chapters_known_stages.dat`. A file that never worked in this world, as on the first start of a new one, has nothing to keep: the stage is missing and what it locks is open. Operators are told in chat with the name of the file: once when the stage keeps its definition, and at every login while its locks are open. To refuse to start instead, see [[Troubleshooting]].
- Everything else is listed once, stage by stage, under `Stage definitions: N problems`: an entry that is not a valid id, an item, fluid, recipe, dimension, entity, block, screen or enchantment that does not exist, an empty tag, an `@mod` that matches nothing, a flag that is not `true` or `false`, a `requires` or `withStages` that names an unknown stage or goes round in a circle, content that two stages list with different flags, a `!` with nothing to take it out of, a stage id without a namespace, a `lootReplacement` that is no item, components that cannot be read, a key that Chapters does not know, such as `hideInJEI`. The rest of the stage still locks.

To leave a note in a file, start the key with `_`, as in `"_comment"`: those keys are not listed.

An id from a mod that is not installed is listed too. You can ignore it. Chemical ids are only checked for their spelling. The list stops at 5 problems per stage and 20 stages.

## Same id in two files

If several stages list the same item, fluid, recipe, dimension, entity, block, screen, structure, or enchantment:

- Owning **any one** of them unlocks it completely, unless an entry says `withStages`.
- While the player has none, a behaviour is blocked if **any** listing has that flag on.

A second pack cannot soften the first by listing the same id with flags set to `false`. That listing is another unlock. Use your own stage ids, and leave an id out when you do not want to gate it.

Inside a **single** file, an explicit id overrides the flags and the `withStages` that a tag or `@mod` in that same file expanded onto it.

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

Add `"chemicals": ["mekanism:hydrogen"]` when you want it. It is safe in a pack without Mekanism: it locks nothing there.

## Copy-paste pack

A `pack.mcmeta` plus several stages, including a flags example:

- [on `main` (1.21)](https://github.com/GabinFqt/chapters/tree/main/examples/datapack/tutorial)
- [on `26`](https://github.com/GabinFqt/chapters/tree/26/examples/datapack/tutorial)

Copy the `tutorial` folder into `saves/<world>/datapacks/`, enable it, `/reload`.

Stage ids from that pack include `tutorial:intro_nether`, `tutorial:intro_dims`, `tutorial:tier_early`, `tutorial:tier_mid`, `tutorial:tier_late`, `tutorial:fluides_base`, `tutorial:recipe_pickaxe`, and `tutorial:granular_emerald`.
