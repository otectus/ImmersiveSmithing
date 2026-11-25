#!/usr/bin/env python3
"""Run two real Forge clients against a disposable local server and verify remote tool swings and that an anvil
workpiece taken with tongs disappears on both clients.

--extra-mods puts more (production, not dev-deobfuscated) mod jars into the server and both clients, and --expect
passes the pack-test expectations to the clients, which then also compare their synced recipes with the server's:
  --extra-mods <epic-fight.jar> <epic-knights.jar> --expect epicfight,epicknights
Required dependencies are added from the pinned production jars Gradle downloaded (versions from gradle.properties)
unless --extra-mods already names one: the server gets only those required on both sides (Diegesis, Patchouli,
GeckoLib), as a real dedicated server would, and the clients also get the client-only playerAnimator. Ponder and Flywheel
come inside the mod's own jar (JarJar), on both sides.

--server-only boots just that dedicated server with nothing but the mod and its both-sides dependencies (no test agent),
waits for it to finish starting, stops it and checks the log for client-only class loading: the minimal-server check.
"""
import argparse
import hashlib
import json
import os
import pathlib
import re
import shutil
import socket
import subprocess
import time
import uuid

ROOT = pathlib.Path(__file__).resolve().parents[2]
INSTALL = pathlib.Path('/home/otectus/Documents/curseforge/minecraft/Install')
FORGE_VERSION = 'forge-47.4.23'
DEFAULT_XVFB = pathlib.Path('/tmp/jewelcraft-xvfb/usr/bin/Xvfb')
GRADLE_FILES = pathlib.Path.home() / '.gradle' / 'caches' / 'modules-2' / 'files-2.1'


# The mod's required dependencies: (name fragments, Gradle cache folder, file name, gradle.properties key, side). The
# server gets the "both" ones only, as a real dedicated server would; the clients get every one.
REQUIRED = [
    (('diegesis',), 'maven.modrinth/diegesis-api/{v}', 'diegesis-api-{v}.jar', 'diegesis_modrinth_id', 'both'),
    (('patchouli',), 'vazkii.patchouli/Patchouli/{v}', 'Patchouli-{v}.jar', 'patchouli_version', 'both'),
    (('geckolib',), 'software.bernie.geckolib/geckolib-forge-1.20.1/{v}', 'geckolib-forge-1.20.1-{v}.jar', 'geckolib_version', 'both'),
    (('player-animation-lib', 'playeranimator'), 'dev.kosmx.player-anim/player-animation-lib-forge/{v}',
     'player-animation-lib-forge-{v}.jar', 'playeranimator_version', 'client'),
]


def gradle_property(name):
    for line in (ROOT / 'gradle.properties').read_text().splitlines():
        if line.startswith(name + '='):
            return line.split('=', 1)[1].strip()
    raise SystemExit(f'gradle.properties has no {name}')


def required_jars(extra_mods):
    """The required dependencies not among the extra jars, as the pinned production jars Gradle downloaded:
    (both sides, clients only)."""
    given = [jar.name.lower() for jar in extra_mods]
    both, client = [], []
    for fragments, folder, name, prop, side in REQUIRED:
        if any(f in jar for jar in given for f in fragments):
            continue
        version = gradle_property(prop)
        found = sorted((GRADLE_FILES / folder.format(v=version)).glob('*/' + name.format(v=version)))
        if not found:
            raise SystemExit(f'{name.format(v=version)} is required but the Gradle cache has no jar for it; build first')
        (both if side == 'both' else client).append(found[0])
    return both, client


def allowed(rules):
    answer = not rules
    for rule in rules or []:
        os_rule = rule.get('os', {})
        matches = (os_rule.get('name', 'linux') == 'linux'
                   and os_rule.get('arch', 'amd64') in ('amd64', 'x86_64')
                   and not rule.get('features'))
        if matches:
            answer = rule['action'] == 'allow'
    return answer


