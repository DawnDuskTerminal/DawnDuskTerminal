"""在独立目录中串行执行受限回归，或只读复查既有轮次。"""
import argparse
import errno
import fcntl
from hashlib import file_digest, sha256
import json
import os
from pathlib import Path
import platform
import re
import shutil
import socket
import subprocess
import sys
import tempfile
import time
import traceback

sys.dont_write_bytecode = True
from audit import (CHECKS, ENGINES, PREPARE, ROOT, ROUNDS, classes, gradle, jolt, live_args, live_probes, logs,
                   network_options, require, result, route)

BASE = ROOT / 'tools/ragdoll'
OUTPUT = ROOT / 'tmp/ragdoll'


def digest(path, algorithm='sha256'):
    with path.open('rb') as stream:
        return file_digest(stream, algorithm).hexdigest()


def source_id():
    # 导出副本没有 Git 元数据。按相对路径及内容标识本次构建输入，不引用历史候选清单。
    stamp = sha256()
    files = [ROOT / name for name in ('settings.gradle', 'build.gradle', 'gradle.properties', 'gradlew')]
    for directory in ('gradle', 'src', 'tools/ragdoll', 'tools/animcheck'):
        files.extend(p for p in (ROOT / directory).rglob('*') if p.is_file() and '__pycache__' not in p.parts)
    for path in sorted(files):
        stamp.update(f'{path.relative_to(ROOT)}\0{digest(path)}\n'.encode())
    return stamp.hexdigest()


def assets_check(root):
    index = root / 'indexes/17.json'
    objects = json.loads(index.read_text())['objects']
    require(objects and 'minecraft/sounds.json' in objects, index)
    for obj in objects.values():
        key = obj['hash']
        require(re.fullmatch('[a-f0-9]{40}', key), index)
        path = root / 'objects' / key[:2] / key
        require(path.stat().st_size == obj['size'] and digest(path, 'sha1') == key, path)
    return digest(index)


def port_check(after_round=False):
    start = time.monotonic()
    deadline = start + 65
    try:
        while True:
            with socket.socket() as test:
                try:
                    test.bind(('127.0.0.1', 25586))
                    return
                except OSError as error:
                    if not after_round or error.errno != errno.EADDRINUSE or time.monotonic() + 1 > deadline:
                        raise
                    time.sleep(1)
                    if time.monotonic() >= deadline:
                        raise
    finally:
        if after_round:
            print(f'PORT_WAIT 127.0.0.1:25586 {time.monotonic() - start:.3f}s', flush=True)


def preflight(mode, assets, port):
    require(sys.flags.optimize == 0, '禁止关闭断言。')
    require(platform.system() == 'Linux' and platform.machine() == 'x86_64' and platform.libc_ver()[0] == 'glibc',
            '此入口仅用于 Linux x86_64 glibc。')
    for key in ('JAVA_TOOL_OPTIONS', '_JAVA_OPTIONS', 'JDK_JAVA_OPTIONS', 'JDK_JAVAC_OPTIONS', 'JAVA_OPTS',
                'GRADLE_OPTS', 'MOD_CLASSES', 'CLASSPATH'):
        require(not os.getenv(key), f'请清除冲突环境变量 {key}。')
    require(not any(k.startswith('ORG_GRADLE_PROJECT_') for k in os.environ), '存在外部 Gradle 项目参数。')
    home = Path(os.environ.get('GRADLE_USER_HOME', Path.home() / '.gradle')).resolve()
    java = Path(os.environ['JAVA_HOME']).resolve()
    for path in (home, java, assets, ROOT):
        require(not re.search(r'''[\s:'"#\\]''', str(path)), f'启动参数路径含不支持的字符：{path}')
    require(re.search(r'^JAVA_VERSION="21[."]', (java / 'release').read_text(), re.M), '需要 JAVA_HOME 指向 JDK 21。')
    for name in ('java', 'javac'):
        require(os.access(java / 'bin' / name, os.X_OK), name)
    os.environ.update(JAVA_HOME=str(java), PATH=f"{java}/bin:{os.environ['PATH']}", GRADLE_USER_HOME=str(home))
    for config in (home / 'gradle.properties', ROOT / 'gradle.properties'):
        if config.exists():
            require(not re.search(r'(?im)^\s*[^#!\n]*(?:proxy|systemProp\.|org.gradle.java.home|minecraft\.api\.)',
                                  config.read_text()), f'请移除 {config} 中的外部 JVM 覆盖。')
    require(not any(home.glob('init.gradle*')) and not any((home / 'init.d').glob('*.gradle*')),
            '请使用无初始化脚本的缓存。')
    wrapper = (ROOT / 'gradle/wrapper/gradle-wrapper.properties').read_text()
    version = re.search(r'/gradle-([\d.]+)-bin\.zip$', wrapper, re.M)[1]
    dist = f'gradle-{version}-bin'
    # 直接执行与 Wrapper 版本一致的已解压发行版，绝不调用 Wrapper 引导程序。
    installed = home / 'wrapper/dists' / dist
    candidates = [p for p in installed.glob(f'*/gradle-{version}/bin/gradle')
                  if os.access(p, os.X_OK) and (p.parents[2] / f'{dist}.zip.ok').is_file()]
    require(len(candidates) == 1, f'需要唯一的已校验发行版：{installed}')
    zig = re.search(r'^ddt_zig_version=(.+)$', (ROOT / 'gradle.properties').read_text(), re.M)[1]
    executable = home / 'ddt-zig' / zig / 'zig'
    require(os.access(executable, os.X_OK), executable)
    rust = re.search(r"^def version = '([^']+)'", (ROOT / 'gradle/rapier.gradle').read_text(), re.M)[1]
    for name in ('cargo', 'rustc', 'rust-std'):
        archive = home / 'ddt-rapier' / rust / f'{name}-{rust}-x86_64-unknown-linux-gnu.tar.xz'
        require(archive.is_file(), archive)
    for name in ('bash', 'tar'):
        require(shutil.which(name), name)
    if mode in ('live', 'performance'):
        for name in (os.environ.get('RAGDOLL_XVFB', 'Xvfb'), 'glxinfo'):
            require(shutil.which(name), name)
        port_check()
    meta = dict(mode=mode, port=port, assets=str(assets), index=assets_check(assets), java=str(java),
                gradle_home=str(home), gradle=str(candidates[0]), source=source_id())
    if mode == 'live':
        meta['rounds'] = [route(*item) for item in ROUNDS]
    return meta


