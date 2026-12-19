"""离线检查受限调度与证据拒绝条件，不启动构建或游戏。"""
from pathlib import Path
import unittest
from unittest.mock import patch

import audit
import regression
import test_live


class RegressionRoutesTest(unittest.TestCase):
    def test_rounds(self):
        engines = ('frostfleee',)
        expected = [(case, engine, 'client') for case in ('placement', 'motion') for engine in engines]
        expected += [('death', engine, side) for engine in engines for side in ('server', 'client')]
        self.assertEqual(audit.ROUNDS, expected)
        self.assertRaises(ValueError, audit.route, 'motion', 'frostfleee', 'server')
        self.assertRaises(ValueError, audit.route, 'death', 'jolt', 'server')
        self.assertEqual(audit.route('death', 'frostfleee', 'server')['solver'],
                         'com.dawnduskterminal.modules.creature.entity.FrostfleeeSolver')
        with patch.dict(audit.death.SERVER_SOLVERS):
            audit.death.SERVER_SOLVERS.pop('frostfleee')
            self.assertRaisesRegex(ValueError, '尚未核实', audit.route, 'death', 'frostfleee', 'server')

    def test_prepare(self):
        out = Path('in-memory')
        flags = {'placement': [], 'motion': ['--motion'], 'death': ['--death']}
        with (patch.object(Path, 'mkdir'), patch.dict(regression.os.environ),
              patch.object(regression, 'execute', side_effect=InterruptedError) as execute):
            for case, engine, side in audit.ROUNDS:
                self.assertRaises(InterruptedError, regression.live, out, case, engine, side, out / 'build', {}, True)
                stage, name, command = execute.call_args.args
                self.assertEqual(stage, out / f'{case}-{engine}-{side}')
                self.assertEqual(name, 'prepare')
                self.assertEqual(command[3:], [engine, f'--side={side}', '--restricted', *flags[case]])

    def test_backend(self):
        run = Path('run')
        solver = audit.route('death', 'frostfleee', 'server')['solver']
        header = 'seed=471203 requested=frostfleee engine=frostfleee side=server'
        line = f'active8 id class {solver} class com.example.Rig class loader\n'
        with patch.object(Path, 'read_text', return_value=f'{header}\n{line}'):
            regression.backend(run, 'frostfleee', solver)
        for invalid in (
                f'junk\n{line}',
                f'{header.replace("requested=frostfleee", "requested=jolt")}\n{line}',
                f'{header.replace("engine=frostfleee", "engine=jolt")}\n{line}',
                f'{header.replace("side=server", "side=client")}\n{line}',
                f'{header.replace("seed=471203", "seed=1")}\n{line}',
                f'{header}\n',
                f'{header}\n{line.replace(solver, audit.route("motion", "frostfleee", "client")["solver"])}'):
            with patch.object(Path, 'read_text', return_value=invalid), self.assertRaises(ValueError):
                regression.backend(run, 'frostfleee', solver)

    def test_performance_rejects_invalid_launch(self):
        out = Path('in-memory')
        build = out / 'checks/check-1/build'
        with (patch.object(Path, 'mkdir'), patch.dict(regression.os.environ),
              patch('server_load.prepare', return_value=out / 'server-jolt/live-1') as prepare,
              patch.object(regression, 'live_args', side_effect=ValueError('proxy')) as check,
              patch('server_load.launch') as launch):
            meta = dict(mode='performance', port=12345)
            self.assertRaisesRegex(ValueError, 'proxy', regression.performance, out, build, meta, True)
            prepare.assert_called_once_with('frostfleee', restricted=True)
            check.assert_called_once_with(prepare.return_value, build, meta, True)
            launch.assert_not_called()
            self.assertEqual(regression.os.environ['CHECK_OUT'], str(build.parent))

    def test_replay(self):
        out = Path('in-memory')
        rounds = [audit.route(*item) for item in audit.ROUNDS]
        meta = dict(mode='live', port=12345, source='fixture', rounds=rounds)
        folders = [out / '-'.join(item) for item in audit.ROUNDS]
        main = {item['solver'].replace('.', '/') + '.class': b'fixture' for item in rounds}
        frost = audit.ROUNDS.index(('death', 'frostfleee', 'server'))
        forged = rounds.copy()
        forged[frost] = dict(rounds[frost], solver=audit.placement.SCENES['frostfleee'])
        with (patch.object(regression, 'source_id', return_value='fixture'),
              patch.object(regression, 'gradle', return_value=out),
              patch.object(regression, 'classes', return_value=main),
              patch.object(regression, 'live') as live,
              patch.object(Path, 'is_dir', return_value=True),
              patch.object(Path, 'iterdir', return_value=folders)):
            regression.regression(out, meta, False)
            self.assertEqual([c.args[1:4] for c in live.call_args_list], audit.ROUNDS)
            for bad in (rounds[:-1], rounds[::-1], [dict(rounds[0], solver='wrong'), *rounds[1:]], forged):
                self.assertRaises(ValueError, regression.regression, out, dict(meta, rounds=bad), False)
            with patch.dict(main):
                main.pop(rounds[frost]['solver'].replace('.', '/') + '.class')
                self.assertRaises(ValueError, regression.regression, out, meta, False)
            folders.pop()
            self.assertRaises(ValueError, regression.regression, out, meta, False)

    def test_probes(self):
        run, build = Path('run'), Path('build')
        modules = dict(death=audit.death, placement=audit.placement, motion=audit.motion)
        for case, engine, side in audit.ROUNDS:
            with self.subTest(case=case, engine=engine, side=side):
                files = test_live.LiveTest().instrument(modules[case], engine, side)
                files['route.txt'] = f'{engine} {side}'
                with (patch.object(Path, 'read_text', lambda p: files[p.name]),
                      patch.object(Path, 'is_file', return_value=True),
                      patch.object(Path, 'exists', return_value=False),
                      patch.object(Path, 'read_bytes', return_value=b'\xca\xfe\xba\xbe')):
                    audit.live_probes(run, build, case, engine, side)
                    with patch.dict(files, {'route.txt': 'wrong'}):
                        self.assertRaises(ValueError, audit.live_probes, run, build, case, engine, side)
                    files['DeathRagdoll.java'] = ''
                    self.assertRaises(ValueError, audit.live_probes, run, build, case, engine, side)

    def test_result(self):
        run = Path('run')
        for case, module in [('death', audit.death), ('motion', audit.motion), ('placement', audit.placement)]:
            with patch.object(module, 'check') as check:
                text = audit.result(run, case, 'frostfleee', 'client')
                check.assert_called_once_with(run, 'frostfleee', 'client')
                self.assertIn(audit.placement.SCENES['frostfleee'], text)
        with patch.object(Path, 'read_bytes', return_value=b'unexpected'):
            self.assertRaisesRegex(ValueError, 'tickets.tsv', audit.result, run, 'death', 'frostfleee', 'server')


if __name__ == '__main__':
    unittest.main()
