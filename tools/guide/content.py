"""Editable source of the Smithing Guide (a Patchouli book): categories, entries and pages, in English.

tools/generate_guide.py turns this into the book's JSON (data/.../patchouli_books/smithing_guide/book.json and
assets/.../patchouli_books/smithing_guide/en_us/...) and the book's English lines in lang/en_us.json; other languages
receive the 1.3.0 guide's translated sections only where a page here is marked as still saying the same thing.

Rules this content keeps (handoff 5.2-5.5):
* Facts a server can change (units, multipliers, quench counts, prices, faces, key names) are never written into prose:
  live cards and $(k:...) key macros show them. Prose explains what happens and why.
* Controls, troubleshooting, recovery and safety are never locked behind progress.
* Every one of the 25 chapters of the 1.3.0 guide keeps its leaf id (guide/GuideData.java maps chapter -> entry).

Page helpers (all text is English; the generator assigns translation keys book.immersive_smithing.<leaf>.<n>.*):
  T(title, text)            text page (title may be None)
  S(item, title, text)      spotlight: an item with text
  RECIPE(item)              live recipe card (the server's routes to that item)
  MATERIAL(family)          live material card (sources, fuel rule, heat bands)
  PROCESS(profile)          live process card: the parts, faces and order ('selected': the browser's choice)
  MADE_THIS_WAY(profile)    live fittings and quench, and the items this server makes with that process
  BROWSER(title)            every process on this server, one at a time, with its demonstration
  QUALITY(aspect)           live quality card ('all', 'effects', 'refinement')
  FACTS(topic, title)       live settings of a topic
  CONTROLS(view)            the player's own bindings ('work', 'work_more', 'world', 'world_more')
  TAG(tag, label, text)     the items of a tag, cycling, with text below
  WATCH(lesson, text)       a 'Watch the demonstration' button and text below
  LAYOUT(text)              the four stations as a rotatable model (a suggestion, not a multiblock rule)
Patchouli macros used in text: $(br2) paragraph, $(li) list item, $(l:category/entry)link$(/l), $(k:key.name) a key binding,
$(item)...$() a highlighted thing, $(o)...$() italics.
"""


def T(title, text, migrate=None):
    return {'kind': 'text', 'title': title, 'text': text, 'migrate': migrate}


def S(item, title, text):
    return {'kind': 'spotlight', 'item': item, 'title': title, 'text': text}


def RECIPE(item):
    return {'kind': 'recipe_card', 'item': item}


def MATERIAL(family):
    return {'kind': 'material_card', 'family': family}


def PROCESS(profile):
    return {'kind': 'process_card', 'profile': profile}


def MADE_THIS_WAY(profile):
    return {'kind': 'process_examples', 'profile': profile}


def QUALITY(aspect='all'):
    return {'kind': 'quality_card', 'aspect': aspect}


def FACTS(topic, title):
    return {'kind': 'live_facts', 'topic': topic, 'title': title}


def CONTROLS(view):
    return {'kind': 'controls_card', 'view': view}


def TAG(tag, label, text):
    return {'kind': 'tag_strip', 'tag': tag, 'label': label, 'text': text}


def WATCH(lesson, text):
    return {'kind': 'watch', 'lesson': lesson, 'text': text}


def BROWSER(title):
    return {'kind': 'process_browser', 'title': title}


def LAYOUT(text):
    return {'kind': 'layout', 'text': text}


BOOK = {
    'name': 'The Smithing Guide',
    'landing': ('A working smith\'s field guide. Each entry explains one part of the craft; the cards show this server\'s own '
                'recipes, metals and settings, and the $(item)Watch$() buttons replay the work in a short demonstration.$(br2)'
                'New to the forge? Start with $(l:first_workshop/getting_started)Getting Started$(/l). Stuck? '
                '$(l:help/troubleshooting)Troubleshooting$(/l) lists what each refusal means and what to do next.'),
    'subtitle': 'Immersive Smithing',
}

CATEGORIES = [
    ('first_workshop', 'First Workshop', 'Setting up a smithy, the tools, and the route from metal to finished piece.',
     'immersive_smithing:smithing_guide', 0),
    ('forge', 'The Forge', 'Fuel and fire, molten metal, the pattern book, heating the billet and casting.',
     'immersive_smithing:smiths_forge', 1),
    ('anvil', 'Anvil and Quench', 'Shaping on the anvil, the quench in the trough, and fitting components.',
     'immersive_smithing:smiths_anvil', 2),
    ('finished', 'Finished Equipment', 'Quality, the Maker\'s Mark, refinement at the grindstone, and melting pieces down.',
     'minecraft:iron_sword', 3),
    ('materials', 'Materials and Integrations', 'Metals and units, netherite, modded equipment, automation and JEI.',
     'minecraft:iron_ingot', 4),
    ('atlas', 'Process Atlas', 'Every process a piece can be shaped by: its parts, faces, order, fittings and quench.',
     'immersive_smithing:hot_workpiece', 5),
    ('help', 'Help and Controls', 'Work views and controls, demonstrations, and what to do when something is refused.',
     'minecraft:compass', 6),
]

