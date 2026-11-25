"""Editable source of the smith's body clips (playerAnimator, Emotecraft JSON v3).

Every clip is authored for a right-armed action and mirrored by the game for a left-armed one; two-handed clips are
symmetric. Only the arms, the torso and (where noted) the head are keyed: the legs are never keyed, so walking and
ordinary movement stay with the game. Angles are degrees in Minecraft's model space:

* ``pitch``: 0 = arm hanging, -90 = arm straight forward, below -90 raised above the shoulder. Torso pitch > 0 leans
  forward (a bow from the neck).
* ``yaw``: positive turns an arm toward the model's right (inward for the left arm, outward for the right arm).
* ``roll``: positive moves the right arm outward (the left arm inward).

Station heights the poses are composed for (the smith standing on the station's floor, a step in front of it): anvil face
1.0, forge tray 0.64, bellows handle 0.44, forge rest 0.38, trough water about 0.4, grindstone rest 0.14 and wheel top
0.94 blocks. A bounded correction in the game turns the working arm toward the real contact point and raises or lowers
it for a station standing higher or lower; the clips never move the player.

Timing contract (``work/presentation/SmithClip.java``): ``length`` in ticks, ``contact`` = the tick the tool or hand
meets its target. The exporter and the GameTests check that both agree.
"""

# Poses: part -> {axis: degrees}. Missing parts stay with the game (vanilla) unless a clip keys them elsewhere.
READY_FORGE = {"rightArm": {"pitch": -47, "yaw": 8, "roll": 4}, "leftArm": {"pitch": -22, "yaw": -6, "roll": -6},
               "torso": {"pitch": 8}}
READY_ANVIL = {"rightArm": {"pitch": -72, "yaw": 2, "roll": 6}, "leftArm": {"pitch": -52, "yaw": 18, "roll": -4},
               "torso": {"pitch": 8}}
READY_TROUGH = {"rightArm": {"pitch": -40, "yaw": 6, "roll": 3}, "leftArm": {"pitch": -12, "yaw": 0, "roll": -5},
                "torso": {"pitch": 6}}
READY_GRINDSTONE = {"rightArm": {"pitch": -46, "yaw": -12, "roll": 2}, "leftArm": {"pitch": -46, "yaw": 12, "roll": -2},
                    "torso": {"pitch": 8}}
CARRY = {"rightArm": {"pitch": -34, "yaw": 4, "roll": 3}, "leftArm": {"pitch": -12, "yaw": 2, "roll": -4},
         "torso": {"pitch": 2}}
QUENCH_HOLD = {"rightArm": {"pitch": -30, "yaw": 4, "roll": 2}, "leftArm": {"pitch": -14, "yaw": 0, "roll": -5},
               "torso": {"pitch": 15}}
GRIND = {"rightArm": {"pitch": -58, "yaw": -16, "roll": 1}, "leftArm": {"pitch": -58, "yaw": 16, "roll": -1},
         "torso": {"pitch": 12}}


def pose(base, **changes):
    """A copy of a pose with some axes changed: pose(READY_ANVIL, rightArm={"pitch": -125})."""
    out = {part: dict(axes) for part, axes in base.items()}
    for part, axes in changes.items():
        out.setdefault(part, {}).update(axes)
    return out


