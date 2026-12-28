# Getting started

Immersive Smithing replaces crafting-table metal gear assembly with hands-on smithing in the world. Melt metal in a **Smith's Forge**, pump the bellows to bring a billet to an even glow, shape it with aimed hammer blows on a **Smith's Anvil**, quench it in a water-filled **Smith's Trough**, and fit its handle or straps. How carefully you heat, strike, and quench sets the finished item's durability and effectiveness.

## Requirements

Install **Immersive Smithing**, **Patchouli**, and **GeckoLib 4** on both the client and the server. Network protocol is **`9`**; clients and servers must match.

| Component | Forge `1.20.1` | NeoForge `1.21.1` | Side | Required | Notes |
| --- | --- | --- | --- | --- | --- |
| Minecraft | `1.20.1` | `1.21.1` | Both | Yes | — |
| Loader / Java | Forge `47.4.23` (`[47,)`), Java 17 | NeoForge `21.1.268` (`[21.1.150,21.2)`), Java 21 | Both | Yes | — |
| Immersive Smithing | `1.3.6` | `1.3.6` | Both | Yes | Mod ID `immersive_smithing` |
| Patchouli | `1.20.1-85-FORGE` (`[1.20.1-85-FORGE,1.20.1-86)`) | `1.21.1-93-NEOFORGE` (`[1.21-87-NEOFORGE,)`) | Both | Yes | Powers the in-game Smithing Guide |
| GeckoLib 4 | `4.8.4` (`[4.8.4,4.9)`) | `4.8.3` (`[4.8.3,5.0)`) | Both | Yes | 3D tools, forge bellows, and grindstone wheel |
| JEI | `15.20.0.135` (`[15.0,)`) | `19.44.0.403` (`[19,)`) | Both (or Client) | Optional | Displays all smithing recipes and hides replaced crafting recipes |
| Jade | `11.13` | `15.0.5` | Both | Optional | Block overlays for station contents, heat, and grindstone XP quotes |
| Ponder | `1.0.91` (`[1.0.91,1.1)`, bundled with Create `6.0.8` + Flywheel `1.0.5`) | `1.0.69` (`[1.0.0,2.0)`) + Flywheel `1.0.7` | Client | Optional | Enables in-guide *Watch* demonstrations |
| playerAnimator | `1.0.2-rc1+1.20` (`[1.0.2-rc1,1.0.3)`) | `2.0.4+1.21.1` (`[2.0.0,3.0)`) | Client | Optional | Two-handed smithing body animations at stations |

Without **Ponder**, the Smithing Guide still opens and works normally, with its *Watch* buttons hidden. Without **playerAnimator**, players use the ordinary vanilla swing animations.

## Setting up your workshop

Start by crafting **Stone Smithing Tongs**, a **Stone Smithing Hammer**, and the three core stations (**Smith's Forge**, **Smith's Anvil**, and **Smith's Trough**). Add a **Smith's Grindstone** once you want to refine finished gear using experience levels.

### Station crafting recipes

**Smith's Forge** (5 Brick Blocks, 1 Furnace, 3 Stone Crafting Materials such as Cobblestone, Blackstone, or Cobbled Deepslate — or an alternate `smiths_forge_from_bloomery` recipe replacing `[Furnace]` with `[Bloomery]` when **Mazu's Furnaces** disables vanilla furnaces):

```text
[Bricks] [Bricks]  [Bricks]
[Bricks] [Furnace] [Bricks]
[Stone]  [Stone]   [Stone]
```

**Smith's Anvil** (3 Iron Ingots, 4 Stone Bricks — separate from the vanilla anvil, which still handles repairs and renaming):

```text
[Iron Ingot]  [Iron Ingot]  [Iron Ingot]
[   Empty   ] [Stone Bricks][   Empty   ]
[Stone Bricks][Stone Bricks][Stone Bricks]
```

**Smith's Trough** (7 Wooden Slabs, 1 Iron Ingot):

```text
[Slab] [   Empty  ] [Slab]
[Slab] [Iron Ingot] [Slab]
[Slab] [   Slab   ] [Slab]
```

**Smith's Grindstone** (1 Diamond, 2 Iron Ingots, 1 Vanilla Grindstone):

```text
[   Empty  ] [  Diamond ] [   Empty  ]
[Iron Ingot] [Grindstone] [Iron Ingot]
[   Empty  ] [   Empty  ] [   Empty  ]
```