# Each entry: id (category/leaf), chapter (a 1.3.0 chapter whose title key it keeps) or name, icon, sortnum, pages.
ENTRIES = [
    # ======================================================================================================== First Workshop
    dict(id='first_workshop/getting_started', chapter='getting_started', icon='immersive_smithing:smiths_forge', sortnum=0, pages=[
        T('Your first workshop',
          'Most metal equipment is made here, by hand, instead of at a crafting table. You need a $(item)Smith\'s Forge$(), a '
          '$(item)Smith\'s Anvil$(), a $(item)Smith\'s Trough$() of water, $(item)tongs$() and a $(item)hammer$(). Stone tools '
          'are enough to make Masterwork pieces.'),
        LAYOUT('A layout that works: forge, anvil and trough side by side, a step apart, with room to stand in front. It is a '
               'suggestion, not a structure: any arrangement within reach works.'),
        T('The route of a piece',
          '$(li)Melt metal in the forge and light the fire.$(li)Pin a pattern in the pattern book.$(li)Commit it at the billet '
          'tray: the metal and components are reserved.$(li)Heat the billet evenly, then draw it with tongs.'
          '$(li)Shape it on the anvil, reheating as needed.$(li)Quench it in the trough.$(li)Fit any components and collect it.'),
        T('Nothing is rushed',
          'There are no timers. A piece only cools while it is out of the fire and in a loaded world, and every step can be '
          'repeated: reheat a cooled piece on the forge\'s rest, lift a quench and lower it again, turn the piece over. '
          'Mistakes cost a little quality, never the piece.'),
        RECIPE('minecraft:iron_sword'),
        WATCH('first_workshop', 'Setting up: the four stations, the tools, and the order the work goes in.'),
        WATCH('first_sword', 'A whole iron sword, from loading the forge to collecting it, in chapters you can skip between.'),
    ]),
    dict(id='first_workshop/smithing_tongs', chapter='smithing_tongs', icon='immersive_smithing:iron_smithing_tongs', sortnum=1, pages=[
        T('Carry hot metal',
          'Tongs commit and draw billets and carry workpieces between the forge, the anvil, the reheat rest and the trough. A '
          'carried piece cools in the air, but only while you carry it in a loaded world; it never cools while you are offline '
          'or its chunk is unloaded.'),
        T('Dropped tongs',
          'Sneak-use loaded tongs in the air to set a workpiece aside into your inventory as a $(item)Hot Workpiece$() with all '
          'its heat and shaping kept. Use empty tongs in the air to grip a Hot Workpiece again. If you drop the tongs or die, '
          'the piece stays in them.'),
        T('Recycle a workpiece',
          'Sneak-use loaded tongs on the forge\'s basin, then again within a few seconds to confirm: the workpiece melts back. '
          'Its shaping is lost, its recoverable metal returns to the basin, and components not yet fitted come back to you.'),
        WATCH('draw_and_transport', 'Gripping the billet, drawing it, carrying it and setting it down where it belongs.'),
        WATCH('interrupted_work', 'What happens to a piece when tongs are dropped or a station breaks, and how to carry on.'),
    ]),
    dict(id='first_workshop/tool_tiers', chapter='tool_tiers', icon='immersive_smithing:diamond_smithing_hammer', sortnum=2, pages=[
        T('Durability and recovery',
          'Tongs and hammers come in stone, iron, diamond and netherite: they are workshop tools crafted at a table, not metals '
          'melted in the forge. Better tools last longer, and a better hammer recovers slightly faster between blows.'),
        FACTS('tools', 'This server\'s tools'),
        T('Skill still matters',
          'Tiers never add quality on their own: a careful smith makes Masterwork equipment with stone tools. Repair tools '
          'with their material at an anvil; Unbreaking and Mending work on them. Tool wear never destroys a workpiece in the '
          'tongs.'),
        WATCH('tool_tiers', 'The four tiers side by side, and what actually changes between them.'),
    ]),

    # ================================================================================================================ Forge
    dict(id='forge/smiths_forge', chapter='smiths_forge', icon='immersive_smithing:smiths_forge', sortnum=0, pages=[
        T('Load and light',
          'Metal goes in the basin at the back of the top, fuel in the firebox below. Light the fuel and the metal melts into '
          'the basin. Sneak-use with an empty hand takes back unmelted metal (top) or fuel that is not burning (bottom).'),
        T('Its working parts',
          '$(li)The $(item)billet tray$(), front of the top: commit, turn and draw.$(li)The $(item)bellows$() and handle, on the '
          'side.$(li)The $(item)reheat rest$(), across the mouth of the fire.$(li)The $(item)pattern book$(), right rim, with the '
          'pinned drawing.$(li)Reserved $(item)components$(), left rim.'),
        T('Between heats',
          'Once nothing is heating and the burning fuel has burnt down, the fire banks: it stays lit for a while without '
          'using fuel, so a piece put back on the rest lights the next fuel by itself.'),
        T('Breaking it',
          'A forge with molten metal or a billet on its tray cannot be broken in survival: cast the metal or cancel the job '
          'first. A piece on the rest drops with all its progress.'),
        FACTS('forge', 'This server\'s forge'),
        WATCH('forge_targets', 'Every part of the forge you can use, one at a time, with the hand that uses it.'),
    ]),
    dict(id='forge/fuels_and_ignition', chapter='fuels_and_ignition', icon='minecraft:flint_and_steel', sortnum=1, pages=[
        T('Solid fuel',
          'Right-click the lower half with fuel, then light it with an igniter. The fire burns fuel while it has something to '
          'heat: metal to melt, a billet on the tray or a piece on the rest. Between heats it banks for a while, then goes '
          'out.'),
        TAG('immersive_smithing:forge_fuels', 'book.immersive_smithing.tag.fuels',
            'What burns here: the forge fuels of this server (a pack can change them).'),
        TAG('immersive_smithing:forge_igniters', 'book.immersive_smithing.tag.igniters',
            'What lights it. A metal that needs no ignition starts heating as soon as it has fuel.'),
        T('Lava',
          'Lava is different: pour a lava bucket into the lower half and it heats the forge straight away, with no ignition. '
          'An empty bucket scoops a full bucket back out.', migrate=('fuels_and_ignition', 1)),
        T('Recover unused fuel',
          'Sneak-use with an empty hand on the lower half to take back fuel that is not burning.',
          migrate=('fuels_and_ignition', 2)),
        WATCH('fuel_and_ignition', 'Solid fuel and lighting it, the lava alternative, recovering fuel, and a banked fire.'),
    ]),
    dict(id='forge/pattern_book', chapter='pattern_book', icon='immersive_smithing:smithing_guide', sortnum=2, pages=[
        T('Plan without spending',
          'Use the book on the forge\'s rim (or empty tongs on a ready forge with nothing pinned). Patterns you can make now '
          'come first; the rest are dimmed with exactly what they still need. Choosing one $(item)pins$() it beside the tray. '
          'Nothing is reserved yet.'),
        T('Finding a pattern',
          'Type to search by name, or $(item)@mod$() for one mod. Tab changes the category; the arrow keys choose and Enter '
          'pins; F or a right-click stars a favourite, which comes first from then on. The last pattern chosen is offered '
          'again as $(o)Repeat last$().'),
        T('Commit',
          'Use the billet tray with empty tongs. Everything is checked again; then the metal is reserved, the exact components '
          'leave your inventory into the job\'s escrow, and a dark billet is cast on the tray.'),
        T('Cancel',
          'Before the billet is drawn, sneak-use the tray with an empty hand, twice: the metal is free again and the '
          'components come back to you, exactly once. The pattern stays pinned, so the next piece only needs another commit.'),
        WATCH('plan_commit_cancel', 'Pinning costs nothing; committing reserves; one confirmed cancel refunds once.'),
    ]),
    dict(id='forge/heating_the_billet', chapter='heating_the_billet', icon='minecraft:blaze_powder', sortnum=3, pages=[
        T('Air and fire',
          'A lit fire alone brings the billet only to a low working heat. Each stroke of the bellows drives the fire hotter for '
          'a few seconds. The billet has three zones, each with its own heat: watch them glow from dark through red, cherry '
          'and orange to yellow. The status names the heat in words too.'),
        T('Even heat',
          'The middle of the tray is hottest. Turn (move) the billet along the tray with tongs so both ends get their share. '
          'An uneven billet still draws, but heats worse: how evenly and how well it was heated is recorded when it is drawn '
          'and becomes most of its Forge score.'),
        T('Workable and ideal',
          'Every metal has a $(item)workable$() band and, inside it, an $(item)ideal$() band. Draw the billet once even its '
          'coolest zone is workable; ideal across all three is best. Above the bands the metal builds $(item)scale$(), which '
          'costs quality; hammering knocks some of it off again.'),
        MATERIAL('minecraft:iron'),
        FACTS('work', 'This server\'s rules'),
        WATCH('even_heat', 'Three zones, a bellows stroke, turning the billet, and drawing it at the right heat.'),
        WATCH('overheat_and_scale', 'Too cold, uneven, too hot: what each looks like and how to correct it.'),
    ]),
    dict(id='forge/casting', chapter='casting', icon='minecraft:iron_ingot', sortnum=4, pages=[
        T('Cast ingots',
          'Open the pattern book on a ready forge. Above the patterns, the Cast panel turns free molten metal back into '
          'ingots: 9 units make one. Choose how many with - and + (Shift steps by 10) or All; the line below shows exactly '
          'what you get. Press Cast. Metal reserved by a committed job is never cast.', migrate=None),
        T('Nuggets and remainders',
          'Metal that does not make a whole ingot stays molten. Cast it as nuggets where the metal has them, or add more of the '
          'same metal. Copper and netherite have no nuggets.', migrate=None),
        T('Nothing else changes',
          'Casting needs no fuel and gives no quality, maker\'s mark or experience. The items go straight into your inventory, '
          'and casting stops when it is full.', migrate=None),
        FACTS('casting', 'This server\'s casting'),
        WATCH('recycle_and_cast', 'Recycling a piece, what comes back, and casting free metal while a remainder stays.'),
    ]),
]

