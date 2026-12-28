#!/usr/bin/env python3
"""Builds the Smithing Guide (Patchouli book) from tools/guide/content.py.

    python3 tools/generate_guide.py           # check (default): the book's JSON and lang lines match the source
    python3 tools/generate_guide.py --write   # write them

Writes data/immersive_smithing/patchouli_books/smithing_guide/book.json, the categories, entries and templates under
assets/immersive_smithing/patchouli_books/smithing_guide/en_us/, and the book's lines in every lang file: English from the
source; other languages only where a page is marked as still saying what a translated 1.3.0 guide section said
(tools/guide/legacy_guide.json, frozen from the 1.3.0 lang files), sentence by sentence. Everything else falls back to
English, as Minecraft does for any missing line.

Validation (both modes): every chapter of guide/GuideData.java has its entry; every lesson a button names exists in
guide/Lessons.java; every $(l:...) link and $(k:...) key resolves; templates exist for every page type; titled text
pages stay within what a book page holds.
"""
import importlib.util
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
CONTENT = ROOT / 'tools' / 'guide' / 'content.py'
LEGACY = ROOT / 'tools' / 'guide' / 'legacy_guide.json'
RES = ROOT / 'src' / 'main' / 'resources'
LANG = RES / 'assets' / 'immersive_smithing' / 'lang'
BOOK_DATA = RES / 'data' / 'immersive_smithing' / 'patchouli_books' / 'smithing_guide'
BOOK_ASSETS = RES / 'assets' / 'immersive_smithing' / 'patchouli_books' / 'smithing_guide' / 'en_us'
JAVA = ROOT / 'src' / 'main' / 'java' / 'com' / 'otectus' / 'immersivesmithing'
NS = 'immersive_smithing'
PKG = 'com.otectus.immersivesmithing.client.guide.'
LANGS = ['en_us', 'es_es', 'pt_br', 'ru_ru', 'zh_cn']
TITLED_LIMIT, UNTITLED_LIMIT = 330, 380

# Card templates: page type -> (component class, its JSON fields, extra components drawn by Patchouli).
TEMPLATES = {
    'recipe_card': ('RecipeCard', ['item', 'recipe'], []),
    'material_card': ('MaterialCard', ['family'], []),
    'process_card': ('ProcessCard', ['profile'], []),
    'process_examples': ('ProcessExamples', ['profile'], []),
    'process_browser': ('ProcessBrowser', [], [{'type': 'patchouli:header', 'text': '#title', 'x': -1, 'y': 0}]),
    'quality_card': ('QualityCard', ['aspect'], []),
    'live_facts': ('LiveFacts', ['topic'], [{'type': 'patchouli:header', 'text': '#title', 'x': -1, 'y': 0}]),
    'controls_card': ('ControlsCard', ['view'], [{'type': 'patchouli:header', 'text': '#title', 'x': -1, 'y': 0}]),
    'tag_strip': ('TagStrip', ['tag', 'label'], [{'type': 'patchouli:text', 'text': '#text', 'x': 0, 'y': 22, 'max_width': 116}]),
    'watch': ('WatchButton', ['lesson', 'entry'], [{'type': 'patchouli:text', 'text': '#text', 'x': 0, 'y': 26, 'max_width': 116}]),
}
CARD_Y = {'live_facts': 14, 'controls_card': 14, 'process_browser': 14}
CONTROL_TITLES = {'work': 'Your keys: work view', 'work_more': 'Your keys: work view (2)', 'world': 'Your keys: World view',
                  'world_more': 'Your keys: World view (2)'}

