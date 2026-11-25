"""Editable source of the GeckoLib rigs: geometry, bones, materials and authored clips.

Everything here is written in RENDER space, in pixels (1/16 block), as the game draws it; tools/generate_gecko_assets.py
converts it to GeckoLib's Bedrock JSON (which mirrors X: cube origins, pivots, X/Y rotations and X positions are negated
by GeckoLib when it bakes the files). The exported JSON opens in Blockbench (GeckoLib plugin) for preview and editing;
change this source and export again so both stay one.

Frames:
* Stations: the block's own north-facing frame with the origin at the bottom centre of the block: x = java_x - 8,
  y = java_y, z = java_z - 8 (front of the station at z = -8). The station renderer turns the whole frame with the block's
  facing once (StationLayout); the rig never applies a facing of its own.
* Tools: the item's 16 x 16 x 16 canvas with the origin at its centre: x = px - 8, y = py - 8, z = pz - 8. The tools are
  modelled upright (handle down, working end up) and turned -45 degrees about Z by their root, so they occupy the same
  diagonal as the 2D sprites and every item display transform (hand, ground, frame) keeps working.

Bone contract (checked by the exporter and the GameTests): every rig has `root`; stations name their moving parts; tools
have `grip` (where the hand holds), the tongs `jaw_left`, `jaw_right` and `workpiece_anchor` (between the jaws), the
hammer `strike_face` (the point that meets the metal). Anchor bones have no cubes.

Materials: every texture sheet is 64 x 32, eight 16 x 16 swatches in two rows; a cube names its swatch and its faces take
1:1 texels from it (art/smithing_art.py paints the swatches from the same palettes as the blocks and item sprites).
"""

