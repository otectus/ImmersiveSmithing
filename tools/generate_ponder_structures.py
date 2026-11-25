#!/usr/bin/env python3
"""Generates the tutorial benches: Ponder structure templates under assets/immersive_smithing/ponder/<name>.nbt.

Each bench is a vanilla structure template (gzipped NBT, DataVersion of 1.20.1): a checkered floor, which Ponder shows as
the scene's base plate, and the stations standing on it facing north (toward Ponder's camera). Station positions must match
SceneKit.Layout in client/compat/ponder/SceneKit.java; this tool reads them from there and refuses to write if they differ.

Usage:  python3 tools/generate_ponder_structures.py           check that the files match (read-only, the default)
        python3 tools/generate_ponder_structures.py --write   write them

Reproducible: the gzip header carries no time and the output depends only on this file and SceneKit.java.
"""
import gzip
import io
import re
import struct
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / 'src/main/resources/assets/immersive_smithing/ponder'
KIT = ROOT / 'src/main/java/com/otectus/immersivesmithing/client/compat/ponder/SceneKit.java'
DATA_VERSION = 3465  # Minecraft 1.20.1
NS = 'immersive_smithing'

FLOOR = ('minecraft:smooth_stone', 'minecraft:polished_andesite')
# Toward Ponder's camera (it looks from the north-west), as SceneKit.FACING; checked against SceneKit.java.
FACING = 'north'
STATIONS = {
    'forge': (f'{NS}:smiths_forge', {'facing': FACING, 'lit': 'false', 'ready': 'false'}),
    'anvil': (f'{NS}:smiths_anvil', {'facing': FACING}),
    'trough': (f'{NS}:smiths_trough', {'facing': FACING}),
    'grindstone': (f'{NS}:smiths_grindstone', {'facing': FACING}),
}

# The benches: plate size and station positions (x, z on layer 1). Extra blocks for the automation bench.
LAYOUTS = {
    'workshop': (9, {'forge': (1, 3), 'anvil': (3, 3), 'trough': (5, 3), 'grindstone': (7, 3)}),
    'forge': (5, {'forge': (2, 2)}),
    'forge_anvil': (5, {'forge': (1, 2), 'anvil': (3, 2)}),
    'anvil_trough': (5, {'anvil': (1, 2), 'trough': (3, 2)}),
    'grindstone': (5, {'grindstone': (2, 2)}),
    'automation': (5, {'forge': (2, 2)}),
}
EXTRA = {
    'automation': [
        ((2, 2, 2), 'minecraft:hopper', {'facing': 'down', 'enabled': 'true'}),
        ((2, 3, 2), 'minecraft:chest', {'facing': 'south', 'type': 'single', 'waterlogged': 'false'}),
        # Fuel from the back (the forge faces north: its back is south).
        ((2, 1, 3), 'minecraft:hopper', {'facing': 'north', 'enabled': 'true'}),
        ((2, 2, 3), 'minecraft:chest', {'facing': 'north', 'type': 'single', 'waterlogged': 'false'}),
        ((3, 1, 2), 'minecraft:comparator', {'facing': 'west', 'mode': 'compare', 'powered': 'false'}),
        ((4, 1, 2), 'minecraft:redstone_lamp', {'lit': 'false'}),
    ],
}
BLOCK_ENTITIES = {'minecraft:hopper': 'minecraft:hopper', 'minecraft:chest': 'minecraft:chest', 'minecraft:comparator': 'minecraft:comparator'}

# ---------------------------------------------------------------- NBT (just what structure templates use)
END, BYTE, INT, STRING, LIST, COMPOUND = 0, 1, 3, 8, 9, 10


class Int(int):
    pass


def _payload(out, tag_type, value):
    if tag_type == INT:
        out.write(struct.pack('>i', value))
    elif tag_type == STRING:
        data = value.encode('utf-8')
        out.write(struct.pack('>H', len(data)))
        out.write(data)
    elif tag_type == LIST:
        element = _type(value[0]) if value else END
        out.write(struct.pack('>bi', element, len(value)))
        for item in value:
            _payload(out, element, item)
    elif tag_type == COMPOUND:
        for key, item in value.items():
            t = _type(item)
            out.write(struct.pack('>b', t))
            _payload(out, STRING, key)
            _payload(out, t, item)
        out.write(struct.pack('>b', END))