### Tool and guide crafting recipes

**Smithing Tongs** (3 Material + 2 Sticks — Stone uses Cobblestone/Blackstone/Cobbled Deepslate; Iron uses Iron Ingots; Diamond uses Diamonds):

```text
[Material] [ Empty  ] [Material]
[ Empty  ] [Material] [ Empty  ]
[ Stick  ] [ Empty  ] [ Stick  ]
```

**Smithing Hammer** (3 Material + 2 Sticks):

```text
[ Empty  ] [Material] [Material]
[ Empty  ] [ Stick  ] [Material]
[ Stick  ] [ Empty  ] [ Empty  ]
```

**Netherite Tongs / Hammer** (shapeless crafting): combine **Diamond Smithing Tongs** or **Diamond Smithing Hammer** with 1 **Netherite Ingot**.

**Smithing Guide** (shapeless crafting, or given automatically the first time you obtain tongs or a hammer): combine 1 **Book** + 1 **Coal or Charcoal**. Toolsmiths and Armorers also sell extra copies for 1 Emerald.

## Controls and work views

Right-clicking a station that has hands-on work waiting enters **Cinematic** mode by default: a framed close-up over the station (`camera.framing = "STANDARD"`, or `"LOWER"` for a closer eye-level angle) with a live status panel, key legend, and hotbar/tool picker. Your player body does not move, and the server checks reach, line of sight, and damage from where you stand. Prefer not to move the camera? Switch to **World** mode in the client config or bind **Cycle work view**.

Stations placed within 3 blocks of each other form one workshop: while focused on one station, press a movement key (`W`/`A`/`S`/`D`) or hold the mouse cursor near the left, right, or top screen edge for `0.6` seconds to glide directly to the adjacent station. Part-selection, flip, heavy-blow, and help keys use scoped station conflict contexts (`WORK_VIEW` / `STATION_HELP`) so they do not conflict with other mods during ordinary gameplay.

| Action | Default binding | Notes |
| --- | --- | --- |
| Work at station (enter / leave view) | `Y` | Opens the focused view of the station you are looking at, or leaves it |
| Cycle work view | *Unbound* | Toggles between Cinematic and World mode |
| Previous / Next part | `Left Arrow` / `Right Arrow` | Scoped to active Work Views / looked-at stations; cycles targets (or mouse scroll in Cinematic view; switches Grindstone aspect in World view) |
| Act on selected part | `Space` (or `Enter` / Attack click) | Pumps bellows, turns billet, strikes anvil, lowers/lifts in trough, or holds to grindstone |
| Secondary use | Vanilla Use click (`Right Click`) | Draws ready billet, flips workpiece on anvil, lifts from trough, or switches grindstone aspect |
| Turn the piece over | `R` | Scoped to active Work Views / looked-at stations; flips the workpiece on the Smith's Anvil (front / back face) |
| Heavy blow (hold) | `Left Alt` | Scoped to active Work Views / looked-at stations; strong blow (`1.6x` work on rough steps, lower precision on finishing steps) |
| Smithing help | `H` | Scoped to stations and active refusal notices; tap for the Smithing Guide page on your current station/refusal, or hold (`0.6s`) to launch its Ponder lesson |
| Unload / grip workpiece in tongs | `Sneak + Right Click` / `Right Click` (in air) | Sneak-right-click in air with loaded tongs stores the workpiece in inventory as a `Hot Workpiece`; right-click in air with empty tongs grips it back |
| Leave focused view | `Esc`, Inventory (`E`), or Jump | Returns the camera to your eyes; movement key with no neighbor also leaves |

## First 10 minutes: forging your first iron sword

