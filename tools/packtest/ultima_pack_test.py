#!/usr/bin/env python3
"""Full-modpack acceptance test for Immersive Smithing against the Ultima CurseForge instance.

Launches an isolated copy of the pack offline, using the launcher's installed libraries (same approach as
UltimaKingdoms/tools/client-test/production_client.py). The real instance is never modified: jars are hardlinked
read-only, everything else is copied into build/packtest/<label>/.

While the client runs, the game window's real on-screen pixels are captured with grim (Hyprland), so a window that
stops presenting (for example stuck on Forge's early loading screen) is detected even when the log shows the game
reaching the title screen. The immersive_smithing_packtest agent (build/libs/*-packtest.jar) then creates a flat world,
checks the smithing data, takes framebuffer screenshots and quits.

Required dependencies the pack lacks, or has only in an older release than the pinned one (Patchouli, GeckoLib),
come into the copy as the pinned production jars Gradle downloaded (versions from gradle.properties), so the copy can load
the mod; the summary names what was replaced. Ponder and playerAnimator are optional and never added: the run uses whatever
the pack has. The real instance is never changed. --extra-mods adds more jars (for example Create, to bring Ponder and play
the demonstrations); --leave-out leaves pack jars out of the copy, for a pack that does not load as it stands.

A run in which one of the pack's own mods fails to construct (Ultima's Epic Knights Addon now and then loses a race for its
config) says nothing about this mod: it is run again in a fresh copy, <label>-retry<n>, up to --retries times (default 2).

Usage:
  python3 tools/packtest/ultima_pack_test.py [--label NAME] [--without-mod] [--mod-jar PATH]
         [--early-window-control true|false] [--no-world] [--expect spartan,shields,upgrades] [--timeout 900]
         [--extra-mods PATH...] [--leave-out NAME...] [--retries 2]
Exit code 0 = PASS.
"""
import argparse
import hashlib
import itertools
import json
import os
import pathlib
import re
import shutil
import subprocess
import sys
import time
import tomllib
import uuid
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[2]
INSTALL = pathlib.Path('/home/otectus/Documents/curseforge/minecraft/Install')
PACK = pathlib.Path('/home/otectus/Documents/curseforge/minecraft/Instances/Ultima')
FORGE_VERSION = 'forge-47.4.23'
HEAP = '10624M'  # the instance's allocatedMemory
COPY_SKIP = {'mods', 'saves', 'logs', 'crash-reports', 'screenshots', 'downloads', 'modernfix', 'quickskin_cache'}
MOJANG_RED = (239, 50, 61)
# Installed builds of this mod are left out of the copy; otes- names are builds from before the rename.
OWN_JAR_PREFIXES = ('immersive-smithing', 'immersive_smithing', 'otes-smithing', 'otes_smithing')
GRADLE_FILES = pathlib.Path.home() / '.gradle' / 'caches' / 'modules-2' / 'files-2.1'


def gradle_property(name):
    for line in (ROOT / 'gradle.properties').read_text().splitlines():
        if line.startswith(name + '='):
            return line.split('=', 1)[1].strip()
    raise SystemExit(f'gradle.properties has no {name}')


# The mod's required dependencies: (mod id, name fragments that identify a jar already in a pack, Gradle cache path, file name,
# gradle.properties keys of the path's {v} and of the version). A pack without one, or with an older release, gets the pinned
# production jar Gradle downloaded.
REQUIRED = [
    ('patchouli', ('patchouli',), 'vazkii.patchouli/Patchouli/{v}', 'Patchouli-{v}.jar', 'patchouli_version', 'patchouli_version'),
    ('geckolib', ('geckolib',), 'software.bernie.geckolib/geckolib-forge-1.20.1/{v}', 'geckolib-forge-1.20.1-{v}.jar', 'geckolib_version',
     'geckolib_version'),
]


def mod_version(jar, mod_id):
    """The version a jar gives the mod (mods.toml, or the manifest it points to), or None for another mod's jar."""
    try:
        with zipfile.ZipFile(jar) as archive:
            mods = tomllib.loads(archive.read('META-INF/mods.toml').decode('utf-8')).get('mods', [])
            version = next((mod.get('version') for mod in mods if mod.get('modId') == mod_id), None)
            if version == '${file.jarVersion}':
                manifest = archive.read('META-INF/MANIFEST.MF').decode('utf-8')
                version = next((line.split(':', 1)[1].strip() for line in manifest.splitlines()
                                if line.startswith('Implementation-Version:')), None)
            return version
    except (KeyError, ValueError, zipfile.BadZipFile):
        return None