# Clips: name -> (length, contact, loop, keyframes [(tick, pose, easing arriving at it)]).
CLIPS = {
    # Standing ready: one held pose with a one-degree breath, never a dramatic sway.
    "ready_forge": (40, 0, True, [(0, READY_FORGE, "linear"), (20, pose(READY_FORGE, torso={"pitch": 9}), "easeInOutSine"),
                                  (40, READY_FORGE, "easeInOutSine")]),
    "ready_anvil": (40, 0, True, [(0, READY_ANVIL, "linear"), (20, pose(READY_ANVIL, torso={"pitch": 9}), "easeInOutSine"),
                                  (40, READY_ANVIL, "easeInOutSine")]),
    "ready_trough": (40, 0, True, [(0, READY_TROUGH, "linear"), (20, pose(READY_TROUGH, torso={"pitch": 7}), "easeInOutSine"),
                                   (40, READY_TROUGH, "easeInOutSine")]),
    "ready_grindstone": (40, 0, True, [(0, READY_GRINDSTONE, "linear"),
                                       (20, pose(READY_GRINDSTONE, torso={"pitch": 9}), "easeInOutSine"),
                                       (40, READY_GRINDSTONE, "easeInOutSine")]),
    # Carrying hot metal: a steady forward grip; the legs stay free to walk.
    "carry": (40, 0, True, [(0, CARRY, "linear"), (20, pose(CARRY, rightArm={"pitch": -35}), "easeInOutSine"),
                            (40, CARRY, "easeInOutSine")]),
    # The bellows: the hand finds the handle, presses it to the bottom of the stroke (contact = the board's bottom at
    # half the 12-tick stroke) and lets it rise.
    "bellows_pump": (12, 6, False, [
        (0, READY_FORGE, "linear"),
        (2, pose(READY_FORGE, rightArm={"pitch": -62, "yaw": 22, "roll": 10}), "easeOutQuad"),
        (6, pose(READY_FORGE, rightArm={"pitch": -28, "yaw": 20, "roll": 10}, torso={"pitch": 13}), "easeInQuad"),
        (9, pose(READY_FORGE, rightArm={"pitch": -50, "yaw": 18, "roll": 8}, torso={"pitch": 10}), "easeOutQuad"),
        (12, READY_FORGE, "easeInOutSine")]),
    # Turning the billet along the tray with the tongs.
    "turn_billet": (8, 4, False, [
        (0, READY_FORGE, "linear"),
        (2, pose(READY_FORGE, rightArm={"pitch": -56, "yaw": 2}), "easeOutQuad"),
        (4, pose(READY_FORGE, rightArm={"pitch": -54, "yaw": 16, "roll": 8}), "easeInOutQuad"),
        (8, READY_FORGE, "easeInOutSine")]),
    # Drawing the billet: reach, grip, lift out toward the carry.
    "draw": (10, 4, False, [
        (0, READY_FORGE, "linear"),
        (2, pose(READY_FORGE, rightArm={"pitch": -58, "yaw": 6}, torso={"pitch": 12}), "easeOutQuad"),
        (4, pose(READY_FORGE, rightArm={"pitch": -55, "yaw": 6, "roll": 2}, torso={"pitch": 12}), "easeInQuad"),
        (7, pose(CARRY, rightArm={"pitch": -42}, torso={"pitch": 4}), "easeOutQuad"),
        (10, CARRY, "easeInOutSine")]),
    # Laying the piece on the anvil face, and taking it back up.
    "place": (9, 5, False, [
        (0, CARRY, "linear"),
        (3, pose(CARRY, rightArm={"pitch": -62, "yaw": 6}, torso={"pitch": 9}), "easeOutQuad"),
        (5, pose(CARRY, rightArm={"pitch": -56, "yaw": 6}, torso={"pitch": 10}), "easeInQuad"),
        (9, pose(READY_ANVIL, rightArm={"pitch": -52, "yaw": 14}), "easeInOutSine")]),
    "take": (9, 4, False, [
        (0, pose(READY_ANVIL, rightArm={"pitch": -52, "yaw": 14}), "linear"),
        (2, pose(READY_ANVIL, rightArm={"pitch": -62, "yaw": 8}, torso={"pitch": 10}), "easeOutQuad"),
        (4, pose(READY_ANVIL, rightArm={"pitch": -58, "yaw": 8}, torso={"pitch": 10}), "easeInQuad"),
        (9, CARRY, "easeInOutSine")]),
    # Low holders (the forge's reheat rest, the grindstone's rest): a bow from the waist, never a crouch.
    "place_low": (10, 6, False, [
        (0, CARRY, "linear"),
        (3, pose(CARRY, rightArm={"pitch": -48, "yaw": 4}, torso={"pitch": 18}), "easeOutQuad"),
        (6, pose(CARRY, rightArm={"pitch": -36, "yaw": 4}, leftArm={"pitch": -18}, torso={"pitch": 26}), "easeInQuad"),
        (10, pose(READY_FORGE, torso={"pitch": 10}), "easeInOutSine")]),
    "take_low": (10, 5, False, [
        (0, pose(READY_FORGE, torso={"pitch": 10}), "linear"),
        (3, pose(READY_FORGE, rightArm={"pitch": -44}, torso={"pitch": 22}), "easeOutQuad"),
        (5, pose(READY_FORGE, rightArm={"pitch": -36}, torso={"pitch": 26}), "easeInQuad"),
        (10, CARRY, "easeInOutSine")]),
    # Hammer blows: anticipation, a fast downstroke that lands on the contact frame, a short rebound. A light blow fits in
    # the fastest hammer's 9-tick recovery; a heavy one has a bigger lift and lean, within its longer recovery.
    "strike_light": (9, 4, False, [
        (0, READY_ANVIL, "linear"),
        (2, pose(READY_ANVIL, rightArm={"pitch": -128, "roll": 9}, torso={"pitch": 4}), "easeOutQuad"),
        (4, pose(READY_ANVIL, rightArm={"pitch": -40, "roll": 5}, torso={"pitch": 12}), "easeInQuad"),
        (5, pose(READY_ANVIL, rightArm={"pitch": -45, "roll": 5}, torso={"pitch": 11}), "easeOutQuad"),
        (9, READY_ANVIL, "easeInOutSine")]),
    "strike_heavy": (12, 6, False, [
        (0, READY_ANVIL, "linear"),
        (3, pose(READY_ANVIL, rightArm={"pitch": -152, "roll": 12}, leftArm={"pitch": -48}, torso={"pitch": -4}),
         "easeOutQuad"),
        (6, pose(READY_ANVIL, rightArm={"pitch": -34, "roll": 4}, leftArm={"pitch": -54}, torso={"pitch": 17}), "easeInCubic"),
        (7, pose(READY_ANVIL, rightArm={"pitch": -40, "roll": 4}, torso={"pitch": 15}), "easeOutQuad"),
        (12, READY_ANVIL, "easeInOutSine")]),
    # Turning the piece over with the tongs: grip, a forearm roll that follows the face change, release.
    "flip": (8, 4, False, [
        (0, pose(READY_ANVIL, rightArm={"pitch": -55, "yaw": 12}), "linear"),
        (2, pose(READY_ANVIL, rightArm={"pitch": -61, "yaw": 10, "roll": 0}), "easeOutQuad"),
        (4, pose(READY_ANVIL, rightArm={"pitch": -58, "yaw": 10, "roll": 34}), "easeInOutQuad"),
        (8, pose(READY_ANVIL, rightArm={"pitch": -55, "yaw": 12}), "easeInOutSine")]),
    # The trough: lower through the waterline (contact = the boundary at 10 ticks), hold, lift clear.
    "quench_lower": (10, 10, False, [
        (0, CARRY, "linear"),
        (4, pose(CARRY, rightArm={"pitch": -46, "yaw": 4}, torso={"pitch": 8}), "easeOutQuad"),
        (10, QUENCH_HOLD, "easeInOutQuad")]),
    "quench_hold": (40, 0, True, [(0, QUENCH_HOLD, "linear"),
                                  (20, pose(QUENCH_HOLD, rightArm={"pitch": -31}, torso={"pitch": 16}), "easeInOutSine"),
                                  (40, QUENCH_HOLD, "easeInOutSine")]),
    "quench_lift": (8, 2, False, [
        (0, QUENCH_HOLD, "linear"),
        (2, pose(QUENCH_HOLD, rightArm={"pitch": -40}, torso={"pitch": 11}), "easeInQuad"),
        (8, CARRY, "easeOutQuad")]),
    # Fitting a component: the free hand reaches the socket and seats it with a twist; the tongs hand steadies the piece.
    "fit": (10, 6, False, [
        (0, pose(READY_ANVIL, rightArm={"pitch": -48, "yaw": 10}), "linear"),
        (3, pose(READY_ANVIL, rightArm={"pitch": -63, "yaw": 6}, torso={"pitch": 11}), "easeOutQuad"),
        (6, pose(READY_ANVIL, rightArm={"pitch": -59, "yaw": 6, "roll": -16}, torso={"pitch": 11}), "easeInOutQuad"),
        (8, pose(READY_ANVIL, rightArm={"pitch": -60, "yaw": 6, "roll": -4}), "easeOutQuad"),
        (10, pose(READY_ANVIL, rightArm={"pitch": -48, "yaw": 10}), "easeInOutSine")]),
    # The grindstone: both hands bring the edge to the wheel, hold it there, and withdraw at once when stopped.
    "grind_enter": (5, 5, False, [(0, READY_GRINDSTONE, "linear"), (5, GRIND, "easeOutQuad")]),
    "grind_loop": (20, 0, True, [(0, GRIND, "linear"),
                                 (10, pose(GRIND, rightArm={"pitch": -60, "yaw": -13}, leftArm={"pitch": -60, "yaw": 19}),
                                  "easeInOutSine"),
                                 (20, GRIND, "easeInOutSine")]),
    "grind_exit": (5, 0, False, [(0, GRIND, "linear"), (5, pose(READY_GRINDSTONE, torso={"pitch": 4}), "easeOutQuad")]),
    # The Maker's Mark: one brief stamp after the inscription is accepted.
    "stamp": (8, 4, False, [
        (0, pose(READY_ANVIL, rightArm={"pitch": -62}), "linear"),
        (2, pose(READY_ANVIL, rightArm={"pitch": -88, "roll": 7}), "easeOutQuad"),
        (4, pose(READY_ANVIL, rightArm={"pitch": -50, "roll": 5}, torso={"pitch": 10}), "easeInQuad"),
        (8, pose(READY_ANVIL, rightArm={"pitch": -62}), "easeInOutSine")]),
    # Taking the finished item: reach, grasp, bring it in.
    "collect": (8, 4, False, [
        (0, pose(READY_ANVIL, rightArm={"pitch": -46, "yaw": 6}), "linear"),
        (3, pose(READY_ANVIL, rightArm={"pitch": -63, "yaw": 6}, torso={"pitch": 11}), "easeOutQuad"),
        (4, pose(READY_ANVIL, rightArm={"pitch": -61, "yaw": 6}, torso={"pitch": 11}), "easeInQuad"),
        (8, pose(CARRY, rightArm={"pitch": -22}), "easeOutQuad")]),
    # A refused blow: the predicted swing retracts to the ready height, no success follow-through.
    "refuse": (5, 0, False, [(0, pose(READY_ANVIL, rightArm={"pitch": -46}), "linear"), (5, READY_ANVIL, "easeOutQuad")]),
    # Committing at the tray, cancelling, and deliberately recycling a piece over the basin.
    "commit": (8, 4, False, [
        (0, READY_FORGE, "linear"),
        (3, pose(READY_FORGE, rightArm={"pitch": -58, "yaw": 4}, torso={"pitch": 11}), "easeOutQuad"),
        (4, pose(READY_FORGE, rightArm={"pitch": -55, "yaw": 4}, torso={"pitch": 11}), "easeInQuad"),
        (8, READY_FORGE, "easeInOutSine")]),
    "cancel": (6, 0, False, [(0, READY_FORGE, "linear"), (3, pose(READY_FORGE, rightArm={"pitch": -24}), "easeOutQuad"),
                             (6, pose(READY_FORGE, rightArm={"pitch": -18}, torso={"pitch": 4}), "easeInOutSine")]),
    "recycle": (10, 6, False, [
        (0, CARRY, "linear"),
        (4, pose(CARRY, rightArm={"pitch": -72, "yaw": 2}, torso={"pitch": 6}), "easeOutQuad"),
        (6, pose(CARRY, rightArm={"pitch": -66, "yaw": 2, "roll": 30}, torso={"pitch": 9}), "easeInOutQuad"),
        (10, pose(READY_FORGE, rightArm={"pitch": -40}), "easeInOutSine")]),
}

# Reduced motion keeps every semantic position (raised, lowered, gripping, empty) but halves each movement away from the
# clip's first pose, removes anticipation overshoot beyond it, and holds loops still.
REDUCED_SCALE = 0.5