def execute(stage, name, command):
    with (stage / f'{name}.log').open('x') as log:
        proc = subprocess.run(command, cwd=ROOT, stdout=log, stderr=subprocess.STDOUT)
    (stage / f'{name}.exit').write_text(f'{proc.returncode}\n')
    proc.check_returncode()


def build(out, stage, meta):
    directory = out / stage
    directory.mkdir()
    os.environ.update(DDT_STAGE=stage, RAGDOLL_OUT=str(directory))
    command = ['bash', BASE / 'check.sh', '--no-daemon', '--no-build-cache', '--no-parallel',
               '-Porg.gradle.java.installations.auto-download=false', '-I', BASE / 'restricted.gradle',
               '-x', 'downloadAssets', '--continue']
    if stage == 'checks':
        command += ['classes', 'processRagdollDevResources', *CHECKS]
        command += PREPARE if meta['mode'] in ('live', 'performance') else ['-Pddt_ragdoll_jolt_suite=true']
    else:
        prop = 'ddt_ragdoll_jolt_suite' if stage == 'suite' else 'ddt_ragdoll_jolt'
        command += [f'-P{prop}=true', 'runGameTestServer']
    execute(directory, 'gradle', command)
    return gradle(directory, meta)


def live(out, case, engine, side, build_dir, meta, run_now):
    stage = out / f'{case}-{engine}-{side}'
    if run_now:
        stage.mkdir()
        os.environ.update(CHECK_OUT=str(build_dir.parent), RAGDOLL_OUT=str(stage))
        command = [sys.executable, '-B', BASE / 'live.py', engine, f'--side={side}', '--restricted']
        flags = {'placement': [], 'motion': ['--motion'], 'death': ['--death']}
        execute(stage, 'prepare', command + flags[case])
    run, = stage.glob('live-*')
    require(run.resolve().parent == stage and (stage / 'prepare.exit').read_text().strip() == '0', stage)
    live_args(run, build_dir, meta, run_now)
    live_probes(run, build_dir, case, engine, side)
    if run_now:
        port_check(after_round=(case, engine, side) != ROUNDS[0])
        (run / 'preflight.log').write_text(f"LOCAL_PREFLIGHT {run} proxy=127.0.0.1:{meta['port']}\n")
        launch = ['bash', BASE / 'launch.sh', run, '--restricted']
        execute(run, 'launch', launch + (['--death'] if case == 'death' else []))
    require((run / 'launch.exit').read_text().strip() == '0', run)
    require((run / 'java-0.exit').read_text().strip() == '0', run)
    for index in (1, 2):
        require((run / f'java-{index}.exit').read_text().strip() == '143', run)
    require((run / 'Xvfb.exit').read_text().strip() in ('0', '143'), run)
    require((run / 'preflight.log').read_text() == f"LOCAL_PREFLIGHT {run} proxy=127.0.0.1:{meta['port']}\n", run)
    for name in ('server', 'client1', 'client2'):
        game = run / name
        console = game / 'console.log'
        flags = ' '.join(network_options(meta['port'])[:5])
        require('Picked up JAVA_TOOL_OPTIONS: ' + flags in console.read_text(), console)
        logs(game, console, case)
    check = run / 'check.log'
    if run_now:
        check.write_text(result(run, case, engine, side))
    require(check.read_text() == result(run, case, engine, side), check)
    print(check, flush=True)


def backend(run, engine, solver):
    lines = (run / 'server/backend.txt').read_text().splitlines()
    require(lines and lines[0] == f'seed=471203 requested={engine} engine={engine} side=server', run)
    rest = lines[1:]
    require(rest and all(f' class {solver} ' in line for line in rest), run)