def older(version, pinned):
    """Whether a release comes before the pinned one, part by part (1.0.0-beta.9 before 1.0.0-beta.19.3 before 1.0.0)."""
    def rank(part):
        # A word is a pre-release, before the release without it; a number comes after it.
        return (1, 0) if part is None else (2, int(part)) if part.isdigit() else (0, part)
    for a, b in itertools.zip_longest(re.split(r'[.+-]', version), re.split(r'[.+-]', pinned)):
        if rank(a) != rank(b):
            return rank(a) < rank(b)
    return False


def required_jars():
    """(pack jars the test copy leaves out, pinned production jars it gets instead)."""
    pack = [jar for jar in sorted((PACK / 'mods').iterdir()) if jar.name.endswith('.jar')]
    left_out, added = [], []
    for mod_id, fragments, folder, name, prop, version_prop in REQUIRED:
        have = [(jar, mod_version(jar, mod_id)) for jar in pack if any(f in jar.name.lower() for f in fragments)]
        have = [(jar, version) for jar, version in have if version]
        if have and not any(older(version, gradle_property(version_prop)) for _, version in have):
            continue
        version = gradle_property(prop)
        found = sorted((GRADLE_FILES / folder.format(v=version)).glob('*/' + name.format(v=version)))
        if not found:
            raise SystemExit(f'{name.format(v=version)} is required but neither the pack nor the Gradle cache has it; build first')
        left_out += [jar.name for jar, _ in have]
        added.append(found[0])
    return left_out, added


def allowed(rules):
    answer = not rules
    for rule in rules or []:
        os_rule = rule.get('os', {})
        matches = (os_rule.get('name', 'linux') == 'linux' and os_rule.get('arch', 'amd64') in ('amd64', 'x86_64')
                   and not rule.get('features'))
        if matches:
            answer = rule['action'] == 'allow'
    return answer


def build_instance(work, mod_jar, agent_jar, early_window_control, left_out):
    (work / 'mods').mkdir(parents=True)
    linked = 0
    for jar in sorted((PACK / 'mods').iterdir()):
        if not jar.name.endswith('.jar') or jar.name.startswith(OWN_JAR_PREFIXES) or jar.name in left_out:
            continue
        target = work / 'mods' / jar.name
        try:
            os.link(jar, target)
        except OSError:
            shutil.copy2(jar, target)
        linked += 1
    for extra in [mod_jar, agent_jar]:
        if extra:
            shutil.copy2(extra, work / 'mods' / extra.name)
    for entry in PACK.iterdir():
        if entry.name in COPY_SKIP or entry.name.startswith('mods-backup') or entry.name == 'minecraftinstance.json':
            continue
        if entry.is_dir():
            shutil.copytree(entry, work / entry.name, symlinks=True)
        else:
            shutil.copy2(entry, work / entry.name)
    options = work / 'options.txt'
    if options.exists():
        lines = options.read_text().splitlines()
        overrides = {'fullscreen': 'false', 'pauseOnLostFocus': 'false', 'soundCategory_master': '0.0',
                     'onboardAccessibility': 'false', 'skipMultiplayerWarning': 'true', 'joinedFirstServer': 'true'}
        seen = set()
        for i, line in enumerate(lines):
            key = line.split(':', 1)[0]
            if key in overrides:
                lines[i] = f'{key}:{overrides[key]}'
                seen.add(key)
        lines += [f'{k}:{v}' for k, v in overrides.items() if k not in seen]
        options.write_text('\n'.join(lines) + '\n')
    fml = work / 'config' / 'fml.toml'
    if early_window_control is not None and fml.exists():
        text = re.sub(r'earlyWindowControl\s*=\s*\w+', f'earlyWindowControl = {early_window_control}', fml.read_text())
        fml.write_text(text)
    # MCA's first-join destiny flow can teleport the player away from the stations the agent stages; the copy skips
    # it. (Origins' choice is made by the agent, as a player would.) Unlink first so a linked file is never written.
    mca = work / 'config' / 'mca.json'
    if mca.exists():
        text = re.sub(r'"launchIntoDestiny"\s*:\s*true', '"launchIntoDestiny": false', mca.read_text())
        mca.unlink()
        mca.write_text(text)
    return linked


