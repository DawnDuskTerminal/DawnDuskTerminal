"""核对 GameTest 的默认批次、隔离批次与构建工作流中的世界生成检查。"""

import re
import unittest
from collections import Counter, defaultdict
from pathlib import Path
from tempfile import TemporaryDirectory

from check_docs import SOURCE_TOKEN, source_code

ROOT = Path(__file__).resolve().parents[1]
WORKFLOWS = ROOT / '.github/workflows'
NAMESPACE = r'[a-z0-9_.-]+'


def required(pattern, text, description):
    matches = re.findall(pattern, text, re.MULTILINE)
    if len(matches) != 1:
        raise AssertionError(f'无法唯一解析{description}。')
    return matches[0]


def declared_namespaces(java):
    constants = defaultdict(list)
    declarations = []
    # 跳过注释和字符串中的示例。方法级的非空 templateNamespace 优先于类注解。
    annotations = re.compile(
        SOURCE_TOKEN.pattern + r'|@(?:\w+\.)*(GameTestHolder|GameTest)\b(?:\s*\(([^)]*)\))?', re.DOTALL)
    for path in java.rglob('*.java'):
        code = source_code(path)
        for field, value in re.findall(
                rf'\bstatic\s+final\s+String\s+(\w+)\s*=\s*"({NAMESPACE})"\s*;', code):
            constants[f'{path.stem}.{field}'].append(value)
        if '@' not in code or 'GameTest' not in code:
            continue
        for annotation in annotations.finditer(code):
            kind, args = annotation.groups()
            if kind == 'GameTestHolder':
                declarations.append((path, re.sub(r'^\s*value\s*=', '', args or '').strip()))
            elif kind == 'GameTest':
                override = re.search(r'(?:^|,)\s*templateNamespace\s*=\s*([^,]+)', args or '')
                if override and override[1].strip() != '""':
                    declarations.append((path, override[1].strip()))

    namespaces = set()
    for path, expression in declarations:
        literal = re.fullmatch(rf'"({NAMESPACE})"', expression)
        if literal:
            namespaces.add(literal[1])
            continue
        key = expression if '.' in expression else f'{path.stem}.{expression}'
        if len(constants[key]) != 1:
            raise AssertionError(f'{path}：无法唯一解析测试命名空间 {expression!r}。')
        namespaces.add(constants[key][0])
    return namespaces


def default_namespaces():
    properties = (ROOT / 'gradle.properties').read_text(encoding='utf-8')
    mod_id = required(rf'^mod_id=({NAMESPACE})$', properties, '模组标识')
    gradle = source_code(ROOT / 'build.gradle')
    defaults = required(
        r"^def gameTestNamespaces = project\.findProperty\('gametest_namespaces'\) \?:\s*"
        r'"([^"\n]+)"$', gradle, 'Gradle 默认命名空间')
    required(r"^ +systemProperty 'neoforge\.enabledGameTestNamespaces', gameTestNamespaces$",
             gradle, 'GameTest 命名空间设置')
    return defaults.replace('${mod_id}', mod_id).split(',')


def workflow_job(workflow, name):
    return required(rf'^  {re.escape(name)}:\n((?:    .*\n|\n)*    .*)', workflow, f'工作流任务 {name}')


def isolated_namespaces(workflow):
    job = workflow_job(workflow, 'gametest-isolated')
    suites = required(rf'^      matrix:\n        suite: \[({NAMESPACE}(?:, *{NAMESPACE})*)\]\n    steps:$',
                      job, '隔离矩阵')
    suites = [suite.strip() for suite in suites.split(',')]
    missing = {'expo', 'native', 'worldgensurvey'} - set(suites)
    if missing:
        raise AssertionError(f'必须单独执行以下批次：{sorted(missing)}。')
    suite_var = re.escape('${{ matrix.suite }}')
    prefix = required(
        r'^        run: >-\n          \./gradlew runGameTestServer\n'
        rf'          -Pgametest_namespaces=({NAMESPACE}){suite_var}\n'
        rf'          -Pgametest_directory=run/gametest-{suite_var}\n'
        r'          --no-daemon --stacktrace$', job, '使用 matrix.suite 的隔离测试命令')
    return [prefix + suite for suite in suites]


def check_coverage(holders, defaults, isolated):
    counts = Counter(defaults + isolated)
    for name, count in counts.items():
        if not re.fullmatch(NAMESPACE, name):
            raise AssertionError(f'无法解析 GameTest 命名空间：{name!r}。')
        if count > 1:
            raise AssertionError(f'GameTest 批次重叠：{name}。')
    missing = holders - counts.keys()
    if missing:
        raise AssertionError(f'GameTest 未覆盖以下命名空间：{sorted(missing)}。')
    unused = counts.keys() - holders
    if unused:
        raise AssertionError(f'以下命名空间没有对应的测试声明：{sorted(unused)}。')


class GameTestCoverageTests(unittest.TestCase):
    def test_worldgen_refs_in_build(self):
        workflow = (WORKFLOWS / 'build.yml').read_text(encoding='utf-8')
        build = workflow_job(workflow, 'build')
        self.assertNotIn('continue-on-error:', build)
        self.assertRegex(build,
                         r'(?m)^      - name: .+\n        run: python3 tools/check_worldgen_refs\.py$')

    def test_gametest_coverage(self):
        workflow = (WORKFLOWS / 'gametest.yml').read_text(encoding='utf-8')
        for name in ('gametest', 'gametest-c2me'):
            job = workflow_job(workflow, name)
            self.assertRegex(job, r'(?m)^        run: \./gradlew runGameTestServer --no-daemon --stacktrace$')
            if name == 'gametest-c2me':
                self.assertIn('run: ./gradlew prepareGameTestC2me ', job.split('runGameTestServer', 1)[0])
        check_coverage(declared_namespaces(ROOT / 'src/main/java'), default_namespaces(),
                       isolated_namespaces(workflow))

    def test_fixed_isolated_namespace(self):
        workflow = (WORKFLOWS / 'gametest.yml').read_text(encoding='utf-8')
        fixed = re.sub(r'-Pgametest_namespaces=.+', '-Pgametest_namespaces=fixed', workflow)
        with self.assertRaisesRegex(AssertionError, r'matrix\.suite'):
            isolated_namespaces(fixed)

    def test_missing_namespace(self):
        with self.assertRaisesRegex(AssertionError, '未覆盖.*extra'):
            check_coverage({'base', 'extra'}, ['base'], [])

    def test_overlapping_namespace(self):
        with self.assertRaisesRegex(AssertionError, '重叠.*base'):
            check_coverage({'base'}, ['base'], ['base'])

    def test_method_namespace(self):
        with TemporaryDirectory() as directory:
            java = Path(directory)
            (java / 'Example.java').write_text(
                '// @GameTestHolder("disabled")\n@GameTestHolder("base") class Example {\n'
                '    @GameTest(template = "empty", templateNamespace = "extra") void check() {}\n'
                '    @GameTest(templateNamespace = "") void inherited() {}\n}', encoding='utf-8')
            self.assertEqual(declared_namespaces(java), {'base', 'extra'})

    def test_unknown_constant(self):
        with TemporaryDirectory() as directory:
            java = Path(directory)
            (java / 'Example.java').write_text('@GameTestHolder(Other.UNKNOWN)', encoding='utf-8')
            with self.assertRaisesRegex(AssertionError, '无法唯一解析.*Other.UNKNOWN'):
                declared_namespaces(java)


if __name__ == '__main__':
    unittest.main()
