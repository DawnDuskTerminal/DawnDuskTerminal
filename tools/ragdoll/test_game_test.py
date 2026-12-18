"""核对直接启动的 GameTest 参数及其服务端记录，不启动游戏。"""
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

import game_test


class GameTestLaunchTest(unittest.TestCase):
    def test_selection(self):
        for script in ('run.py', 'live.py'):
            for args in ([], ['test'], ['test', 'ode'], ['test', 'jolt', 'rapier']):
                with self.assertRaisesRegex(SystemExit, script + ' test'):
                    game_test.parse_test_engine(args, script)
            for mode in ('compile', 'prepare', 'contacts', 'drag', 'jolt'):
                self.assertIsNone(game_test.parse_test_engine([mode], script))
        stale = ('-Dddt.ragdoll.joltSuite=true\n-Dddt.ragdoll.testEngine=jolt\n'
                 '-Dneoforge.enabledGameTestNamespaces=dawnduskterminaljolt\n')
        with patch.object(Path, 'read_text', return_value=stale):
            for engine in ('jolt', 'rapier', 'frostfleee'):
                chosen = game_test.parse_test_engine(['test', engine], 'run.py')
                args = game_test.vm_args(Path('.'), 'gameTestServer', 'legacy.txt', chosen)
                self.assertEqual(args.splitlines(), ['-Dneoforge.enabledGameTestNamespaces=dawnduskterminalragdoll',
                                                     f'-Dddt.ragdoll.testEngine={engine}'])
            for target in ('server', 'client'):
                self.assertNotIn('ragdoll.', game_test.vm_args(Path('.'), target, 'legacy.txt', None))

    def test_required_markers(self):
        with TemporaryDirectory() as out, patch.object(game_test.subprocess, 'run') as launch:
            launch.return_value.returncode = 0
            path = Path(out)
            log = 'RAGDOLL_SUITE engine=rapier mode=server\nAll 48 required tests passed'
            for text in (log.replace('rapier', 'jolt'), log.replace('48', '1'), ''):
                with patch.object(Path, 'read_text', return_value=text), self.assertRaises(SystemExit):
                    game_test.launch_test(path, 'rapier', 48)
            with patch.object(Path, 'read_text', return_value=log):
                game_test.launch_test(path, 'rapier', 48)