# Lines the cards, buttons and help use (kept with the book so a translator finds them together).
UI = {
    'book.immersive_smithing.card.unavailable': 'This card could not be drawn here (see the log). The rest of this entry still applies.',
    'book.immersive_smithing.card.loading': 'Reference data is still loading from the server.',
    'book.immersive_smithing.card.example': 'Example (as bundled; this server may differ)',
    'book.immersive_smithing.card.live': 'This server',
    'book.immersive_smithing.card.recipe.unknown_item': 'No such item: %s',
    'book.immersive_smithing.card.recipe.none': 'No smithing recipe makes this on this server. It is made another way (see Troubleshooting).',
    'book.immersive_smithing.card.recipe.metal': 'Metal: %s of %s',
    'book.immersive_smithing.card.recipe.components': 'Components (fitted after the quench):',
    'book.immersive_smithing.card.recipe.consumes': 'Consumes (melted into the piece):',
    'book.immersive_smithing.card.recipe.process': 'Process: %s',
    'book.immersive_smithing.card.recipe.replaces': 'Replaces the recipe %s',
    'book.immersive_smithing.card.recipe.auto': 'Found automatically from %s',
    'book.immersive_smithing.card.recipe.routes': '%s routes on this server; shown in turn.',
    'book.immersive_smithing.card.process.missing': 'This server has no such process.',
    'book.immersive_smithing.card.process.how': '(%s, %s)',
    'book.immersive_smithing.card.process.after': ' after %s',
    'book.immersive_smithing.card.process.more': '...and %s more parts (see JEI).',
    'book.immersive_smithing.card.process.fittings': 'Fitted after the quench: %s',
    'book.immersive_smithing.card.process.no_fittings': 'No fittings: finished as it leaves the water.',
    'book.immersive_smithing.card.process.quench': 'Quench: about %s s, at least %s%% under.',
    'book.immersive_smithing.card.process.examples': 'Made this way on this server:',
    'book.immersive_smithing.card.process.examples_count': '%s items use this process.',
    'book.immersive_smithing.card.process.examples_none': 'No recipe on this server uses this process.',
    'book.immersive_smithing.card.material.missing': 'This server has no metal %s.',
    'book.immersive_smithing.card.material.fuel_tag': 'Heats only with the fuels of %s.',
    'book.immersive_smithing.card.material.fuel_ignite': 'Any forge fuel, lit with an igniter.',
    'book.immersive_smithing.card.material.fuel_any': 'Any forge fuel; it lights by itself.',
    'book.immersive_smithing.card.material.heat': 'Heat bands (outline: workable; white: ideal):',
    'book.immersive_smithing.card.material.bands': 'Workable %s-%s, ideal %s-%s (of 100).',
    'book.immersive_smithing.card.material.zone_cool': 'cool',
    'book.immersive_smithing.card.material.zone_ideal': 'ideal',
    'book.immersive_smithing.card.material.zone_hot': 'too hot',
    'book.immersive_smithing.card.material.default_bands': 'This metal uses the process\'s bands (or the defaults).',
    'book.immersive_smithing.card.quality.effects': 'What the scores do',
    'book.immersive_smithing.card.quality.durability': 'Durability: %s at 0, %s at 50, %s at 100.',
    'book.immersive_smithing.card.quality.efficacy': 'Efficacy: %s at 0, %s at 50, %s at 100.',
    'book.immersive_smithing.card.quality.faulty': 'Faulty: %s durability, %s efficacy.',
    'book.immersive_smithing.card.quality.grades': 'Grades (average of both)',
    'book.immersive_smithing.card.quality.grade_list': '%s below 35, %s 35-69, %s 70-89, %s 90 and above.',
    'book.immersive_smithing.card.quality.refinement': 'Refinement',
    'book.immersive_smithing.card.quality.grindstone_off': 'The grindstone is switched off on this server.',
    'book.immersive_smithing.card.quality.step': '+%s per pass, holding the edge for %s s.',
    'book.immersive_smithing.card.quality.cost': 'Price: %s level(s), one more for every %s points the score already has.',
    'book.immersive_smithing.card.quality.quote': 'The grindstone shows the exact price for your piece before you start; it is charged only when a pass completes.',
    'book.immersive_smithing.card.tag.empty': 'Nothing is in this list on this server.',
    'book.immersive_smithing.card.lesson_missing': 'Missing demonstration: %s',
    'book.immersive_smithing.watch': 'Watch: %s',
    'book.immersive_smithing.watch.tooltip': 'Opens the demonstration; Escape comes back to this page. Nothing in it touches your world.',
    'book.immersive_smithing.tag.fuels': 'Forge fuels',
    'book.immersive_smithing.tag.igniters': 'Igniters',
    'book.immersive_smithing.tag.netherite_fuels': 'Netherite heat',
    'book.immersive_smithing.layout.name': 'A workshop',
    'book.immersive_smithing.controls.work.attack': '%s: act on the part',
    'book.immersive_smithing.controls.work.use': '%s: second action',
    'book.immersive_smithing.controls.work.next': '%s: next part',
    'book.immersive_smithing.controls.work.previous': '%s: previous part',
    'book.immersive_smithing.controls.work.act': '%s: act (keyboard)',
    'book.immersive_smithing.controls.work.flip': '%s: turn the piece over',
    'book.immersive_smithing.controls.work.heavy': '%s (held): heavy blow',
    'book.immersive_smithing.controls.work.move': '%s and the other movement keys: the station beside, or leave',
    'book.immersive_smithing.controls.work.leave': '%s or Escape: leave',
    'book.immersive_smithing.controls.world.attack': '%s: strike, pump the bellows',
    'book.immersive_smithing.controls.world.use': '%s: everything else (tongs, fitting, the wheel)',
    'book.immersive_smithing.controls.world.focus': '%s: the work view of the station you look at',
    'book.immersive_smithing.controls.world.flip': '%s: turn the piece over',
    'book.immersive_smithing.controls.world.heavy': '%s (held): heavy blow',
    'book.immersive_smithing.controls.world.camera': '%s: change the work view',
    'book.immersive_smithing.controls.help': '%s: help for what you are doing',
    'book.immersive_smithing.fact.forge.capacity': 'The basin holds %s ingots of metal.',
    'book.immersive_smithing.fact.forge.lava': 'Up to %s buckets of lava.',
    'book.immersive_smithing.fact.forge.any_fuel': 'Any furnace fuel burns in the forge.',
    'book.immersive_smithing.fact.forge.tag_fuel': 'Only the forge fuels burn in the forge.',
    'book.immersive_smithing.fact.forge.reach': 'Stations are worked from up to %s blocks away.',
    'book.immersive_smithing.fact.trough.quenches': 'One bucket of water is good for %s quenches.',
    'book.immersive_smithing.fact.trough.capacity': 'A trough holds %s buckets.',
    'book.immersive_smithing.fact.trough.time': 'Quenches take %s%% of their usual time.',
    'book.immersive_smithing.fact.tools.tier': '%s: %s uses, %s s between blows.',
    'book.immersive_smithing.fact.work.priority': 'A committed job stays its smith\'s for %s minutes after they last touch it.',
    'book.immersive_smithing.fact.work.idle': 'A station is let go %s s after its smith\'s last action.',
    'book.immersive_smithing.fact.work.burns_on': 'Metal held far too hot burns (Faulty), after a warning.',
    'book.immersive_smithing.fact.work.burns_off': 'Metal never burns here: overheating only builds scale.',
    'book.immersive_smithing.fact.automation.off': 'Automation is switched off on this server.',
    'book.immersive_smithing.fact.automation.metal': 'Metal enters a forge through: %s.',
    'book.immersive_smithing.fact.automation.fuel': 'Fuel enters a forge through: %s.',
    'book.immersive_smithing.fact.automation.water_on': 'Pipes can fill a trough.',
    'book.immersive_smithing.fact.automation.water_off': 'Troughs only take buckets.',
    'book.immersive_smithing.fact.signing.off': 'Engraving is switched off on this server.',
    'book.immersive_smithing.fact.signing.limits': 'Titles up to %s letters; up to %s lines of %s.',
    'book.immersive_smithing.fact.signing.resign_on': 'A piece can be engraved again.',
    'book.immersive_smithing.fact.signing.resign_off': 'A piece can be engraved once.',
    'book.immersive_smithing.fact.casting.on': 'Casting is available.',
    'book.immersive_smithing.fact.casting.off': 'Casting is switched off on this server.',
    'book.immersive_smithing.fact.casting.nuggets_on': 'Remainders can be cast as nuggets.',
    'book.immersive_smithing.fact.casting.nuggets_off': 'Only whole ingots are cast.',
    'book.immersive_smithing.fact.integrations.spartan': 'Spartan Weaponry: %s',
    'book.immersive_smithing.fact.integrations.epic_fight': 'Epic Fight: %s',
    'book.immersive_smithing.fact.integrations.epic_knights': 'Epic Knights: %s',
    'book.immersive_smithing.fact.integrations.simply_swords': 'Simply Swords: %s',
    'book.immersive_smithing.fact.integrations.terrafirmacraft': 'TerraFirmaCraft: %s',
    'tier.immersive_smithing.stone': 'Stone',
    'tier.immersive_smithing.iron': 'Iron',
    'tier.immersive_smithing.diamond': 'Diamond',
    'tier.immersive_smithing.netherite': 'Netherite',
    'kind.immersive_smithing.draw': 'draw',
    'kind.immersive_smithing.spread': 'spread',
    'kind.immersive_smithing.punch': 'punch',
    'kind.immersive_smithing.shape': 'shape',
    'kind.immersive_smithing.curve': 'curve',
    'kind.immersive_smithing.dish': 'dish',
    'kind.immersive_smithing.finish': 'finish',
    'face.immersive_smithing.front': 'front',
    'face.immersive_smithing.back': 'back',
    'face.immersive_smithing.any': 'either face',
    'key.immersive_smithing.help': 'Smithing help',
    'message.immersive_smithing.tutorials_unavailable': 'Demonstrations are not available (Ponder is missing).',
    'message.immersive_smithing.tutorial_missing': 'That demonstration could not be opened.',
    'tutorial.immersive_smithing.made_none': 'none yet (no recipe uses this process)',
    'book.immersive_smithing.card.process.finish': 'After the anvil',
    'book.immersive_smithing.card.browser.previous': 'Previous process',
    'book.immersive_smithing.card.browser.next': 'Next process',
    'book.immersive_smithing.card.browser.watch': 'Watch how it is worked',
    'book.immersive_smithing.card.browser.count': '%s of %s',
    'book.immersive_smithing.card.browser.bundled': 'Bundled with the mod; it has its own page in this Atlas.',
    'book.immersive_smithing.card.browser.datapack': 'Added by a datapack or another mod.',
    'book.immersive_smithing.card.browser.used_by': 'Smithing recipes using it here: %s',
    'book.immersive_smithing.card.browser.lesson': 'Demonstration: %s',
    'book.immersive_smithing.card.browser.general': 'No demonstration of its own: "%s" shows how every process is worked.',
    'book.immersive_smithing.card.browser.facing': 'Its parts are on the facing page; its fittings and quench overleaf.',
    'hud.immersive_smithing.keys.help': '%1$s: help · hold %1$s: watch',
    'hud.immersive_smithing.keys.help_guide': '%1$s: help',
    'screen.immersive_smithing.help.open_guide': 'Click to open this in the Smithing Guide.',
    'screen.immersive_smithing.help.watch': 'Watch: %s',
    'help.immersive_smithing.while_reading.forge': 'The forge does not wait while you read: its fire burns on and the billet\'s heat keeps changing.',
    'help.immersive_smithing.while_reading.anvil': 'The piece on the anvil keeps cooling while you read.',
    'help.immersive_smithing.while_reading.trough': 'Your piece is still in the water while you read.',
    'message.immersive_smithing.help_after_view': 'Leaving the work view to open the guide...',
    'book.immersive_smithing.patchouli.forged_with': 'Forge: %1$s %2$s',
    'book.immersive_smithing.patchouli.forged_at_stations': 'Forged at the Smith\'s Forge & Anvil',
}

