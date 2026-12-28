# Stations and hands-on smithing

Every piece of forged gear goes through the same in-world loop across up to four stations: **Forge -> Anvil -> Trough -> (Anvil fitting) -> (Grindstone)**. All simulation, heat decay, timing, and scoring are calculated authoritatively on the server; leaving a station or walking away never deletes work in progress.

## The Smith's Forge and Bellows

The **Smith's Forge** has distinct interactive zones (when facing the hearth front): the **metal basin** (top rear), the **billet tray** (top front), the **firebox** (bottom), the **pattern book** (right rim), **reserved components** (left rim), the **bellows** (left side), and the **reheat rest** (bar across the front mouth). While the forge is empty or unlit, its HUD prompts you to add metal and fuel rather than asking for a pattern first.

### Melting metal and fuel

- **Adding metal:** Right-click the upper half with ingots (`9` units), nuggets (`1` unit), raw metal (`9` units), storage blocks (`81` units), or recognized metal equipment. Sneak-right-click inserts the entire held stack at once. Each forge holds **one material family at a time** up to **`648` units** (`72` ingots / `8` blocks) by default.
- **Removing unmelted metal:** While the forge is not lit and has no active lava, sneak-right-click the upper half with an empty hand to pull back the last deposited stack. Once melted, molten metal cannot be removed as raw ore — cast it into ingots/nuggets or forge with it.
- **Solid fuel:** Right-click the lower half with any `#immersive_smithing:forge_fuels` item (logs, planks, wooden slabs, sticks, coal, charcoal, `#forge:coal_coke` on `1.20.1` / `#c:coal_coke` on `1.21.1`). Solid fuel burns **`4.0x` faster** than in a vanilla furnace. Sneak-right-click the lower half with an empty hand to retrieve unburned solid fuel while unlit.
- **Ignition:** Light solid fuel with any `#immersive_smithing:forge_igniters` item (Flint and Steel, Fire Charge, or supported survival lighters).
- **Lava:** Right-click the forge with a **Lava Bucket** to supply **`4,000` ticks** per bucket (max `4` buckets = `16,000` ticks). Lava requires **no ignition** and cannot be mixed with solid fuel; empty buckets can scoop a full bucket back from the lower half. **Netherite**, **Dragonsteel**, **Ignitium**, **Cursium**, **Witherite**, **Pyrium**, **Twilight Forest Fiery**, **Advanced Netherite** (`netherite_iron`, `netherite_gold`, `netherite_emerald`, `netherite_diamond`), **Silent Gear** (`blaze_gold`, `tyrian_steel`), **Simple Weapons** (`adamantite`, `pendorite` on `1.20.1`), and **Tinkers' Construct** (`queens_slime`, `hepatizon`, `manyullyn` on `1.20.1`) melt *only* with lava.
- **Banked fire:** Once deposits finish melting and nothing is on the tray or reheat rest, the remaining burning fuel finishes its item and then **banks** for **`1,200` ticks (`60` seconds)** without burning extra fuel, provided solid fuel remains in the firebox. Placing a piece on the reheat rest or committing a new billet during that minute automatically resumes the fire without needing Flint and Steel again.
- **Break protection & comparators:** In Survival, a forge holding molten metal, an open pattern book lock, or a committed billet cannot be broken until emptied. A comparator reads `0` when empty, `1-14` while melting/holding deposits, and `15` when ready.

### The Pattern Book and Casting

Right-click the **pattern book** on the right rim (or use a forge with molten metal in its basin with empty hands or tongs when no billet is active) to open the **Pattern Book**:

