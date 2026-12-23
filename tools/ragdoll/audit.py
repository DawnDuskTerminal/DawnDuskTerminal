"""从本轮未插桩构建和运行记录复查身份、启动限制及验收断言，不执行证据中的命令。"""
from contextlib import redirect_stdout
from hashlib import sha256
from io import StringIO
from pathlib import Path
import re
import tomllib

import death
import motion
import placement

ROOT = Path(__file__).resolve().parents[2]
LOCAL = 'http://127.0.0.1:0'
PROFILE_REFUSED = re.compile(
    r'com\.mojang\.authlib\.exceptions\.MinecraftClientException: Failed to read from '
    + re.escape(LOCAL) + r'/session/minecraft/profile/[0-9a-f]{32}\?unsigned=false '
    r'due to Connection refused \(connect failed\)')
CHECKS = ['localPlacementCheck', 'frostfleeeSolverCheck', 'ragdollCheck', 'ragdollModeCheck', 'spotlessCheck']
PREPARE = ['prepareClientRun', 'prepareServerRun', 'prepareGameTestServerRun']
ENGINES = ('frostfleee',)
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


def logs(game, console, stage):
    # NeoForge 首次启动会向配置文件补写其他默认键。
    require(tomllib.loads((game / 'config/fml.toml').read_text())['versionCheck'] is False, game)
    allowed = ['Failed to request yggdrasil public key']
    allowed.append('Error while loading the narrator' if game.name.startswith('client') else
                   'No key layers in MapLike[{}]')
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
                                                    f'-Djava.io.tmpdir={side}']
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
        probe('Live', f'ddt ragdoll mode {side}')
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