PROCESS_NAMES = {
    'straight_blade': 'Straight blade', 'short_blade': 'Short blade', 'curved_blade': 'Curved blade',
    'curved_thrown': 'Curved thrown weapon', 'polearm_head': 'Polearm head', 'chopping_head': 'Chopping head',
    'pick_head': 'Pick head', 'hammer_head': 'Hammer head', 'digging_plate': 'Digging plate', 'armor_plate': 'Armour plate',
    'shield_hardware': 'Shield hardware', 'ranged_hardware': 'Ranged hardware', 'katar_blade': 'Katar blade',
    'beaked_head': 'Beaked head', 'generic': 'General piece',
}

LESSON_TITLES = {
    'first_workshop': 'Your first workshop', 'first_sword': 'A whole iron sword', 'forge_targets': 'The parts of the forge',
    'fuel_and_ignition': 'Fuel and fire', 'materials_and_units': 'Metals and units', 'plan_commit_cancel': 'Pin, commit, cancel',
    'even_heat': 'Even heat', 'overheat_and_scale': 'Too cold, too hot', 'draw_and_transport': 'Drawing and carrying',
    'anvil_basics': 'At the anvil', 'turn_and_reheat': 'Turning and reheating', 'marks_and_recovery': 'Marks and recovery',
    'quench': 'The quench', 'quench_interruptions': 'Quench interrupted', 'fitting': 'Fitting components',
    'grindstone': 'The grindstone', 'quality_and_mark': 'Quality and the mark', 'recycle_and_cast': 'Recycling and casting',
    'tool_tiers': 'Tool tiers', 'work_views_and_controls': 'Views and controls', 'shared_workshop': 'A shared workshop',
    'interrupted_work': 'Interrupted work', 'automation_boundaries': 'What automation does', 'recipe_routes': 'Recipe routes',
    'netherite': 'Netherite', 'epic_knights_upgrades': 'Epic Knights upgrades',
}
for _p, _n in PROCESS_NAMES.items():
    LESSON_TITLES[f'atlas_{_p}'] = f'Process: {_n}'

