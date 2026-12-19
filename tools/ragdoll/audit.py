"""从本轮未插桩构建和运行记录复查身份、启动限制及验收断言，不执行证据中的命令。"""
from contextlib import redirect_stdout
from hashlib import sha256
from io import StringIO
from math import expm1, isfinite
from pathlib import Path
import re
import tomllib
from zipfile import ZipFile

import death
import motion
import placement

ROOT = Path(__file__).resolve().parents[2]
LOCAL = 'http://127.0.0.1:0'
PROFILE_REFUSED = re.compile(
    r'com\.mojang\.authlib\.exceptions\.MinecraftClientException: Failed to read from '
    + re.escape(LOCAL) + r'/session/minecraft/profile/[0-9a-f]{32}\?unsigned=false '
    r'due to Connection refused \(connect failed\)')
CHECKS = ['joltRangerCheck', 'joltRuntimeCheck', 'localPlacementCheck', 'rapierSceneCheck',
          'frostfleeeSolverCheck', 'ragdollCheck', 'ragdollModeCheck', 'spotlessCheck']
PREPARE = ['prepareClientRun', 'prepareServerRun', 'prepareGameTestServerRun']
ENGINES = ('jolt', 'rapier', 'frostfleee')
ROUNDS = [(case, engine, 'client') for case in ('placement', 'motion') for engine in ENGINES]
ROUNDS += [('death', engine, side) for engine in ENGINES for side in ('server', 'client')]


def require(ok, detail):
    if not ok:
        raise ValueError(str(detail))


def network_options(port):
    return [f'-D{scheme}.proxy{key}={value}' for scheme in ('http', 'https')
            for key, value in [('Host', '127.0.0.1'), ('Port', port)]] + [
        '-Dhttp.nonProxyHosts=localhost|127.0.0.1|[::1]',
        f'-Dminecraft.api.session.host={LOCAL}', f'-Dminecraft.api.services.host={LOCAL}']


def classes(root):
    return {p.relative_to(root).as_posix(): sha256(p.read_bytes()).digest() for p in root.rglob('*.class')}


def folders(roots):
    return '-Dfml.modFolders=' + ':'.join(f'dawnduskterminal%%{r}' for r in roots)


def matrix(text, path):
    expected = []
    falls = []
    for kind, mob, server, local in [
            ('FOREST_RANGER', 'forest_ranger', 10, 10), ('LIVING_ARMOR', 'living_armor', 10, 6),
            ('GHAST_ELITE', 'ghast_elite', 22, 22), ('GHAST_FRUITY', 'ghastfruity', 19, 19),
            ('GHAYELLIUPITER', 'ghayelliupiter', 35, 35), ('GHASBIGAIL', 'ghasbigail', 19, 19),
            ('GHASLIME', 'ghaslime', 1, 1), ('GHASLIME_HATCHLING', 'ghaslime_hatchling', 1, 1),
            ('VIRTUAL_IMAGE', 'virtual_image', 6, 6), ('STRING_SMALL', 'string', 8, 8),
            ('STRING_LARGE', 'string', 12, 12), ('TOWER_GHAST', 'tower_ghast', 10, 10),
            ('ZOMBIE', 'minecraft:zombie', 10, 6), ('LOYAL_ZOMBIE', 'twilightforest:loyal_zombie', 10, 6)]:
        if ':' not in mob:
            mob = 'dawnduskterminal:' + mob
        for backend, mode, parts in [('JOLT', 'SERVER', server), ('JOLT', 'CLIENT', local),
                                     ('RAPIER', 'SERVER', server), ('RAPIER', 'CLIENT', local),
                                     ('FROSTFLEEE', 'SERVER', server), ('FROSTFLEEE', 'CLIENT', local)]:
            expected.append(f'{mob} / {kind} / {backend} / {mode} declared=true routed=true parts={parts} adapterOnly=false')
            for size in ((2, 4) if kind == 'GHASLIME' else (0,)):
                falls.append((kind, backend, mode, size))
    cells = [line.split('RAGDOLL_CELL ', 1)[1].strip() for line in text.splitlines() if 'RAGDOLL_CELL ' in line]
    require(sorted(cells) == sorted(expected), (path, cells))
    require(text.count('RAGDOLL_MATRIX ') == 1, path)
    measured = []
    for line in text.splitlines():
        if 'RAGDOLL_FALL ' not in line:
            continue
        sample = re.fullmatch(r'(\w+) (\w+) (\w+) size=(\d+) ticks=8 mean=(\S+) center=(\S+)',
                              line.split('RAGDOLL_FALL ', 1)[1].strip())
        require(sample, line)
        kind, backend, mode, size, mean, center = sample.groups()
        measured.append((kind, backend, mode, int(size)))
        gravity = 32 if backend == 'FROSTFLEEE' else 9.81
        flying = kind in ('GHAST_ELITE', 'GHAST_FRUITY', 'TOWER_GHAST', 'GHAYELLIUPITER',
                          'GHASBIGAIL', 'GHASLIME_HATCHLING')
        distance = (0.4 + expm1(-0.9 * 0.4) / 0.9) / 0.9 if flying else 0.5 * 0.4 ** 2
        ratio = float(center) / (gravity * distance)
        require(isfinite(float(mean)) and (0.087 < ratio < 0.096 if flying else 0.8 < ratio < 1.06), line)
    require(sorted(measured) == sorted(falls), (path, measured))
    restored = [line.split('JOLT_FAMILY ', 1)[1].strip() for line in text.splitlines() if 'JOLT_FAMILY ' in line]
    require(sorted(restored) == sorted([
        f'{mob} appearance={size} parts={parts} death=1 restored=1' for mob, size, parts in [
            ('ghayelliupiter', 0, 35), ('ghasbigail', 0, 19), ('ghaslime', 2, 1),
            ('ghaslime', 4, 1), ('ghaslime_hatchling', 0, 1)]]), (path, restored))