SHEET = (64, 32)
SLOTS = {i: ((i % 4) * 16, (i // 4) * 16) for i in range(8)}

# Swatch indices per sheet (art/smithing_art.py paints them).
BELLOWS_MATERIALS = {'wood': 0, 'iron': 1, 'leather': 2, 'leather_dark': 3, 'bronze': 4}
WHEEL_MATERIALS = {'edge': 0, 'side': 1, 'iron': 2}
TONGS_MATERIALS = {'metal': 0, 'grip': 1, 'bronze': 2, 'tip': 3}
HAMMER_MATERIALS = {'metal': 0, 'handle': 1, 'wrap': 2, 'face': 3}


def box(x0, y0, z0, x1, y1, z1, material, inflate=0.0):
    return {'from': (x0, y0, z0), 'to': (x1, y1, z1), 'material': material, 'inflate': inflate}


def java(x0, y0, z0, x1, y1, z1, material):
    """A station cube given in the station's Java block-model pixels (0..16), as the baked shell is authored."""
    return box(x0 - 8, y0, z0 - 8, x1 - 8, y1, z1 - 8, material)


RIGS = {
    # The forge's bellows: the leather bag (compresses), the hinged top board and its handle. Replaces the baked moving
    # board of 1.3.0 and the static bag of the forge shell, so nothing is drawn twice.
    'forge_bellows': {
        'materials': BELLOWS_MATERIALS,
        'texture': 'textures/entity/workstations/forge_bellows.png',
        'bones': [
            {'name': 'root', 'pivot': (0, 0, 0)},
            # Within the stations' geometry budget (tools/model_preview.py): folds and stitching are painted, not modelled.
            {'name': 'bellows_body', 'parent': 'root', 'pivot': (6.5, 2, -3), 'cubes': [
                java(13, 2, 1, 16, 5, 9, 'leather'),
            ]},
            {'name': 'bellows_board', 'parent': 'root', 'pivot': (6.5, 5, 1), 'cubes': [
                java(13, 5, 1, 16, 6, 9, 'wood'),
            ]},
            {'name': 'bellows_handle', 'parent': 'bellows_board', 'pivot': (6.5, 7, -7), 'cubes': [
                java(14, 6, 0.5, 15, 8.5, 1.5, 'iron'),
            ]},
        ],
    },
    # The grinding wheel: five stepped courses about the axle (x axis through y 10, z 8), as the 1.3.0 baked wheel.
    'grindstone_wheel': {
        'materials': WHEEL_MATERIALS,
        'texture': 'textures/entity/workstations/grindstone_wheel.png',
        'bones': [
            {'name': 'root', 'pivot': (0, 0, 0)},
            {'name': 'wheel', 'parent': 'root', 'pivot': (0, 10, 0), 'cubes': [
                java(5, 5, 6, 11, 6, 10, 'edge'),
                java(5, 6, 4, 11, 8, 12, 'edge'),
                java(5, 8, 3, 11, 12, 13, 'edge'),
                java(5, 12, 4, 11, 14, 12, 'edge'),
                java(5, 14, 6, 11, 15, 10, 'edge'),
            ], 'side_material': 'side'},
        ],
    },
    # Smithing tongs (shared by the four tiers; the tier is the texture). Two levers crossing at the rivet: each is a
    # handle below the rivet and a jaw above it on the other side. Opening = the levers turning apart about the rivet.
    'smithing_tongs': {
        'materials': TONGS_MATERIALS,
        'texture': None,  # per tier: textures/item/tools/<tier>_smithing_tongs.png
        'bones': [
            {'name': 'root', 'pivot': (0, 0, 0), 'rotation': (0, 0, -45)},
            {'name': 'grip', 'parent': 'root', 'pivot': (0, -5, 0)},
            {'name': 'lever_left', 'parent': 'root', 'pivot': (0, 1, 0), 'cubes': [
                box(-1.45, -7, -0.6, -0.45, 0.5, 0.0, 'metal'),
                box(-1.8, -7, -0.75, -0.15, -3, 0.15, 'grip'),
                box(-0.55, 0.5, -0.6, 0.45, 1.5, 0.0, 'metal'),
            ]},
            {'name': 'jaw_left', 'parent': 'lever_left', 'pivot': (0, 1, 0), 'cubes': [
                box(0.25, 1.5, -0.6, 1.1, 5.5, 0.0, 'metal'),
                box(-0.15, 5.5, -0.6, 0.75, 7.0, 0.0, 'tip'),
            ]},
            {'name': 'lever_right', 'parent': 'root', 'pivot': (0, 1, 0), 'cubes': [
                box(0.45, -7, 0.0, 1.45, 0.5, 0.6, 'metal'),
                box(0.15, -7, -0.15, 1.8, -3, 0.75, 'grip'),
                box(-0.45, 0.5, 0.0, 0.55, 1.5, 0.6, 'metal'),
            ]},
            {'name': 'jaw_right', 'parent': 'lever_right', 'pivot': (0, 1, 0), 'cubes': [
                box(-1.1, 1.5, 0.0, -0.25, 5.5, 0.6, 'metal'),
                box(-0.75, 5.5, 0.0, 0.15, 7.0, 0.6, 'tip'),
            ]},
            {'name': 'rivet', 'parent': 'root', 'pivot': (0, 1, 0), 'cubes': [
                box(-0.5, 0.5, -0.85, 0.5, 1.5, 0.85, 'bronze'),
            ]},
            {'name': 'workpiece_anchor', 'parent': 'root', 'pivot': (0, 6.2, 0)},
        ],
    },
    # Smithing hammer (shared by the four tiers). Upright: the handle below, the head across the top, the striking face
    # on +x and the peen on -x; turned -45 degrees like the sprite.
    'smithing_hammer': {
        'materials': HAMMER_MATERIALS,
        'texture': None,  # per tier: textures/item/tools/<tier>_smithing_hammer.png
        'bones': [
            {'name': 'root', 'pivot': (0, 0, 0), 'rotation': (0, 0, -45)},
            {'name': 'grip', 'parent': 'root', 'pivot': (0, -5.5, 0)},
            {'name': 'handle', 'parent': 'root', 'pivot': (0, -7, 0), 'cubes': [
                box(-0.6, -7, -0.6, 0.6, 3.2, 0.6, 'handle'),
                box(-0.8, -7, -0.8, 0.8, -4, 0.8, 'wrap'),
            ]},
            {'name': 'head', 'parent': 'root', 'pivot': (0, 3.5, 0), 'cubes': [
                box(-3.0, 2.0, -1.4, 4.0, 5.0, 1.4, 'metal'),
                box(4.0, 2.3, -1.2, 4.6, 4.7, 1.2, 'face'),
                box(-3.6, 2.8, -0.8, -3.0, 4.2, 0.8, 'metal'),
            ]},
            {'name': 'strike_face', 'parent': 'head', 'pivot': (4.6, 3.5, 0)},
        ],
    },
}

# Authored clips, render space: rotation in degrees (applied Z, Y, X about the bone's pivot), position in pixels,
# scale as factors. Keyframes: time in ticks -> value, with the easing that arrives at it. Clip lengths are in ticks.
CLIPS = {
    'forge_bellows': {
        # One stroke of the bellows (12 ticks, ThermalRules.PUMP_COOLDOWN_TICKS): the board's front dips 11 degrees
        # about its back hinge while the bag compresses, bottoming out at half the stroke, then both recover.
        'pump': {'length': 12, 'bones': {
            'bellows_board': {'rotation': [(0, (0, 0, 0), 'linear'), (6, (-11, 0, 0), 'easeInQuad'), (12, (0, 0, 0), 'easeOutQuad')]},
            'bellows_body': {'scale': [(0, (1, 1, 1), 'linear'), (6, (1, 0.74, 1), 'easeInQuad'), (12, (1, 1, 1), 'easeOutQuad')]},
            'bellows_handle': {'rotation': [(0, (0, 0, 0), 'linear'), (6, (4, 0, 0), 'easeInQuad'), (12, (0, 0, 0), 'easeOutQuad')]},
        }},
        'rest': {'length': 1, 'bones': {
            'bellows_board': {'rotation': [(0, (0, 0, 0), 'linear'), (1, (0, 0, 0), 'linear')]},
        }},
    },
    'grindstone_wheel': {
        # For preview: one turn of the wheel. In the game the wheel follows the grindstone's own synchronised angle.
        'spin': {'length': 15, 'bones': {
            'wheel': {'rotation': [(0, (0, 0, 0), 'linear'), (15, (360, 0, 0), 'linear')]},
        }},
    },
    'smithing_tongs': {
        # Jaw angles: each lever turns by half the opening about the rivet; positive opens.
        'open': {'length': 4, 'bones': {
            'lever_left': {'rotation': [(0, (0, 0, 0), 'linear'), (4, (0, 0, -9), 'easeOutQuad')]},
            'lever_right': {'rotation': [(0, (0, 0, 0), 'linear'), (4, (0, 0, 9), 'easeOutQuad')]},
        }},
        'grip': {'length': 3, 'bones': {
            'lever_left': {'rotation': [(0, (0, 0, -9), 'linear'), (2, (0, 0, 1.5), 'easeInQuad'), (3, (0, 0, 0), 'easeOutQuad')]},
            'lever_right': {'rotation': [(0, (0, 0, 9), 'linear'), (2, (0, 0, -1.5), 'easeInQuad'), (3, (0, 0, 0), 'easeOutQuad')]},
        }},
        'release': {'length': 3, 'bones': {
            'lever_left': {'rotation': [(0, (0, 0, 0), 'linear'), (3, (0, 0, -9), 'easeOutQuad')]},
            'lever_right': {'rotation': [(0, (0, 0, 0), 'linear'), (3, (0, 0, 9), 'easeOutQuad')]},
        }},
        # Carrying: a slight sway of the loaded jaws, never enough to suggest the piece is loose.
        'carry': {'length': 40, 'loop': True, 'bones': {
            'jaw_left': {'rotation': [(0, (0, 0, 0), 'linear'), (20, (0, 0, -0.8), 'easeInOutSine'), (40, (0, 0, 0), 'easeInOutSine')]},
            'jaw_right': {'rotation': [(0, (0, 0, 0), 'linear'), (20, (0, 0, 0.8), 'easeInOutSine'), (40, (0, 0, 0), 'easeInOutSine')]},
        }},
    },
    'smithing_hammer': {
        # The work rig's swing curve (the focused smith's own hammer at the anvil). The curve is the root's X rotation:
        # swing = degrees / 90, where 0 = held ready beside the work, 1 = head on the metal (contact) and negative = lifted
        # back; Z stays at the item diagonal. The rig aims and places the hammer at the real contact point itself. The
        # held item never plays these: a hammer has no moving parts of its own. Timing follows the 1.3.0 predicted
        # blow: wind-up 110 ms (2.2 ticks), downstroke 70 ms (contact at 3.6 ticks), rebound 160 ms; a heavy blow lifts
        # higher (-0.6). The pause at contact while the server answers is the rig's, between the two halves of the curve.
        'strike_light': {'length': 6.8, 'contact': 3.6, 'bones': {
            'root': {'rotation': [(0, (0, 0, -45), 'linear'), (2.2, (-36, 0, -45), 'easeInOutSine'),
                                  (3.6, (90, 0, -45), 'easeInOutSine'), (6.8, (0, 0, -45), 'easeInOutSine')]},
        }},
        'strike_heavy': {'length': 6.8, 'contact': 3.6, 'bones': {
            'root': {'rotation': [(0, (0, 0, -45), 'linear'), (2.2, (-54, 0, -45), 'easeInOutSine'),
                                  (3.6, (90, 0, -45), 'easeInOutSine'), (6.8, (0, 0, -45), 'easeInOutSine')]},
        }},
        # The Maker's Mark stamp: a short tap.
        'stamp': {'length': 6, 'contact': 3, 'bones': {
            'root': {'rotation': [(0, (0, 0, -45), 'linear'), (1.6, (-18, 0, -45), 'easeInOutSine'),
                                  (3, (90, 0, -45), 'easeInOutSine'), (6, (0, 0, -45), 'easeInOutSine')]},
        }},
    },
}