KNOWN_KEYS = {'key.attack', 'key.use', 'key.inventory', 'key.chat', 'key.ponder.ponder'}


def load(path, name):
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def java_enum(path, pattern):
    return re.findall(pattern, path.read_text(), re.M)


def sentences(text):
    """Sentence pieces of a paragraph (also CJK full stops), for splitting a section across pages."""
    parts = re.split(r'(?<=[.!?。！？])\s+|(?<=[。！？])', text.strip())
    return [p.strip() for p in parts if p.strip()]


def sections(text):
    """A 1.3.0 chapter split into (title or None, body): by '## ' headings, or by blank lines when it has none."""
    if '## ' not in text:
        return [(None, p.strip()) for p in text.split('\n\n') if p.strip()]
    out = []
    for block in text.split('## ')[1:]:
        title, _, body = block.partition('\n')
        out.append((title.strip(), body.strip()))
    return out


def legacy():
    if not LEGACY.exists():
        frozen = {}
        for lang in LANGS:
            data = json.loads((LANG / f'{lang}.json').read_text())
            frozen[lang] = {k: v for k, v in data.items() if k.startswith('guide.immersive_smithing.') and k.endswith('.text')}
        LEGACY.write_text(json.dumps(frozen, indent=2, ensure_ascii=False, sort_keys=True) + '\n')
    return json.loads(LEGACY.read_text())