def logs(game, console, stage):
    # NeoForge 首次启动会向配置文件补写其他默认键。
    require(tomllib.loads((game / 'config/fml.toml').read_text())['versionCheck'] is False, game)
    allowed = ['Failed to request yggdrasil public key']
    if stage in ('suite', 'unload'):
        allowed.append('Failed to load properties from file: server.properties')
    else:
        allowed.append('Error while loading the narrator' if game.name.startswith('client') else
                       'No key layers in MapLike[{}]')
    if stage == 'unload':
        allowed.append('求解失败，停止发布并释放。')
    for path in [console, game / 'logs/latest.log']:
        text = path.read_text()
        for marker in ['Global NeoForge version check system disabled',
                       f'sessionHost={LOCAL}, servicesHost={LOCAL}']:
            require(marker in text, f'{path} 缺少 {marker}')
        for line in text.splitlines():
            require(not re.search(r'Starting version check|downloadAssets|Found status:|FATAL', line), line)
            if (stage in ('placement', 'motion', 'death', 'sync') and game.name in ('client1', 'client2')
                    and PROFILE_REFUSED.fullmatch(line)):
                continue
            for url in re.findall(r'https?://[^\s,\]]+', line):
                require(url in (LOCAL, LOCAL + '/publickeys') or url.startswith('https://docs.gradle.org/'), line)
            if 'ERROR' in line:
                require(any(msg in line for msg in allowed), line)
        if stage not in ('suite', 'unload'):
            continue
        require(f'Failed to read from {LOCAL}/publickeys due to Connection refused' in text, path)
        if stage == 'suite':
            for marker in ['JOLT_SUITE Ragdoll mode: server', 'jolt_marked_target',
                           'RAGDOLL_MATRIX ids=11 variants=14 cells=84 zombies=2',
                           'FROSTFLEEE_SERVER saved=1 mismatch=preserved restored=1 released=true',
                           'FROSTFLEEE_PUSH players=2 wall=true sleeping=true released=true',
                           'FROSTFLEEE_SUPPORT response=', 'FROSTFLEEE_TERRAIN escaped=true dropped=true',
                           'RAPIER_SERVER saved=1 mismatch=preserved restored=1 released=true',
                           'JOLT_TOWER death=1 parts=10 falling=true restored=1',
                           'JOLT_SWITCH off=true saved=true rejected=true queue=true active=true',
                           'RAPIER_PUSH players=2 wall=true sleeping=true released=true',
                           'All 76 required tests passed']:
                require(marker in text, f'{path} 缺少 {marker}')
            matrix(text, path)
            require('求解失败' not in text, path)
        else:
            require(text.count('求解失败') == text.count('分段超出骨架范围：1') == 1, path)
            reopened = re.search(r'JOLT_RANGER fell=true expired=true cleared=true reopened=([0-9a-f-]+)', text)
            require(reopened and f'JOLT_RANGER unloading={reopened[1]} world=true rigs=1' in text, path)
            require(re.search(r'JOLT_RANGER unloaded=.*world=false removed=true', text), path)
            require('All 1 required tests passed' in text, path)


