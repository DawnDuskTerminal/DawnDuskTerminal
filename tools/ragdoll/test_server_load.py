"""离线校验专服采样参数及结果，不启动游戏。"""
from contextlib import redirect_stderr
from io import StringIO
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

import server_load
import sync_load


class ServerLoadTest(unittest.TestCase):
    def test_arguments(self):
        self.assertEqual(vars(server_load.arguments([])), {'engine': 'jolt', 'side': 'server'})
        for engine in ('jolt', 'rapier', 'frostfleee'):
            options = server_load.arguments(['--engine', engine, '--side', 'server'])
            self.assertEqual((options.engine, options.side), (engine, 'server'))
        for args in (['--engine', 'ode'], ['--side', 'client'], ['--side', 'off']):
            with redirect_stderr(StringIO()), self.assertRaises(SystemExit):
                server_load.arguments(args)

    def test_instrument(self):
        for engine in ('jolt', 'rapier', 'frostfleee'):
            with self.subTest(engine=engine), TemporaryDirectory() as out:
                files = {p.name: p.read_text() for p in server_load.instrument(Path(out), engine)}
                self.assertIn(f'RagdollBackend.valueOf("{engine.upper()}")', files['ServerLoad.java'])
                self.assertIn('solver.getClass().getName()', files['ServerLoad.java'])
                world = files['RagdollPhysicsWorld.java']
                self.assertEqual(world.count('            ServerLoad.sample('), 1)
                self.assertEqual(world.count('entity.publish(frame); ServerLoad.frames++;'), 1)
                self.assertEqual(world.count('solver.step();'), 1)
                start = world.index('int previous = ServerLoad.enter(2);')
                step = world.index('solver.step();', start)
                self.assertIn('ServerLoad.enter(previous);', world[start:step])
                end = world.index('ServerLoad.enter(2);', step)
                self.assertIn('ServerLoad.solverNs +=', world[step:end])
                self.assertIn('ServerLoad.enter(previous);', world[end:world.index('pushMobs();', end)])

    def test_duplicate_step_rejected(self):
        read = Path.read_text
        def duplicate(path):
            return read(path) + ('\n            solver.step();' if path.name == 'RagdollPhysicsWorld.java' else '')

        with TemporaryDirectory() as out, patch.object(Path, 'read_text', duplicate):
            self.assertRaisesRegex(ValueError, '唯一观测点', server_load.instrument, Path(out), 'jolt')

    def test_ticks(self):
        options = server_load.arguments(['--engine', 'rapier'])
        header = 'scene,age,players,seen,engine,side,solverSteps,solverNs,tickNs,frames\n'
        ticks = header + ''.join(f'active8,{age},0,8,rapier,server,2,17,100,1\n' for age in range(-80, 140))

        def check(text, done='ok'):
            with patch.object(Path, 'read_text', return_value=done), patch.object(Path, 'open', return_value=StringIO(text)):
                server_load.validate(Path('.'), options, [('active8', 0)])

        check(ticks)
        with self.assertRaises(ValueError):
            check(ticks, '')
        for invalid in (header, ticks[:-40], ticks.replace('rapier', 'jolt', 1), ticks.replace('server', 'client', 1),
                        ticks.replace('2,17,100', '0,0,100'), ticks.replace('100,1', '100,0')):
            with self.assertRaises(ValueError):
                check(invalid)

    def test_decoded_poses(self):
        wire = 'window,scene,age,failed,pending,writes,ok,frames,poseBytes,bytes\n' + ''.join(
            f'{age+80},active_p2r1_8,{age},0,0,1,1,1,20,30\n' for age in range(-80, 140))
        poses = 'window,id,source,hash\n80,42,source,11\n'
        received = 'id,source,hash\n42,source,11\n'

        def check(second):
            files = map(StringIO, (wire, poses, received, wire, poses, second))
            with patch.object(sync_load, 'scenes', return_value=[('active_p2r1_8', 2)]), patch.object(Path, 'open', side_effect=files):
                sync_load.validate_sync(Path('.'))

        check(received)
        for invalid in ('', received.replace('11', '12')):
            with self.assertRaises(ValueError):
                check(invalid)


if __name__ == '__main__':
    unittest.main()