def main():
    write = '--write' in sys.argv[1:]
    content = load(CONTENT, 'guide_content')
    old = legacy()
    problems = []
    files = {}
    lang = {l: {} for l in LANGS}
    en = lang['en_us']

    chapters = re.findall(r'"([a-z_]+)"', re.search(r'CHAPTERS = \{(.*?)\};', (JAVA / 'guide' / 'GuideData.java').read_text(), re.S).group(1))
    lessons = {m.lower() for m in java_enum(JAVA / 'guide' / 'Lessons.java', r'^\s+([A-Z_]+)\(Component\.')}
    entry_ids = {e['id'] for e in content.ENTRIES}

    book = {
        'name': 'book.immersive_smithing.title', 'landing_text': 'book.immersive_smithing.landing',
        'subtitle': 'book.immersive_smithing.subtitle', 'version': 1, 'use_resource_pack': True, 'i18n': True,
        'dont_generate_book': True, 'custom_book_item': f'{NS}:smithing_guide', 'model': f'{NS}:smithing_guide',
        'use_blocky_font': True, 'pause_game': False, 'show_progress': False,
        'book_texture': 'patchouli:textures/gui/book_brown.png', 'creative_tab': 'none',
    }
    files[BOOK_DATA / 'book.json'] = book
    en['book.immersive_smithing.title'] = content.BOOK['name']
    en['book.immersive_smithing.landing'] = content.BOOK['landing']
    en['book.immersive_smithing.subtitle'] = content.BOOK['subtitle']

    for cid, name, description, icon, sortnum in content.CATEGORIES:
        files[BOOK_ASSETS / 'categories' / f'{cid}.json'] = {
            'name': f'book.immersive_smithing.category.{cid}', 'description': f'book.immersive_smithing.category.{cid}.description',
            'icon': icon, 'sortnum': sortnum}
        en[f'book.immersive_smithing.category.{cid}'] = name
        en[f'book.immersive_smithing.category.{cid}.description'] = description

    for template, (cls, fields, extra) in TEMPLATES.items():
        component = {'type': 'patchouli:custom', 'class': PKG + cls, 'x': 0, 'y': CARD_Y.get(template, 0)}
        for field in fields:
            component[field] = '#' + field
        files[BOOK_ASSETS / 'templates' / f'{template}.json'] = {'components': [component] + extra}

    covered = set()
    for entry in content.ENTRIES:
        eid = entry['id']
        category, leaf = eid.split('/')
        if entry.get('chapter'):
            name_key = f'guide.immersive_smithing.{entry["chapter"]}.title'
            covered.add(entry['chapter'])
        elif entry.get('process'):
            name_key = f'process.immersive_smithing.{entry["process"]}'
        else:
            name_key = f'book.immersive_smithing.entry.{leaf}'
            en[name_key] = entry['name']
        prefix = f'book.immersive_smithing.{category}.{leaf}'
        pages = []
        for n, page in enumerate(entry['pages']):
            key = f'{prefix}.{n}'
            kind = page['kind']
            if kind in ('text', 'spotlight', 'tag_strip', 'watch', 'layout') and page.get('text') is not None and page['text'] != '':
                en[key + '.text'] = page['text']
                check_text(page['text'], eid, entry_ids, problems)
                limit = UNTITLED_LIMIT if not page.get('title') else TITLED_LIMIT
                if kind in ('spotlight', 'tag_strip', 'watch', 'layout'):
                    limit = 230
                if len(page['text']) > limit:
                    problems.append(f'{eid} page {n}: {len(page["text"])} characters is more than a page holds ({limit})')
            if page.get('title'):
                en[key + '.title'] = page['title']
            if kind == 'text':
                out = {'type': 'patchouli:text', 'text': key + '.text'}
                if page.get('title'):
                    out['title'] = key + '.title'
                if page.get('migrate'):
                    migrate(page, key, old, lang, problems, eid)
            elif kind == 'spotlight':
                out = {'type': 'patchouli:spotlight', 'item': page['item'], 'title': key + '.title', 'text': key + '.text'}
            elif kind == 'recipe_card':
                out = {'type': f'{NS}:recipe_card', 'item': page['item'], 'recipe': ''}
            elif kind == 'material_card':
                out = {'type': f'{NS}:material_card', 'family': page['family']}
            elif kind == 'process_card':
                out = {'type': f'{NS}:process_card', 'profile': page['profile']}
            elif kind == 'process_examples':
                out = {'type': f'{NS}:process_examples', 'profile': page['profile']}
            elif kind == 'process_browser':
                out = {'type': f'{NS}:process_browser', 'title': key + '.title'}
            elif kind == 'quality_card':
                out = {'type': f'{NS}:quality_card', 'aspect': page['aspect']}
            elif kind == 'live_facts':
                out = {'type': f'{NS}:live_facts', 'topic': page['topic'], 'title': key + '.title'}
            elif kind == 'controls_card':
                en[key + '.title'] = CONTROL_TITLES[page['view']]
                out = {'type': f'{NS}:controls_card', 'view': page['view'], 'title': key + '.title'}
            elif kind == 'tag_strip':
                out = {'type': f'{NS}:tag_strip', 'tag': page['tag'], 'label': page['label'], 'text': key + '.text'}
            elif kind == 'watch':
                if page['lesson'] not in lessons:
                    problems.append(f'{eid}: lesson {page["lesson"]} is not in Lessons.java')
                out = {'type': f'{NS}:watch', 'lesson': page['lesson'], 'entry': f'{NS}:{eid}',
                       'text': key + '.text' if page.get('text') else ''}
            elif kind == 'layout':
                out = {'type': 'patchouli:multiblock', 'name': 'book.immersive_smithing.layout.name', 'enable_visualize': False,
                       'text': key + '.text', 'multiblock': {
                           'mapping': {'F': f'{NS}:smiths_forge[facing=south]', 'A': f'{NS}:smiths_anvil[facing=south]',
                                       'T': f'{NS}:smiths_trough[facing=south]', 'G': f'{NS}:smiths_grindstone[facing=south]',
                                       'S': 'minecraft:polished_andesite', '0': 'minecraft:polished_andesite'},
                           'pattern': [['F_A_T_G'], ['SSS0SSS']]}}
            else:
                problems.append(f'{eid}: unknown page kind {kind}')
                continue
            pages.append(out)
        titles = [page.get('title') for page in entry['pages']]
        for anchor, title in getattr(content, 'ANCHORS', {}).get(eid, {}).items():
            if titles.count(title) != 1:
                problems.append(f'{eid}: anchor {anchor} names the page titled {title!r}, which the entry has {titles.count(title)} times')
                continue
            pages[titles.index(title)]['anchor'] = anchor
        files[BOOK_ASSETS / 'entries' / category / f'{leaf}.json'] = {
            'name': name_key, 'icon': entry['icon'], 'category': f'{NS}:{category}', 'sortnum': entry['sortnum'], 'pages': pages}

    check_help(content, entry_ids, problems)
    for chapter in chapters:
        if chapter not in covered:
            problems.append(f'chapter {chapter} of GuideData has no entry')
    en.update(UI)
    for profile, name in PROCESS_NAMES.items():
        en[f'process.immersive_smithing.{profile}'] = name
    for lesson in lessons:
        if lesson not in LESSON_TITLES:
            problems.append(f'lesson {lesson} has no title')
    for lesson, title in LESSON_TITLES.items():
        en[f'lesson.immersive_smithing.{lesson}'] = title

    if problems:
        print('\n'.join(problems))
        return 1
    return finish(write, files, lang)


