#!/usr/bin/env python3
"""Generates Immersive Smithing 1.20.1 Forge compatibility data for Simple Weapons for Better Combat."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATA = ROOT / 'src/main/resources/data/immersive_smithing'

WEAPONS = [
    # (item_suffix, units, aux_count, pattern)
    ('dagger', 9, 1, 'dagger'),
    ('fist', 9, 2, 'katar'),
    ('scimitar', 18, 1, 'saber'),
    ('katana', 18, 1, 'katana'),
    ('spear', 27, 2, 'spear'),
    ('halberd', 27, 2, 'halberd'),
    ('sickle', 27, 2, 'crowbill'),
    ('scythe', 36, 2, 'scythe'),
    ('greatsword', 36, 1, 'greatsword'),
]

TIERS_ALL = [
    'adamantite', 'corinthium', 'diamond', 'electrum', 'fiery', 'iron',
    'ironwood', 'knightmetal', 'netherite', 'pendorite', 'steeleaf', 'stone', 'warden',
]

# Exact upstream recipe ID producing each forgeable simple_weapons item (inspected from 681693:4843041).
# Note upstream swaps ironwood_dagger_recipe <-> ironwood_scimitar_recipe, uses dead 1.19 minecraft:smithing
# for electrum_* and pendorite_*, and references nonexistent enlightened_end:ender_smithing_template for adamantite_*.
REPLACES_OVERRIDES = {
    'simple_weapons:iron_sickle': ['simple_weapons:iron_crowbill_recipe'],
    'simple_weapons:knightmetal_fist': ['simple_weapons:knightmetal_katar_recipe'],
    'simple_weapons:knightmetal_sickle': ['simple_weapons:knightmetal_crowbill_recipe'],
    'simple_weapons:ironwood_dagger': ['simple_weapons:ironwood_scimitar_recipe'],
    'simple_weapons:ironwood_scimitar': ['simple_weapons:ironwood_dagger_recipe'],
    'simple_weapons:ironwood_fist': ['simple_weapons:ironwood_katar_recipe'],
    'simple_weapons:ironwood_sickle': ['simple_weapons:ironwood_crowbill_recipe'],
    'simple_weapons:fiery_fist': ['simple_weapons:fiery_katar_recipe'],
    'simple_weapons:fiery_sickle': ['simple_weapons:fiery_crowbill_recipe'],
    'simple_weapons:netherite_sickle': ['simple_weapons:netherite_crowbill_recipe'],
    'simple_weapons:corinthium_sickle': ['simple_weapons:corinthium_crowbill_recipe'],
    'simple_weapons:adamantite_sickle': [],
    'simple_weapons:electrum_sickle': [],
    'simple_weapons:pendorite_sickle': [],
}


def polearm_for_tier(tier: str) -> str:
    return 'halberd' if tier in ('diamond', 'netherite', 'pendorite') else 'spear'


def dump_json(path: Path, data: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8')


def main() -> None:
    # 1. Clean previously generated simple_weapons compat recipes (keep unrelated dirs untouched).
    sw_dir = DATA / 'recipes/compat/simple_weapons'
    sw_dir.mkdir(parents=True, exist_ok=True)
    for old in sw_dir.glob('*.json'):
        old.unlink()

    # 2. Materials specific to Simple Weapons & Twilight Forest (1.20.1)
    dump_json(DATA / 'immersive_smithing/materials/compat/simple_weapons/corinthium.json', {
        'conditions': [{'type': 'forge:mod_loaded', 'modid': 'simplecorinthium'}],
        'family': 'simplecorinthium:corinthium',
        'display_name': 'material.simplecorinthium.corinthium',
        'sources': [
            {'item': 'simplecorinthium:corinthium_ingot', 'units': 9},
            {'item': 'simplecorinthium:corinthium_nugget', 'units': 1},
            {'item': 'simplecorinthium:corinthium_block', 'units': 81},
        ],
        'melt_time_multiplier': 1.25,
        'requires_ignition': True,
        'tint': '#D47B46',
        'casting': {
            'ingot': 'simplecorinthium:corinthium_ingot',
            'nugget': 'simplecorinthium:corinthium_nugget',
        },
    })

    dump_json(DATA / 'immersive_smithing/materials/compat/simple_weapons/adamantite.json', {
        'conditions': [{'type': 'forge:mod_loaded', 'modid': 'enlightened_end'}],
        'family': 'forge:adamantite',
        'display_name': 'material.forge.adamantite',
        'sources': [
            {'item': 'enlightened_end:adamantite_ingot', 'units': 9},
            {'item': 'enlightened_end:adamantite_nugget', 'units': 1},
            {'item': 'enlightened_end:adamantite_block', 'units': 81},
        ],
        'melt_time_multiplier': 1.6,
        'requires_ignition': True,
        'tint': '#7B3FE4',
        'required_fuel_tag': 'immersive_smithing:netherite_fuels',
        'casting': {
            'ingot': 'enlightened_end:adamantite_ingot',
            'nugget': 'enlightened_end:adamantite_nugget',
        },
    })

    dump_json(DATA / 'immersive_smithing/materials/compat/simple_weapons/pendorite.json', {
        'conditions': [{'type': 'forge:not', 'value': {'type': 'forge:tag_empty', 'tag': 'forge:ingots/pendorite'}}],
        'family': 'forge:pendorite',
        'display_name': 'material.forge.pendorite',
        'sources': [
            {'tag': 'forge:ingots/pendorite', 'units': 9},
        ],
        'melt_time_multiplier': 1.8,
        'requires_ignition': True,
        'tint': '#4C64D8',
        'required_fuel_tag': 'immersive_smithing:netherite_fuels',
    })

    dump_json(DATA / 'immersive_smithing/materials/compat/twilightforest/ironwood.json', {
        'conditions': [{'type': 'forge:mod_loaded', 'modid': 'twilightforest'}],
        'family': 'twilightforest:ironwood',
        'display_name': 'material.twilightforest.ironwood',
        'sources': [
            {'tag': 'forge:ingots/ironwood', 'units': 9},
            {'tag': 'forge:storage_blocks/ironwood', 'units': 81},
        ],
        'melt_time_multiplier': 1.0,
        'requires_ignition': True,
        'tint': '#7C8560',
        'casting': {'ingot': 'twilightforest:ironwood_ingot'},
    })

    dump_json(DATA / 'immersive_smithing/materials/compat/twilightforest/knightmetal.json', {
        'conditions': [{'type': 'forge:mod_loaded', 'modid': 'twilightforest'}],
        'family': 'twilightforest:knightmetal',
        'display_name': 'material.twilightforest.knightmetal',
        'sources': [
            {'tag': 'forge:ingots/knightmetal', 'units': 9},
            {'tag': 'forge:storage_blocks/knightmetal', 'units': 81},
        ],
        'melt_time_multiplier': 1.35,
        'requires_ignition': True,
        'tint': '#9CB484',
        'casting': {'ingot': 'twilightforest:knightmetal_ingot'},
    })

    dump_json(DATA / 'immersive_smithing/materials/compat/twilightforest/fiery.json', {
        'conditions': [{'type': 'forge:mod_loaded', 'modid': 'twilightforest'}],
        'family': 'twilightforest:fiery',
        'display_name': 'material.twilightforest.fiery',
        'sources': [
            {'tag': 'forge:ingots/fiery', 'units': 9},
            {'tag': 'forge:storage_blocks/fiery', 'units': 81},
        ],
        'melt_time_multiplier': 1.5,
        'requires_ignition': False,
        'tint': '#FF6B1A',
        'required_fuel_tag': 'immersive_smithing:netherite_fuels',
        'casting': {'ingot': 'twilightforest:fiery_ingot'},
    })

    # 3. 72 smithing recipes
    metal_tiers = [
        # (tier, material, extra_mods, kind, extra_aux_item, aux_item, template, result_nbt)
        ('iron', 'minecraft:iron', [], 'base', None, 'minecraft:stick', None, None),
        ('knightmetal', 'twilightforest:knightmetal', ['twilightforest'], 'base', None, 'minecraft:stick', None, None),
        ('ironwood', 'twilightforest:ironwood', ['twilightforest'], 'base', None, 'minecraft:stick', None,
         '{Enchantments:[{id:"minecraft:knockback",lvl:1s}]}'),
        ('fiery', 'twilightforest:fiery', ['twilightforest'], 'base', None, 'minecraft:blaze_rod', None, None),
        ('corinthium', 'simplecorinthium:corinthium', ['simplecorinthium'], 'base', None, 'minecraft:stick', None, None),
        ('netherite', 'minecraft:netherite', [], 'upgrade', 'diamond', None, 'minecraft:netherite_upgrade_smithing_template', None),
        ('electrum', 'forge:electrum', ['oreganized'], 'upgrade', 'diamond', None, 'oreganized:electrum_upgrade_smithing_template', None),
        ('adamantite', 'forge:adamantite', ['enlightened_end'], 'upgrade', 'iron', None, 'enlightened_end:adamantite_smithing_template', None),
        ('pendorite', 'forge:pendorite', [], 'upgrade', 'netherite', None, None, None),
    ]

    generated = 0
    for tier, material, mods, kind, base_tier, stick_item, template, nbt in metal_tiers:
        for base_shape, units, aux_count, pattern in WEAPONS:
            if base_shape in ('spear', 'halberd'):
                if base_shape != polearm_for_tier(tier):
                    continue
            item_id = f'simple_weapons:{tier}_{base_shape}'
            conditions = [{'type': 'forge:mod_loaded', 'modid': 'simple_weapons'}]
            for m in mods:
                conditions.append({'type': 'forge:mod_loaded', 'modid': m})
            if tier == 'electrum':
                conditions.append({'type': 'forge:not', 'value': {'type': 'forge:tag_empty', 'tag': 'forge:ingots/electrum'}})

            result_obj = {'item': item_id}
            if nbt:
                result_obj['nbt'] = nbt

            if kind == 'base':
                aux = [{'ingredient': {'item': stick_item}, 'count': aux_count}]
                recipe_units = units
            else:
                base_shape_for_base = polearm_for_tier(base_tier) if base_shape in ('spear', 'halberd') else base_shape
                base_item = f'simple_weapons:{base_tier}_{base_shape_for_base}'
                aux = [{'ingredient': {'item': base_item}, 'count': 1, 'consume_equipment': True}]
                if template:
                    aux.append({'ingredient': {'item': template}, 'count': 1})
                recipe_units = 9

            replaces = REPLACES_OVERRIDES.get(
                item_id,
                [] if tier in ('adamantite', 'electrum', 'pendorite') else [f'simple_weapons:{tier}_{base_shape}_recipe'],
            )
            doc = {
                'conditions': conditions,
                'type': 'immersive_smithing:smithing',
                'material': material,
                'metal_units': recipe_units,
                'auxiliary': aux,
                'result': result_obj,
                'forge_pattern': 'immersive_smithing:standard',
                'anvil_pattern': f'immersive_smithing:{pattern}',
            }
            if replaces:
                doc['replaces'] = replaces
            dump_json(sw_dir / f'{tier}_{base_shape}.json', doc)
            generated += 1

    # 4. Tags: katars, crowbills, smithable_equipment, quality_eligible, non_recyclable
    dump_json(DATA / 'tags/items/katars.json', {
        'replace': False,
        'values': [{'id': f'simple_weapons:{t}_fist', 'required': False} for t in TIERS_ALL],
    })
    dump_json(DATA / 'tags/items/crowbills.json', {
        'replace': False,
        'values': [{'id': f'simple_weapons:{t}_sickle', 'required': False} for t in TIERS_ALL],
    })

    def merge_tag(path: Path, additions: list[str]) -> None:
        data = json.loads(path.read_text(encoding='utf-8'))
        existing = {e['id'] if isinstance(e, dict) else e for e in data['values']}
        for item_id in additions:
            if item_id not in existing:
                data['values'].append({'id': item_id, 'required': False})
        dump_json(path, data)

    adamantite_items = [f'simple_weapons:adamantite_{s}' for s in ('dagger', 'fist', 'scimitar', 'katana', 'spear', 'sickle', 'scythe', 'greatsword')]
    warden_items = [f'simple_weapons:warden_{s}' for s in ('dagger', 'fist', 'scimitar', 'katana', 'spear', 'sickle', 'scythe', 'greatsword')]
    steeleaf_items = [f'simple_weapons:steeleaf_{s}' for s in ('dagger', 'fist', 'scimitar', 'katana', 'spear', 'sickle', 'scythe', 'greatsword')]
    diamond_items = [f'simple_weapons:diamond_{s}' for s in ('dagger', 'fist', 'scimitar', 'katana', 'halberd', 'sickle', 'scythe', 'greatsword')]
    stone_items = [f'simple_weapons:stone_{s}' for s in ('dagger', 'fist', 'scimitar', 'katana', 'spear', 'sickle', 'scythe', 'greatsword')]

    merge_tag(DATA / 'tags/items/smithable_equipment.json', adamantite_items)
    merge_tag(DATA / 'tags/items/quality_eligible.json', adamantite_items + warden_items + steeleaf_items)
    merge_tag(DATA / 'tags/items/non_recyclable.json', steeleaf_items)

    # 5. Coverage policies
    dump_json(DATA / 'immersive_smithing/coverage/simple_weapons.json', {
        'conditions': [{'type': 'forge:mod_loaded', 'modid': 'simple_weapons'}],
        'mod': 'simple_weapons',
        'tested_version': '1.4.4',
        'policies': [
            {
                'items': stone_items,
                'disposition': 'native_nonmetal_recipe',
                'reason': 'not metal work: crafted from cobblestone',
            },
            {
                'items': diamond_items,
                'disposition': 'native_nonmetal_recipe',
                'reason': 'not metal work: crafted from diamond gems',
            },
            {
                'items': steeleaf_items,
                'disposition': 'native_nonmetal_recipe',
                'reason': 'not metal work: crafted from botanical Twilight Forest steeleaf',
            },
            {
                'items': warden_items,
                'disposition': 'native_transformation',
                'reason': 'upgraded natively via deeperdarker:warden_upgrade_smithing_template and reinforced echo shard',
            },
            {
                'items': ['simple_weapons:crowbill'],
                'disposition': 'non_equipment',
                'reason': 'Creative icon / display item with no crafting route or combat stats',
            },
        ],
    })

    # When companion mods are absent, conditional Simple Weapons tiers report material_unavailable rather than missing_support.
    missing_tiers = [
        ('corinthium', ['simplecorinthium'], 'corinthium_ingot requires Simple Corinthium'),
        ('electrum', ['oreganized'], 'electrum_ingot requires Oreganized'),
        ('adamantite', ['enlightened_end'], 'adamantite_ingot requires Enlightened End'),
        ('ironwood', ['twilightforest'], 'ironwood_ingot requires The Twilight Forest'),
        ('knightmetal', ['twilightforest'], 'knightmetal_ingot requires The Twilight Forest'),
        ('fiery', ['twilightforest'], 'fiery_ingot requires The Twilight Forest'),
    ]
    missing_policies = []
    for t, req_mods, why in missing_tiers:
        items = [f'simple_weapons:{t}_{polearm_for_tier(t) if s == "spear" else s}'
                 for s in ('dagger', 'fist', 'scimitar', 'katana', 'spear', 'sickle', 'scythe', 'greatsword')]
        cond = [{'type': 'forge:mod_loaded', 'modid': 'simple_weapons'},
                {'type': 'forge:not', 'value': {'type': 'forge:mod_loaded', 'modid': req_mods[0]}}]
        dump_json(DATA / f'immersive_smithing/coverage/simple_weapons_missing_{t}.json', {
            'conditions': cond,
            'policies': [{'items': items, 'disposition': 'material_unavailable', 'reason': why}],
        })
    dump_json(DATA / 'immersive_smithing/coverage/simple_weapons_missing_pendorite.json', {
        'conditions': [{'type': 'forge:mod_loaded', 'modid': 'simple_weapons'},
                       {'type': 'forge:tag_empty', 'tag': 'forge:ingots/pendorite'}],
        'policies': [{'items': [f'simple_weapons:pendorite_{polearm_for_tier("pendorite") if s == "spear" else s}'
                                for s in ('dagger', 'fist', 'scimitar', 'katana', 'spear', 'sickle', 'scythe', 'greatsword')],
                      'disposition': 'material_unavailable',
                      'reason': 'pendorite_ingot requires Oh The Biomes You\'ll Go / an empty forge:ingots/pendorite supplier'}],
    })

    print(f'Generated {generated} simple_weapons smithing recipes and updated tags/coverage.')


if __name__ == '__main__':
    main()
