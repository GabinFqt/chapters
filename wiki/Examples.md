# Examples

Each block is one pack decision. Stage ids are yours: rename `mypack:` to your pack.

Grant a stage with `/chapters add <player> <stage>`, with `PlayerStages.of(player).add('…')`, or with an FTB Quests Stage Reward ([[FTB-integration]]). Or let the game give it, with `grantedBy`: see [the first dragon](#the-first-dragon-opens-the-end-for-everybody).

Scripts go in `kubejs/server_scripts/`. Write `defineStage` at the top of the script, as in these samples, so that `/reload` applies your edits. Do not wrap it in `ServerEvents.loaded`: KubeJS fires that only when the server starts. See [[KubeJS]].

Repo copies: [KubeJS on `main`](https://github.com/GabinFqt/chapters/tree/main/examples/kubejs) · [on `26`](https://github.com/GabinFqt/chapters/tree/26/examples/kubejs).

---

## One item

Lock netherite until the stage exists.

```js
ChaptersEvents.defineStage('mypack:netherite', ['minecraft:netherite_ingot'])
```

Until the player has `mypack:netherite`, the ingot is hidden in JEI, EMI and REI, cannot be picked up, is dropped from the inventory, and cannot be crafted.

```
/chapters add Steve mypack:netherite
```

---

## A whole mod

Lock Create, and keep the Nether closed, until the iron age.

```js
ChaptersEvents.defineStage('mypack:iron_age', [
  'mod:@create',
  'dimension:minecraft:the_nether'
])
```

`mod:@create` covers everything of that mod: items, fluids, recipes, blocks, entities, screens. To let players see and break the blocks of others, use `'@create'` instead, which covers its items and fluids (and Mekanism chemicals). Create machines can still craft other unlocked items: see [[Limits]].

---

## Three tiers

Three items, three stages. Owning the early stage does not open the later items.

```js
ChaptersEvents.defineStage('mypack:tier_early', ['minecraft:diamond'])
ChaptersEvents.defineStage('mypack:tier_mid', ['minecraft:emerald'])
ChaptersEvents.defineStage('mypack:tier_late', ['minecraft:golden_apple'])
```

With none of them, all three items are locked. With only `mypack:tier_early`, diamond works. Emerald and the golden apple stay locked.

If you list the **same** item on two stages, owning **either** stage unlocks it completely. See [[Restriction-flags]].

---

## A tag

```js
ChaptersEvents.defineStage('mypack:swords', ['#minecraft:swords'])
```

Every item in `#minecraft:swords` at the time the stage is loaded. `/chapters reload` picks up a datapack tag change. A tag added by a KubeJS script needs that script to reload first.

---

## A fluid

```js
ChaptersEvents.defineStage('mypack:no_lava', ['fluid:minecraft:lava'])
```

The player cannot place lava or move it with a bucket or a tank. JEI, EMI and REI hide it. A pipe can still move it ([[Limits]]).

Fluid only, without the mod's items: `'fluid:@create'`. The bare `'@create'` form locks items and fluids together.

---

## One recipe

```js
ChaptersEvents.defineStage('mypack:no_diamond_pick', [
  'recipe:minecraft:diamond_pickaxe'
])
```

That recipe id will not craft on the vanilla grid or a vanilla station, and JEI, EMI and REI hide it. A diamond pickaxe obtained another way still works. To lock the item too, add `'minecraft:diamond_pickaxe'` on this stage or another one.

The terminals of Applied Energistics 2 and the machines of Mekanism and Create refuse it too. Most of those of other mods do too, for the player who placed them. See [[Limits]].

---

## Dimensions

```js
ChaptersEvents.defineStage('mypack:late_dims', [
  'dimension:minecraft:the_nether',
  'dimension:minecraft:the_end'
])
```

Portals and `/tp` are cancelled. A player already inside is sent to the Overworld spawn on login, on respawn, and when the stage is removed. If the Overworld is locked too, they stay where they are (so two locked dimensions cannot bounce forever).

`'dimension:@aether'` locks every loaded dimension from that namespace. An item `@mod` line does not.

---

## Coal instead of diamonds

```js
ChaptersEvents.defineStage('mypack:deep_mining', [
  { id: 'minecraft:diamond', lootReplacement: 'minecraft:coal' }
])
```

Until the stage, a diamond in a chest, from a mob, on a fishing rod or in an ore is a piece of coal. Villagers do not offer diamond trades to that player either, because `preventTrade` is on by default. See [[Restriction-flags]].

---

## Nobody enters the ancient city

```js
ChaptersEvents.defineStage('mypack:deep_dark', [
  { id: 'structure:minecraft:ancient_city', preventEnter: true }
])
```

A player who walks into it is put back outside within a second. What happens after a login inside: [[Limits]].

---

## No villagers yet

```js
ChaptersEvents.defineStage('mypack:trade_age', [
  'entity:minecraft:villager',
  { id: 'entity:minecraft:creeper', preventAttack: false }
])
```

Villagers cannot be hurt or traded with, and those of a village are still there. Creepers do not spawn next to a player without the stage, and a player who meets one can still fight it. See [[Limits]].

---

## One machine

```js
ChaptersEvents.defineStage('mypack:ore_doubling', [
  'screen:mekanism:enrichment_chamber',
  'block:mekanism:enrichment_chamber'
])
```

The player cannot open the machine, place it or break it. The item stays free: add `'mekanism:enrichment_chamber'` to lock it too. `/chapters why screen` completes the ids of the screens. What a machine still does without the player: [[Limits]].

---

## Mekanism hydrogen

With Mekanism installed. Without it, and on Minecraft 26, the line is accepted and locks nothing.

```js
ChaptersEvents.defineStage('mypack:hydrogen', ['chemical:mekanism:hydrogen'])
```

The player cannot move that chemical by hand, in a machine slot or with a Gauge Dropper. A tube still can. See [[Limits]].

---

## Visible in JEI, still locked

The default hides the item. This one leaves it in JEI so a quest can point at it. Pickup, the inventory drop, and vanilla crafting stay on.

```js
ChaptersEvents.defineStage(
  'mypack:tease_netherite',
  ['minecraft:netherite_ingot'],
  { hideInViewers: false }
)
```

More mixes (holdable, not craftable, one item inside a tag): [[Restriction-flags]].

---

## The first dragon opens the End for everybody

No quest mod, no script event. `global` makes it a stage of the server.

```js
ChaptersEvents.defineStage('mypack:after_the_dragon', [
  'minecraft:elytra',
  'mod:@ae2'
], { global: true, grantedBy: { kills: ['minecraft:ender_dragon'] } })
```

Whoever kills the dragon first gives the stage to every player, those who join later too. Without `global`, it goes to that player and their FTB party alone.

---

## The first diamond opens the next tier

```js
ChaptersEvents.defineStage('mypack:diamond_age', ['minecraft:diamond_pickaxe', 'minecraft:enchanting_table'], {
  requires: ['mypack:iron_age'],
  grantedBy: { items: ['minecraft:diamond'] }
})
```

A player who finds a diamond before `mypack:iron_age` loses nothing: the stage waits, and comes with `mypack:iron_age`. The other ways to earn a stage: [[Stages-datapack]].

---

## No Mending yet

```js
ChaptersEvents.defineStage('mypack:mending', ['enchantment:minecraft:mending'])
```

The enchanting table and the anvil do not give it, librarians do not sell it, and a book or a tool that has it already is a locked item. To let players keep and use what they have, and only close the ways to get more:

```js
ChaptersEvents.defineStage('mypack:mending', ['enchantment:minecraft:mending'],
  { preventPickup: false, dropFromInventory: false, preventUse: false })
```

---

## Grant from a script

Built-in FTB Quests Stage Reward does not need this. Use a script when the grant depends on something else.

```js
PlayerStages.of(player).add('mypack:iron_age')

if (PlayerStages.of(player).has('mypack:tier_early')) {
  PlayerStages.of(player).add('mypack:tier_mid')
}
```

`player` comes from the KubeJS event you are in. A full FTB Custom Reward sample is on [[FTB-integration]].