ENTRIES += [
    # ======================================================================================================= Anvil and Quench
    dict(id='anvil/smiths_anvil', chapter='smiths_anvil', icon='immersive_smithing:smiths_anvil', sortnum=0, pages=[
        T('Place and retrieve',
          'Use loaded tongs on the anvil to set the piece down, and empty tongs to pick it up. The anvil holds one piece, or '
          'one finished item waiting to be collected. While someone works at it, nobody else can take the piece.'),
        T('If the anvil breaks',
          'The piece drops as a $(item)Hot Workpiece$() item with all its progress. Use empty tongs in the air to pick it up, '
          'or place it on another anvil.'),
        T('Repairs and names',
          'The Smith\'s Anvil does not repair or rename items; that is still the vanilla anvil\'s job. Sneak-use it with a '
          'finished piece in hand to engrave a $(l:finished/makers_mark)Maker\'s Mark$(/l).'),
        WATCH('anvil_basics', 'The marked part, the right face, the right order, light and heavy blows, and the metal moving.'),
    ]),
    dict(id='anvil/shaping', chapter='shaping', icon='immersive_smithing:iron_smithing_hammer', sortnum=1, pages=[
        T('Strike the marks',
          'Chalk marks outline what is left to do: draw out a blade, punch an eye, spread a bit, dish a plate. Aim at a marked '
          'part and strike with a hammer in hand. Where inside the part you hit does not matter; doing the right part, in '
          'order, at the right heat does.'),
        T('Heat',
          'Metal below its workable heat does not move: put the piece on the forge\'s lower front reheat rest, where its tang '
          'protrudes in view, and all its shaping stays. Use empty tongs on the rest to take it back once glowing. At the '
          'ideal heat every blow is clean.'),
        T('Light and heavy blows',
          'Hold $(k:key.immersive_smithing.heavy) for a heavy blow. It does rough work (drawing, spreading, punching) faster, but '
          'it mars finishing work. A heavy blow takes longer to recover from; neither blow waits on a timer.'),
        T('Turn it over',
          'Some parts are on the other face: turn the piece with $(k:key.immersive_smithing.flip) or a use-click. A part whose '
          'work is done saturates: more blows there only leave marks, and a few clean blows at the ideal heat smooth marks '
          'out again.'),
        T('Order',
          'Some parts need others first: a point needs its blade drawn, an edge is dressed last. The status names the next '
          'part, and a refused blow says why: too cold, the other face, or another part first.'),
        WATCH('turn_and_reheat', 'Turning the piece, taking it to the rest to reheat, and bringing it back with its work intact.'),
        WATCH('marks_and_recovery', 'A wrong or heavy finishing blow, the marks it leaves, and the clean blows that recover it.'),
    ]),
    dict(id='anvil/smiths_trough', chapter='smiths_trough', icon='immersive_smithing:smiths_trough', sortnum=2, pages=[
        T('Fill with water',
          'Use water buckets on the trough. Each bucket is good for several quenches, and pipes can supply water too.'),
        FACTS('trough', 'This server\'s trough'),
        T('Quench',
          'Hold the shaped piece in tongs and lower it in: it crosses the waterline and starts to hiss. Keep it under while it '
          'hisses; when the hiss subsides and the steam clears, lift it with empty tongs. Anything from the end of the hiss to '
          'a while after is a perfect quench.'),
        T('Interruptions',
          'Lifted before it touches the water, nothing is used. Lifted early, it keeps its progress: lower it again to finish '
          '(each extra dip costs a little quality). A piece left in very long cools completely and costs a little more. Its '
          'water is used once, when it first goes under.'),
        WATCH('quench', 'Lowering through the waterline, holding, the cues that it is done, and lifting it out.'),
        WATCH('quench_interruptions', 'Lifting before the water, lifting early, dipping again and leaving it too long.'),
    ]),
    dict(id='anvil/fitting', chapter='fitting', icon='minecraft:stick', sortnum=3, pages=[
        T('After the quench',
          'A piece that needs a handle, straps or other parts comes out of the trough cooled but unfinished. Lay it on the '
          'anvil: the components committed with it wait on the tray beside it. They were reserved at the forge and are '
          'exactly the ones that will be fitted.'),
        T('Fit',
          'Use the anvil with an empty hand (or the work view) to fit each component into its marked socket. With the last one '
          'the finished item appears on the anvil: take it. A container a component leaves behind (a bucket) comes back to '
          'you.'),
        T('Pieces without components',
          'A piece whose process has no fittings is finished as it leaves the water and goes straight to your inventory.'),
        WATCH('fitting', 'Components already reserved, their sockets, each fitting, and collecting the finished piece.'),
    ]),

    # ===================================================================================================== Finished Equipment
    dict(id='finished/equipment_quality', chapter='equipment_quality', icon='minecraft:iron_sword', sortnum=0, pages=[
        T('Forge: durability',
          'Smithed items carry two scores from 0 to 100. The $(item)Forge score$() comes from heating the billet (most of it) '
          'and from the quench. It scales wear per hit so the piece lasts longer, while its nominal maximum durability number '
          'stays unchanged.'),
        T('Anvil: efficacy',
          'The $(item)Anvil score$() comes from the shaping: every required part, the heat each blow was struck at, the right '
          'kind of blow, and marks left behind. It sets efficacy: attack damage for weapons, mining speed for tools and '
          'armour points for armour.'),
        QUALITY('effects'),
        T('Reading a piece',
          'The label averages both scores. Hold Shift over a piece for its two scores and what they do. Shields and horse '
          'armour keep their own defence; their scores only show the work.'),
        WATCH('quality_and_mark', 'Reading the scores and grade of a finished piece, and engraving it.'),
    ]),
    dict(id='finished/faulty_equipment', chapter='faulty_equipment', icon='minecraft:iron_ingot', sortnum=1, pages=[
        T('What Faulty means',
          'Faulty items work, but poorly. New work only becomes Faulty when the server lets metal burn: metal held far too hot '
          'for too long burns, with a warning first. Pieces from before 1.3.0 and found pieces keep the grade they had.'),
        QUALITY('effects'),
        T('How to recover',
          'The grindstone cannot refine Faulty items. Melt them down at a forge of their metal and forge again: see '
          '$(l:finished/reforging)Reforging$(/l).'),
        FACTS('work', 'This server\'s rules'),
    ]),
    dict(id='finished/makers_mark', chapter='makers_mark', icon='minecraft:name_tag', sortnum=2, pages=[
        T('Every piece knows its smith',
          'A finished piece records who completed it: hover over it and it says Crafted by you. The mark stays through '
          'repairs, enchanting, dyeing and elemental upgrades; only melting the piece down removes it.'),
        T('Title and inscription',
          'Engrave it whenever you like: sneak-use a Smith\'s Anvil with the finished piece in hand to give it a title and a '
          'few lines. A stamp rings out on the anvil once the inscription is accepted. Faulty work cannot be signed.'),
        FACTS('signing', 'This server\'s marks'),
        T('Found gear',
          'Equipment from chests and treasure carries an honest grade of its own, never better than Standard, so a Fine or '
          'Masterwork piece was always made by a smith.'),
    ]),
    dict(id='finished/smiths_grindstone', chapter='smiths_grindstone', icon='immersive_smithing:smiths_grindstone', sortnum=3, pages=[
        T('Rest a piece at the wheel',
          'Use the grindstone while holding a finished, smithed piece: it rests by the wheel and the price of one pass is '
          'shown. Switch between durability and efficacy with your use button in the work view, or '
          '$(k:key.immersive_smithing.next_part).'),
        T('Hold it to the wheel',
          'Hold the edge to the turning wheel (hold use, or hold the click in the work view) for one pass. The experience is '
          'charged, and the score raised, only when the pass completes; lift it early and nothing happens and nothing is '
          'charged.'),
        QUALITY('refinement'),
        T('Take it back',
          'Sneak-use with an empty hand. A piece that was never graded starts from Standard. Faulty items cannot be refined, '
          'and the scores stop at 100.'),
        WATCH('grindstone', 'Resting a piece, the quote, choosing the aspect, a cancelled pass and a completed one.'),
    ]),
    dict(id='finished/reforging', chapter='reforging', icon='minecraft:lava_bucket', sortnum=4, pages=[
        T('Recover the metal',
          'Metal equipment the forge recognises can go back into a forge of its metal: enchanted, Faulty or anything in '
          'between. Use it on the basin. The metal it is worth on this server returns to the basin.'),
        T('What is lost',
          'Enchantments, quality, custom names and repair history are lost when it melts. Datapacks can mark special items as '
          'not recyclable. An unfinished workpiece is recycled only on purpose: sneak-use the basin with it, twice.'),
        T('Two steps, on purpose',
          'Putting a piece in the basin does not melt it yet. Until the fire has melted it, sneak-use the top with an empty '
          'hand while the fire is out to take it back unchanged. Once it has melted it is gone for good. A workpiece in tongs '
          'asks twice before it melts.'),
        WATCH('recycle_and_cast', 'Confirming a recycle, what returns and what is lost, and casting the free metal.'),
    ]),
]