def launch_command(work, props):
    vanilla = json.loads((INSTALL / 'versions/1.20.1/1.20.1.json').read_text())
    forge = json.loads((INSTALL / f'versions/{FORGE_VERSION}/{FORGE_VERSION}.json').read_text())
    libraries = {}
    for lib in vanilla['libraries'] + forge['libraries']:
        if allowed(lib.get('rules')):
            parts = lib['name'].split(':')
            libraries[':'.join(parts[:2]) + (':' + parts[3] if len(parts) > 3 else '')] = lib
    cp = []
    for lib in libraries.values():
        artifact = lib.get('downloads', {}).get('artifact')
        if artifact:
            path = INSTALL / 'libraries' / artifact['path']
            if not path.exists():
                raise SystemExit(f'Missing library {path}')
            cp.append(str(path))
    cp.append(str(INSTALL / 'versions/1.20.1/1.20.1.jar'))
    (work / 'natives').mkdir(exist_ok=True)
    values = {'auth_player_name': 'PackTest', 'version_name': FORGE_VERSION, 'game_directory': str(work),
              'assets_root': str(INSTALL / 'assets'), 'assets_index_name': vanilla['assetIndex']['id'],
              'auth_uuid': uuid.uuid3(uuid.NAMESPACE_DNS, 'OfflinePlayer:PackTest').hex, 'auth_access_token': '0',
              'clientid': '', 'auth_xuid': '', 'user_type': 'legacy', 'version_type': 'release',
              'natives_directory': str(work / 'natives'), 'launcher_name': 'ImmersiveSmithingPackTest', 'launcher_version': '1',
              'classpath': ':'.join(cp), 'classpath_separator': ':', 'library_directory': str(INSTALL / 'libraries')}

    def expand(args):
        result = []
        for arg in args:
            if isinstance(arg, dict):
                if not allowed(arg.get('rules')):
                    continue
                arg = arg['value']
            for value in arg if isinstance(arg, list) else [arg]:
                expanded = re.sub(r'\$\{([^}]+)\}', lambda m: values[m[1]], value)
                if expanded.startswith('-DignoreList='):
                    expanded += ',1.20.1.jar'
                result.append(expanded)
        return result

    jvm = [f'-Xmx{HEAP}', '-Xms256M'] + [f'-D{k}={v}' for k, v in props.items()]
    return (['java'] + jvm + expand(vanilla['arguments']['jvm'] + forge['arguments']['jvm']) + [forge['mainClass']]
            + expand(vanilla['arguments']['game'] + forge['arguments']['game']) + ['--width', '1280', '--height', '800'])


def hypr(*args):
    try:
        return json.loads(subprocess.run(['hyprctl', '-j', *args], capture_output=True, text=True, timeout=5).stdout)
    except Exception:
        return None


def capture(pid, path):
    """Grab the window's on-screen pixels. Returns None when the window is not visible on the active workspace."""
    clients = hypr('clients') or []
    active = (hypr('activeworkspace') or {}).get('id')
    for c in clients:
        if c.get('pid') == pid and c.get('mapped') and not c.get('hidden') and c.get('workspace', {}).get('id') == active:
            (x, y), (w, h) = c['at'], c['size']
            if w < 50 or h < 50:
                return None
            if subprocess.run(['grim', '-g', f'{x},{y} {w}x{h}', str(path)], capture_output=True, timeout=10).returncode == 0:
                return path
    return None


def analyse(path):
    from PIL import Image
    image = Image.open(path).convert('RGB').resize((96, 54))
    raw = image.tobytes()
    pixels = [raw[i:i + 3] for i in range(0, len(raw), 3)]
    red = sum(1 for p in pixels if all(abs(p[i] - MOJANG_RED[i]) < 30 for i in range(3))) / len(pixels)
    digest = hashlib.md5(image.convert('L').resize((24, 14)).tobytes()).hexdigest()
    return red, digest


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--label', default=time.strftime('%Y%m%d-%H%M%S'))
    parser.add_argument('--mod-jar', type=pathlib.Path)
    parser.add_argument('--without-mod', action='store_true')
    parser.add_argument('--early-window-control', choices=['true', 'false'])
    parser.add_argument('--no-world', action='store_true')
    parser.add_argument('--expect', default='')
    parser.add_argument('--extra-mods', type=pathlib.Path, nargs='*', default=[],
                        help='original production jars added only to the isolated test copy (e.g. pinned Epic Knights)')
    parser.add_argument('--leave-out', nargs='*', default=[], metavar='NAME',
                        help='file names of pack jars the test copy goes without (mods that keep the pack itself from loading)')
    parser.add_argument('--timeout', type=int, default=900)
    parser.add_argument('--observe-after-title', type=int, default=30,
                        help='seconds to keep watching after the title screen when no agent runs')
    parser.add_argument('--retries', type=int, default=2,
                        help='fresh runs after one in which a pack mod (not this one) failed to construct')
    args = parser.parse_args()
    for extra in args.extra_mods:
        if not extra.is_file() or extra.suffix != '.jar':
            parser.error(f'Extra mod is not a jar: {extra}')
    for name in args.leave_out:
        if not (PACK / 'mods' / name).is_file():
            parser.error(f'The pack has no jar of this name: {name}')
    for n in range(args.retries + 1):
        label = args.label if n == 0 else f'{args.label}-retry{n}'
        passed, work = attempt(args, label)
        failed = pack_mod_failed(work)
        if passed or failed is None or n == args.retries:
            break
        print(f'[packtest] the pack\'s {failed} failed to construct, not this mod: running again in a fresh copy', flush=True)
    sys.exit(0 if passed else 1)


