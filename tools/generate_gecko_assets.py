#!/usr/bin/env python3
"""Exports the GeckoLib rigs of art/smithing_rigs.py to GeckoLib 4 JSON (Bedrock geometry 1.12.0, animations 1.8.0).

    python3 tools/generate_gecko_assets.py           # check (default): exports match the source and the bone contract
    python3 tools/generate_gecko_assets.py --write   # write assets/immersive_smithing/geo/ and animations/

The source is in render space; GeckoLib mirrors X when it bakes Bedrock data (cube origins, pivots and X positions are
negated, X and Y rotations are negated), so the exporter applies the inverse here and the game draws exactly the source.
Every cube face gets a 1:1 texel window of its material's 16 x 16 swatch, aligned with the block grid so grain runs on
across neighbouring cubes like the Java block models. Read-only unless --write is given.
"""
import importlib.util
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / 'art' / 'smithing_rigs.py'
ASSETS = ROOT / 'src/main/resources/assets/immersive_smithing'

# The bones the game's code addresses, per rig (client/presentation/geo and the GameTests read the same names).
CONTRACT = {
    'forge_bellows': ['root', 'bellows_body', 'bellows_board', 'bellows_handle'],
    'grindstone_wheel': ['root', 'wheel'],
    'smithing_tongs': ['root', 'grip', 'lever_left', 'lever_right', 'jaw_left', 'jaw_right', 'workpiece_anchor'],
    'smithing_hammer': ['root', 'grip', 'handle', 'head', 'strike_face'],
}
CLIP_CONTRACT = {
    'forge_bellows': ['pump'],
    'grindstone_wheel': ['spin'],
    'smithing_tongs': ['open', 'grip', 'release', 'carry'],
    'smithing_hammer': ['strike_light', 'strike_heavy', 'stamp'],
}


def load_source():
    spec = importlib.util.spec_from_file_location('smithing_rigs', SOURCE)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def r(value):
    return round(value, 4) + 0.0


def face_uv(source, slot, face, lo, hi):
    """A 1:1 texel window of the swatch for one face, block-grid aligned and kept inside the swatch."""
    su, sv = source.SLOTS[slot]
    (x0, y0, z0), (x1, y1, z1) = lo, hi
    if face in ('north', 'south'):
        u, v, w, h = x0 + 8, 16 - y1, x1 - x0, y1 - y0
    elif face in ('east', 'west'):
        u, v, w, h = z0 + 8, 16 - y1, z1 - z0, y1 - y0
    else:
        u, v, w, h = x0 + 8, z0 + 8, x1 - x0, z1 - z0
    if w > 16 or h > 16:
        raise SystemExit(f'face {face} of {lo}-{hi} is larger than a 16 x 16 swatch')
    u = min(max(u % 16 if u >= 16 or u < 0 else u, 0), 16 - w)
    v = min(max(v % 16 if v >= 16 or v < 0 else v, 0), 16 - h)
    return {'uv': [r(su + u), r(sv + v)], 'uv_size': [r(w), r(h)]}


def wheel_side_uv(source, slot, lo, hi):
    """The wheel's flat sides: rings centred on the axle (y 10, z 8), as the 1.3.0 wheel was painted."""
    su, sv = source.SLOTS[slot]
    (x0, y0, z0), (x1, y1, z1) = lo, hi
    return {'uv': [r(su + z0 + 8), r(sv + 18 - y1)], 'uv_size': [r(z1 - z0), r(y1 - y0)]}


def geometry(name, rig, source):
    width, height = source.SHEET
    bones = []
    for bone in rig['bones']:
        px, py, pz = bone['pivot']
        out = {'name': bone['name'], 'pivot': [r(-px), r(py), r(pz)]}
        if bone.get('parent'):
            out['parent'] = bone['parent']
        if bone.get('rotation'):
            rx, ry, rz = bone['rotation']
            out['rotation'] = [r(-rx), r(-ry), r(rz)]
        cubes = []
        for cube in bone.get('cubes', []):
            lo, hi = cube['from'], cube['to']
            if any(b <= a for a, b in zip(lo, hi)):
                raise SystemExit(f'{name}/{bone["name"]}: empty cube {lo}-{hi}')
            slot = rig['materials'][cube['material']]
            uv = {}
            for face in ('north', 'south', 'east', 'west', 'up', 'down'):
                side = bone.get('side_material')
                if side and face in ('east', 'west'):
                    uv[face] = wheel_side_uv(source, rig['materials'][side], lo, hi)
                else:
                    uv[face] = face_uv(source, slot, face, lo, hi)
            c = {'origin': [r(-hi[0]), r(lo[1]), r(lo[2])], 'size': [r(hi[0] - lo[0]), r(hi[1] - lo[1]), r(hi[2] - lo[2])], 'uv': uv}
            if cube.get('inflate'):
                c['inflate'] = cube['inflate']
            cubes.append(c)
        if cubes:
            out['cubes'] = cubes
        bones.append(out)
    return {
        'format_version': '1.12.0',
        'minecraft:geometry': [{
            'description': {'identifier': f'geometry.immersive_smithing.{name}', 'texture_width': width, 'texture_height': height,
                            'visible_bounds_width': 3, 'visible_bounds_height': 3, 'visible_bounds_offset': [0, 1, 0]},
            'bones': bones,
        }],
    }