ENTRIES += [
    # ============================================================================================= Materials and Integrations
    dict(id='materials/material_families', chapter='material_families', icon='minecraft:iron_ingot', sortnum=0, pages=[
        T('One family per forge',
          'Every metal belongs to a material family: iron, gold, copper, netherite, and metals from other mods found through '
          'their forge:ingots tags.', migrate=('material_families', 0)),
        T('Material units',
          'Items are worth material units: a nugget is 1, an ingot or raw ore is 9 and a storage block is 81. A forge holds one '
          'family at a time; a pattern costs its metal in units, the card of each recipe says how many.'),
        T('Melting speed',
          'Families melt at different speeds. Gold melts quickly, netherite slowly.', migrate=('material_families', 2)),
        MATERIAL('minecraft:iron'),
        MATERIAL('minecraft:gold'),
        WATCH('materials_and_units', 'One family per forge, units, a refused metal, and casting to empty the forge.'),
    ]),
    dict(id='materials/netherite', chapter='netherite', icon='minecraft:netherite_ingot', sortnum=1, pages=[
        T('Forge directly',
          'Netherite equipment is forged directly from netherite ingots: no smithing template and no diamond equipment. It is '
          'listed dimmed, with what it still needs, while the forge holds too little.'),
        RECIPE('minecraft:netherite_sword'),
        T('Modded upgrades',
          'The same goes for other mods\' smithing-table upgrades, such as netherite shields and weapons: they are forged from '
          'the metal, in the shape of the item they used to upgrade, and the smithing-table recipe is disabled.',
          migrate=('netherite', 1)),
        TAG('immersive_smithing:netherite_fuels', 'book.immersive_smithing.tag.netherite_fuels',
            'The heat netherite needs on this server: lava, unless the server changed it. Lava needs no ignition.'),
        MATERIAL('minecraft:netherite'),
        WATCH('netherite', 'Netherite forged directly, with the heat it needs, and how that differs from an upgrade.'),
    ]),
    dict(id='materials/modded_equipment', chapter='modded_equipment', icon='minecraft:iron_axe', sortnum=2, pages=[
        T('Finding modded metals',
          'Immersive Smithing finds metals from other mods through their forge:ingots, nuggets, storage_blocks and '
          'raw_materials tags, and studies the crafting recipes of weapons, tools, armor and metal shields.',
          migrate=('modded_equipment', 0)),
        T('Recipe detection',
          'When a weapon, tool or armor piece is made mostly of one metal (the one it is repaired with), its recipe becomes a '
          'smithing recipe and that recipe is disabled. Sticks, leather and small fittings of another metal are components '
          'taken from your inventory.', migrate=('modded_equipment', 1, 0, 2)),
        T(None,
          'A metal shield built on a wooden base shield only needs the metal: the base is not required. A recipe that only '
          'reshapes a finished piece, such as a sword made into a spear, still works at the crafting table and keeps the '
          'piece\'s quality.', migrate=('modded_equipment', 1, 2, 4)),
        T(None,
          'Recipes that mix two metals, or are otherwise unclear, are skipped and still crafted normally. Datapacks can add or '
          'override anything.', migrate=('modded_equipment', 1, 4, 6)),
        T('Spartan Weaponry',
          'Spartan Weaponry is supported out of the box: every metal weapon, including throwing weapons, longbows and heavy '
          'crossbows, has its own recipe and anvil pattern. The studded club and cestus need only their iron.',
          migrate=('modded_equipment', 2, 0, 2)),
        T(None,
          'Arrows and bolts are still crafted. A thrown weapon keeps its quality in flight, and arrows share the quality of the '
          'bow or crossbow that fires them.', migrate=('modded_equipment', 2, 2, 4)),
        T('Epic Fight and Simply Swords',
          'Epic Fight\'s metal weapons come with built-in forge recipes that need no setup, netherite ones forged from '
          'netherite directly. Simply Swords\' metal weapons are found automatically and forged on an anvil pattern of their '
          'shape. Quality counts once, in either hand and in battle mode.'),
        T(None,
          'Runic weapons, rerolls and unique weapons are still made or found the way their mod intends. Found weapons can '
          'carry quality and be refined at the grindstone, and unique weapons can\'t be melted down. Epic Knights has '
          '$(l:materials/epic_knights)its own entry$(/l).'),
        T('The current answer',
          'A mod being installed does not prove a recipe is active: a pack can disable a route. The recipe cards in this book '
          'and JEI show what this server forges. Operators can run /immersivesmithing recipe <item> to see every decision '
          'about an item.'),
        FACTS('integrations', 'This server\'s integrations'),
        WATCH('recipe_routes', 'A replaced recipe, a native route that is kept, an external one, and finding the answer.'),
    ]),
    dict(id='materials/epic_knights', chapter='epic_knights', icon='minecraft:iron_chestplate', sortnum=3, pages=[
        T('Upgrades',
          'Metal equipment follows the loaded native recipes. A structural upgrade consumes the exact base piece, added metal '
          'and every fitting: the recipe card shows them. Forge and anvil scores and the maker are renewed; supported names, '
          'enchantments, decorations and proportional wear survive.'),
        T(None,
          'Rings and mail have fractional metal content. The forge rounds the final charge up once; recycling rounds known '
          'content down. Minor plating and other materials are not returned. Direct melting of fractional components is '
          'unavailable.', migrate=('epic_knights', 1)),
        T(None,
          'Gilding, darkening, dyes, heraldry, trims, attachments, ammunition and alloys keep their native processes. Cosmetic '
          'changes keep quality and the original maker. Visors use the native swap; rare gear keeps its original acquisition. '
          'Shields retain native blocking, and horse armor retains native protection.', migrate=('epic_knights', 2)),
        T(None,
          'Fire or unload guns before upgrading or melting them; refinement keeps the loaded stack intact. Supported shots use '
          'the firing weapon’s quality once, without changing loading or ammunition. Overgeared, TerraFirma and '
          'TerraFirmaGreg bridges retain their own manufacturing and equipment effects.', migrate=('epic_knights', 3)),
        WATCH('epic_knights_upgrades', 'With Epic Knights installed: an exact-base upgrade, what it keeps, and native routes.'),
    ]),
    dict(id='materials/automation', chapter='automation', icon='minecraft:hopper', sortnum=4, pages=[
        T('Feed your stations',
          'Hoppers and pipes can feed metal and fuel into a forge and water into a trough, through the faces this server '
          'allows. Comparators read the forge and the trough.'),
        FACTS('automation', 'This server\'s faces'),
        T('Work by hand',
          'Automation can never pin a pattern, commit a job, heat or draw a billet, shape, quench or fit: every item is made '
          'by a smith.'),
        WATCH('automation_boundaries', 'The faces that take metal, fuel and water, and the work that still needs a smith.'),
    ]),
    dict(id='materials/jei', chapter='jei', icon='minecraft:knowledge_book', sortnum=5, pages=[
        T('Browse recipes',
          'With Just Enough Items installed, every smithing recipe, including those detected from other mods, appears in the '
          'Smithing category. It shows the metal, the components, the anvil pattern and the Forge, Anvil and Trough steps.',
          migrate=('jei', 0)),
        T('Replaced recipes',
          'Crafting recipes that smithing replaced are not shown. Recipes it keeps, such as one that reshapes a finished '
          'piece, still appear in their usual categories.', migrate=('jei', 1)),
        T('Demonstrations',
          'Hold $(k:key.ponder.ponder) (Ponder) over a station, tongs, a hammer or a hot workpiece, in JEI or your inventory, '
          'to watch how it is used. Every demonstration is also listed under $(l:help/demonstrations)Demonstrations$(/l).'),
    ]),

    # ===================================================================================================== Help and Controls
    dict(id='help/work_views', chapter='work_views', icon='minecraft:spyglass', sortnum=0, pages=[
        T('Two views',
          '$(item)Cinematic$() flies the camera to a framed view of the station when you start hands-on work; $(item)World$() '
          'never moves the camera. Both use the same rules and reach the same quality. Change it in the client config, or '
          'with $(k:key.immersive_smithing.camera_mode).'),
        T('In a work view',
          'Point at a part and click, or choose parts with the arrow keys and act. Your attack button acts, your use button is '
          'the second action. Number keys or a click on the hotbar take another tool in hand; a tool over the hotbar comes into '
          'it when clicked. Pointing at a finished piece, one at the wheel or the drawing shows its tooltip.'),
        CONTROLS('work'),
        CONTROLS('work_more'),
        T('Stations side by side',
          'A movement key, or the pointer resting at the edge of the screen, flies over to the station beside yours; where '
          'there is none, a movement key leaves. Escape, the inventory key or the work-at-station key leave at once; the chat '
          'key leaves and opens the chat.'),
        CONTROLS('world'),
        CONTROLS('world_more'),
        T('Comfort',
          'Reduced motion cuts instead of flying and keeps animations small; the smith\'s body animations, the stations\' '
          'moving parts and the tutorials\' camera have their own options. Heat and progress are always also named in words, '
          'never shown by colour alone.'),
        T('Help while working',
          'Tap $(k:key.immersive_smithing.help) at a station for the page about what you are doing or the last refusal; hold '
          'it to watch. It first ends a held action (an edge on the wheel, a piece held in the water) and leaves the view; to '
          'work again, use the station again. The server does not pause while you read.'),
        WATCH('work_views_and_controls', 'One operation in the Cinematic and World views, with the keyboard, and leaving.'),
    ]),
    dict(id='help/troubleshooting', chapter='troubleshooting', icon='minecraft:barrier', sortnum=1, pages=[
        T('Nothing to commit',
          'Make sure the metal has melted (the basin glows) and a pattern is pinned: use the book on the rim. The pinned '
          'drawing beside the tray shows what will be made. A pattern of another metal than the basin\'s is refused.'),
        T('Patterns listed dimmed',
          'Patterns you cannot make yet are dimmed with what they still need: more metal, a component such as sticks, or a '
          'requirement of another mod.'),
        T('The piece will not shape',
          'It is too cold (reheat it on the forge\'s rest), the part is on the other face (turn it over), or another part '
          'must be done first. The status and the refusal message say which.'),
        T('Where did my piece go?',
          'Check the $(item)reheat rest$() across the lower front mouth of the forge (separate from the top billet tray): its '
          'HUD names any piece resting there, and empty tongs take it out. To empty loaded tongs safely, sneak-use in the air; '
          'empty tongs in the air grip a Hot Workpiece back.'),
        T('The station is busy',
          'One smith works a station at a time. A committed job stays its smith\'s for a while after they last touched it; '
          'after that anyone may work, draw or cancel it. Claims and spawn protection are respected.'),
        T('Missing or unexpected recipe',
          'A recipe may be replaced, disabled or excluded by the pack. Operators can run /immersivesmithing report, '
          '/immersivesmithing process and /immersivesmithing recipe <item> to see why. After changing the server config, run '
          '/immersivesmithing reload.'),
        FACTS('work', 'This server\'s rules'),
        WATCH('shared_workshop', 'Two smiths at one workshop: a busy station, letting go, and handing a job over.'),
    ]),
    dict(id='help/demonstrations', name='Demonstrations', icon='minecraft:ender_eye', sortnum=2, pages=[
        T('Watch the work',
          'Short demonstrations of every station and process. They run in their own little world: nothing in them touches your '
          'inventory, your stations or the server. Use the arrows to step through, and Escape to come back to this page.'),
    ] + [WATCH(lesson, '') for lesson in (
        'first_workshop', 'first_sword', 'forge_targets', 'fuel_and_ignition', 'materials_and_units', 'plan_commit_cancel',
        'even_heat', 'overheat_and_scale', 'draw_and_transport', 'anvil_basics', 'turn_and_reheat', 'marks_and_recovery',
        'quench', 'quench_interruptions', 'fitting', 'grindstone', 'quality_and_mark', 'recycle_and_cast', 'tool_tiers',
        'work_views_and_controls', 'shared_workshop', 'interrupted_work', 'automation_boundaries', 'recipe_routes',
        'netherite', 'epic_knights_upgrades')]),
]