def check_help(content, entry_ids, problems):
    """Help navigation (client/guide/HelpTopics.java): every topic's entry and anchor exist, and every refusal the server
    sends (Feedback.fail with a message key, and the screen refusals HelpTopics lists) has a page."""
    source = (JAVA / 'client' / 'guide' / 'HelpTopics.java').read_text()
    anchors = getattr(content, 'ANCHORS', {})
    for entry, anchor in re.findall(r'topic\("([a-z_/]+)", (?:"([a-z_]+)"|null)', source):
        if entry not in entry_ids:
            problems.append(f'HelpTopics: no entry {entry}')
        elif anchor and anchor not in anchors.get(entry, {}):
            problems.append(f'HelpTopics: entry {entry} has no anchor {anchor}')
    mapped = set()
    for group in re.findall(r'failure\([A-Z_]+, ((?:\s*"[a-z_.]+",?)+)\)', source):
        mapped.update(re.findall(r'"([a-z_.]+)"', group))
    sent = set()
    for path in JAVA.rglob('*.java'):
        text = path.read_text()
        sent.update(re.findall(r'Feedback\.fail\([a-zA-Z]+, "([a-z_]+)"', text))
        sent.update(k[len('message.immersive_smithing.'):] for k in
                    re.findall(r'Feedback\.(?:fail|warn)\([a-zA-Z]+, Component\.translatable\("(message\.immersive_smithing\.[a-z_]+)"', text))
    for key in sorted(sent - mapped):
        problems.append(f'HelpTopics: the refusal message.immersive_smithing.{key} has no help page')
    for key in sorted(mapped):
        full = key if key.startswith('screen.') else f'message.immersive_smithing.{key}'
        if full not in LANG_KEYS():
            problems.append(f'HelpTopics: {full} is not a translation key')