def animations(name, clips):
    out = {}
    for clip, data in clips.items():
        bones = {}
        for bone, channels in data['bones'].items():
            entry = {}
            for channel, frames in channels.items():
                keys = {}
                for tick, value, easing in frames:
                    x, y, z = value
                    if channel == 'rotation':
                        vector = [r(-x), r(-y), r(z)]
                    elif channel == 'position':
                        vector = [r(-x), r(y), r(z)]
                    else:
                        vector = [r(x), r(y), r(z)]
                    keys[f'{tick / 20:.4f}'.rstrip('0').rstrip('.') or '0'] = {'vector': vector, 'easing': easing}
                entry[channel] = keys
            bones[bone] = entry
        animation = {'animation_length': r(data['length'] / 20), 'bones': bones}
        if data.get('loop'):
            animation['loop'] = True
        if data.get('contact') is not None:
            animation['timeline'] = {f'{data["contact"] / 20:.4f}'.rstrip('0').rstrip('.'): 'contact'}
        out[clip] = animation
    return {'format_version': '1.8.0', 'animations': out}


def validate(source):
    problems = []
    for name, required in CONTRACT.items():
        rig = source.RIGS.get(name)
        if rig is None:
            problems.append(f'{name}: missing rig')
            continue
        names = [b['name'] for b in rig['bones']]
        for bone in required:
            if bone not in names:
                problems.append(f'{name}: required bone {bone} is missing')
        if len(set(names)) != len(names):
            problems.append(f'{name}: duplicate bone names')
        for bone in rig['bones']:
            if bone.get('parent') and bone['parent'] not in names:
                problems.append(f'{name}/{bone["name"]}: unknown parent {bone["parent"]}')
            for cube in bone.get('cubes', []):
                if cube['material'] not in rig['materials']:
                    problems.append(f'{name}/{bone["name"]}: unknown material {cube["material"]}')
        for clip in CLIP_CONTRACT[name]:
            if clip not in source.CLIPS.get(name, {}):
                problems.append(f'{name}: required clip {clip} is missing')
        for clip, data in source.CLIPS.get(name, {}).items():
            for bone in data['bones']:
                if bone not in names:
                    problems.append(f'{name}/{clip}: animates unknown bone {bone}')
            for channels in data['bones'].values():
                for frames in channels.values():
                    ticks = [f[0] for f in frames]
                    if ticks != sorted(ticks) or ticks[0] != 0 or abs(ticks[-1] - data['length']) > 1e-6:
                        problems.append(f'{name}/{clip}: keyframes must run from 0 to the clip length in order')
            contact = data.get('contact')
            if contact is not None and not any(abs(f[0] - contact) < 1e-6 for ch in data['bones'].values() for fr in ch.values() for f in fr):
                problems.append(f'{name}/{clip}: the contact time {contact} must be a keyframe')
    return problems


def main():
    write = '--write' in sys.argv[1:]
    source = load_source()
    problems = validate(source)
    if problems:
        print('\n'.join(problems))
        return 1
    expected = {}
    for name, rig in source.RIGS.items():
        expected[ASSETS / 'geo' / f'{name}.geo.json'] = json.dumps(geometry(name, rig, source), indent=2) + '\n'
        if name in source.CLIPS:
            expected[ASSETS / 'animations' / f'{name}.animation.json'] = json.dumps(animations(name, source.CLIPS[name]), indent=2) + '\n'
    if write:
        for path, text in expected.items():
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text)
        print(f'wrote {len(expected)} GeckoLib files')
        return 0
    stale = [str(p.relative_to(ROOT)) for p, text in expected.items() if not p.exists() or p.read_text() != text]
    if stale:
        print('GeckoLib exports differ from art/smithing_rigs.py; run with --write:', *stale, sep='\n  ')
        return 1
    print(f'{len(expected)} GeckoLib exports match their source and the bone/clip contract')
    return 0


if __name__ == '__main__':
    sys.exit(main())