# ============================================================================================================== Process Atlas
ATLAS = [
    ('straight_blade', 'minecraft:iron_sword', 'Long blades: swords, longswords, greatswords, rapiers. The tang first, then the '
     'long draw of the blade, then the point; the edge is dressed last, on the back face.'),
    ('short_blade', 'immersive_smithing:hot_workpiece', 'Daggers and knives: a compact piece with close-set parts. The same order '
     'as a long blade, in less metal, so each part fills quickly.'),
    ('curved_blade', 'immersive_smithing:hot_workpiece', 'Katanas, sabres and glaives: the blade is drawn straight, then the curve '
     'is set, and the edge is dressed on the back face after the curve.'),
    ('curved_thrown', 'immersive_smithing:hot_workpiece', 'Boomerangs and chakrams: two arms drawn out, then bent to join, then '
     'balanced on the back face.'),
    ('polearm_head', 'immersive_smithing:hot_workpiece', 'Spears, halberds, glaives and javelins: a socket punched for the shaft, '
     'the head drawn, the point set, the edges dressed on the back face.'),
    ('chopping_head', 'minecraft:iron_axe', 'Axes: the eye punched first, the cheeks formed around it, the bit spread wide, and '
     'the edge dressed on the back face.'),
    ('pick_head', 'minecraft:iron_pickaxe', 'Pickaxes: the eye punched, both arms drawn out to their points, and the head curved '
     'on the back face once both arms are done.'),
    ('hammer_head', 'immersive_smithing:hot_workpiece', 'Hammers, maces and flails: a socket punched, the neck formed, the head '
     'upset, and its flanges raised on the back face.'),
    ('digging_plate', 'minecraft:iron_shovel', 'Shovels and hoes: the socket formed, the blade spread into a plate, and dished on '
     'the back face.'),
    ('armor_plate', 'minecraft:iron_chestplate', 'Armour: the front rim rolled, the plate dished, the back rim rolled, and the '
     'surface planished on the back face. Straps, linings and fittings follow the quench.'),
    ('shield_hardware', 'minecraft:shield', 'Shield hardware: the two rims spread, the boss dished, and the surface planished on '
     'the back face. The backing and strap are fitted after the quench.'),
    ('ranged_hardware', 'minecraft:crossbow', 'Longbow and heavy crossbow hardware: both limbs drawn and the riser formed, then the '
     'limbs tempered together on the back face. String, grip and stock are fitted after the quench.'),
    ('katar_blade', 'immersive_smithing:hot_workpiece', 'Katars and punch daggers: the transverse tang formed, the wide thrusting '
     'blade drawn, the point set, and both edges dressed on the back face. Grip and guard bars fit after the quench.'),
    ('beaked_head', 'immersive_smithing:hot_workpiece', 'Crowbills and war-picks: the socket eye punched, the hammer poll shaped, '
     'the beak drawn to a point, and the piercing curve set on the back face.'),
    ('generic', 'immersive_smithing:hot_workpiece', 'The fallback for anything without its own process: the body roughed out, the '
     'end formed, and the surface dressed on the back face. Its parts are honest about the piece; they never pretend to be a '
     'blade.'),
]