_lang_keys = None


def LANG_KEYS():
    global _lang_keys
    if _lang_keys is None:
        _lang_keys = set(json.loads((LANG / 'en_us.json').read_text()))
    return _lang_keys


def check_text(text, eid, entry_ids, problems):
    for link in re.findall(r'\$\(l:([^)]+)\)', text):
        if link.split('#')[0] not in entry_ids:
            problems.append(f'{eid}: link to unknown entry {link}')
    keys = set(KNOWN_KEYS)
    keys |= {f'key.immersive_smithing.{k}' for k in re.findall(r'new KeyMapping\("key\.immersive_smithing\.([a-z_]+)"',
                                                                (JAVA / 'client' / 'work' / 'WorkKeys.java').read_text())}
    for key in re.findall(r'\$\(k:([^)]+)\)', text):
        if key not in keys:
            problems.append(f'{eid}: unknown key binding {key}')


def migrate(page, key, old, lang, problems, eid):
    chapter, section = page['migrate'][0], page['migrate'][1]
    span = page['migrate'][2:] if len(page['migrate']) > 2 else None
    source_key = f'guide.immersive_smithing.{chapter}.text'
    english = sections(old['en_us'][source_key])[section]
    english_body = english[1] if span is None else ' '.join(sentences(english[1])[span[0]:span[1]])
    if english_body != page['text'] or (span is None and english[0] is not None and english[0] != page['title']):
        problems.append(f'{eid}: page marked as migrated from {chapter}[{section}] but its English differs from the 1.3.0 text')
        return
    for language in LANGS[1:]:
        translated = old.get(language, {}).get(source_key)
        if not translated:
            continue
        parts = sections(translated)
        if len(parts) != len(sections(old['en_us'][source_key])):
            continue
        title, body = parts[section]
        if span is not None:
            pieces = sentences(body)
            if len(pieces) != len(sentences(english[1])):
                continue
            # The translations separate sentences as the English does (zh_cn uses ASCII stops with a space).
            body = ' '.join(pieces[span[0]:span[1]])
        lang[language][key + '.text'] = body
        if page.get('title') and title and span is None:
            lang[language][key + '.title'] = title
        elif page.get('title') and title and span is not None and span[0] == 0:
            lang[language][key + '.title'] = title


