#!/usr/bin/env python3
"""Exports the smith's body clips from art/smith_poses.py to playerAnimator's JSON (Emotecraft format, version 3).

    python3 tools/generate_player_animations.py           # check (default): exports match the source and SmithClip
    python3 tools/generate_player_animations.py --write   # write assets/immersive_smithing/player_animation/*.json

Each clip is written twice: <name>.json and <name>_reduced.json (reduced motion). The check also compares every clip's
length, contact tick and loop flag with work/presentation/SmithClip.java, so the Java timing contract and the finished
assets cannot drift apart. Read-only unless --write is given.
"""
import importlib.util
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / 'art' / 'smith_poses.py'
OUT = ROOT / 'src/main/resources/assets/immersive_smithing/player_animation'
JAVA = ROOT / 'src/main/java/com/otectus/immersivesmithing/work/presentation/SmithClip.java'
CONSTANTS = {
    'ThermalRules.PUMP_COOLDOWN_TICKS': ROOT / 'src/main/java/com/otectus/immersivesmithing/work/ThermalRules.java',
    'QuenchRules.BOUNDARY_TICKS': ROOT / 'src/main/java/com/otectus/immersivesmithing/work/QuenchRules.java',
}
AXES = ('pitch', 'yaw', 'roll', 'x', 'y', 'z')
PARTS = ('head', 'torso', 'rightArm', 'leftArm')


def load_source():
    spec = importlib.util.spec_from_file_location('smith_poses', SOURCE)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def java_constants():
    values = {}
    for name, path in CONSTANTS.items():
        field = name.split('.')[1]
        match = re.search(r'\b' + field + r'\s*=\s*(\d+)\s*;', path.read_text())
        if not match:
            raise SystemExit(f'cannot read {name} from {path}')
        values[name] = int(match.group(1))
    return values


def java_clips():
    """SmithClip entries: NAME(length, contact, loop, twoHanded), with the two named constants resolved."""
    constants = java_constants()
    text = JAVA.read_text()
    out = {}
    for match in re.finditer(r'^\s+([A-Z_]+)\(([^)]*)\)[,;]?$', text, re.M):
        args = [a.strip() for a in match.group(2).split(',')]
        if len(args) != 4:
            continue

        def value(expr):
            for name, number in constants.items():
                expr = expr.replace(name, str(number))
            return int(eval(expr, {'__builtins__': {}}))  # only digits, '/' and constants remain

        out[match.group(1).lower()] = (value(args[0]), value(args[1]), args[2] == 'true')
    return out


def export(name, length, contact, loop, keyframes, reduced, scale):
    if reduced:
        first = keyframes[0][1]
        frames = []
        for tick, pose, easing in keyframes:
            if loop:
                pose = first
            changed = {}
            for part, axes in pose.items():
                changed[part] = {}
                for axis, degrees in axes.items():
                    base = first.get(part, {}).get(axis, 0.0)
                    changed[part][axis] = round(base + (degrees - base) * scale, 2)
            frames.append((tick, changed, 'easeInOutSine' if tick else easing))
        keyframes = frames
    moves = []
    for tick, pose, easing in keyframes:
        for part in PARTS:
            if part in pose:
                moves.append({'tick': tick, 'easing': easing, part: {a: pose[part][a] for a in AXES if a in pose[part]}})
    asset = name + ('_reduced' if reduced else '')
    return {
        'version': 3,
        'name': asset,
        'description': f'Immersive Smithing: {name.replace("_", " ")}' + (' (reduced motion)' if reduced else ''),
        'author': 'Immersive Smithing',
        'contact': contact,
        'emote': {
            'beginTick': 0,
            'endTick': length,
            # One-shots ease back toward the game's own pose over three ticks if nothing follows them.
            'stopTick': length if loop else length + 3,
            'isLoop': loop,
            'returnTick': 0,
            'degrees': True,
            'easeBeforeKeyframe': True,
            'moves': moves,
        },
    }


def validate(name, length, contact, loop, keyframes):
    problems = []
    ticks = [k[0] for k in keyframes]
    if ticks[0] != 0:
        problems.append(f'{name}: the first keyframe must be at tick 0')
    if ticks != sorted(set(ticks)):
        problems.append(f'{name}: keyframe ticks must be strictly increasing')
    if ticks[-1] != length:
        problems.append(f'{name}: the last keyframe must be at the clip length {length}')
    if contact and contact not in ticks:
        problems.append(f'{name}: the contact tick {contact} must be a keyframe (never rounded away)')
    for tick, pose, _ in keyframes:
        for part in pose:
            if part not in PARTS:
                problems.append(f'{name}: tick {tick} keys {part}; only {PARTS} may be keyed (legs stay free)')
    return problems


def main():
    write = '--write' in sys.argv[1:]
    source = load_source()
    contract = java_clips()
    problems = []
    expected = {}
    for name, (length, contact, loop, keyframes) in source.CLIPS.items():
        problems += validate(name, length, contact, loop, keyframes)
        java = contract.get(name)
        if java is None:
            problems.append(f'{name}: not in SmithClip.java')
        elif java != (length, contact, loop):
            problems.append(f'{name}: source (length, contact, loop) {(length, contact, loop)} != SmithClip {java}')
        for reduced in (False, True):
            asset = export(name, length, contact, loop, keyframes, reduced, source.REDUCED_SCALE)
            expected[asset['name'] + '.json'] = json.dumps(asset, indent=2) + '\n'
    for name in contract:
        if name not in source.CLIPS:
            problems.append(f'{name}: in SmithClip.java but has no clip in {SOURCE.name}')
    if problems:
        print('\n'.join(problems))
        return 1
    if write:
        OUT.mkdir(parents=True, exist_ok=True)
        for old in OUT.glob('*.json'):
            if old.name not in expected:
                old.unlink()
        for file, text in expected.items():
            (OUT / file).write_text(text)
        print(f'wrote {len(expected)} clips to {OUT.relative_to(ROOT)}')
        return 0
    stale = [f for f, text in expected.items() if not (OUT / f).exists() or (OUT / f).read_text() != text]
    extra = [p.name for p in OUT.glob('*.json') if p.name not in expected] if OUT.exists() else []
    if stale or extra:
        print('player animations differ from art/smith_poses.py; run with --write:', *(stale + extra), sep='\n  ')
        return 1
    print(f'{len(expected)} player animation exports match their source and SmithClip')
    return 0


if __name__ == '__main__':
    sys.exit(main())