ENTRIES += [
    dict(id='atlas/overview', name='Reading the Atlas', icon='immersive_smithing:hot_workpiece', sortnum=-1, pages=[
        T('What a process is',
          'Every smithing recipe is shaped by a $(item)process$(): the parts the piece needs, which face each is struck on, the '
          'order, the kind of blow that suits it, the components fitted after the quench, and the quench itself.'),
        T('Reading a card',
          'The strip runs from the tang (left) to the tip (right), a row per part: solid on the front face, hatched on the '
          'back, outlined for either. Rough work (drawing, spreading, punching) welcomes heavy blows; finishing does not.'),
        BROWSER('Every process on this server'),
        PROCESS('selected'),
        MADE_THIS_WAY('selected'),
        T('This server and examples',
          'Cards marked $(o)this server$() come from the server you are playing on; a datapack can change any process or add '
          'its own, and the list before this page shows them all. Demonstrations use the bundled processes as examples; a '
          'datapack\'s process is taught by the general anvil lesson unless a resource pack maps it to one.'),
    ]),
] + [
    dict(id=f'atlas/{profile}', name=None, process=profile, icon=icon, sortnum=i, pages=[
        PROCESS(f'immersive_smithing:{profile}'),
        MADE_THIS_WAY(f'immersive_smithing:{profile}'),
        T(None, text),
        WATCH(f'atlas_{profile}', ''),
    ]) for i, (profile, icon, text) in enumerate(ATLAS)
]