![Smith's Anvil blueprint modal selecting weapons, tools, or armor blank patterns](/screenshots/docs/immersive-smithing/anvil-pattern-selection.webp "Pick any metal pattern from the Smith's Forge Pattern Book before heating and hammering billets.")

- **Search & filtering:** Filter by category tabs (**All**, **Weapons**, **Tools**, **Armor**, **Other**), item name, or `@modid` (as in JEI). Star recipes (`Right-click` or `F`) to pin favorites to the top, or click **Repeat last** to quickly re-select your previous pattern.
- **Dimmed rows:** Recipes whose metal cost or inventory components you lack are dimmed with the exact missing requirement.
- **Pinning vs committing:** Selecting a recipe **pins** its blueprint on the right rim beside the billet tray and closes the book without consuming anything (clicking the pinned drawing reopens the book cleanly even while holding ingots or other items). Use **empty Smithing Tongs** on the billet tray to **commit** the job: molten units are reserved, required components (sticks, leather, or consumed upgrade bases) are moved into escrow at the forge's left rim, and a billet casts at `25%` (`2500/10000`) heat.
- **Cancelling a committed billet:** Before drawing the billet, sneak-right-click the billet tray twice within 3 seconds (`60` ticks) with an empty hand to cancel the job. Your reserved molten metal is freed and escrowed components are returned.
- **Casting ingots and nuggets:** When `casting.enabled` is true, the top of the Pattern Book offers a **Cast** panel to convert **free** (unreserved) molten metal back into ingots (`9` units each) or nuggets (`1` unit each). Casting grants no quality or XP.

### Heating with the Bellows

A freshly cast billet has **3 thermal zones** along its length. Each zone heats toward the fire's target temperature based on which of the **3 tray positions** the billet sits in:

![Glowing orange steel billet heating in the roaring coal hearth of the Smith's Forge](/screenshots/docs/immersive-smithing/smiths-forge-billet-heating.webp "Pump bellows and monitor billet glow temperature inside the Smith's Forge.")

- Position 0 heats zone 1 directly (`100%` exposure), zone 2 moderately (`65%`), and zone 3 lightly (`35%`).
- Position 1 heats the center (`65%` / `100%` / `65%`).
- Position 2 heats zone 3 directly (`35%` / `65%` / `100%`).

Operating the forge:

1. **Pump the bellows:** Click the bellows (or select Bellows and press `Space`) to add `+400` air (capped at `1,000`, decaying by `4` per tick, with a `12`-tick pump cooldown). Without bellows air, fire sits at `50%` temperature (`5000`); at full blast it reaches `98%` (`9800`), hotter than any metal's safe limit.
2. **Turn the billet:** Act on the billet (or sneak-use in World view) to rotate it across the 3 tray positions so the coolest end sits over the hottest coals.
3. **Avoid overheating:** Holding metal above its upper workable limit builds **scale** (reducing Forge Score unless knocked off by hammering). When `work.overheatBurns` is `true`, holding any zone at `>= 95%` (`9500`) heat for **3 seconds (`60` ticks)** burns the piece permanently into **Faulty** quality.
4. **Draw the billet:** Once the coolest zone reaches at least the metal's **workable** band (ideally all 3 zones evenly inside the **Ideal** band `58%-72%` with spread `<= 6%`), draw it with **empty Smithing Tongs** (secondary click / `Right Click` on the billet in Cinematic view, or right-click when drawable in World view). Drawing locks in your **heat preparation** score (`70%` of Forge Score by default) and consumes 1 durability from the tongs (without breaking them).

### Reheat rest, tongs unloading, and deliberate recycling

- **Reheating (lower front rest vs top billet tray):** Cooling in air is exponential (roughly `30` seconds from the top of the ideal band to the bottom of the workable band at default cooling). Place a cooling workpiece onto the **lower front reheat rest** across the forge mouth with loaded tongs (`85%` even exposure across all zones). Its tang protrudes visibly past the front rim, the target label and HUD/Jade overlay name the exact piece (`Reheat rest: <Item>`) alongside 3-zone heat bars and fuel readiness (`Out of fuel`, `Fire is out`, or `Needs hotter fuel`, even when the molten basin is empty), and all anvil shaping progress is preserved! Right-clicking a forge holding a cold piece on the rest with empty tongs opens Cinematic Work View, clicking the Pattern Book or Bellows with loaded tongs never dumps a piece onto the rest, and clicking the top billet tray with empty tongs while a piece sits on the rest will not silently commit a second billet. Take the piece back with empty tongs once glowing again.
- **Unloading Smithing Tongs safely:** Sneak-right-click in the air while holding loaded Smithing Tongs to set the workpiece aside into your inventory as a single `Hot Workpiece` item (preserving exact process ID, heat, shaping progress, and tongs durability/enchantments; full inventories refuse cleanly without dropping or losing the piece). Right-click in the air with empty Smithing Tongs to grip a `Hot Workpiece` back.
- **Melting back a workpiece:** Sneak-right-click the forge **basin** twice within 3 seconds while holding a loaded workpiece (or `Hot Workpiece` item) to deliberately melt its recoverable metal back into the forge reservoir. Unfitted components are returned to your inventory; assimilated upgrade bases are converted into their metal units.

## The Smith's Anvil

Place a hot workpiece onto the **Smith's Anvil** using loaded tongs (or a dropped `Hot Workpiece` item).

### Aimed hammer blows and process profiles

Each piece follows one of **15 Process Profiles** (covering all **46 built-in anvil patterns**):

![Hammering a glowing hot iron blade along forge contour targets on the Smith's Anvil](/screenshots/docs/immersive-smithing/smiths-anvil-blade-shaping.webp "Strike hot contour zones cleanly before the billet cools to maximize forging score.")

| Process profile | Anvil patterns served | Quench time | Sockets | Anvil operations (order & face) |
| --- | --- | --- | --- | --- |
| `straight_blade` | `sword`, `longsword`, `greatsword`, `rapier`, `twinblade` | `60` ticks (`3.0s`) | `grip` | Tang (`shape`, front), Blade (`draw`, front), Tip (`shape`, front, after blade), Edge (`finish`, back, after blade) |
| `short_blade` | `dagger`, `parrying_dagger`, `throwing_knife` | `45` ticks (`2.25s`) | `grip` | Tang (`shape`, front), Blade (`draw`, front), Tip (`shape`, front, after blade), Edge (`finish`, back, after blade) |
| `curved_blade` | `katana`, `saber`, `warglaive` | `70` ticks (`3.5s`) | `grip`, `guard` | Tang (`shape`, front), Blade (`draw`, front), Curve (`curve`, front, after blade), Edge (`finish`, back, after curve) |
| `curved_thrown` | `boomerang`, `chakram` | `50` ticks (`2.5s`) | `grip` | Arm A (`draw`, front), Arm B (`draw`, front), Join (`curve`, front, after arms), Balance (`finish`, back, after join) |
| `chopping_head` | `axe`, `battleaxe`, `tomahawk` | `55` ticks (`2.75s`) | `haft` | Eye (`punch`, front), Cheeks (`shape`, front, after eye), Bit (`spread`, front), Edge (`finish`, back, after bit) |
| `pick_head` | `pickaxe` | `55` ticks (`2.75s`) | `haft` | Eye (`punch`, front), Back arm (`draw`, front), Point (`draw`, front), Curve (`curve`, back, after arms) |
| `digging_plate` | `shovel`, `hoe` | `50` ticks (`2.5s`) | `haft` | Socket (`shape`, front), Blade (`spread`, front), Dish (`dish`, back, after blade) |
| `hammer_head` | `battle_hammer`, `warhammer`, `flanged_mace`, `club`, `flail` | `65` ticks (`3.25s`) | `haft`, `grip` | Socket (`punch`, front), Neck (`shape`, front, after socket), Head (`spread`, front), Flanges (`shape`, back, after head) |
| `polearm_head` | `glaive`, `halberd`, `javelin`, `lance`, `pike`, `scythe`, `spear`, `quarterstaff` | `55` ticks (`2.75s`) | `shaft` | Socket (`punch`, front), Head (`draw`, front), Point (`shape`, front, after head), Edges (`finish`, back, after point) |
| `armor_plate` | `helmet`, `chestplate`, `leggings`, `boots`, `generic_armor` | `80` ticks (`4.0s`) | `strap`, `lining`, `fitting` | Front rim (`curve`, front), Plate (`dish`, front), Back rim (`curve`, front), Surface (`finish`, back, after plate) |
| `shield_hardware` | `shield`, `cestus` | `70` ticks (`3.5s`) | `backing`, `strap` | Left rim (`spread`, front), Boss (`dish`, front), Right rim (`spread`, front), Surface (`finish`, back, after boss) |
| `ranged_hardware` | `longbow`, `heavy_crossbow` | `60` ticks (`3.0s`) | `string`, `grip`, `stock` | Upper limb (`draw`, front), Riser (`shape`, front), Lower limb (`draw`, front), Temper (`finish`, back, after limbs) |
| `katar_blade` | `katar` | `45` ticks (`2.25s`) | `grip`, `guard` | Tang (`shape`, front), Blade (`draw`, front), Tip (`shape`, front, after blade), Edges (`finish`, back, after blade) |
| `beaked_head` | `crowbill` | `55` ticks (`2.75s`) | `haft`, `strap` | Eye (`punch`, front), Back arm (`shape`, front), Point (`draw`, front), Curve (`curve`, back, after point) |
| `generic` | `generic_weapon`, `generic_tool`, `generic_equipment` | `60` ticks (`3.0s`) | *(none)* | Rough out (`draw`, front), End (`shape`, front), Dress (`finish`, back, after end) |

### Striking rules

- **Tool recovery:** Hammers have a short cooldown between accepted blows (`12` ticks stone, `11` iron, `10` diamond, `9` netherite). Swinging earlier does nothing.
- **Blow strength:**
  - **Normal blows** always give `100%` precision (`1.0x` work).
  - **Heavy blows** (hold `Left Alt`) do **`1.6x` work** at `100%` precision on rough steps (`punch`, `spread`, `draw`), **`1.25x` work** at `90%` precision on `shape`, `curve`, `dish`, and **`1.0x` work** at `75%` precision on `finish` steps. Heavy blows also take `1.5x` recovery time.
- **Heat effect on blows:** Striking in the **Ideal** band (`58%-72%`) gives `100%` heat quality. Cooler workable hits (`45%-58%`) grade smoothly down to `50%` quality and move metal more slowly (`70%` work at the bottom of workable). Striking below workable is refused (**Too cold**). Accepted hammer blows also knock `40` scale off the piece per hit!
- **Faces and prerequisites:** Operations marked `(back)` require turning the piece over (`R` or right-click with hammer). Operations with `after` dependencies require their prerequisite step to finish first.
- **Overworking & mark correction:** Imprecise blows (`quality < 80%`) leave marks (up to `-30%` penalty on that operation's quality). Striking an already completed step **overworks** it (`+150` marks), *unless* it already has marks and you land a clean normal blow in the ideal band (`quality >= 95%`), which repairs `-200` marks (up to `4` corrections per operation).
- **Hammer wear:** When all operations finish (entering `SHAPED`), the hammer takes 1 durability damage.

### Fitting components and collecting

After quenching (see below), if the recipe has non-equipment components (sticks, leather, planks, string, etc.), place the cooled piece back on the **Smith's Anvil**:

![Quenched Iron Sword resting on the anvil awaiting grip attachment with control prompts](/screenshots/docs/immersive-smithing/anvil-component-fitting.webp "Fit grips, handles, or leather padding onto quenched heads at the anvil.")

- The camera glides to a closer `fitting` shot.
- Click or press `Space` on each highlighted socket to attach the reserved components (container remainders like empty buckets are returned).
- Once the last socket is attached, the finished item spawns resting on the anvil face! Click or `Space` to collect it into your inventory (if your inventory is full, it stays safely on the anvil).

## The Smith's Trough

![Submerging a white-hot blade into the water-filled Smith's Trough in clouds of steam](/screenshots/docs/immersive-smithing/smiths-trough-quenching.webp "Quench hot blades accurately at the Smith's Trough to lock hardness without cracking.")

- **Water capacity:** Holds `2` buckets (`2,000 mB`) by default; each quench consumes `250 mB` (`4` quenches per bucket). Refill with Water Buckets or fluid pipes; comparators read the fill level.
- **Lowering & boundary:** Use loaded tongs on the trough to lower the shaped piece. Crossing the waterline takes **`10` ticks (`0.5s`)** — lifting *before* those 10 ticks cancels cleanly without using water.
- **Hold until the hiss subsides:** Keep the piece submerged until the quench bar reaches `100%` (`2.25s - 4.0s` depending on profile, scaled by `quenchTimeMultiplier`).
  - **Ideal quench window:** Lifting anywhere between **`1x` and `3x`** the target duration scores **`100%` quench control**.
  - **Lifting early:** Keeps your quench progress so you can dip it again, but costs `-12%` quench control per extra dip (max `-36%` penalty).
  - **Overstaying:** Holding past `3x` duration slowly reduces quench control (up to `-25%` penalty at `6x` duration).
- **Completion:** Items *with* sockets come back onto your tongs as cooled pieces ready for fitting on the anvil; items *without* sockets (like vanilla armor or shears) finish immediately on lift, grant quality & Maker's Mark, and consume 1 tongs durability.

## The Smith's Grindstone

The **Smith's Grindstone** improves finished equipment (forged or `#immersive_smithing:quality_eligible`) using experience levels, without removing enchantments or Maker's Marks.

![Sparks flying off a spinning Smith's Grindstone wheel while honing a forged weapon](/screenshots/docs/immersive-smithing/smiths-grindstone-sharpening.webp "Spend XP levels on the spinning Grindstone to refine edge quality after forging.")

1. Right-click the grindstone with a finished, non-Faulty piece to rest it on the tool rest; the quote, HUD, and Jade overlay display the current → projected score (`X → Y/100`), grade tier, effective lifespan / effectiveness `%`, XP level cost, neutral `50/50` Standard starting baseline for ungraded gear, `100/100` cap status, and any Faulty or ineligibility reason.
2. Choose **Durability** (Forge Score) or **Efficacy** (Anvil Score) via right-click / arrow keys.
3. Hold the edge against the turning wheel (hold click or `Space` when `holdToAct` is on, or tap to toggle) for **`40` ticks (`2.0` seconds)**.
4. Nothing is spent until the pass completes; upon completion, XP levels are taken and that score increases by `+5` (up to `100`). Sneak-right-click (or target *Take* in Cinematic view) with an empty hand to retrieve the piece.

See [Quality, repair, and Maker's Mark](QUALITY_AND_REFINEMENT.md) for the exact XP cost formula and stat multipliers.

## Multiplayer workshops and automation

- **Station leases & framing:** One player can actively work a station at a time. Opening Cinematic view (`camera.framing = "STANDARD"` or `"LOWER"`) holds a focused lease refreshed every `2` seconds (and ends automatically if you leave, take damage, change dimension, or move out of `6.0` blocks). An idle World-view hold yields to another smith after `3` seconds (`60` ticks).
- **Single-owner transfers, job priority & escrow hardening (`1.3.4`–`1.3.6`):** Every workpiece move across tongs, `Hot Workpiece` items, the forge tray/rest, anvil, and trough runs as a single server-validated preflight-and-commit transaction (`WorkpieceTransfer`) preserving exact process UUID, heat, progress, and single ownership (`count == 1`). A committed billet belongs exclusively to its smith for **`300` seconds (`5` minutes)** after they last touched it (`work.jobPrioritySeconds`). After that window, anyone in the workshop may heat, draw, or cancel it, and refreshing a takeover lease or having another smith interact preserves the original owner's priority timestamp (`touchJob` updates only for the job owner). Multi-auxiliary ingredients resolve via order-independent maximum-flow matching across main inventory and off-hand (`AuxAllocation`), with escrow overflow checks (`fitsRepresentation`) preventing partial reservations and explicit main/off-hand flags preventing cross-hand stealing after hotbar swaps.
- **Offline safety:** Thermal clocks are tied to each holder's loaded ticks — pieces never cool down while you are logged out or while chunks are unloaded. If a station is broken mid-work, it drops a glowing **`Hot Workpiece`** item preserving all progress; pick it up by right-clicking in the air with empty tongs.
- **Automation:** Hoppers and pipes can feed metal into the forge (`up`, `east`, `west` faces relative to front by default), solid fuel into the forge (`down`, `south`), and water into the trough. Automation cannot extract, choose plans, pump bellows, hammer, or quench.