def launcher_data():
    vanilla = json.loads((INSTALL / 'versions/1.20.1/1.20.1.json').read_text())
    forge = json.loads((INSTALL / f'versions/{FORGE_VERSION}/{FORGE_VERSION}.json').read_text())
    libraries = {}
    for library in vanilla['libraries'] + forge['libraries']:
        if allowed(library.get('rules')):
            parts = library['name'].split(':')
            libraries[':'.join(parts[:2]) + (':' + parts[3] if len(parts) > 3 else '')] = library
    classpath = [str(INSTALL / 'libraries' / library['downloads']['artifact']['path'])
                 for library in libraries.values() if library.get('downloads', {}).get('artifact')]
    classpath.append(str(INSTALL / 'versions/1.20.1/1.20.1.jar'))
    return vanilla, forge, ':'.join(classpath)


def expand(arguments, values):
    result = []
    for argument in arguments:
        if isinstance(argument, dict):
            if not allowed(argument.get('rules')):
                continue
            argument = argument['value']
        for value in argument if isinstance(argument, list) else [argument]:
            value = re.sub(r'\$\{([^}]+)\}', lambda match: values[match.group(1)], value)
            if value.startswith('-DignoreList='):
                value += ',1.20.1.jar'
            result.append(value)
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--work-dir', type=pathlib.Path,
                        default=ROOT / 'build' / 'visual-test' / time.strftime('%Y%m%d-%H%M%S'))
    parser.add_argument('--xvfb', type=pathlib.Path,
                        help='optional Xvfb binary; omit to use the current graphical session')
    parser.add_argument('--display', default=':96')
    parser.add_argument('--timeout', type=int, default=480)
    parser.add_argument('--fullscreen-clients', action='store_true',
                        help='use Minecraft fullscreen for landscape captures under tiling window managers')
    parser.add_argument('--server-libraries', type=pathlib.Path, default=INSTALL / 'libraries',
                        help='libraries directory from a Forge 47.4.23 dedicated-server installation')
    parser.add_argument('--extra-mods', type=pathlib.Path, nargs='*', default=[],
                        help='production mod jars loaded by the server and both clients')
    parser.add_argument('--expect', default='', help='pack-test expectations for the clients, e.g. epicfight,epicknights')
    parser.add_argument('--server-only', action='store_true',
                        help='boot a dedicated server with only the mod and its both-sides dependencies, then stop it')
    args = parser.parse_args()
    work = args.work_dir.resolve()
    if work.exists():
        raise SystemExit(f'Refusing to reuse {work}')
    missing = [str(jar) for jar in args.extra_mods if not jar.is_file()]
    if missing:
        raise SystemExit(f'Extra mod jars not found: {missing}')
    both_sides, client_only = required_jars(args.extra_mods)
    if args.xvfb is not None and not args.xvfb.is_file():
        raise SystemExit(f'Headless X server not found: {args.xvfb}')
    server_libraries = args.server_libraries.resolve()
    server_args = server_libraries / 'net/minecraftforge/forge/1.20.1-47.4.23/unix_args.txt'
    if not server_args.is_file():
        raise SystemExit('A client installation does not contain dedicated-server libraries. '
                         'Pass --server-libraries from a Forge 47.4.23 server installation.')
    libs = ROOT / 'build' / 'libs'
    mod = max((path for path in libs.glob('immersive-smithing-*.jar') if not path.stem.endswith(('-packtest', '-slim'))),
              key=lambda path: path.stat().st_mtime)
    agent = max(libs.glob('immersive-smithing-*-packtest.jar'), key=lambda path: path.stat().st_mtime)
    vanilla, forge, classpath = launcher_data()
    work.mkdir(parents=True)
    shared = work / 'shared'
    shared.mkdir()
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        port = sock.getsockname()[1]

    def prepare(folder, client):
        folder.mkdir()
        (folder / 'mods').mkdir()
        artifacts = [mod, *args.extra_mods, *both_sides]
        if not args.server_only:
            artifacts.append(agent)
        if client:
            artifacts += client_only
        for artifact in artifacts:
            shutil.copy2(artifact, folder / 'mods' / artifact.name)

    server = work / 'server'
    prepare(server, False)
    (server / 'libraries').symlink_to(server_libraries, target_is_directory=True)
    (server / 'natives').mkdir()
    (server / 'eula.txt').write_text('eula=true\n')
    (server / 'server.properties').write_text(
        'online-mode=false\nenforce-secure-profile=false\nserver-ip=127.0.0.1\n'
        f'server-port={port}\nlevel-type=minecraft:flat\ngenerate-structures=false\n'
        'generator-settings={"biome":"minecraft:plains","layers":[{"block":"minecraft:bedrock","height":1},'
        '{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],'
        '"lakes":false,"features":false,"structure_overrides":[]}\n'
        'difficulty=peaceful\nspawn-monsters=false\nview-distance=3\nsimulation-distance=3\nspawn-protection=0\n')
    common_values = {'classpath': classpath, 'classpath_separator': ':',
                     'library_directory': str(INSTALL / 'libraries'),
                     'natives_directory': str(server / 'natives'),
                     'launcher_name': 'ImmersiveSmithingVisualTest', 'launcher_version': '1',
                     'version_name': FORGE_VERSION}
    properties = [f'-Dimmersive_smithing.packtest.multiplayer=true',
                  f'-Dimmersive_smithing.packtest.shared={shared}']
    server_command = ['java', '-Xmx2G', '-Xms256M', *properties, f'@{server_args}', 'nogui']
    (server / 'launch-command.json').write_text(json.dumps(server_command, indent=2) + '\n')

    processes = []
    logs = []
    clients = []
    environment = os.environ.copy()
    if args.xvfb is not None:
        environment.update(DISPLAY=args.display, LIBGL_ALWAYS_SOFTWARE='1')

    def spawn(command, cwd, log_path, env=environment):
        output = log_path.open('w')
        logs.append(output)
        process = subprocess.Popen(command, cwd=cwd, stdin=subprocess.PIPE, stdout=output,
                                   stderr=subprocess.STDOUT, text=True, env=env)
        processes.append(process)
        return process

    def wait_until(predicate, timeout):
        deadline = time.monotonic() + timeout
        while time.monotonic() < deadline:
            if predicate():
                return
            failed = [process for process in processes if process.poll() not in (None, 0)]
            if failed:
                raise RuntimeError(f'Runtime exited with an error; inspect {work}')
            time.sleep(.25)
        raise RuntimeError(f'Timed out; inspect {work}')

    try:
        if args.xvfb is not None:
            spawn([str(args.xvfb), args.display, '-screen', '0', '2200x900x24',
                   '-nolisten', 'tcp', '-ac'], work, work / 'xvfb.log')
            display_number = args.display.removeprefix(':').split('.')[0]
            wait_until(lambda: pathlib.Path('/tmp/.X11-unix', 'X' + display_number).exists(), 30)
        dedicated = spawn(server_command, server, server / 'console.log')
        wait_until(lambda: 'Done (' in (server / 'console.log').read_text(errors='replace'), 180)
        if args.server_only:
            dedicated.stdin.write('stop\n')
            dedicated.stdin.flush()
            code = dedicated.wait(timeout=60)
            log = (server / 'console.log').read_text(errors='replace')
            bad = [line for line in log.splitlines() if any(sign in line for sign in (
                'NoClassDefFoundError', 'ClassNotFoundException', 'for invalid dist', 'Missing or unsupported mandatory dependencies',
                'dev/kosmx/playerAnim', 'dev.kosmx.playerAnim'))]
            mods = sorted(path.name for path in (server / 'mods').iterdir())
            summary = {'pass': code == 0 and not bad, 'exit_code': code, 'mods': mods, 'problems': bad[:20],
                       'artifacts': {artifact.name: hashlib.sha256(artifact.read_bytes()).hexdigest() for artifact in (mod, *both_sides)}}
            (work / 'summary.json').write_text(json.dumps(summary, indent=2) + '\n')
            if not summary['pass']:
                raise RuntimeError(f'The minimal dedicated server failed; inspect {work / "summary.json"}')
            print('PASS: the dedicated server started and stopped with only ' + ', '.join(mods))
            print(f'Evidence: {work}')
            return

        for role, name in [('leader', 'VisualLeader'), ('peer', 'VisualPeer')]:
            folder = work / role
            prepare(folder, True)
            (folder / 'natives').mkdir()
            (folder / 'options.txt').write_text(
                f'fullscreen:{str(args.fullscreen_clients).lower()}\n'
                'onboardAccessibility:false\npauseOnLostFocus:false\nguiScale:2\nrenderDistance:3\n'
                'tutorialStep:none\ngamma:1.0\n'
                'soundCategory_master:0.0\n')
            values = dict(common_values,
                          auth_player_name=name, version_name=FORGE_VERSION, game_directory=str(folder),
                          assets_root=str(INSTALL / 'assets'), assets_index_name=vanilla['assetIndex']['id'],
                          auth_uuid=uuid.uuid3(uuid.NAMESPACE_DNS, 'OfflinePlayer:' + name).hex,
                          auth_access_token='0', clientid='', auth_xuid='', user_type='legacy',
                          version_type='release', natives_directory=str(folder / 'natives'),
                          launcher_name='ImmersiveSmithingVisualTest', launcher_version='1')
            props = [f'-Dimmersive_smithing.packtest.output={folder}',
                     '-Dimmersive_smithing.packtest.multiplayer=true',
                     f'-Dimmersive_smithing.packtest.role={role}',
                     f'-Dimmersive_smithing.packtest.server=127.0.0.1:{port}',
                     f'-Dimmersive_smithing.packtest.shared={shared}',
                     f'-Dimmersive_smithing.packtest.expect={args.expect}']
            command = (['java', '-Xmx2G', '-Xms256M', *props,
                        *expand(vanilla['arguments']['jvm'] + forge['arguments']['jvm'], values), forge['mainClass'],
                        *expand(vanilla['arguments']['game'] + forge['arguments']['game'], values),
                        '--width', '1280', '--height', '720'])
            (folder / 'launch-command.json').write_text(json.dumps(command, indent=2) + '\n')
            clients.append(spawn(command, folder, folder / 'console.log'))

        wait_until(lambda: all((work / role / 'packtest-result.json').is_file()
                               for role in ('leader', 'peer')), args.timeout)
        results = {role: json.loads((work / role / 'packtest-result.json').read_text())
                   for role in ('leader', 'peer')}
        for process in clients:
            if process.wait(timeout=60) != 0:
                raise RuntimeError('Client exited with an error')
        dedicated.stdin.write('stop\n')
        dedicated.stdin.flush()
        if dedicated.wait(timeout=60) != 0:
            raise RuntimeError('Dedicated server exited with an error')
        screenshots = sorted(str(path.relative_to(work)) for path in work.glob('*/screenshots/packtest_multiplayer_*.png'))
        anvil_shots = [shot for shot in screenshots if '_anvil_after_pickup' in shot]
        passed = all(result.get('pass') for result in results.values()) and len(screenshots) >= 4 and len(anvil_shots) == 2
        if 'epicknights' in args.expect.split(','):
            passed = passed and (shared / 'upgrade-result').is_file() and 'pass=true' in (shared / 'upgrade-result').read_text()
        summary = {'pass': passed, 'results': results, 'screenshots': screenshots,
                   'artifacts': {artifact.name: hashlib.sha256(artifact.read_bytes()).hexdigest()
                                 for artifact in (mod, agent, *args.extra_mods, *both_sides, *client_only)}}
        (work / 'summary.json').write_text(json.dumps(summary, indent=2) + '\n')
        if not passed:
            raise RuntimeError(f'Multiplayer visual assertions failed; inspect {work / "summary.json"}')
        print('PASS: remote swings, anvil pickup, and requested upgrade reservation/reload checks passed on both real clients')
        print(f'Evidence: {work}')
    finally:
        for process in reversed(processes):
            if process.poll() is None:
                process.terminate()
                try:
                    process.wait(timeout=20)
                except subprocess.TimeoutExpired:
                    process.kill()
                    process.wait(timeout=10)
        for output in logs:
            output.close()


if __name__ == '__main__':
    main()