# Page anchors: help (client/guide/HelpTopics.java) and links name a page by anchor, never by its number. Entry -> anchor ->
# the title of the page that carries it; tools/generate_guide.py writes the anchor into that page and checks that every
# anchor HelpTopics uses exists.
ANCHORS = {
    'first_workshop/smithing_tongs': {'carry': 'Carry hot metal', 'dropped': 'Dropped tongs', 'recycle': 'Recycle a workpiece'},
    'first_workshop/tool_tiers': {'tiers': 'Durability and recovery'},
    'forge/smiths_forge': {'load': 'Load and light', 'parts': 'Its working parts', 'banked': 'Between heats', 'breaking': 'Breaking it'},
    'forge/fuels_and_ignition': {'fuel': 'Solid fuel', 'lava': 'Lava', 'recover': 'Recover unused fuel'},
    'forge/pattern_book': {'plan': 'Plan without spending', 'find': 'Finding a pattern', 'commit': 'Commit', 'cancel': 'Cancel'},
    'forge/heating_the_billet': {'air': 'Air and fire', 'even': 'Even heat', 'bands': 'Workable and ideal'},
    'forge/casting': {'cast': 'Cast ingots', 'remainders': 'Nuggets and remainders'},
    'anvil/smiths_anvil': {'place': 'Place and retrieve', 'broken': 'If the anvil breaks'},
    'anvil/shaping': {'marks': 'Strike the marks', 'heat': 'Heat', 'blows': 'Light and heavy blows', 'flip': 'Turn it over', 'order': 'Order'},
    'anvil/smiths_trough': {'fill': 'Fill with water', 'quench': 'Quench', 'interrupt': 'Interruptions'},
    'anvil/fitting': {'after': 'After the quench', 'fit': 'Fit'},
    'finished/smiths_grindstone': {'rest': 'Rest a piece at the wheel', 'wheel': 'Hold it to the wheel', 'take': 'Take it back'},
    'finished/makers_mark': {'mark': 'Every piece knows its smith', 'engrave': 'Title and inscription'},
    'finished/faulty_equipment': {'recover': 'How to recover'},
    'finished/reforging': {'two_steps': 'Two steps, on purpose'},
    'materials/material_families': {'family': 'One family per forge', 'units': 'Material units'},
    'help/work_views': {'views': 'Two views', 'help': 'Help while working'},
    'atlas/overview': {'browser': 'Every process on this server'},
    'help/troubleshooting': {'commit': 'Nothing to commit', 'dimmed': 'Patterns listed dimmed', 'shape': 'The piece will not shape',
                             'busy': 'The station is busy', 'recipe': 'Missing or unexpected recipe'},
}
