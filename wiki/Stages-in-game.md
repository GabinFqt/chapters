# Build a stage in the game

From Chapters 1.10. An operator can write a stage with commands: hold the thing, look at it, or open it, and add it. Every word completes with Tab.

The result is a normal stage file, the one of [[Stages-datapack]], in a datapack of the world. You can go on in an editor at any time.

## A stage in one minute

```
/chapters stage create mypack:iron_age
/chapters stage add hand
/chapters stage add @create
/chapters stage add dimension minecraft:the_nether
/chapters stage flag @create hideInViewers off
/chapters stage save
```

Nothing is locked before `save`. Then the locks are in place at once, for everybody online, without a `/reload`. Check in survival: no lock applies to a player in creative.

## Commands

`create` or `open` chooses the stage. The other commands change that one, until you choose another. Each operator has their own.

| Command | What it does |
| --- | --- |
| `/chapters stage create <id>` | Starts a stage. The id needs a namespace: `mypack:iron_age` |
| `/chapters stage create <id> force` | For a stage of another datapack: starts from a copy of its file. Once saved, the copy wins over it |
| `/chapters stage open <stage>` | Goes on with a stage written by these commands |
| `/chapters stage add …` | Puts something in the stage: see [below](#what-you-can-add) |
| `/chapters stage remove <entry>` | Takes it out |
| `/chapters stage flag <entry> <flag> on` or `off` | Sets a flag of one entry, or of the whole stage with `*` as the entry. See [[Restriction-flags]] |
| `/chapters stage flag <entry> lootReplacement <item>` or `off` | What loot gives in place of the entry, or of every item of the stage with `*` |
| `/chapters stage requires add <stage>`, `requires remove <stage>` | Stages that a player must have before this one |
| `/chapters stage granted-by add kills <entity>`, `granted-by remove …` | What gives the stage. Also `advancements`, `dimensions` and `items`: see [[Stages-datapack]] |
| `/chapters stage global on` or `off` | Whether it belongs to the whole server |
| `/chapters stage name <text>` | What players read for this stage |
| `/chapters stage show` | What is in it. Click the title to copy the file, or a line to remove it |
| `/chapters stage save` | Writes the file and locks. It then says what is wrong with it, as `/chapters problems` does |
| `/chapters stage discard` | Drops what you have not saved |

What is not saved is lost when the server stops.

## What you can add

| After `/chapters stage add` | It adds |
| --- | --- |
| `hand` | The item in your main hand |
| `hand exact` | Only stacks with the same components as the one in your hand: one potion, one enchanted book. Wear does not count |
| `minecraft:diamond`, `#minecraft:swords`, `@create`, `!create:wrench` | An item, a tag, a mod, an exception |
| `block looking-at` | The block you look at, up to 20 blocks away |
| `entity looking-at` | The mob you look at |
| `fluid looking-at`, `fluid hand` | The fluid you look at, or the one in the bucket or tank in your hand |
| `enchantment hand` | The first enchantment of the book or the gear in your hand |
| `dimension here` | The dimension you are in |
| `structure here`, `structure looking-at` | The structure you stand in, or the one around the block you look at |
| `screen open` | The last container screen you opened. Open the machine, close it, and run this |
| `mod:@create` | Everything of a mod |
| `block <id>`, `entity <id>`, `fluid <id>`, `dimension <id>`, `screen <id>`, `structure <id>`, `enchantment <id>`, `recipe <id>`, `chemical <id>` | The same by id. `#tag`, `@mod` and `!` work too |
| `recipe #<type>` | Every recipe of a type, such as `#minecraft:smelting` |

An entry can also be written as in a script: `/chapters stage add block:minecraft:anvil`. `flag` and `remove` use that form.

## Where the files are

`<world>/datapacks/chapters_generated/data/<namespace>/chapters/stages/<name>.json`

To put the stages in your pack, copy that `data` folder into the datapack that you ship, and take `chapters_generated` out of the world.

- **Your files are safe.** The commands remember what they wrote. A file that you made or edited yourself in that folder is not replaced: `save` says so, and `save force` replaces it. To go on from your edit instead, `discard` the stage and `open` it again.
- A stage that a KubeJS script defines cannot be changed here, because the script wins over any file.
- `withStages`, `hidden`, and a `name` with colours have no command. Write them in the file: the commands keep them.