def gradle(stage, meta):
    out, = stage.glob('check-*')
    require(out.resolve().parent == stage and (stage / 'gradle.exit').read_text().strip() == '0', stage)
    log = (out / 'gradle.log').read_text()
    port = meta['port']
    require(f'OFFLINE_PREFLIGHT {out} proxy=127.0.0.1:{port} asset_index=17' in log, out)
    require('Picked up JAVA_TOOL_OPTIONS: ' + ' '.join(network_options(port)[:5]) in log, out)
    require('> Task :installZig SKIPPED' in log and 'BUILD SUCCESSFUL' in log, out)
    require(not re.search(r'^> Task :\S*download|^Downloading ', log, re.M | re.I), out)
    props = out / 'build/moddev/minecraft_assets.properties'
    require(props.read_text() == f"asset_index=17\nassets_root={meta['assets']}\n", props)
    tasks = ['runGameTestServer'] if stage.name != 'checks' else CHECKS + (PREPARE if meta['mode'] in ('live', 'performance') else [])
    for task in tasks:
        require(re.search(rf'^> Task :{task}(?: UP-TO-DATE)?$', log, re.M), f'{out} 缺少任务 {task}')
    return out


def jolt(out, stage, main):
    game = out / 'gametest'
    log = out / 'gradle.log'
    require(f'LOCAL_PREFLIGHT {game} versionCheck=false session={LOCAL} services={LOCAL}' in log.read_text(), log)
    logs(game, log, stage)
    roots = [out / 'build' / p for p in ('classes/java/main', 'resources/main',
                                          'classes/java/ragdollDev', 'resources/ragdollDev')]
    args = (out / 'launch.txt').read_text().splitlines()
    require([a for a in args if a.startswith('-Dfml.modFolders=')] == [folders(roots)], out)
    require([a for a in args if a.startswith('@')] == [f'@{out}/build/moddev/gameTestServerRunProgramArgs.txt'], out)
    require(sorted(a for a in args if a.startswith('-Dminecraft.api.')) == sorted(network_options(0)[5:]), out)
    require(classes(roots[0]) == main, '主类与本轮未插桩构建不符。')
    timing = {'JoltWorld$Contacts.class', 'RagdollSolver$Meter.class', 'ServerLoad.class'}
    for root in roots:
        names = main.keys() if root == roots[0] else classes(root).keys()
        require(not timing.intersection(Path(k).name for k in names), f'{root} 存在计时插桩。')
        if root != roots[0]:
            require(not main.keys() & names, f'{root} 存在重名主类。')
    archive, = (roots[1] / 'META-INF/dawnduskterminal/jolt').glob('jolt-jni-Linux64-*-ReleaseDp.jar')
    extracted, = (game / 'ddt-jolt').glob('*/libjoltjni.so')
    with ZipFile(archive) as jar:
        entry, = [n for n in jar.namelist() if Path(n).name == extracted.name]
        require(jar.read(entry) == extracted.read_bytes(), extracted)
    seen = {}
    direct = 'union:' + roots[0].as_uri().removeprefix('file://') + '/%23'
    with (out / 'class-load.log').open() as stream:
        for number, line in enumerate(stream):
            if '] com.dawnduskterminal.' not in line or ' source: ' not in line:
                continue
            name, source = line.strip().split('] ')[-1].split(' source: ', 1)
            key = name.replace('.', '/') + '.class'
            simple = name.split('.')[-1].split('$')[0]
            require(simple != 'ServerLoad', line)
            if simple not in ('JoltLibrary', 'JoltWorld', 'JoltRig', 'RagdollPhysicsWorld', 'RagdollSolver'):
                continue
            if key not in main:
                require('$' in name and Path(key).name not in timing, line)
                continue
            require(key not in seen, line)
            require(source == '__JVM_DefineClass__' if '/jolt/isolated/' in key else source.startswith(direct), line)
            seen[key] = number
    base = 'com/dawnduskterminal/modules/creature/'
    world = seen[base + 'jolt/isolated/JoltWorld.class']
    require(seen[base + 'jolt/JoltLibrary.class'] < world < seen[base + 'jolt/isolated/JoltRig.class'], seen)
    require(seen[base + 'entity/RagdollPhysicsWorld.class'] < world, seen)