def performance(out, build_dir, meta, run_now):
    import server_load
    import sync_load

    for engine in ENGINES:
        options = server_load.arguments(['--engine', engine, '--side', 'server'])
        solver = route('death', engine, 'server')['solver']
        for case, tool in [('server', server_load), ('sync', sync_load)]:
            stage = out / f'{case}-{engine}'
            if run_now:
                stage.mkdir()
                os.environ.update(CHECK_OUT=str(build_dir.parent), RAGDOLL_OUT=str(stage))
                run = server_load.prepare(engine, restricted=True)
                if case == 'sync':
                    sync_load.instrument(run)
                live_args(run, build_dir, meta, True)
                port_check(after_round=True)
                if case == 'sync':
                    sync_load.launch(run, restricted=True)
                else:
                    server_load.launch(run)
            run, = stage.glob('live-*')
            require(run.resolve().parent == stage, run)
            live_args(run, build_dir, meta)
            exits = ['load-compile', 'sync-compile', 'sync-launch'] if case == 'sync' else ['load-compile', 'server']
            for name in exits:
                require((run / f'{name}.exit').read_text().strip() == '0', run)
            for name in (('server', 'client1', 'client2') if case == 'sync' else ('server',)):
                game = run / name
                console = game / 'console.log'
                flags = ' '.join(network_options(meta['port'])[:5])
                require('Picked up JAVA_TOOL_OPTIONS: ' + flags in console.read_text(), console)
                logs(game, console, case)
            backend(run, engine, solver)
            server_load.validate(run, options, tool.scenes())
            if case == 'sync':
                sync_load.validate_sync(run)
            print(case, solver, run, 'OK', flush=True)


def regression(out, meta, run_now):
    def stage(name):
        require(source_id() == meta['source'], '源码与本轮输入不一致。')
        return build(out, name, meta) if run_now else gradle(out / name, meta)

    require(meta['mode'] in ('jolt', 'live', 'performance'), '预检记录不是回归证据。')
    require(isinstance(meta['port'], int) and 0 < meta['port'] < 65536, '回环端口无效。')
    if meta['mode'] == 'live':
        require(meta.get('rounds') == [route(*item) for item in ROUNDS], '实机轮次或求解器记录不符。')
    reference = stage('checks') / 'build'
    main = classes(reference / 'classes/java/main')
    require(main, reference)
    if meta['mode'] == 'performance':
        performance(out, reference, meta, run_now)
    elif meta['mode'] == 'jolt':
        for name in ('suite', 'unload'):
            jolt(stage(name), name, main)
            print(name, 'OK', flush=True)
    else:
        for item in meta['rounds']:
            require(item['solver'].replace('.', '/') + '.class' in main, item)
        for case, engine, side in ROUNDS:
            live(out, case, engine, side, reference, meta, run_now)
        stages = {p.name for p in out.iterdir() if p.is_dir() and p.name.startswith(('placement-', 'motion-', 'death-'))}
        require(stages == {'-'.join(item) for item in ROUNDS}, stages)
    require(source_id() == meta['source'], '复测期间源码发生变化。')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest='mode', required=True)
    for mode in ('preflight', 'jolt', 'live', 'performance'):
        commands.add_parser(mode).add_argument('--assets', type=Path, required=True)
    commands.add_parser('verify').add_argument('directory', type=Path)
    args = parser.parse_args()
    if args.mode == 'verify':
        out = args.directory.resolve()
        require((out / 'run.exit').read_text().strip() == '0', '失败轮次不得判为通过。')
        regression(out, json.loads((out / 'preflight.json').read_text()), False)
        return 0
    OUTPUT.mkdir(parents=True, exist_ok=True)
    out = Path(tempfile.mkdtemp(prefix='regression-', dir=OUTPUT))
    print(out, flush=True)
    code = 1
    try:
        with socket.socket() as proxy:
            # 占用回环端口但不监听，使本轮所有 JVM 的外部 HTTP(S) 请求失败。
            lock = os.open(OUTPUT, os.O_RDONLY)
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
            proxy.bind(('127.0.0.1', 0))
            port = proxy.getsockname()[1]
            meta = preflight(args.mode, args.assets.resolve(), port)
            (out / 'preflight.json').write_text(json.dumps(meta, indent=2) + '\n')
            os.environ.update(JAVA_TOOL_OPTIONS=' '.join(network_options(port)[:5]), DDT_PORT=str(port),
                              DDT_ASSETS=meta['assets'], RAGDOLL_GRADLE=meta['gradle'], TMPDIR=str(out),
                              CARGO_NET_OFFLINE='true', PYTHONDONTWRITEBYTECODE='1')
            if args.mode != 'preflight':
                regression(out, meta, True)
            code = 0
    except Exception as error:
        (out / 'failure.log').write_text(traceback.format_exc())
        print(error, file=sys.stderr)
        if isinstance(error, subprocess.CalledProcessError):
            code = error.returncode if error.returncode > 0 else 128 - error.returncode
    finally:
        (out / 'run.exit').write_text(f'{code}\n')
    return code


if __name__ == '__main__':
    sys.exit(main())
