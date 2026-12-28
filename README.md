# Immersive Smithing

Metal equipment is forged, not crafted. Melt metal in the Smith's Forge, heat a billet with the bellows, shape it with
aimed hammer blows on the Smith's Anvil and quench it in the Smith's Trough. The work happens in the world, at the
stations, and how well you heat, strike and quench decides the durability and efficacy of what you make.

Available for **Minecraft 1.20.1 (Forge)** and **Minecraft 1.21.1 (NeoForge)**.

## Documentation

Start with **[Getting started](docs/GETTING_STARTED.md)**. The full index is in [docs/README.md](docs/README.md).

| Players | Servers and pack makers | Reference |
| --- | --- | --- |
| [Getting started](docs/GETTING_STARTED.md) | [Commands](docs/COMMANDS.md) | [Datapack and Java API](docs/API.md) |
| [Stations and hands-on smithing](docs/FORGE_AND_STATIONS.md) | [Configuration](docs/CONFIGURATION.md) | [Changelog](CHANGELOG.md) |
| [Quality, repair, and Maker's Mark](docs/QUALITY_AND_REFINEMENT.md) | [Compatibility](docs/COMPATIBILITY.md) | |
| [Metals and tier progression](docs/METALS_AND_PROGRESSION.md) | [Pack authors](docs/PACK_AUTHORS.md) | |
| [Guide, JEI, Ponder, and Jade](docs/GUIDE_JEI_AND_PONDER.md) | | |
| [FAQ and troubleshooting](docs/FAQ.md) | | |

## How it works

1. Put metal (ingots, nuggets, raw metal, storage blocks or old metal equipment) into the top of a Smith's Forge
   and fuel into the bottom.
2. Ignite the fuel with Flint and Steel or a Fire Charge and wait for the metal to melt. Lava needs no ignition,
   and netherite melts only with lava.
3. Open the pattern book on the forge and choose an item: its plan is pinned beside the billet tray. Commit it with
   empty Smithing Tongs; the metal is reserved and a billet is cast on the tray.
4. **Heat the billet.** Pump the bellows and turn the billet so the cooler end sits over the hottest coals, until all
   of it glows evenly in the ideal band. Draw it with the tongs.
5. **Shape it.** Set it on a Smith's Anvil and, with a Smithing Hammer, strike the marked parts of the piece: each blow
   deforms the metal where it lands, some work needs the piece turned over, and blows on cooling metal do less. Put
   the piece back on the forge's lower front reheat rest whenever it cools (or sneak-right-click in the air with loaded
   tongs to set the `Hot Workpiece` safely into your inventory); nothing is lost.
6. **Quench it.** Lower it into a Smith's Trough and hold it under until the hiss subsides, then lift it out.
7. **Fit and finish.** Fit its handle or other components at the anvil and collect the finished piece. Optionally,
   refine it at the Smith's Grindstone or engrave it.

