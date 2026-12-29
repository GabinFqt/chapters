# KubeJS

KubeJS is the way to define stages. Install **KubeJS** next to **Chapters**. The script API shows up when both mods load.

A datapack works if you cannot ship scripts: [[Stages-datapack]]. A KubeJS `defineStage` with the **same id** as a datapack file **replaces** that file. It does not merge entries, and `/chapters problems` names the stage. Prefer one source per stage id.

Flag meanings: [[Restriction-flags]]. FTB Teams storage: [[FTB-integration]].

---

## Define

Put this in `kubejs/server_scripts/`, outside any event.

```js
ChaptersEvents.defineStage('mypack:iron_age', [
  'minecraft:netherite_ingot',
  '#minecraft:swords',
  '@create',
  'fluid:minecraft:lava',
  'recipe:minecraft:diamond_pickaxe',
  'dimension:minecraft:the_nether'
])
```

Reload with `/reload`, `/chapters reload`, or `/kubejs reload server-scripts`. Each one runs the script again, so an edited stage changes and a deleted stage goes away.

If a script fails, the stages that no script defines any more keep the last definition that worked in this world, on a reload and after a restart, until all scripts load again. The world remembers them in `<world>/data/chapters_known_stages.dat`. A script that never worked in this world has nothing to keep, so its locks are open. The log, the chat of the operators and `/chapters problems` name the error. To refuse to start instead, see [[Troubleshooting]].

`defineStage` also works inside `ServerEvents.loaded`, but KubeJS fires that event **once, when the server starts**. No reload command runs it again, so edits and deletions there wait for a restart.

Several `defineStage` calls in the same load are applied together.

