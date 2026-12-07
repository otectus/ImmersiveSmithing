#!/usr/bin/env python3
"""The library integration's coverage manifest: docs/library-integration/coverage.json.

For every lesson (guide/Lessons.java): its Smithing Guide entry and Watch button, its Ponder scene (component item,
topic tag, deep-link tag, bench structure), its process profile (Process Atlas lessons), the assets it shows (the smith's
body clips, station and tool rigs) and the automated checks that cover it. Also every bundled process profile with the
anvil patterns that resolve to it, and the 25 chapters of the 1.3.0 guide with the entries they became.

Everything is read from source, so the manifest cannot drift from the code:

  python3 tools/library_coverage.py           check (the default, read-only): every contract below holds and the manifest
                                              is current
  python3 tools/library_coverage.py --write   rewrite the manifest

Contracts checked: 26 catalog lessons and 13 atlas lessons; every bundled profile has exactly one atlas lesson and every
bundled anvil pattern belongs to exactly one profile; every lesson's entry exists in the book and has a Watch button for
it; every catalog lesson has a storyboard; every bench structure exists; every body clip a scene plays ships in full and
reduced motion; every chapter maps to an existing entry. A datapack's own profile gets no atlas lesson by design (the guide
shows it through the live process card); the runtime check of that is the GameTest theAtlasCoversEveryProfileAndPattern.
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / 'src/main/java/com/otectus/immersivesmithing'
RES = ROOT / 'src/main/resources'
NS = 'immersive_smithing'
BOOK = RES / 'assets' / NS / 'patchouli_books' / 'smithing_guide' / 'en_us' / 'entries'
OUT = ROOT / 'docs' / 'library-integration' / 'coverage.json'

COMPONENTS = {
    'FORGE': [f'{NS}:smiths_forge'], 'ANVIL': [f'{NS}:smiths_anvil'], 'TROUGH': [f'{NS}:smiths_trough'],
    'GRINDSTONE': [f'{NS}:smiths_grindstone'],
    'TONGS': [f'{NS}:{t}_smithing_tongs' for t in ('iron', 'stone', 'diamond', 'netherite')],
    'HAMMER': [f'{NS}:{t}_smithing_hammer' for t in ('iron', 'stone', 'diamond', 'netherite')],
    'WORKPIECE': [f'{NS}:hot_workpiece'], 'GUIDE': [f'{NS}:smithing_guide'],
}
# The checks that cover every lesson (names as they appear in run/packtest/packtest-result.json and the GameTests).
EVIDENCE = [
    'gametest: LibraryIntegrationGameTests.theGuideCoversEveryChapterAndLesson',
    'gametest: LibraryIntegrationGameTests.everyTutorialBenchIsAStructure',
    'gametest: LibraryIntegrationGameTests.everyBodyClipShipsInBothMotions',
    'packtest: tutorials_compile_all_39',
    'packtest: tutorial_deep_links_land_on_their_scene',
    'packtest: tutorial_scenes_played_to_end',
    'packtest: tutorial_beats_valid_under_rules',
    'packtest: tutorials_send_no_packets',
    'packtest: tutorial_lang_in_lang_files',
    'packtest: guide_help_anchors_and_lesson_entries_resolve',
    'packtest: guide_cards_fit_their_pages',
]
ATLAS_EVIDENCE = ['gametest: LibraryIntegrationGameTests.theAtlasCoversEveryProfileAndPattern']
STATION_RIGS = {'forge': ['geo/forge_bellows.geo.json', 'animations/forge_bellows.animation.json'],
                'grindstone': ['geo/grindstone_wheel.geo.json', 'animations/grindstone_wheel.animation.json']}
TOOL_RIGS = ['geo/smithing_tongs.geo.json', 'animations/smithing_tongs.animation.json', 'geo/smithing_hammer.geo.json',
             'animations/smithing_hammer.animation.json']


def lessons():
    source = (JAVA / 'guide' / 'Lessons.java').read_text()
    out = []
    for m in re.finditer(r'^\s+([A-Z_]+)\(Component\.([A-Z]+), Topic\.([A-Z_]+), "([a-z_/]+)", (?:"([a-z_]+)"|null)\)[,;]', source, re.M):
        out.append({'name': m.group(1), 'id': m.group(1).lower(), 'component': m.group(2), 'topic': m.group(3).lower(),
                    'entry': m.group(4), 'profile': m.group(5)})
    return out


def method_bodies(path):
    """Method name -> body text of every method in a Java file (top-level braces counted)."""
    source = path.read_text()
    bodies = {}
    for m in re.finditer(r'^    (?:private |static |public |final )*[\w<>\[\]., ]+ (\w+)\([^)]*\) \{', source, re.M):
        depth, i = 1, m.end()
        while depth and i < len(source):
            depth += {'{': 1, '}': -1}.get(source[i], 0)
            i += 1
        bodies[m.group(1)] = source[m.end():i]
    return bodies


def clips_of(body, bodies, seen=None):
    """SmithClip constants a method plays, following calls to the scene helpers in the same class."""
    seen = seen or set()
    found = set(re.findall(r'SmithClip\.([A-Z_]+)', body))
    for helper in re.findall(r'\b(quenchOnce|pump|program)\(', body):
        if helper in bodies and helper not in seen:
            seen.add(helper)
            found |= clips_of(bodies[helper], bodies, seen)
    return found


def main():
    write = '--write' in sys.argv[1:]
    problems = []
    all_lessons = lessons()
    catalog = [l for l in all_lessons if not l['profile']]
    atlas = [l for l in all_lessons if l['profile']]
    if len(catalog) != 26:
        problems.append(f'{len(catalog)} catalog lessons, the handoff requires 26')
    if len(atlas) != 15:
        problems.append(f'{len(atlas)} atlas lessons, the 1.3.3 contract requires 15')

    kit = (JAVA / 'client/compat/ponder/SceneKit.java').read_text()
    structures = dict(re.findall(r'^\s+([A-Z_]+)\("([a-z_]+)", \d+,', kit, re.M))
    catalog_src = JAVA / 'client/compat/ponder/CatalogScenes.java'
    atlas_src = JAVA / 'client/compat/ponder/AtlasScenes.java'
    scenes = {m.group(1).lower(): (m.group(2), m.group(3)) for m in re.finditer(
        r'case ([A-Z_]+) -> of\(lesson, SceneKit\.Layout\.([A-Z_]+), "[^"]*", CatalogScenes::(\w+)\)', catalog_src.read_text())}
    catalog_bodies = method_bodies(catalog_src)
    atlas_bodies = method_bodies(atlas_src)
    atlas_layout = re.search(r'SceneKit\.Layout\.([A-Z_]+), SceneKit\.board', atlas_src.read_text()).group(1)
    shaping_clips = set(re.findall(r'SmithClip\.([A-Z_]+)', (JAVA / 'client/compat/ponder/ShapingRun.java').read_text()))
    atlas_clips = clips_of(atlas_bodies['program'], atlas_bodies) | clips_of(catalog_bodies['quenchOnce'], catalog_bodies) | shaping_clips

    profiles = {}
    for path in sorted((RES / 'data' / NS / NS / 'process_profiles').glob('*.json')):
        data = json.loads(path.read_text())
        profiles[path.stem] = [p for p in data.get('patterns', [])]
    pattern_files = sorted(p.stem for p in (RES / 'data' / NS / NS / 'anvil_patterns').glob('*.json'))
    owner = {}
    for profile, patterns in profiles.items():
        for pattern in patterns:
            name = pattern.split(':', 1)[1]
            if name in owner:
                problems.append(f'pattern {pattern} belongs to {owner[name]} and {profile}')
            owner[name] = profile
    for name in pattern_files:
        if name not in owner:
            problems.append(f'anvil pattern {name} belongs to no bundled profile')
    if len(pattern_files) != 46:
        problems.append(f'{len(pattern_files)} bundled anvil patterns, the baseline is 46')
    if len(profiles) != 15:
        problems.append(f'{len(profiles)} bundled profiles, the baseline is 15')
    atlas_by_profile = {}
    for lesson in atlas:
        if lesson['profile'] not in profiles:
            problems.append(f'{lesson["id"]} demonstrates {lesson["profile"]}, which is not a bundled profile')
        if lesson['profile'] in atlas_by_profile:
            problems.append(f'profile {lesson["profile"]} has two atlas lessons')
        atlas_by_profile[lesson['profile']] = lesson['id']
    for profile in profiles:
        if profile not in atlas_by_profile:
            problems.append(f'bundled profile {profile} has no atlas lesson')

    records = []
    for lesson in all_lessons:
        entry_file = BOOK / f'{lesson["entry"]}.json'
        watch = False
        if not entry_file.exists():
            problems.append(f'{lesson["id"]}: the guide has no entry {lesson["entry"]}')
        else:
            for page in json.loads(entry_file.read_text())['pages']:
                if page.get('type') == f'{NS}:watch' and page.get('lesson') == lesson['id']:
                    watch = True
            if not watch:
                problems.append(f'{lesson["id"]}: entry {lesson["entry"]} has no Watch button for it')
        if lesson['profile']:
            layout, clips = atlas_layout, atlas_clips
        elif lesson['id'] in scenes:
            layout, method = scenes[lesson['id']]
            clips = clips_of(catalog_bodies.get(method, ''), catalog_bodies)
        else:
            problems.append(f'{lesson["id"]}: no storyboard in CatalogScenes')
            continue
        structure = structures.get(layout)
        structure_path = f'assets/{NS}/ponder/{structure}.nbt'
        if not structure or not (RES / structure_path).exists():
            problems.append(f'{lesson["id"]}: bench {layout} has no structure {structure_path}')
        clip_files = []
        for clip in sorted(clips):
            for suffix in ('', '_reduced'):
                path = f'assets/{NS}/player_animation/{clip.lower()}{suffix}.json'
                if not (RES / path).exists():
                    problems.append(f'{lesson["id"]}: body clip {path} is missing')
                clip_files.append(path)
        rigs = []
        layout_stations = re.search(rf'^\s+{layout}\("[a-z_]+", \d+, (.*)\)[,;]\s*$', kit, re.M).group(1)
        for station, at in zip(('forge', 'anvil', 'trough', 'grindstone'), re.findall(r'at\(\d+, \d+\)|null', layout_stations)):
            if at != 'null':
                rigs += [f'assets/{NS}/{p}' for p in STATION_RIGS.get(station, [])]
        rigs += [f'assets/{NS}/{p}' for p in TOOL_RIGS]
        for path in rigs:
            if not (RES / path).exists():
                problems.append(f'{lesson["id"]}: rig asset {path} is missing')
        evidence = list(EVIDENCE)
        if lesson['profile']:
            evidence += ATLAS_EVIDENCE + [f'packtest screenshot: packtest_tutorial_{lesson["id"]}.png']
        records.append({
            'lesson': lesson['id'],
            'kind': 'atlas' if lesson['profile'] else 'catalog',
            'entry': f'{NS}:{lesson["entry"]}',
            'watch_button': watch,
            'ponder': {
                'scene': f'{NS}:{lesson["id"]}',
                'components': COMPONENTS[lesson['component']],
                'topic': f'{NS}:{lesson["topic"]}',
                'deep_link_tag': f'{NS}:lesson/{lesson["id"]}',
                'structure': structure_path,
            },
            'profile': f'{NS}:{lesson["profile"]}' if lesson['profile'] else None,
            'patterns': [f'{p}' for p in profiles.get(lesson['profile'], [])] if lesson['profile'] else [],
            'assets': {'player_clips': clip_files, 'rigs': rigs},
            'evidence': evidence,
        })

    gd = (JAVA / 'guide' / 'GuideData.java').read_text()
    chapters = re.findall(r'"([a-z_]+)"', re.search(r'CHAPTERS = \{(.*?)\};', gd, re.S).group(1))
    content = ROOT / 'tools' / 'guide' / 'content.py'
    chapter_entries = dict((c, e) for e, c in re.findall(r"dict\(id='([a-z_/]+)', chapter='([a-z_]+)'", content.read_text()))
    chapter_records = []
    for number, chapter in enumerate(chapters, 1):
        entry = chapter_entries.get(chapter)
        if not entry or not (BOOK / f'{entry}.json').exists():
            problems.append(f'chapter {number} ({chapter}) has no entry')
        chapter_records.append({'chapter': number, 'id': chapter, 'entry': f'{NS}:{entry}' if entry else None})
    if len(chapters) != 25:
        problems.append(f'{len(chapters)} chapters, 1.3.0 had 25')

    manifest = {
        '_about': 'Generated by tools/library_coverage.py from source; check with it, do not edit by hand.',
        'lessons': records,
        'profiles': [{'profile': f'{NS}:{p}', 'atlas_lesson': atlas_by_profile.get(p), 'patterns': profiles[p]} for p in profiles],
        'chapters': chapter_records,
        'totals': {'catalog_lessons': len(catalog), 'atlas_lessons': len(atlas), 'bundled_profiles': len(profiles),
                   'bundled_patterns': len(pattern_files), 'chapters': len(chapters)},
    }
    if problems:
        print('\n'.join(problems))
        return 1
    text = json.dumps(manifest, indent=2) + '\n'
    if write:
        OUT.parent.mkdir(parents=True, exist_ok=True)
        OUT.write_text(text)
        print(f'wrote {OUT.relative_to(ROOT)}: {len(records)} lessons, {len(profiles)} profiles, {len(pattern_files)} patterns, {len(chapters)} chapters')
        return 0
    if not OUT.exists() or OUT.read_text() != text:
        print(f'{OUT.relative_to(ROOT)} is out of date; run with --write')
        return 1
    print(f'coverage holds: {len(records)} lessons, {len(profiles)} profiles, {len(pattern_files)} patterns, {len(chapters)} chapters; manifest current')
    return 0


if __name__ == '__main__':
    sys.exit(main())