Using a station for hands-on work flies the camera to a framed **Cinematic** view of it; **World** view keeps your own
view instead. The camera never moves your character.
Stations side by side are one workshop: a movement key flies over to the forge, anvil, trough or
grindstone beside you, and leaves where there is none; Escape leaves at any moment. Every part can be used with the
mouse or from the keyboard (arrow keys choose a part, Space acts), and the hotbar stays in view. Stone tongs and a stone hammer are
enough to start, and a careful iron sword takes about a minute. Most metal weapons,
tools and armor can no longer be made at a crafting table. Players receive the Smithing Guide the first time they
obtain smithing tongs or a hammer: a Patchouli book with live pages that show what this server actually does (recipes,
metals and heat bands, every process's parts, quality, settings, your own key bindings), a Process Atlas of every kind
of piece, and a "Watch" button on each subject that opens its Ponder demonstration. The help key (H by default) at a
station opens the page about what you are doing or the last refusal; hold it to watch instead.

At the stations, the bellows pump, the grinding wheel spins, and tongs and hammers of every tier are 3D tools in hand
(GeckoLib); players working are seen working, with both hands (playerAnimator). All of it is presentation: the server
decides every outcome.

## Stations and tools

| Block or item | Crafted from | Purpose |
| --- | --- | --- |
| Smith's Forge | 5 bricks, a furnace, 3 cobblestone, blackstone or cobbled deepslate | Melts metal. Metal goes on top, fuel below. |
| Smith's Anvil | 3 iron ingots, 4 stone bricks | Shapes hot workpieces with a Smithing Hammer. |
| Smith's Trough | 7 wooden slabs, an iron ingot | Quenches shaped workpieces in water. |
| Smith's Grindstone | a diamond, 2 iron ingots, a grindstone | Refines smithed equipment for experience. |
| Smithing Tongs and Smithing Hammer | 3 stone, iron ingots or diamonds and 2 sticks; netherite: the diamond tool and a netherite ingot | Start forging and carry workpieces; strike at the anvil. |
| Smithing Guide | a book and coal or charcoal | The in-game guide. |

The four stations are built from few, large boxes (32 model cuboids together), and their outlines and collision
follow the same shapes.

Tongs and hammers come in stone, iron, diamond and netherite. Better hammers recover faster between blows (12, 11,
10 and 9 ticks) and tools last longer, but never add quality on their own. They can be repaired with their
material at an anvil and accept Unbreaking and Mending.

## Quality

Every smithed item carries two scores from 0 to 100.

- **Forge score** sets durability (effective lifespan): 75% of normal at 0, normal at 50, 125% at 100, scaling wear per hit while the nominal maximum durability number stays unchanged.
- **Anvil score** sets efficacy: attack damage for weapons, mining speed for tools and armor points for armor.
  85% at 0, normal at 50, 115% at 100.

The average of both scores gives the item's label:

| Label | Average score |
| --- | --- |
| Crude | below 35 |
| Standard | 35 to 69 |
| Fine | 70 to 89 |
| Masterwork | 90 and above |

The forge score comes from how evenly and well the billet was heated (70%) and how the quench went (30%); the anvil
score from the quality of the blows that shaped each part. There is no timer. With the server option
`work.overheatBurns`, metal left far too hot for three seconds burns and the piece comes out **Faulty**: half
durability and 70% efficacy. The Smith's Grindstone adds
5 points to one score for experience levels, up to 100, and keeps enchantments; it cannot refine Faulty items. A
piece that has no grade yet but could carry one starts from Standard; that grade is written only when you pay for the
refinement.
Any metal equipment the forge recognises, enchanted or Faulty, can be melted back down: undamaged pieces recover all of
their metal by default, while worn gear scales recovery proportionally with remaining durability (`recycling.scaleRecyclingByDurability`). Equipment found in chests and treasure carries a grade of its own, never above Standard by
default, so anything Fine or better was made by a smith. That includes equipment the forge never makes, such as
Simply Swords' runic and unique weapons, Botania's Glass Pickaxe, Iron's Botany mage gear, Cataclysm boss weapons, and Epic Knights' gilded pieces and relics.

### The Maker's Mark

Every finished piece records who forged it ("Crafted by" in the tooltip). The smith can give it a title and up to
three lines of inscription by sneak-using the Smith's Anvil with it. The mark, the
title and the inscription survive repairs, enchanting, dyeing and elemental upgrades; only melting the piece down
removes them. Faulty work is never signed.

## Metals

Metal is measured in units: a nugget is 1, an ingot or raw ore 9 and a storage block 81. An iron sword costs 18
units (two ingots) plus a stick.

Iron, gold, copper and netherite families are built in. Tin, bronze, steel, silver, electrum, lead, nickel,
invar, constantan, platinum and aluminum have definitions that apply when another mod supplies them, and any other
`forge:ingots/<metal>` (`1.20.1`) or `c:ingots/<metal>` (`1.21.1`) tag becomes a material family automatically. Families melt at different speeds: gold
quickly, netherite slowly.

Netherite equipment is forged straight from netherite ingots, with no smithing template or diamond equipment.
Smithing-table upgrades from other mods, such as netherite shields and weapons, are forged the same way, and the
smithing-table recipe is disabled. Scarce boss metals can use the `addition` upgrade policy instead: an ignitium
helmet costs one ingot plus the netherite helmet it reworks. Armor trims are never affected.

## Other mods

- **Automatic detection.** Crafting and smithing-table recipes for weapons, tools, armor and metal shields made
  mostly of one metal become smithing recipes. The main metal is the one the item is repaired with. Components such
  as sticks or leather, and small fittings of another metal, are taken from your inventory. A native recipe is
  disabled only when a smithing recipe replaces that exact recipe. Recipes that only reshape a finished piece (a
  sword into a spear) and custom recipe types (Simply Swords' runic rerolls) are kept. Recipes that mix metals or are
  otherwise unclear are left alone, and a metal shield built on a wooden base shield needs only the metal.
- **Upgrade chains.** A crafting recipe that reworks a piece the forge makes with more metal (Botania's terrasteel
  armour from manasteel armour) becomes a smithing recipe too, with the base piece consumed.
- **Spartan Weaponry** is supported out of the box: every metal weapon of all 24 types, including throwing weapons,
  longbows and heavy crossbows, has its own recipe and anvil pattern. A thrown weapon keeps its quality in flight,
  and arrows and bolts take the quality of the bow or crossbow that fires them. Spartan Fire's dragonsteel weapons
  are covered the same way.
- **Epic Fight** and **Epic Knights** come with built-in forge recipes that need no setup. Epic Knights is covered with
  its add-ons: Addon, Slavic Armory, Antique Legacy, Ice and Fire, Ores and Alloys, Dark Ages, Open Helms, Seven
  Kingdoms, Artilleries and Firearms, Medieval Boomsticks release/alpha, Japanese Armory, Ingots Addition, Thirty Years
  War and Epic Fletchery. Reviewed metal weapons, armour and shields are forged on
  anvil patterns of their shapes. Each forge recipe disables only the native recipes it replaces. Epic Fight's
  uchigatana can be forged (36 iron, a diamond, two leather and a stick), and its bokken is crafted from two planks and
  a stick. Gilding, darkening, visor swaps, firearms assembly, relics and wooden or leather pieces keep their own route,
  and cosmetic transformations keep their quality and original maker. Structural upgrades consume the exact base
  plus added metal; the knight chestplate needs a halfarmor chestplate and 45 steel units (five plates). Fractional
  costs round up once and recovery rounds down. Actual firing/thrown stacks supply supported ranged efficacy once.
  Tested profiles, coverage rules, and known upstream limits are documented in [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md).
  Quality applies once in Epic Fight's battle mode, in
  the main hand and the off hand.
- **Simply Swords** weapons are found by automatic detection and forged on patterns that match their shapes, including
  the twinblade, warglaive and chakram patterns. Quality also applies to its abilities and thrown weapons. Runic
  upgrades, rerolls and unique weapons keep their usual way of being obtained, and unique weapons can't be melted
  down by default.
- [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md) gives tested versions, costs, switches,
  and known upstream issues across all integrations. Each integration has its own switch
  in the server config, including **Overgeared + add-ons**, **Mazu's Furnaces**, **Simple Weapons for Better Combat** (`1.20.1`),
  **The Twilight Forest**, **Advanced Netherite**, **L_Ender's Cataclysm + Spartan Cataclysm**, **Botania + Iron's Botany**,
  **Iron's Spells 'n Spellbooks**, **Ice and Fire** (`1.20.1`), **Durability Rarity** coexistence, and modular gear isolation
  for **Silent Gear**, **Tetra**, and **Tinkers' Construct**. Overgeared, TerraFirma and TerraFirmaGreg bridges keep native manufacturing and equipment
  effects, with no bypass through generic forging or duplicate quality. Shields and horse armor keep native defense.
- **Pack metals & third-party Patchouli books.** Cataclysm (black steel, ancient metal, witherite, cursium, ignitium), Ice and Fire dragonsteel,
  Iron's mithril and pyrium, Twilight Forest (ironwood, knightmetal, fiery), Advanced Netherite tiers, Botania's manasteel, terrasteel and elementium and MCA's rose gold have names, tints,
  melt rules and upgrade policies. Third-party Patchouli guidebooks (such as *Lexica Botanica*) automatically render inline Smith's Forge summary cards for replaced crafting and smithing recipes. Fire Sticks, Lit It Up and Hardcore Torches fire starters light the forge.
- **Progression mods** can listen to `ItemSmithedEvent` (and, by default, the vanilla crafted event) to reward
  smithing; **Jade** shows what a forge, anvil or trough holds and what the grindstone would charge.
- **JEI** (optional) shows every smithing recipe, detected ones included, in a Smithing category, and hides the
  crafting recipes that smithing replaced. Its recipe keys work over the items of a work view, and its page returns to it.
- The automated tests also run with Spartan Weaponry, Spartan Shields and Immersive Armors installed, with Epic
  Fight and Simply Swords, and with Epic Knights alone, with each add-on and with the largest compatible set.

Datapacks can add or override material families (with their heat bands), smithing recipes, recycling values and
process profiles (the operations, quench and components of each kind of piece); resource packs can restyle how pieces
deform. The formats and the Java/IMC API are documented in [docs/API.md](docs/API.md).

## Multiplayer and automation

The server runs the work: clients only send what the smith does (pump, turn, strike here, lower, lift), and the
server checks reach, sight, tools, heat and timing, and scores it. One smith works a station at a time; a committed
forge job stays its smith's for five minutes after they last touch it, then anyone may finish or cancel it. Leaving a
station never loses the work on it.

Hoppers and pipes can feed metal and fuel into a forge and water into a trough, and comparators read both.
Automation can never choose a recipe, do the hands-on work, move a workpiece or quench it.

Toolsmiths and Weaponsmiths sell tongs and hammers. They and Armorers also sell iron equipment forged at a random
quality, never Faulty by default.

## Configuration

`immersive_smithing-server.toml` (per world, or shared in `config/`, synced to clients) covers recipe replacement and automatic detection,
forge capacity and fuel, heat and cooling rates, blow recovery, station holds and job priority, quality multipliers,
durability-scaled recycling, quench time, the trough and grindstone, villager
trades, automation faces, loot quality, the Maker's Mark (signing) and the integrations (Spartan Weaponry, Epic
Fight, Epic Knights and single add-ons, Simply Swords, Overgeared, Mazu's Furnaces, Simple Weapons, Advanced Netherite,
Twilight Forest, Ice and Fire, Cataclysm, Botania / Iron's Botany, Iron's Spells 'n Spellbooks, Silent Gear, Tetra,
Tinkers' Construct, TerraFirmaCraft, the vanilla craft event, quality
inheritance). Run `/immersivesmithing reload` (or `/reload`) after changing recipe or integration options.

`immersive_smithing-client.toml` covers presentation only: the work view (Cinematic or World view, side, `framing`
(`STANDARD` or `LOWER`), transition speed, field of view), reduced motion, work guides and expanded numeric status, hold or toggle for held
actions, effect volume, numeric quality scores in tooltips, reduced screen shake and flashes, particle amount,
high-contrast guides, larger and colorblind-safe marks, cue sounds, station messages kept above the hotbar
(`stationNotices`, `noticeSeconds`; off uses the action bar), and in `[presentation]` the smith's body animations
(`workAnimations`: FULL, REDUCED, DISABLED), the stations' and tools' moving parts (`stationMotion`) and the
demonstrations' camera (`tutorialMotion`). These options never change scoring.

## Commands

Operators (permission level 2):

| Command | Purpose |
| --- | --- |
| `/immersivesmithing reload` | Full datapack and active server config reload. |
| `/immersivesmithing config` | Active server config mode (`WORLD` or `SHARED`) and file path. |
| `/immersivesmithing material <item>` | Family, units and the rule that matched, or the recycling value. |
| `/immersivesmithing recipe <item>` | Smithing recipes for the item and the recipes they disabled. |
| `/immersivesmithing quality` | Quality and multipliers of the held item. |
| `/immersivesmithing report` | Writes `logs/immersive_smithing_report.txt` with every detection decision. |
| `/immersivesmithing session` | Open pattern books and which smith holds which station. |
| `/immersivesmithing process` | Writes `logs/immersive_smithing_process_report.txt`: the process profile of every recipe and how it was chosen. |
| `/immersivesmithing catalog <modid>` | Writes `logs/immersive_smithing_catalog_<modid>.json`: every piece of equipment the mod registers, how it is obtained (its disposition and the reason), its smithing recipes, what happened to its native recipes, quality and recycling. |

## Requirements

- **Forge `1.20.1`:** Minecraft `1.20.1` with Forge `47` or later (`47.4.23` tested), **Java 17**, [Patchouli](https://modrinth.com/mod/patchouli) `1.20.1-85-FORGE`, and [GeckoLib](https://modrinth.com/mod/geckolib) `4.8.4` (`[4.8.4,4.9)`) on both client and server.
- **NeoForge `1.21.1`:** Minecraft `1.21.1` with NeoForge `21.1.150` or later (`21.1.268` tested), **Java 21**, [Patchouli](https://modrinth.com/mod/patchouli) `1.21.1-93-NEOFORGE`, and [GeckoLib](https://modrinth.com/mod/geckolib) `4.8.3` (`[4.8.3,5.0)`) on both client and server.
- Install on both the client and the server (network protocol `9`). The tested versions and accepted ranges are in `gradle.properties`.
- Optional: Just Enough Items (`15.20.0.135` on `1.20.1`; `19.44.0.403` on `1.21.1`), Jade (`11.13` on `1.20.1`; `15.0.5` on `1.21.1`); on the client, [playerAnimator](https://modrinth.com/mod/playeranimator) (`1.0.2-rc1+1.20` on `1.20.1`; `2.0.4+1.21.1` on `1.21.1`) for smith body poses and Ponder (`1.0.91` via Create `6.0.8` on `1.20.1`; `1.0.69` + Flywheel `1.0.7` on `1.21.1`) for in-guide Watch demonstrations.

## Building

```sh
./gradlew build                  # jar in build/libs/
./gradlew runGameTestServer      # headless GameTests
./gradlew runGameTestServer -PcompatMods   # the same with Spartan Weaponry, Spartan Shields and Immersive Armors
./gradlew runGameTestServer -PepicFight -PsimplySwords   # with Epic Fight and/or Simply Swords (either flag alone works)
./gradlew runGameTestServer -PepicKnights=all,thirtyyearswar,fletchery,japanese,ingots -PgameTestProfile=combined
./gradlew runGameTestServer -PepicKnights=overgeared -PgameTestProfile=overgeared # separate native-workflow checks
python3 tools/model_preview.py --check           # station model budgets and model/texture resolution
```

Artwork sources and Blockbench model notes are in [art/README.md](art/README.md).

## License

GPL-3.0. See [LICENSE](LICENSE).