**Order.** Some rules look at the first stage, such as [`lootReplacement`](Restriction-flags#something-else-instead). The order is: the stage files, by the name of the file and then by namespace, then the stages of the scripts in the order in which they are defined, then those of other mods. A script that replaces a file takes the place of that file. KubeJS runs its scripts by their `priority`, then by name.

### `ChaptersEvents.defineStage(stageId, entries, restrictions)`

| Argument | Meaning |
| --- | --- |
| `stageId` | `'mypack:iron_age'`. Without a namespace, `'iron_age'` becomes `'minecraft:iron_age'`, and `/chapters problems` says so |
| `entries` | Strings, or objects `{ id: '…', hideInViewers: false }` |
| `restrictions` | Optional defaults for the whole stage, such as `{ hideInViewers: false }`. Also `requires`, `grantedBy` and `global`, and `name` and `hidden`, for what players read: see [[Stages-datapack]] |

`restrictions` can be omitted. Missing flags stay at their default, which is `true` (fully locked) for all but `preventLoot` and `preventEnter`. `lootReplacement: 'minecraft:coal'` goes there too, or on one entry.

### Prefixes

| You write | Meaning |
| --- | --- |
| `'minecraft:diamond'` | One item |
| `'#minecraft:swords'` | Item tag |
| `'@create'` | Every item from that mod, plus its fluids and Mekanism chemicals |
| `'mod:@create'` | Everything of that mod, of every kind below, dimensions, structures and the kinds that other mods add included |
| `'fluid:minecraft:lava'` | One fluid |
| `'fluid:#minecraft:water'` | Fluid tag |
| `'fluid:@create'` | Fluids from that mod only |
| `'chemical:mekanism:hydrogen'` | One Mekanism chemical, when Mekanism is installed. Without it the line is accepted and locks nothing |
| `'chemical:#mekanism:dirty'` | Chemical tag |
| `'chemical:@mekanism'` | Chemicals from that mod only |
| `'recipe:minecraft:diamond_pickaxe'` | That recipe id: the crafting grid, the vanilla stations, the terminals and the autocrafting of AE2, the machines of Mekanism and Create, and the recipe viewers. The output item stays free unless you also lock the item |
| `'recipe:@create'` | Every recipe id of that mod |
| `'recipe_type:minecraft:smelting'` | Every recipe of that type |
| `'dimension:minecraft:the_nether'` | One dimension |
| `'dimension:#namespace:tag'` | Dimension tag |
| `'dimension:@modid'` | Every loaded dimension from that namespace |
| `'entity:minecraft:villager'` | One entity type: no attack, no right click, no spawn. From 1.10 |
| `'entity:#minecraft:raiders'`, `'entity:@modid'` | Entity tag, or every entity of a mod |
| `'block:minecraft:anvil'` | One block: no placing, breaking or clicking it. Its item stays free |
| `'block:#namespace:tag'`, `'block:@modid'` | Block tag, or every block of a mod |
| `'screen:minecraft:anvil'` | One container screen, by the id of its menu type |
| `'screen:@modid'` | Every container screen of a mod |
| `'structure:minecraft:desert_pyramid'` | One structure: nothing inside is broken, placed, clicked or opened. Players can walk in, unless `preventEnter` is on. From 1.10 |
| `'structure:#minecraft:village'`, `'structure:@modid'` | Structure tag, or every structure of a mod |
| `'enchantment:minecraft:mending'` | One enchantment: not in the enchanting table, not added on an anvil, and what carries it is a locked item. From 1.10 |
| `'enchantment:#minecraft:curse'`, `'enchantment:@modid'` | Enchantment tag, or every enchantment of a mod |
| `'!create:wrench'`, `'fluid:!create:honey'` | Not this one. Takes it out of the `#` and `@` lines of the same kind in this stage |

An item `'@mod'` line does **not** lock dimensions, entities, blocks, screens, structures, or enchantments. `'mod:@mod'` does. To leave something out of it, write an exclusion of its kind, such as `'entity:!create:super_glue'`.

Object form, when one entry needs different flags:

```js
{ id: 'minecraft:raw_copper', preventPickup: false }
```

`item` is accepted as an alias of `id`. The object starts from the stage `restrictions`, then applies the keys you set.

### Rules between stages, and item components

From 1.10. The same keys as in a stage file, explained in [[Stages-datapack]]:

```js
ChaptersEvents.defineStage('mypack:sky', [
  '@create', '!create:wrench',
  { id: 'minecraft:beacon', withStages: ['mypack:nether', 'mypack:ocean'] },
  { id: 'minecraft:potion', components: { 'minecraft:potion_contents': { potion: 'minecraft:strength' } } }
], { requires: ['mypack:nether'] })
```

- `requires`: the stage is refused until the player has these. `add` then returns `false`.
- `withStages`: this stage unlocks the entry only next to these.
- `components` and `predicates`: only these stacks of the item are locked.

### A stage that the game gives, and one for the whole server

From 1.10. Also with the keys of a stage file:

```js
ChaptersEvents.defineStage('mypack:after_the_dragon', ['minecraft:elytra'], {
  grantedBy: { kills: ['minecraft:ender_dragon'], advancements: ['mypack:secret'] },
  global: true
})
```

- `grantedBy`: any one of its `advancements`, `kills`, `dimensions` and `items` gives the stage.
- `global`: once somebody has it, everybody has it.

### Remove a runtime stage

```js
ChaptersEvents.clearStage('mypack:iron_age')
```

This drops the KubeJS definition. It does not take the stage away from players who already have it. Use `PlayerStages.of(player).remove(...)` for that.

---

## Grant, check, revoke

| Call | Use |
| --- | --- |
| `PlayerStages.of(player).has(stageId)` | `true` / `false` |
| `PlayerStages.of(player).get()` | Stage ids that player effectively has |
| `PlayerStages.of(player).add(stageId)` | Grant. `false` when nothing was added |
| `PlayerStages.of(player).missingFor(stageId)` | The stages it still `requires`. Empty when it can be granted |
| `PlayerStages.of(player).remove(stageId)` | Revoke |
| `PlayerStages.addToServer(server, stageId)` | Give a `global` stage without a player. `false` when nothing was added |
| `PlayerStages.removeFromServer(server, stageId)` | Take it away from everybody |
| `PlayerStages.ofServer()` | The stages that the server has |

```js
PlayerStages.of(player).add('mypack:iron_age')

if (PlayerStages.of(player).has('mypack:tier_mid')) {
  player.tell('Mid game is open.')
}
```

`player` is the one from your KubeJS event.

With **FTB Teams** and `syncWithFtbTeams` left on (the default), these calls read and write the **team**. The party shares the stage. With the config off, or without Teams, they use the per-player store. See [[FTB-integration]].

### Ask what is locked

| Call | Use |
| --- | --- |
| `PlayerStages.of(player).isLocked(content)` | `true` while the player's stages do not unlock it |
| `PlayerStages.of(player).unlockedBy(content)` | Stage ids of which **any one** unlocks it, or with `withStages`, those the player still lacks. Empty when it is not locked for the player |

`content` is one id, written as in `defineStage`: `'minecraft:diamond'`, `'fluid:minecraft:lava'`, `'recipe:minecraft:diamond_pickaxe'`, `'dimension:minecraft:the_nether'`. `chemical:`, `entity:`, `block:`, `screen:`, `structure:`, `enchantment:` and the prefixes that other mods add work too. Tags and `@mod` are not accepted. An unknown item or fluid is a script error. A lock on some stacks of an item does not count here.

A restriction flag can still allow some uses of locked content. See [[Restriction-flags]].

---

## React to a stage

```js
ChaptersEvents.stageAdded('mypack:iron_age', event => {
  event.player.tell('The iron age begins.')
})

ChaptersEvents.stageRemoved(event => {
  console.info(`${event.player.name.string} lost ${event.stage}`)
})
```

Leave the id out to hear about every stage. Register them outside any event, in `server_scripts`.

| In the event | Meaning |
| --- | --- |
| `event.player` | The player who gained or lost the stage |
| `event.stage` | The stage id |
| `event.fromTeam` | `true` when the stage belongs to the player's FTB Teams party. `false` for a stage of the server, which gives one event for each online player |

They fire after the change, whatever caused it: `/chapters`, a script, an FTB Quests reward, a party join. In a party, **each online member** gets one event. Nothing fires at login for stages the player already had.

To refuse a change before it happens, use the Java events in [[For-mod-developers]].

---

## Same item on two stages

If two `defineStage` calls list the same item, owning **either** stage unlocks it for every behaviour. While the player has neither, a behaviour stays blocked if **any** of those stages enables it.

Listing an item with every flag set to `false` still counts. Granting that stage unlocks the item for every other pack that locked it. Leave the id out if you only wanted a comment. Full rules: [[Restriction-flags]].

---

## Samples

- [on `main` (1.21)](https://github.com/GabinFqt/chapters/tree/main/examples/kubejs)
- [on `26`](https://github.com/GabinFqt/chapters/tree/26/examples/kubejs)

Recipes written out: [[Examples]].