def pack_mod_failed(work):
    """The id of a mod other than this one (or its test agent) that failed to construct in the run, or None."""
    log = work / 'client.log'
    text = log.read_text(errors='replace') if log.is_file() else ''
    for mod_id in re.findall(r'Failed to create mod instance\. ModID: ([a-z0-9_.-]+)', text):
        if not mod_id.startswith('immersive_smithing'):
            return mod_id
    return None


def attempt(args, label):
    """One run of the pack in a fresh copy, build/packtest/<label>/: (whether it passed, the copy)."""
    libs = ROOT / 'build' / 'libs'
    mod_jar = agent_jar = None
    if not args.without_mod:
        mod_jar = args.mod_jar or max((p for p in libs.glob('immersive-smithing-*.jar') if not p.stem.endswith(('-packtest', '-slim'))),
                                      key=lambda p: p.stat().st_mtime)
        agent_jar = max(libs.glob('immersive-smithing-*-packtest.jar'), key=lambda p: p.stat().st_mtime)
    work = ROOT / 'build' / 'packtest' / label
    if work.exists():
        raise SystemExit(f'Refusing to reuse {work}')
    work.mkdir(parents=True)
    replaced, pinned = required_jars() if mod_jar else ([], [])
    linked = build_instance(work, mod_jar, agent_jar, args.early_window_control, [*replaced, *args.leave_out])
    given = {extra.name.lower() for extra in args.extra_mods}
    extras = [*args.extra_mods, *(jar for jar in pinned if jar.name.lower() not in given)]
    for extra in extras:
        destination = work / 'mods' / extra.name
        if destination.exists():
            raise SystemExit(f'Extra jar duplicates a pack filename: {extra.name}')
        shutil.copy2(extra, destination)
    props = {}
    if agent_jar:
        props = {'immersive_smithing.packtest.output': str(work), 'immersive_smithing.packtest.world': str(not args.no_world).lower(),
                 'immersive_smithing.packtest.expect': args.expect}
    cmd = launch_command(work, props)
    artifacts = {p.name: hashlib.sha256(p.read_bytes()).hexdigest() for p in [mod_jar, agent_jar, *extras] if p}
    (work / 'launch.json').write_text(json.dumps({'command': cmd, 'artifacts': artifacts, 'pack_jars': linked,
                                                  'pack_jars_replaced': replaced, 'pack_jars_left_out': args.leave_out,
                                                  'early_window_control': args.early_window_control}, indent=2))
    print(f'[packtest] {work.name}: {linked} pack jars, mod={mod_jar.name if mod_jar else "none"}, '
          f'earlyWindowControl={args.early_window_control or "pack default"}'
          + (f', replaced by the pinned release: {", ".join(replaced)}' if replaced else '')
          + (f', left out: {", ".join(args.leave_out)}' if args.leave_out else ''), flush=True)

    captures = work / 'captures'
    captures.mkdir()
    log_path = work / 'client.log'
    start = time.time()
    title_at = None
    frames = []  # (seconds, red fraction, digest, file)
    with log_path.open('w') as log:
        proc = subprocess.Popen(cmd, cwd=work, stdout=log, stderr=subprocess.STDOUT)
        next_capture = 0.0
        while proc.poll() is None:
            now = time.time() - start
            if now > args.timeout:
                proc.terminate()
                try:
                    proc.wait(20)
                except subprocess.TimeoutExpired:
                    proc.kill()
                break
            # FancyMenu logs startup timing in Ultima; the test agent observes the actual
            # TitleScreen in minimal profiles where FancyMenu is absent.
            startup_log = log_path.read_text(errors='replace') if title_at is None else ''
            if title_at is None and ('seconds to start' in startup_log
                                     or 'PACKTEST title screen reached after ' in startup_log):
                title_at = now
                print(f'[packtest] title screen logged at {now:.0f}s', flush=True)
            if now >= next_capture:
                next_capture = now + 5
                shot = capture(proc.pid, captures / f'{int(now):04d}.png')
                if shot:
                    red, digest = analyse(shot)
                    frames.append((round(now, 1), round(red, 3), digest, shot.name))
            if agent_jar is None and title_at is not None and now - title_at > args.observe_after_title:
                proc.terminate()
                try:
                    proc.wait(20)
                except subprocess.TimeoutExpired:
                    proc.kill()
                break
            time.sleep(1)
    elapsed = time.time() - start

    # Verdicts.
    text = log_path.read_text(errors='replace')
    after_title = [f for f in frames if title_at is not None and f[0] >= title_at + 20]
    if title_at is None:
        freeze = 'NO_TITLE'
    elif len(after_title) < 3:
        freeze = 'UNOBSERVED'
    elif all(f[1] > 0.5 for f in after_title):
        freeze = 'FROZEN'
    else:
        freeze = 'OK'
    handoff_error = 'trouble handing off the window' in text or 'ERROR DISPLAY' in text
    if handoff_error:
        freeze = 'EARLY_DISPLAY_HANDOFF_FAILED'
    own_frames = sorted(set(own_traces(text)))
    crashes = sorted(p.name for p in (work / 'crash-reports').glob('*.txt')) if (work / 'crash-reports').is_dir() else []
    own_errors = [line for line in text.splitlines()
                  if ('/ERROR]' in line or '/FATAL]' in line) and ('immersive_smithing' in line or 'immersivesmithing' in line)]
    result = None
    if (work / 'packtest-result.json').exists():
        result = json.loads((work / 'packtest-result.json').read_text())
    passed = (freeze in ('OK', 'UNOBSERVED') and title_at is not None and not own_frames and not own_errors and not crashes
              and (agent_jar is None or args.no_world or (result is not None and result.get('pass'))))
    summary = {'pass': passed, 'freeze': freeze, 'title_seconds': title_at, 'elapsed_seconds': round(elapsed),
               'exit_code': proc.returncode, 'pack_jars_replaced': replaced, 'pack_jars_left_out': args.leave_out,
               'agent_result': result, 'own_stack_frames': own_frames[:20],
               'own_error_lines': own_errors[:20], 'crash_reports': crashes, 'frames': frames}
    (work / 'summary.json').write_text(json.dumps(summary, indent=2))
    print(f'[packtest] {"PASS" if passed else "FAIL"}: freeze={freeze}, title={title_at and round(title_at)}s, '
          f'agent={result and result.get("pass")}, own stack traces={len(own_frames)}, own errors={len(own_errors)}, '
          f'crash reports={len(crashes)}')
    print(f'[packtest] evidence: {work}/summary.json, {work}/client.log, {captures}/')
    return passed, work