def finish(write, files, lang):
    stale = []
    expected_paths = set(files)
    for root in (BOOK_ASSETS, BOOK_DATA):
        if root.exists():
            for path in root.rglob('*.json'):
                if path not in expected_paths:
                    stale.append(path)
    lang_changes = {}
    for language, lines in lang.items():
        path = LANG / f'{language}.json'
        data = json.loads(path.read_text())
        # Lines this tool owns: the book's, the cards', lesson and process names; the 1.3.0 chapter text is retired.
        owned = lambda k: (k.startswith('book.immersive_smithing.') or k.startswith('lesson.immersive_smithing.')
                           or k.startswith('process.immersive_smithing.') or (k.startswith('guide.immersive_smithing.') and k.endswith('.text')))
        # Existing lines keep their place; new ones are added at the end, in the source's order.
        updated = {k: v for k, v in data.items() if not owned(k) or k in lines}
        for k, v in lines.items():
            if language == 'en_us' or owned(k):
                updated[k] = v
        if list(updated.items()) != list(data.items()):
            lang_changes[path] = updated
    if write:
        for path in stale:
            path.unlink()
        for path, data in files.items():
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n')
        for path, data in lang_changes.items():
            path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n')
        print(f'wrote {len(files)} book files, removed {len(stale)} stale ones, updated {len(lang_changes)} lang files')
        return 0
    different = [p for p, d in files.items() if not p.exists() or json.loads(p.read_text()) != d]
    if different or stale or lang_changes:
        print('The Smithing Guide differs from tools/guide/content.py; run with --write:')
        for p in different + stale + list(lang_changes):
            print('  ' + str(p.relative_to(ROOT)))
        return 1
    print(f'{len(files)} book files and the lang lines match tools/guide/content.py')
    return 0


if __name__ == '__main__':
    sys.exit(main())