def live_args(run, build, meta, preparing=False):
    classes_dir = 'load-classes' if meta.get('mode') == 'performance' else 'classes'
    roots = [run / classes_dir, build / 'resources/main', ROOT / 'src/ragdollDev/resources',
             build / 'resources/ragdollDev']
    for name in ('server', 'client1', 'client2'):
        side = run / name
        require(side.resolve() == side, side)
        mod, = (side / 'mods').iterdir()
        require(mod.name.endswith('7797302.jar') and mod.is_symlink(), mod)
        jar = mod.readlink()
        require(jar.is_relative_to(Path(meta['gradle_home']) / 'caches/modules-2/files-2.1/curse.maven'), jar)
        if preparing:
            require(jar.is_file(), jar)
        require(tomllib.loads((side / 'config/fml.toml').read_text())['versionCheck'] is False, side)
        args = (side / 'launch.args').read_text().splitlines()
        expected = network_options(meta['port']) + [folders(roots), f'-DlegacyClassPath.file={side}/legacy.txt',
                                                    f'-Djava.io.tmpdir={side}', '-Dddt.ragdoll.serverDefault=true']
        target = 'server' if name == 'server' else 'client'
        expected.append(f'-Dlog4j2.configurationFile={build}/moddev/{target}Log4j2.xml')
        for value in expected:
            require([a for a in args if a.startswith(value.split('=')[0] + '=')] == [value], value)
        for arg in args:
            require(not arg.startswith(('@', '-javaagent:', '-agentlib:', '-Duser.home=')), arg)
            if re.search(r'(?i)^-D[^=]*(proxy|minecraft\.api\.)', arg):
                require(arg in expected, arg)
        options = {'--gameDir': '.', '--launchTarget': f'forge{target}dev'}
        if target == 'client':
            options.update({'--username': 'RagdollTester' + name[-1], '--assetIndex': '17',
                            '--assetsDir': meta['assets'], '--quickPlayMultiplayer': '127.0.0.1:25586'})
        else:
            if preparing:
                props = (side / 'server.properties').read_text().splitlines()
                for prop in ('server-ip=127.0.0.1', 'server-port=25586', 'online-mode=false'):
                    require(prop in props, prop)
        for key, value in options.items():
            require(args.count(key) == 1 and args[args.index(key) + 1] == value, key)
        legacy = (side / 'legacy.txt').read_text().splitlines()
        require(args.count('-cp') == 1 and args[args.index('-cp') + 1].split(':') == legacy, side)
        require(args.count('-p') == 1, side)
        for path in legacy + args[args.index('-p') + 1].split(':'):
            p = Path(path)
            require(p.is_absolute() and (p.is_relative_to(build / 'moddev') or
                                         p.is_relative_to(Path(meta['gradle_home']) / 'caches')), p)
            if preparing:
                require(p.is_file(), p)


def route(case, engine, side):
    require((case, engine, side) in ROUNDS, (case, engine, side))
    solver = death.SERVER_SOLVERS.get(engine) if side == 'server' else placement.local_scene(engine, side)
    require(solver, f'尚未核实服务端求解器：{engine}。请检查 death.SERVER_SOLVERS。')
    return dict(case=case, engine=engine, side=side, solver=solver)


def live_probes(run, build, case, engine, side):
    solver = route(case, engine, side)['solver']
    require((run / 'route.txt').read_text() == f'{engine} {side}', run)
    key = solver.replace('.', '/') + '.class'
    original = build / 'classes/java/main' / key
    require(original.is_file() and original.read_bytes() == (run / 'classes' / key).read_bytes(), solver)

    def probe(name, *markers):
        source = run / f'{name}.java'
        text = source.read_text()
        require(all(marker in text for marker in markers), source)
        package = re.search(r'^package ([\w.]+);', text, re.M)[1].replace('.', '/')
        key = f'{package}/{name}.class'
        compiled = (run / 'classes' / key).read_bytes()
        main = build / 'classes/java/main' / key
        require(compiled.startswith(b'\xca\xfe\xba\xbe') and (not main.exists() or compiled != main.read_bytes()), source)

    probe('DeathRagdoll', 'world.getClass().getName()')
    if case == 'death':
        probe('Live', f'ENGINE = "{engine}"', f'SIDE = "{side}"', 'switch.txt', 'solvers.tsv')
        probe('RagdollPhysicsWorld', 'Live.solvers.println', 'solver.getClass().getName()')
        if side == 'server':
            probe('Driver', 'tracking(mc)')
        else:
            probe('RagdollClients', 'Live.tickets.println(source.getUUID()', 'Live.tickets.println("finished')
            probe('DeathMotionPayload', 'Live.tickets.println(p.uuid()')
    else:
        probe('Live', f'ddt ragdoll switch {engine} {side}')
        require(('motion.tsv' in (run / 'Live.java').read_text()) == (case == 'motion'), run)
        if case == 'motion':
            probe('RagdollRig', 'Live.speed(')


def result(run, case, engine, side):
    expected = route(case, engine, side)
    output = StringIO()
    with redirect_stdout(output):
        print(case, engine, side, expected['solver'])
        if case == 'death' and side == 'server':
            for folder in ('server', 'client1', 'client2'):
                tickets = run / folder / 'tickets.tsv'
                require(not tickets.read_bytes(), tickets)
        module = {'placement': placement, 'motion': motion, 'death': death}[case]
        module.check(run, engine, side)
    return output.getvalue()
