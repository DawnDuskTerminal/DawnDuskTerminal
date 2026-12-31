"""离线检查发布工作流的分支判断与发布条件，不执行检出、版本递增或发布步骤。"""

from pathlib import Path
import re
import subprocess
import textwrap
import unittest


def workflow(name):
    path = Path(__file__).resolve().parents[1] / '.github/workflows' / name
    return '\n'.join(line for line in path.read_text(encoding='utf-8').splitlines()
                     if not line.lstrip().startswith('#'))


def job(text, name):
    body = text.split(f'\n  {name}:\n', 1)[1]
    return re.split(r'\n  \S', body, maxsplit=1)[0]


def gate(body):
    condition = re.search(r'^    if: >-\n((?:      .+\n)+)', body, re.MULTILINE)
    return ' '.join(condition[1].split())


WORKFLOW = workflow('release.yml')
GAMETEST = workflow('gametest.yml')
CLASSIFY = job(WORKFLOW, 'classify')
BUMP_JOB = job(WORKFLOW, 'bump-version')
BUILD = job(WORKFLOW, 'build')
CALL = job(WORKFLOW, 'gametest')
RELEASE = job(WORKFLOW, 'release')
GUARD = textwrap.dedent(CLASSIFY.split('        run: |\n', 1)[1])


class ReleaseBranchTest(unittest.TestCase):
    def test_exact_main_ref(self):
        for ref, expected in {
            'refs/heads/main': 'is_main=true',
            'refs/heads/Main': 'is_main=false',
            'refs/heads/MAIN': 'is_main=false',
            'refs/heads/topic/main': 'is_main=false',
            'refs/tags/main': 'is_main=false',
        }.items():
            with self.subTest(ref=ref):
                result = subprocess.run(
                    ['/bin/bash', '-eu', '-o', 'pipefail', '-c', GUARD],
                    env={'GITHUB_REF': ref, 'GITHUB_OUTPUT': '/dev/stdout', 'PATH': '/dev/null'},
                    capture_output=True, text=True, check=True,
                )
                self.assertEqual(result.stdout.strip(), expected)

    def test_bump_and_build_gates(self):
        self.assertIn('permissions: {}', CLASSIFY)
        self.assertIn("if: needs.classify.outputs.is_main == 'true'", BUMP_JOB)
        guard = gate(BUILD)
        self.assertIn("needs.classify.result == 'success'", guard)
        self.assertIn("needs.classify.outputs.is_main == 'false' && needs.bump-version.result == 'skipped'", guard)
        # 主分支前移时，递增步骤不输出提交，构建不得退回原提交。
        self.assertIn('commit: ${{ steps.bump.outputs.commit }}', BUMP_JOB)
        self.assertIn("needs.bump-version.result == 'success' && needs.bump-version.outputs.commit != ''", guard)

    def test_build_checks(self):
        self.assertRegex(BUILD, r'(?m)^      - name: .+\n        run: python3 tools/check_worldgen_refs\.py$')
        self.assertIn("        run: python3 -m unittest discover -s tools -p 'test_*.py' -v", BUILD.splitlines())
        self.assertNotIn('continue-on-error:', BUILD)

    def test_build_commit_is_tested(self):
        self.assertIn('ref: ${{ needs.bump-version.outputs.commit || github.sha }}', BUILD)
        self.assertIn('echo "commit=$(git rev-parse HEAD)" >> "$GITHUB_OUTPUT"', BUILD)
        self.assertIn('commit: ${{ steps.release.outputs.commit }}', BUILD)
        self.assertIn('    needs: build', CALL.splitlines())
        self.assertEqual(gate(CALL), "${{ !cancelled() && needs.build.result == 'success' && "
                                    "needs.build.outputs.commit != '' }}")
        self.assertIn('uses: ./.github/workflows/gametest.yml', CALL)
        self.assertIn('commit: ${{ needs.build.outputs.commit }}', CALL)
        for name in ('gametest', 'gametest-c2me', 'gametest-isolated'):
            with self.subTest(job=name):
                body = job(GAMETEST, name)
                checkout = body.split('uses: actions/checkout@', 1)[1].split('      - name:', 1)[0]
                self.assertIn('ref: ${{ inputs.commit || github.sha }}', checkout)
                self.assertNotIn('continue-on-error:', body)
                self.assertNotIn('if:', body.split('      - name: Upload log', 1)[0])

    def test_all_gametests_required(self):
        interface = ' '.join(GAMETEST.split('  workflow_call:', 1)[1].split('permissions:', 1)[0].split())
        self.assertIn("tested_commit: value: >- ${{ jobs.gametest.result == 'success' && "
                      "jobs.gametest-c2me.result == 'success' && jobs.gametest-isolated.result == 'success' && "
                      "inputs.commit || '' }}", interface)

    def test_release_requires_matching_commit(self):
        self.assertIn('    needs: [ build, gametest ]', RELEASE.splitlines())
        self.assertEqual(gate(RELEASE), "${{ !cancelled() && needs.build.result == 'success' && "
                         "needs.gametest.result == 'success' && needs.build.outputs.commit != '' && "
                         "needs.gametest.outputs.tested_commit == needs.build.outputs.commit }}")
        self.assertIn('RELEASE_COMMIT: ${{ needs.build.outputs.commit }}', RELEASE)


if __name__ == '__main__':
    unittest.main()
