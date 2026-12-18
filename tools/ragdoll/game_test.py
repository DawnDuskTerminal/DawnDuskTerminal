"""直接启动开发 GameTest 时，明确选择普通回归引擎并核对服务端结果。"""
import os
from pathlib import Path
import subprocess

from placement import SCENES


def parse_test_engine(argv, script):
    if argv and argv[0] != 'test':
        return None
    if len(argv) != 2 or argv[1] not in SCENES:
        raise SystemExit('请显式指定测试引擎 jolt、rapier 或 frostfleee。\n'
                         f'示例：uv run --offline --no-project tools/ragdoll/{script} test jolt')
    return argv[1]


def dependencies(md):
    cache = Path(os.environ.get('GRADLE_USER_HOME', Path.home() / '.gradle')) / 'caches/modules-2/files-2.1'
    twilight, = cache.glob('curse.maven/the-twilight-forest-227639/7797302/*/*7797302.jar')
    mixin, = cache.glob('io.github.llamalad7/mixinextras-neoforge/0.5.3/*/mixinextras-neoforge-0.5.3.jar')
    return cache, twilight, [twilight, mixin, md / 'artifacts/neoforge-21.1.252.jar']


def vm_args(md, target, legacy, engine):
    args = (md / f'{target}RunVmArgs.txt').read_text().replace(str(md / f'{target}LegacyClasspath.txt'), str(legacy))
    # 准备参数可能来自先前的专用套件，不能沿用当时的命名空间或选择。
    keys = ('-Dddt.ragdoll.testEngine=', '-Dddt.ragdoll.joltSuite=', '-Dneoforge.enabledGameTestNamespaces=')
    lines = [line for line in args.splitlines() if not line.startswith(keys)]
    if target == 'gameTestServer':
        if engine not in SCENES:
            raise ValueError('普通回归缺少有效引擎。')
        lines.extend(['-Dneoforge.enabledGameTestNamespaces=dawnduskterminalragdoll',
                      f'-Dddt.ragdoll.testEngine={engine}'])
    return '\n'.join(lines) + '\n'


def program_args(md, target, name):
    args = (md / f'{target}RunProgramArgs.txt').read_text() + '\n'
    if target == 'client':
        for instance in ('1', '2'):
            args = args.replace(f'--username\nRagdollTester{instance}\n', '')
        args += f'--username\nRagdollTester{name[-1]}\n'
    return args


def launch_test(directory, engine, count):
    log = directory / 'console.log'
    with log.open('w') as stream:
        result = subprocess.run(['java', '-Dstraight=' + os.getenv('STRAIGHT', 'false'), '@launch.args'],
                                cwd=directory, stdout=stream, stderr=subprocess.STDOUT)
    if result.returncode:
        raise SystemExit(result.returncode)
    text = log.read_text()
    for marker in (f'RAGDOLL_SUITE engine={engine} mode=server', f'All {count} required tests passed'):
        if marker not in text:
            raise SystemExit(f'{log} 缺少测试记录：{marker}')