# Frames from these packages never decide who threw: the first frame outside them names the responsible mod.
PLATFORM_PACKAGES = ('java.', 'javax.', 'jdk.', 'sun.', 'net.minecraft.', 'com.mojang.', 'net.minecraftforge.',
                     'cpw.mods.', 'org.spongepowered.', 'com.llamalad7.', 'com.google.', 'it.unimi.', 'io.netty.',
                     'org.apache.', 'org.lwjgl.')


def own_traces(text):
    """Innermost non-platform frame of every stack trace (and each Caused by) that belongs to Immersive Smithing.

    Our frames deeper in a stack do not count: the pack-test agent creating a world is on the stack whenever
    another mod's reload listener logs an exception, and that exception is not ours."""
    found, current, resource_owner = [], [], None
    for line in text.splitlines() + ['']:
        stripped = line.strip()
        if stripped.startswith('at '):
            current.append(stripped)
            continue
        if current:
            first = next((f for f in current if not f[3:].startswith(PLATFORM_PACKAGES)), None)
            # Vanilla parsing of an upstream JSON can have only platform frames before
            # our test driver's createWorld call. The resource ID in RecipeManager's
            # error establishes ownership; a deeper test launcher is not the cause.
            upstream_parse = (resource_owner is not None and resource_owner != 'immersive_smithing'
                              and first is not None and first[3:].startswith('com.otectus.immersivesmithing.packtest.'))
            if first and first[3:].startswith('com.otectus.immersivesmithing') and not upstream_parse:
                found.append(first)
            current = []
        if line.startswith('['):
            resource = re.search(r'\[minecraft/RecipeManager\]: Parsing error loading recipe ([a-z0-9_.-]+):', line)
            resource_owner = resource[1] if resource else None
    return found


if __name__ == '__main__':
    main()