![Stone and timber blacksmith shop with Forge, Smith's Anvil, Trough, and Grindstone](/screenshots/docs/immersive-smithing/smithing-workshop-overview.webp "Full Immersive Smithing bay housing Forge, Anvil, Quench Trough, and Grindstone.")

1. **Craft your workshop.** Craft a **Smith's Forge**, **Smith's Anvil**, **Smith's Trough**, **Stone Smithing Tongs**, and a **Stone Smithing Hammer**. Obtaining tongs or a hammer unlocks *The Trade* advancement and gives you the **Smithing Guide**.
2. **Load and light the forge.** Place the forge, anvil, and trough side by side. Right-click the **upper half** of the forge twice with **Iron Ingots** (18 metal units total; sneak-right-click inserts a whole stack). Right-click the **lower half** with **Coal** or **Charcoal**, then right-click the forge with **Flint and Steel** or a **Fire Charge** to ignite it.
3. **Fill the trough.** Right-click the **Smith's Trough** with a **Water Bucket** (holds up to 2 buckets; 1 bucket covers 4 quenches by default).
4. **Pick and commit the sword plan.** Once the iron finishes melting, right-click the **Pattern Book** on the forge rim (or right-click the ready forge with empty hands or tongs) and select **Iron Sword** (costs 18 Iron units and 1 Stick). Keep at least 1 Stick in your inventory, then left-click or right-click the **billet tray** with empty **Stone Smithing Tongs** to commit the job and reserve the Stick.
5. **Heat the billet evenly.** Pump the **bellows** (`Left Click` or `Space`) to stoke the coals, and **turn the billet** along the three tray positions so the coolest end sits over the hottest coals. Watch the three heat bars until all zones glow evenly in the **Ideal** band (`58%-72%`), then **draw** the billet with empty tongs.
6. **Shape the blade on the anvil.** Set the hot billet onto the **Smith's Anvil**. Aim at each glowing target area with your **Stone Smithing Hammer** (or cycle targets with the arrow keys):
   - Strike **tang**, **blade**, and **tip** on the front face (wait for the hammer's brief recovery between blows).
   - If the metal cools below workable heat (`Cold`), carry it with tongs to the **lower front reheat rest** at the mouth of the forge (its tang protrudes visibly past the front bar) — nothing is lost and there is no timer. Need your hands free? Sneak-right-click in the air with loaded tongs to store the `Hot Workpiece` safely in your inventory.
   - When prompted, press `R` (or right-click) to **turn the piece over** and strike the **edge** on the back face.
7. **Quench and fit the grip.** Pick up the shaped blade with empty tongs, move to the **Smith's Trough**, and **lower** it into the water. Hold it submerged until the hiss subsides and the bar finishes (`3` seconds for a straight blade), then **lift** it out.
8. **Fit the handle and collect.** Place the cooled blade back on the **Smith's Anvil**, strike/click the **grip** socket to attach your reserved Stick, and collect your finished **Iron Sword**!
9. **Leave your mark (optional).** Sneak-right-click the **Smith's Anvil** while holding the sword to give it a custom title and up to three lines of inscription.

## Advancements

Immersive Smithing adds an advancement tab tracking your workshop milestones (nothing in gameplay is locked behind advancements):

| Advancement | How to unlock |
| --- | --- |
| **The Trade** | Obtain any Smithing Tongs or Smithing Hammer (grants the Smithing Guide) |
| **Stoke the Forge** | Ignite a Smith's Forge |
| **Into Shape** | Draw a hot billet from the forge |
| **Hammer and Steel** | Finish shaping a workpiece on the Smith's Anvil |
| **Hiss** | Complete a quench in a Smith's Trough |
| **Fine Work** | Forge a piece of **Fine** quality (average score 70-89) |
| **Master Smith** | Forge a piece of **Masterwork** quality (average score 90+) |
| **That'll Buff Out** | Create a **Faulty** piece (by overheating when `work.overheatBurns` is enabled) |
| **Again** | Put previously forged equipment back into a Smith's Forge to melt it down |
| **Maker's Mark** | Title and inscribe a piece you forged at the Smith's Anvil |

## Where to go next

- [Forge, stations, and hands-on loop](FORGE_AND_STATIONS.md) — every action at the Forge, Anvil, Trough, Grindstone, and shared workshops
- [Quality, repair, and Maker's Mark](QUALITY_AND_REFINEMENT.md) — scoring formulas, Grindstone refinement, repairs, loot, and engraving
- [Metals and tier progression](METALS_AND_PROGRESSION.md) — unit values, built-in/modded metals, heat bands, Netherite, and tool tiers
- [Guide, JEI, and Ponder](GUIDE_JEI_AND_PONDER.md) — in-game documentation, Ponder demonstrations, JEI, and Jade overlays
- [FAQ and troubleshooting](FAQ.md) — quick answers for stuck billets, camera errors, and modpack behavior
