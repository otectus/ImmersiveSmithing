#!/usr/bin/env python3
"""Generates Priority 1-3 extended compatibility data for Forge 1.20.1 and NeoForge 1.21.1."""
import glob
import json
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
IS_NEO_BRANCH = (ROOT / 'src/main/resources/META-INF/neoforge.mods.toml').exists()
DATA_120 = None if IS_NEO_BRANCH else (ROOT / 'src/main/resources/data/immersive_smithing')
DATA_121 = (
    (ROOT / 'src/main/resources/data/immersive_smithing')
    if IS_NEO_BRANCH
    else (ROOT / 'neoforge-1.21.1/src/main/resources/data/immersive_smithing' if (ROOT / 'neoforge-1.21.1').exists() else None)
)
CACHE_MODS = Path.home() / '.gradle/caches/modules-2/files-2.1'


def dump_json(path: Path, data: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8')


def clear_dir(path: Path) -> None:
    path.mkdir(parents=True, exist_ok=True)
    for f in path.glob('*.json'):
        f.unlink()


def find_cached_jar(substr: str) -> Path:
    hits = [Path(p) for p in glob.glob(str(CACHE_MODS / '**' / '*.jar'), recursive=True) if substr in p]
    if not hits:
        raise FileNotFoundError(f'Cached jar matching {substr!r} not found under {CACHE_MODS}')
    return hits[0]


def cond_mod(loader: str, modid: str) -> dict:
    return {'type': f'{loader}:mod_loaded', 'modid': modid}


def cond_tag_nonempty(loader: str, tag: str) -> dict:
    return {'type': f'{loader}:not', 'value': {'type': f'{loader}:tag_empty', 'tag': tag}}


def cond_item_exists(loader: str, item: str) -> dict:
    return {'type': f'{loader}:item_exists', 'item': item}


def cond_key(loader: str) -> str:
    return 'conditions' if loader == 'forge' else 'neoforge:conditions'


def result_obj(loader: str, item_id: str, enchantments: dict[str, int] | None = None) -> dict:
    if loader == 'forge':
        out = {'item': item_id}
        if enchantments:
            ench_list = ','.join(f'{{id:"{k}",lvl:{v}s}}' for k, v in enchantments.items())
            out['nbt'] = f'{{Enchantments:[{ench_list}]}}'
        return out
    out = {'id': item_id}
    if enchantments:
        out['components'] = {'minecraft:enchantments': {'levels': dict(enchantments)}}
    return out


def merge_tag(path: Path, additions: list[str]) -> None:
    data = json.loads(path.read_text(encoding='utf-8'))
    existing = {e['id'] if isinstance(e, dict) else e for e in data['values']}
    for item_id in additions:
        if item_id not in existing:
            data['values'].append({'id': item_id, 'required': False})
            existing.add(item_id)
    dump_json(path, data)


def map_spartan_unofficial_item(old_id: str) -> str:
    if not old_id.startswith('spartanweaponry:'):
        return old_id
    name = old_id.split(':', 1)[1]
    for weapon_type in ('boomerang', 'javelin', 'throwing_knife', 'tomahawk'):
        if name.endswith('_' + weapon_type):
            metal = name[:-(len(weapon_type) + 1)]
            return f'spartan_weaponry_unofficial:{weapon_type}_{metal}'
    for bow_type in ('longbow', 'heavy_crossbow'):
        if name.endswith('_' + bow_type):
            metal = name[:-(len(bow_type) + 1)]
            return f'spartan_weaponry_unofficial:{bow_type}_{metal}_strengthened'
    return f'spartan_weaponry_unofficial:{name}'


def map_spartan_unofficial_recipe(old_rid: str) -> str:
    if not old_rid.startswith('spartanweaponry:'):
        return old_rid
    stem = old_rid.split(':', 1)[1]
    smith = stem.endswith('_smithing')
    core = stem[:-9] if smith else stem
    mapped_core = map_spartan_unofficial_item('spartanweaponry:' + core).split(':', 1)[1]
    return 'spartan_weaponry_unofficial:' + mapped_core + ('_smithing' if smith else '')


# ------------------------------------------------------------------ 1. NeoForge 1.21.1 Spartan Weaponry Unofficial
def generate_spartan_unofficial_121() -> int:
    src_dir = DATA_121 / 'recipe/compat/spartanweaponry'
    dst_dir = DATA_121 / 'recipe/compat/spartan_weaponry_unofficial'
    clear_dir(dst_dir)

    def rewrite_str(val: str) -> str:
        if val == 'spartanweaponry':
            return 'spartan_weaponry_unofficial'
        return map_spartan_unofficial_item(val)

    def rewrite(obj, parent_key: str | None = None):
        if isinstance(obj, dict):
            return {k: rewrite(v, k) for k, v in obj.items()}
        if isinstance(obj, list):
            return [rewrite(v, parent_key) for v in obj]
        if isinstance(obj, str):
            if parent_key == 'replaces':
                return map_spartan_unofficial_recipe(obj)
            if parent_key == 'tag':
                return obj.replace('spartanweaponry:', 'spartan_weaponry_unofficial:')
            return rewrite_str(obj)
        return obj

    count = 0
    for f in sorted(src_dir.glob('*.json')):
        data = rewrite(json.loads(f.read_text(encoding='utf-8')))
        result_path = data['result']['id'].split(':', 1)[1]
        dump_json(dst_dir / f'{result_path}.json', data)
        count += 1

    # Sync singular spartan_weaponry_unofficial:<category> tags in NeoForge 1.21.1 anvil pattern definitions.
    for pat in sorted((DATA_121 / 'immersive_smithing/anvil_patterns').glob('*.json')):
        data = json.loads(pat.read_text(encoding='utf-8'))
        orig = list(data.get('categories', []))
        if not any(c.startswith('spartanweaponry:') for c in orig):
            continue
        cleaned = [c for c in orig if not c.startswith('spartan_weaponry_unofficial:')]
        cleaned.append(f'spartan_weaponry_unofficial:{pat.stem}')
        if cleaned != orig:
            data['categories'] = cleaned
            dump_json(pat, data)
    return count


# ------------------------------------------------------------------ 2. Forge 1.20.1 Spartan Cataclysm
SPARTAN_PATTERNS = {
    'battle_hammer': 'battle_hammer', 'battleaxe': 'battleaxe', 'boomerang': 'boomerang', 'dagger': 'dagger',
    'flanged_mace': 'flanged_mace', 'glaive': 'glaive', 'greatsword': 'greatsword', 'halberd': 'halberd',
    'heavy_crossbow': 'heavy_crossbow', 'javelin': 'javelin', 'katana': 'katana', 'lance': 'lance',
    'longbow': 'longbow', 'longsword': 'longsword', 'parrying_dagger': 'parrying_dagger', 'pike': 'pike',
    'quarterstaff': 'quarterstaff', 'rapier': 'rapier', 'saber': 'saber', 'scythe': 'scythe',
    'spear': 'spear', 'throwing_knife': 'throwing_knife', 'tomahawk': 'tomahawk', 'warhammer': 'warhammer',
}


def generate_spartancataclysm_120() -> int:
    jar = find_cached_jar('spartancataclysm-yuMfxdHs')
    out_dir = DATA_120 / 'recipes/compat/spartancataclysm'
    clear_dir(out_dir)
    count = 0
    with zipfile.ZipFile(jar) as z:
        for entry in sorted(z.namelist()):
            if not entry.startswith('data/spartancataclysm/recipes/') or not entry.endswith('.json'):
                continue
            src = json.loads(z.read(entry).decode('utf-8'))
            rtype = src.get('type')
            if rtype not in ('minecraft:crafting_shaped', 'minecraft:smithing_transform'):
                continue
            stem = Path(entry).stem
            res_id = src['result']['item']
            path_name = res_id.split(':', 1)[1]
            mat_prefix, _, wtype = path_name.partition('_')
            if mat_prefix in ('ancient', 'black'):
                parts = path_name.split('_', 2)
                mat_prefix = '_'.join(parts[:2])
                wtype = parts[2]
            pattern = SPARTAN_PATTERNS[wtype]
            family = f'cataclysm:{mat_prefix}'
            conds = [cond_mod('forge', 'spartancataclysm'), cond_mod('forge', 'spartanweaponry')]
            for c in src.get('conditions', []):
                if c.get('type') == 'spartanweaponry:type_disabled':
                    conds.append({'type': 'spartanweaponry:type_disabled', 'disabled': c['disabled']})
                elif c.get('type') == 'forge:not':
                    conds.append(c)
            if not any(c.get('type') == 'spartanweaponry:type_disabled' for c in conds):
                conds.append({'type': 'spartanweaponry:type_disabled', 'disabled': [wtype]})

            if rtype == 'minecraft:crafting_shaped':
                pat = ''.join(src['pattern'])
                mat_keys = [k for k, v in src['key'].items() if 'ingot' in json.dumps(v)]
                assert len(mat_keys) == 1, f'Unexpected keys in {entry}: {src["key"]}'
                mk = mat_keys[0]
                units = pat.count(mk) * 9
                aux = [{'ingredient': v, 'count': pat.count(k)}
                       for k, v in sorted(src['key'].items()) if k != mk and pat.count(k)]
                recipe_doc = {
                    'conditions': conds,
                    'type': 'immersive_smithing:smithing',
                    'material': family,
                    'metal_units': units,
                    'auxiliary': aux,
                    'result': {'item': res_id},
                    'forge_pattern': 'immersive_smithing:standard',
                    'anvil_pattern': f'immersive_smithing:{pattern}',
                    'replaces': [f'spartancataclysm:{stem}'],
                }
            else:
                recipe_doc = {
                    'conditions': conds,
                    'type': 'immersive_smithing:smithing',
                    'material': family,
                    'metal_units': 9,
                    'auxiliary': [
                        {'ingredient': src['base'], 'count': 1, 'consume_equipment': True},
                        {'ingredient': src['template'], 'count': 1},
                    ],
                    'result': {'item': res_id},
                    'forge_pattern': 'immersive_smithing:standard',
                    'anvil_pattern': f'immersive_smithing:{pattern}',
                    'replaces': [f'spartancataclysm:{stem}'],
                }
            dump_json(out_dir / f'{path_name}.json', recipe_doc)
            count += 1
    return count


# ------------------------------------------------------------------ 3. Twilight Forest (1.20.1 & 1.21.1)
TF_IRONWOOD_ENCHANTS = {
    'helmet': {'minecraft:aqua_affinity': 1},
    'chestplate': {'minecraft:protection': 1},
    'leggings': {'minecraft:protection': 1},
    'boots': {'minecraft:feather_falling': 1},
    'sword': {'minecraft:knockback': 1},
    'pickaxe': {'minecraft:efficiency': 1},
    'axe': {'minecraft:fortune': 1},
    'shovel': {'minecraft:unbreaking': 1},
    'hoe': {'minecraft:efficiency': 1},
}

SHAPES = {
    'helmet': (45, None, 0, 'helmet'),
    'chestplate': (72, None, 0, 'chestplate'),
    'leggings': (63, None, 0, 'leggings'),
    'boots': (36, None, 0, 'boots'),
    'sword': (18, 'stick', 1, 'sword'),
    'pickaxe': (27, 'stick', 2, 'pickaxe'),
    'axe': (27, 'stick', 2, 'axe'),
    'shovel': (9, 'stick', 2, 'shovel'),
    'hoe': (18, 'stick', 2, 'hoe'),
}


def generate_twilightforest(data_root: Path, loader: str) -> int:
    tag_ns = 'forge' if loader == 'forge' else 'c'
    ck = cond_key(loader)
    mat_dir = data_root / 'immersive_smithing/materials/compat/twilightforest'
    dump_json(mat_dir / 'ironwood.json', {
        ck: [cond_mod(loader, 'twilightforest')],
        'family': 'twilightforest:ironwood',
        'display_name': 'material.twilightforest.ironwood',
        'sources': [
            {'tag': f'{tag_ns}:ingots/ironwood', 'units': 9},
            {'tag': f'{tag_ns}:storage_blocks/ironwood', 'units': 81},
        ],
        'melt_time_multiplier': 1.0,
        'requires_ignition': True,
        'tint': '#7C8560',
        'casting': {'ingot': 'twilightforest:ironwood_ingot'},
    })
    dump_json(mat_dir / 'knightmetal.json', {
        ck: [cond_mod(loader, 'twilightforest')],
        'family': 'twilightforest:knightmetal',
        'display_name': 'material.twilightforest.knightmetal',
        'sources': [
            {'tag': f'{tag_ns}:ingots/knightmetal', 'units': 9},
            {'tag': f'{tag_ns}:storage_blocks/knightmetal', 'units': 81},
        ],
        'melt_time_multiplier': 1.35,
        'requires_ignition': True,
        'tint': '#9CB484',
        'casting': {'ingot': 'twilightforest:knightmetal_ingot'},
    })
    dump_json(mat_dir / 'fiery.json', {
        ck: [cond_mod(loader, 'twilightforest')],
        'family': 'twilightforest:fiery',
        'display_name': 'material.twilightforest.fiery',
        'sources': [
            {'tag': f'{tag_ns}:ingots/fiery', 'units': 9},
            {'tag': f'{tag_ns}:storage_blocks/fiery', 'units': 81},
        ],
        'melt_time_multiplier': 1.5,
        'requires_ignition': False,
        'tint': '#FF6B1A',
        'required_fuel_tag': 'immersive_smithing:netherite_fuels',
        'casting': {'ingot': 'twilightforest:fiery_ingot'},
    })

    rec_dir = data_root / ('recipes' if loader == 'forge' else 'recipe') / 'compat/twilightforest'
    clear_dir(rec_dir)
    count = 0

    def emit(name: str, family: str, units: int, aux: list[dict], res_id: str, pattern: str, replaces: list[str], ench=None):
        nonlocal count
        doc = {
            ck: [cond_mod(loader, 'twilightforest')],
            'type': 'immersive_smithing:smithing',
            'material': family,
            'metal_units': units,
            'auxiliary': aux,
            'result': result_obj(loader, res_id, ench),
            'forge_pattern': 'immersive_smithing:standard',
            'anvil_pattern': f'immersive_smithing:{pattern}',
            'replaces': replaces,
        }
        if not aux:
            doc.pop('auxiliary')
        dump_json(rec_dir / f'{name}.json', doc)
        count += 1

    # Ironwood (9)
    for piece, (units, aux_kind, aux_count, pat) in SHAPES.items():
        aux = [{'ingredient': {'tag': f'{tag_ns}:rods/wooden'}, 'count': aux_count}] if aux_kind else []
        emit(f'ironwood_{piece}', 'twilightforest:ironwood', units, aux,
             f'twilightforest:ironwood_{piece}', pat,
             [f'twilightforest:equipment/ironwood_{piece}'], TF_IRONWOOD_ENCHANTS[piece])

    # Knightmetal (7 + shield = 8)
    for piece in ('helmet', 'chestplate', 'leggings', 'boots', 'sword', 'pickaxe', 'axe'):
        units, aux_kind, aux_count, pat = SHAPES[piece]
        aux = [{'ingredient': {'tag': f'{tag_ns}:rods/wooden'}, 'count': aux_count}] if aux_kind else []
        emit(f'knightmetal_{piece}', 'twilightforest:knightmetal', units, aux,
             f'twilightforest:knightmetal_{piece}', pat,
             [f'twilightforest:equipment/knightmetal_{piece}'])

    emit('knightmetal_shield', 'twilightforest:knightmetal', 27,
         [{'ingredient': {'item': 'twilightforest:knightmetal_ring'}, 'count': 1},
          {'ingredient': {'tag': 'twilightforest:towerwood'}, 'count': 2}],
         'twilightforest:knightmetal_shield', 'shield',
         ['twilightforest:equipment/knightmetal_shield'])

    # Fiery (6, dual crafting recipe replacement)
    fiery_pieces = {
        'helmet': (45, [], 'helmet', ['twilightforest:equipment/fiery_helmet', 'twilightforest:equipment/fiery_fiery_helmet']),
        'chestplate': (72, [], 'chestplate', ['twilightforest:equipment/fiery_chestplate', 'twilightforest:equipment/fiery_fiery_chestplate']),
        'leggings': (63, [], 'leggings', ['twilightforest:equipment/fiery_leggings', 'twilightforest:equipment/fiery_fiery_leggings']),
        'boots': (36, [], 'boots', ['twilightforest:equipment/fiery_boots', 'twilightforest:equipment/fiery_fiery_boots']),
        'sword': (18, [{'ingredient': {'tag': f'{tag_ns}:rods/blaze'}, 'count': 1}], 'sword',
                  ['twilightforest:equipment/fiery_sword', 'twilightforest:equipment/fiery_iron_sword']),
        'pickaxe': (27, [{'ingredient': {'tag': f'{tag_ns}:rods/blaze'}, 'count': 2}], 'pickaxe',
                    ['twilightforest:equipment/fiery_pickaxe', 'twilightforest:equipment/fiery_iron_pickaxe']),
    }
    for piece, (units, aux, pat, replaces) in fiery_pieces.items():
        emit(f'fiery_{piece}', 'twilightforest:fiery', units, aux, f'twilightforest:fiery_{piece}', pat, replaces)

    # Steeleaf exclusions (#non_recyclable)
    tags_sub = 'tags/items' if loader == 'forge' else 'tags/item'
    merge_tag(data_root / tags_sub / 'non_recyclable.json',
              [f'twilightforest:steeleaf_{p}' for p in SHAPES])
    return count


# ------------------------------------------------------------------ 4. Advanced Netherite (1.20.1 & 1.21.1)
def generate_advancednetherite(data_root: Path, loader: str) -> int:
    tag_ns = 'forge' if loader == 'forge' else 'c'
    ck = cond_key(loader)
    mat_dir = data_root / 'immersive_smithing/materials/compat/advancednetherite'
    tiers = [
        ('netherite_iron', '#525252'),
        ('netherite_gold', '#C49A2D'),
        ('netherite_emerald', '#2EA04A'),
        ('netherite_diamond', '#33B5C5'),
    ]
    for mat, tint in tiers:
        dump_json(mat_dir / f'{mat}.json', {
            ck: [cond_mod(loader, 'advancednetherite')],
            'family': f'advancednetherite:{mat}',
            'display_name': f'material.advancednetherite.{mat}',
            'sources': [
                {'item': f'advancednetherite:{mat}_ingot', 'units': 9},
                {'item': f'advancednetherite:{mat}_block', 'units': 81},
            ],
            'melt_time_multiplier': 1.75,
            'requires_ignition': False,
            'tint': tint,
            'required_fuel_tag': 'immersive_smithing:netherite_fuels',
            'upgrade_policy': 'shape',
            'casting': {'ingot': f'advancednetherite:{mat}_ingot'},
        })

    rec_dir = data_root / ('recipes' if loader == 'forge' else 'recipe') / 'compat/advancednetherite'
    clear_dir(rec_dir)
    singular_base = loader == 'neoforge'
    count = 0
    for mat, _ in tiers:
        for piece in SHAPES:
            base_cat = piece if (singular_base or piece == 'boots' or piece == 'leggings') else piece + 's'
            doc = {
                ck: [cond_mod(loader, 'advancednetherite')],
                'type': 'immersive_smithing:smithing',
                'material': f'advancednetherite:{mat}',
                'metal_units': 9,
                'auxiliary': [
                    {'ingredient': {'tag': f'advancednetherite:{base_cat}/upgrade_to_{mat}'}, 'count': 1, 'consume_equipment': True},
                    {'ingredient': {'item': 'minecraft:netherite_upgrade_smithing_template'}, 'count': 1},
                ],
                'result': result_obj(loader, f'advancednetherite:{mat}_{piece}'),
                'forge_pattern': 'immersive_smithing:standard',
                'anvil_pattern': f'immersive_smithing:{piece}',
                'replaces': [f'advancednetherite:{mat}_{piece}_smithing'],
            }
            dump_json(rec_dir / f'{mat}_{piece}.json', doc)
            count += 1
    return count


# ------------------------------------------------------------------ 5. Cataclysm (1.20.1 & 1.21.1)
def generate_cataclysm(data_root: Path, loader: str) -> int:
    ck = cond_key(loader)
    rec_dir = data_root / ('recipes' if loader == 'forge' else 'recipe') / 'compat/cataclysm'
    clear_dir(rec_dir)
    count = 0

    def emit(name: str, material: str, units: int, aux: list[dict], res_id: str, pattern: str, replaces: list[str]):
        nonlocal count
        doc = {
            ck: [cond_mod(loader, 'cataclysm')],
            'type': 'immersive_smithing:smithing',
            'material': material,
            'metal_units': units,
            'auxiliary': aux,
            'result': result_obj(loader, res_id),
            'forge_pattern': 'immersive_smithing:standard',
            'anvil_pattern': f'immersive_smithing:{pattern}',
            'replaces': replaces,
        }
        if not aux:
            doc.pop('auxiliary')
        dump_json(rec_dir / f'{name}.json', doc)
        count += 1

    # Black steel tools + targe
    for piece in ('sword', 'pickaxe', 'axe', 'shovel', 'hoe'):
        units, _, aux_count, pat = SHAPES[piece]
        emit(f'black_steel_{piece}', 'cataclysm:black_steel', units,
             [{'ingredient': {'item': 'minecraft:stick'}, 'count': aux_count}],
             f'cataclysm:black_steel_{piece}', pat, [f'cataclysm:black_steel_{piece}'])
    emit('black_steel_targe', 'cataclysm:black_steel', 13,
         [{'ingredient': {'tag': 'minecraft:planks'}, 'count': 4}],
         'cataclysm:black_steel_targe', 'shield', ['cataclysm:black_steel_targe'])
    emit('ancient_spear', 'cataclysm:ancient_metal', 36, [],
         'cataclysm:ancient_spear', 'spear', ['cataclysm:ancient_spear'])

    for tier in ('ignitium', 'cursium'):
        for slot in ('helmet', 'chestplate', 'leggings', 'boots'):
            emit(f'{tier}_{slot}', f'cataclysm:{tier}', 9,
                 [{'ingredient': {'item': f'minecraft:netherite_{slot}'}, 'count': 1, 'consume_equipment': True},
                  {'ingredient': {'item': f'cataclysm:{tier}_upgrade_smithing_template'}, 'count': 1}],
                 f'cataclysm:{tier}_{slot}', slot, [f'cataclysm:smithing/{tier}_{slot}'])

    tags_sub = 'tags/items' if loader == 'forge' else 'tags/item'
    boss_weapons = [
        'cataclysm:ancient_spear', 'cataclysm:astrape', 'cataclysm:bulwark_of_the_flame', 'cataclysm:ceraunus',
        'cataclysm:coral_bardiche', 'cataclysm:coral_spear', 'cataclysm:gauntlet_of_bulwark',
        'cataclysm:gauntlet_of_guard', 'cataclysm:gauntlet_of_maelstrom', 'cataclysm:ignitium_elytra_chestplate',
        'cataclysm:infernal_forge', 'cataclysm:khopesh', 'cataclysm:meat_shredder', 'cataclysm:monstrous_helm',
        'cataclysm:soul_render', 'cataclysm:the_annihilator', 'cataclysm:the_immolator',
        'cataclysm:the_incinerator', 'cataclysm:tidal_claws', 'cataclysm:void_forge',
        'cataclysm:wrath_of_the_desert',
    ]
    merge_tag(data_root / tags_sub / 'quality_eligible.json', boss_weapons)
    merge_tag(data_root / tags_sub / 'smithable_equipment.json', ['cataclysm:ancient_spear'])
    return count


# ------------------------------------------------------------------ 6. Iron's Spells 'n Spellbooks (1.20.1 & 1.21.1)
def generate_irons_spellbooks(data_root: Path, loader: str) -> int:
    tag_ns = 'forge' if loader == 'forge' else 'c'
    ck = cond_key(loader)
    rec_dir = data_root / ('recipes' if loader == 'forge' else 'recipe') / 'compat/irons_spellbooks'
    clear_dir(rec_dir)
    count = 0

    def emit(name: str, material: str, units: int, aux: list[dict], res_id: str, pattern: str, replaces: list[str], item_gate=False):
        nonlocal count
        conds = [cond_mod(loader, 'irons_spellbooks')]
        if item_gate:
            conds.append(cond_item_exists(loader, res_id))
        dump_json(rec_dir / f'{name}.json', {
            ck: conds,
            'type': 'immersive_smithing:smithing',
            'material': material,
            'metal_units': units,
            'auxiliary': aux,
            'result': result_obj(loader, res_id),
            'forge_pattern': 'immersive_smithing:standard',
            'anvil_pattern': f'immersive_smithing:{pattern}',
            'replaces': replaces,
        })
        count += 1

    emit('spellbreaker', f'{tag_ns}:mithril', 18,
         [{'ingredient': {'tag': f'{tag_ns}:gems/diamond'}, 'count': 2},
          {'ingredient': {'item': 'irons_spellbooks:weapon_parts'}, 'count': 1}],
         'irons_spellbooks:spellbreaker', 'sword', ['irons_spellbooks:spellbreaker'])
    emit('legionnaire_flamberge', f'{tag_ns}:pyrium', 9,
         [{'ingredient': {'item': 'irons_spellbooks:keeper_flamberge'}, 'count': 1, 'consume_equipment': True},
          {'ingredient': {'item': 'irons_spellbooks:timeless_slurry'}, 'count': 1}],
         'irons_spellbooks:legionnaire_flamberge', 'greatsword', ['irons_spellbooks:legionnaire_flamberge_repair'])
    emit('hellrazor', f'{tag_ns}:pyrium', 9,
         [{'ingredient': {'item': 'irons_spellbooks:decrepit_scythe'}, 'count': 1, 'consume_equipment': True},
          {'ingredient': {'item': 'irons_spellbooks:timeless_slurry'}, 'count': 1}],
         'irons_spellbooks:hellrazor', 'scythe', ['irons_spellbooks:decrepit_scythe_repair'], item_gate=True)

    for slot in ('helmet', 'chestplate', 'leggings', 'boots'):
        emit(f'netherite_mage_{slot}', 'minecraft:netherite', 9,
             [{'ingredient': {'tag': f'irons_spellbooks:wizard_base_{slot}'}, 'count': 1, 'consume_equipment': True},
              {'ingredient': {'item': 'minecraft:netherite_upgrade_smithing_template'}, 'count': 1}],
             f'irons_spellbooks:netherite_mage_{slot}', slot, [f'irons_spellbooks:netherite_mage_{slot}'])

    tags_sub = 'tags/items' if loader == 'forge' else 'tags/item'
    eligible = [
        'irons_spellbooks:amethyst_rapier', 'irons_spellbooks:magehunter', 'irons_spellbooks:keeper_flamberge',
        'irons_spellbooks:legionnaire_flamberge', 'irons_spellbooks:decrepit_scythe', 'irons_spellbooks:hellrazor',
        'irons_spellbooks:dreadsword', 'irons_spellbooks:spellbreaker', 'irons_spellbooks:boreal_blade',
        'irons_spellbooks:misery', 'irons_spellbooks:truthseeker', 'irons_spellbooks:pyrium_staff',
        'irons_spellbooks:graybeard_staff', 'irons_spellbooks:ice_staff', 'irons_spellbooks:blood_staff',
        'irons_spellbooks:paladin_chestplate', 'irons_spellbooks:infernal_sorcerer_chestplate',
    ]
    merge_tag(data_root / tags_sub / 'quality_eligible.json', eligible)
    return count


# ------------------------------------------------------------------ 7. Ice and Fire (1.20.1 Forge)
def generate_iceandfire_120() -> int:
    rec_dir = DATA_120 / 'recipes/compat/iceandfire'
    clear_dir(rec_dir)
    count = 0

    def emit(name: str, material: str, units: int, aux: list[dict], res_id: str, pattern: str, replace_id: str):
        nonlocal count
        doc = {
            'conditions': [cond_mod('forge', 'iceandfire')],
            'type': 'immersive_smithing:smithing',
            'material': material,
            'metal_units': units,
            'auxiliary': aux,
            'result': {'item': res_id},
            'forge_pattern': 'immersive_smithing:standard',
            'anvil_pattern': f'immersive_smithing:{pattern}',
            'replaces': [f'iceandfire:{replace_id}'],
        }
        if not aux:
            doc.pop('auxiliary')
        dump_json(rec_dir / f'{name}.json', doc)
        count += 1

    for prefix, mat, armor_prefix in [
        ('copper', 'minecraft:copper', 'armor_copper_metal'),
        ('silver', 'forge:silver', 'armor_silver_metal'),
    ]:
        for piece in ('sword', 'pickaxe', 'axe', 'shovel', 'hoe'):
            units, _, aux_count, pat = SHAPES[piece]
            emit(f'{prefix}_{piece}', mat, units,
                 [{'ingredient': {'tag': 'forge:rods/wooden'}, 'count': aux_count}],
                 f'iceandfire:{prefix}_{piece}', pat, f'{prefix}_{piece}')
        for slot in ('helmet', 'chestplate', 'leggings', 'boots'):
            units, _, _, pat = SHAPES[slot]
            emit(f'{armor_prefix}_{slot}', mat, units, [],
                 f'iceandfire:{armor_prefix}_{slot}', pat, f'{armor_prefix}_{slot}')

    for kind in ('fire', 'ice', 'lightning'):
        mat = f'forge:{kind}_dragonsteel'
        prefix = f'dragonsteel_{kind}'
        for piece in ('sword', 'pickaxe', 'axe', 'shovel', 'hoe'):
            units, _, aux_count, pat = SHAPES[piece]
            emit(f'{prefix}_{piece}', mat, units,
                 [{'ingredient': {'tag': 'forge:bones/wither'}, 'count': aux_count}],
                 f'iceandfire:{prefix}_{piece}', pat, f'{prefix}_{piece}')
        for slot in ('helmet', 'chestplate', 'leggings', 'boots'):
            units, _, _, pat = SHAPES[slot]
            emit(f'{prefix}_{slot}', mat, units, [],
                 f'iceandfire:{prefix}_{slot}', pat, f'{prefix}_{slot}')

    unique_iaf = [
        'iceandfire:tide_trident', 'iceandfire:hippogryph_sword', 'iceandfire:amphithere_macuahuitl',
        'iceandfire:stymphalian_bird_dagger', 'iceandfire:troll_weapon_axe', 'iceandfire:troll_weapon_column',
        'iceandfire:troll_weapon_column_forest', 'iceandfire:troll_weapon_column_frost',
        'iceandfire:troll_weapon_hammer', 'iceandfire:troll_weapon_trunk', 'iceandfire:troll_weapon_trunk_frost',
        'iceandfire:dragonbone_sword', 'iceandfire:dragonbone_sword_fire', 'iceandfire:dragonbone_sword_ice',
        'iceandfire:dragonbone_sword_lightning', 'iceandfire:dragonbone_pickaxe', 'iceandfire:dragonbone_axe',
        'iceandfire:dragonbone_shovel', 'iceandfire:dragonbone_hoe',
        'iceandfire:myrmex_desert_sword', 'iceandfire:myrmex_desert_sword_venom',
        'iceandfire:myrmex_jungle_sword', 'iceandfire:myrmex_jungle_sword_venom',
    ]
    merge_tag(DATA_120 / 'tags/items/quality_eligible.json', unique_iaf)
    return count


# ------------------------------------------------------------------ 8. Silent Gear & Tinkers' Construct Materials
SILENTGEAR_METALS = [
    ('crimson_iron', '#C83E4D', 1.2, True, False),
    ('crimson_steel', '#9E1F32', 1.4, True, False),
    ('blaze_gold', '#FF9B26', 1.25, False, True),
    ('azure_silver', '#8CC8E8', 1.15, True, False),
    ('azure_electrum', '#4DA6E6', 1.35, True, False),
    ('tyrian_steel', '#9435A8', 1.75, False, True),
]

TCONSTRUCT_METALS = [
    ('cobalt', '#2669D4', 1.4, True, False),
    ('slimesteel', '#59A6C4', 1.2, True, False),
    ('amethyst_bronze', '#B67BC4', 1.1, True, False),
    ('pig_iron', '#D48A8A', 1.15, True, False),
    ('queens_slime', '#8EC74C', 1.5, False, True),
    ('manyullyn', '#7A42B8', 1.75, False, True),
    ('hepatizon', '#5F496B', 1.6, False, True),
    ('cinderslime', '#C25330', 1.4, True, False),
    ('soulsteel', '#698A7E', 1.5, True, False),
    ('knightslime', '#9E62B5', 1.3, True, False),
]


def generate_modular_metals() -> None:
    targets = []
    if DATA_120 is not None:
        targets.append((DATA_120, 'forge'))
    if DATA_121 is not None:
        targets.append((DATA_121, 'neoforge'))
    for data_root, loader in targets:
        tag_ns = 'forge' if loader == 'forge' else 'c'
        ck = cond_key(loader)
        for name, tint, mult, ign, neth in SILENTGEAR_METALS:
            doc = {
                ck: [cond_mod(loader, 'silentgear'), cond_tag_nonempty(loader, f'{tag_ns}:ingots/{name}')],
                'family': f'{tag_ns}:{name}',
                'display_name': f'material.{tag_ns}.{name}',
                'sources': [
                    {'tag': f'{tag_ns}:ingots/{name}', 'units': 9},
                    {'tag': f'{tag_ns}:nuggets/{name}', 'units': 1},
                    {'tag': f'{tag_ns}:storage_blocks/{name}', 'units': 81},
                ],
                'melt_time_multiplier': mult,
                'requires_ignition': ign,
                'tint': tint,
            }
            if neth:
                doc['required_fuel_tag'] = 'immersive_smithing:netherite_fuels'
            dump_json(data_root / f'immersive_smithing/materials/compat/silentgear/{name}.json', doc)

    if DATA_120 is not None:
        for name, tint, mult, ign, neth in TCONSTRUCT_METALS:
            doc = {
                'conditions': [cond_mod('forge', 'tconstruct'), cond_tag_nonempty('forge', f'forge:ingots/{name}')],
                'family': f'forge:{name}',
                'display_name': f'material.forge.{name}',
                'sources': [
                    {'tag': f'forge:ingots/{name}', 'units': 9},
                    {'tag': f'forge:nuggets/{name}', 'units': 1},
                    {'tag': f'forge:storage_blocks/{name}', 'units': 81},
                ],
                'melt_time_multiplier': mult,
                'requires_ignition': ign,
                'tint': tint,
            }
            if neth:
                doc['required_fuel_tag'] = 'immersive_smithing:netherite_fuels'
            dump_json(DATA_120 / f'immersive_smithing/materials/compat/tconstruct/{name}.json', doc)


def update_lang_materials() -> None:
    new_materials = {
        'material.simplecorinthium.corinthium': 'Corinthium',
        'material.forge.adamantite': 'Adamantite',
        'material.forge.pendorite': 'Pendorite',
        'material.twilightforest.ironwood': 'Ironwood',
        'material.twilightforest.knightmetal': 'Knightmetal',
        'material.twilightforest.fiery': 'Fiery Metal',
        'material.advancednetherite.netherite_iron': 'Netherite-Iron',
        'material.advancednetherite.netherite_gold': 'Netherite-Gold',
        'material.advancednetherite.netherite_emerald': 'Netherite-Emerald',
        'material.advancednetherite.netherite_diamond': 'Netherite-Diamond',
        'material.forge.crimson_iron': 'Crimson Iron',
        'material.c.crimson_iron': 'Crimson Iron',
        'material.forge.crimson_steel': 'Crimson Steel',
        'material.c.crimson_steel': 'Crimson Steel',
        'material.forge.blaze_gold': 'Blaze Gold',
        'material.c.blaze_gold': 'Blaze Gold',
        'material.forge.azure_silver': 'Azure Silver',
        'material.c.azure_silver': 'Azure Silver',
        'material.forge.azure_electrum': 'Azure Electrum',
        'material.c.azure_electrum': 'Azure Electrum',
        'material.forge.tyrian_steel': 'Tyrian Steel',
        'material.c.tyrian_steel': 'Tyrian Steel',
        'material.forge.cobalt': 'Cobalt',
        'material.forge.slimesteel': 'Slimesteel',
        'material.forge.amethyst_bronze': 'Amethyst Bronze',
        'material.forge.pig_iron': 'Pig Iron',
        'material.forge.queens_slime': "Queen's Slime",
        'material.forge.manyullyn': 'Manyullyn',
        'material.forge.hepatizon': 'Hepatizon',
        'material.forge.cinderslime': 'Cinderslime',
        'material.forge.soulsteel': 'Soulsteel',
        'material.forge.knightslime': 'Knightslime',
    }
    for lang_path in (
        ROOT / 'src/main/resources/assets/immersive_smithing/lang/en_us.json',
        ROOT / 'neoforge-1.21.1/src/main/resources/assets/immersive_smithing/lang/en_us.json',
    ):
        if not lang_path.exists():
            continue
        data = json.loads(lang_path.read_text(encoding='utf-8'))
        changed = False
        for k, v in new_materials.items():
            if k not in data:
                data[k] = v
                changed = True
        if changed:
            lang_path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')


def main() -> None:
    n_swu = generate_spartan_unofficial_121() if DATA_121 is not None else 0
    n_scat = generate_spartancataclysm_120() if DATA_120 is not None else 0
    n_tf120 = generate_twilightforest(DATA_120, 'forge') if DATA_120 is not None else 0
    n_tf121 = generate_twilightforest(DATA_121, 'neoforge') if DATA_121 is not None else 0
    n_an120 = generate_advancednetherite(DATA_120, 'forge') if DATA_120 is not None else 0
    n_an121 = generate_advancednetherite(DATA_121, 'neoforge') if DATA_121 is not None else 0
    n_cat120 = generate_cataclysm(DATA_120, 'forge') if DATA_120 is not None else 0
    n_cat121 = generate_cataclysm(DATA_121, 'neoforge') if DATA_121 is not None else 0
    n_isb120 = generate_irons_spellbooks(DATA_120, 'forge') if DATA_120 is not None else 0
    n_isb121 = generate_irons_spellbooks(DATA_121, 'neoforge') if DATA_121 is not None else 0
    n_iaf120 = generate_iceandfire_120() if DATA_120 is not None else 0
    generate_modular_metals()
    update_lang_materials()
    print(f'1.21.1 spartan_weaponry_unofficial={n_swu}')
    print(f'1.20.1 spartancataclysm={n_scat}, iaf={n_iaf120}')
    print(f'Both: tf=({n_tf120},{n_tf121}) an=({n_an120},{n_an121}) cat=({n_cat120},{n_cat121}) isb=({n_isb120},{n_isb121})')


if __name__ == '__main__':
    main()