def _type(value):
    if isinstance(value, bool):
        raise TypeError('booleans are not used in templates')
    if isinstance(value, int):
        return INT
    if isinstance(value, str):
        return STRING
    if isinstance(value, list):
        return LIST
    if isinstance(value, dict):
        return COMPOUND
    raise TypeError(value)


def nbt_bytes(root):
    out = io.BytesIO()
    out.write(struct.pack('>b', COMPOUND))
    _payload(out, STRING, '')
    _payload(out, COMPOUND, root)
    return out.getvalue()


def gz(data):
    buffer = io.BytesIO()
    with gzip.GzipFile(fileobj=buffer, mode='wb', mtime=0, filename='') as f:
        f.write(data)
    return buffer.getvalue()


# ---------------------------------------------------------------- templates

def template(name):
    plate, stations = LAYOUTS[name]
    palette, index = [], {}

    def state(block, props):
        key = (block, tuple(sorted(props.items())))
        if key not in index:
            entry = {'Name': block}
            if props:
                entry['Properties'] = dict(sorted(props.items()))
            index[key] = len(palette)
            palette.append(entry)
        return index[key]

    blocks = []
    for x in range(plate):
        for z in range(plate):
            blocks.append({'pos': [x, 0, z], 'state': state(FLOOR[(x + z) % 2], {})})
    height = 2
    for station, (x, z) in sorted(stations.items()):
        block, props = STATIONS[station]
        blocks.append({'nbt': {'id': block}, 'pos': [x, 1, z], 'state': state(block, props)})
    for (x, y, z), block, props in EXTRA.get(name, []):
        entry = {'pos': [x, y, z], 'state': state(block, props)}
        if block in BLOCK_ENTITIES:
            entry['nbt'] = {'id': BLOCK_ENTITIES[block]}
        blocks.append(entry)
        height = max(height, y + 1)
    return {'DataVersion': DATA_VERSION, 'blocks': blocks, 'entities': [], 'palette': palette, 'size': [plate, height, plate]}


def kit_layouts():
    """SceneKit.Layout's benches as written in Java: name -> (plate, {station: (x, z)})."""
    source = KIT.read_text()
    found = {}
    for m in re.finditer(r'^\s+[A-Z_]+\("([a-z_]+)", (\d+), (.*)\)[,;]\s*$', source, re.M):
        name, plate, rest = m.group(1), int(m.group(2)), m.group(3)
        stations = {}
        for station, arg in zip(('forge', 'anvil', 'trough', 'grindstone'), re.findall(r'at\(\d+, \d+\)|null', rest)):
            if arg != 'null':
                x, z = map(int, re.findall(r'\d+', arg))
                stations[station] = (x, z)
        found[name] = (plate, stations)
    return found


def main():
    write = '--write' in sys.argv[1:]
    java = kit_layouts()
    problems = []
    if set(java) != set(LAYOUTS):
        problems.append(f'SceneKit.Layout has {sorted(java)}, this tool {sorted(LAYOUTS)}')
    for name, layout in LAYOUTS.items():
        if name in java and java[name] != layout:
            problems.append(f'{name}: SceneKit.Layout says {java[name]}, this tool {layout}')
    facing = re.search(r'static final Direction FACING = Direction\.([A-Z]+);', KIT.read_text())
    if not facing or facing.group(1).lower() != FACING:
        problems.append(f'SceneKit.FACING is {facing.group(1) if facing else "missing"}, this tool {FACING}')
    if problems:
        print('\n'.join(problems))
        return 1
    different = []
    for name in LAYOUTS:
        path = OUT / f'{name}.nbt'
        data = nbt_bytes(template(name))
        if write:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(gz(data))
        elif not path.exists() or gzip.decompress(path.read_bytes()) != data:
            different.append(path)
    stale = [p for p in OUT.glob('*.nbt') if p.stem not in LAYOUTS] if OUT.exists() else []
    if write:
        for p in stale:
            p.unlink()
        print(f'wrote {len(LAYOUTS)} tutorial benches, removed {len(stale)} stale')
        return 0
    if different or stale:
        print('Tutorial benches differ; run with --write:')
        for p in different + stale:
            print('  ' + str(p.relative_to(ROOT)))
        return 1
    print(f'{len(LAYOUTS)} tutorial benches match')
    return 0


if __name__ == '__main__':
    sys.exit(main())
