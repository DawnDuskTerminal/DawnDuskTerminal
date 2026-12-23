"""仅核对插桩与校验逻辑，不编译或启动游戏，也不写入证据目录。"""
from pathlib import Path
import unittest
from unittest.mock import patch

import contact_probe
import corpse_probe
import sync_load
import death
import drag_probe
import motion
import placement


BASE = Path(__file__).resolve().parent
ROOT = BASE.parents[1]
CORPSE = ROOT / 'src/main/java/com/dawnduskterminal/modules/creature/entity/RagdollCorpseEntity.java'


class LiveTest(unittest.TestCase):
    def test_default_side(self):
        self.assertEqual(placement.resolve_side('frostfleee'), 'client')
        self.assertEqual(placement.resolve_side('frostfleee', 'server'), 'server')
        self.assertRaises(ValueError, placement.resolve_side, 'jolt')
        self.assertRaises(ValueError, placement.resolve_side, 'frostfleee', 'off')
        self.assertRaises(ValueError, placement.local_scene, 'frostfleee', 'server')
        self.assertRaises(ValueError, placement.resolve_side, 'other', 'client')

    def test_solver(self):
        solver = 'com.dawnduskterminal.modules.creature.entity.FrostfleeeSolver'
        steps = [['source', 'corpse', str(tick), 'frostfleee', solver] for tick in range(10, 13)]
        self.assertEqual(death.check_solver(steps, 'source', 'corpse', 'frostfleee', 10, 12), solver)
        for invalid in ([], steps[1:], steps[:1] + steps[2:], steps + steps[-1:],
                        [row[:-1] + ['unknown.FrostfleeeSolver'] for row in steps],
                        [row[:3] + ['frostfleee', placement.SCENES['frostfleee']] for row in steps]):
            self.assertRaises(ValueError, death.check_solver, invalid, 'source', 'corpse', 'frostfleee', 10, 12)
        for source, corpse, engine in [('other', 'corpse', 'frostfleee'), ('source', 'other', 'frostfleee'),
                                       ('source', 'corpse', 'jolt'), ('source', 'corpse', 'unknown')]:
            self.assertRaises(ValueError, death.check_solver, steps, source, corpse, engine, 10, 12)

    def instrument(self, module, *options):
        run = BASE / 'in-memory'
        read, exists = Path.read_text, Path.exists
        files = {run / 'Driver.java': (BASE / 'Driver.java.inc').read_text()}
        with (patch.object(Path, 'read_text', lambda p: files[p] if p in files else read(p)),
              patch.object(Path, 'exists', lambda p: p in files or exists(p)),
              patch.object(Path, 'write_text', lambda p, text: files.__setitem__(p, text))):
            corpse_probe.instrument_live(CORPSE, run / CORPSE.name)
            sources = module.instrument(ROOT, run, *options)
        self.assertEqual(len(set(sources)), len(sources))
        self.assertTrue(all(p.parent == run for p in files))
        return {p.name: text for p, text in files.items()}

    def test_pose_probes(self):
        run = BASE / 'in-memory'
        with patch.object(Path, 'write_text') as write:
            corpse_probe.instrument_live(CORPSE, run / CORPSE.name)
            live = write.call_args.args[0]
            sync_load.instrument_corpse(run)
            sync = write.call_args.args[0]
        for text, probe in [(live, 'Live.frames.println('), (sync, 'SyncMeter.decoded(')]:
            self.assertEqual(text.count(probe), 1)
            start = text.index('CompoundTag pose = entityData.get(POSE);')
            end = text.index('\n            }\n        } else if (ARMOR.equals(key))', start)
            decoded = text[start:end]
            self.assertIn('Frame frame = Frame.decode(pose, skeleton);\n            if (frame != null) {', decoded)
            self.assertIn('blend.offer(frame, pose.getLong("sampleTick"), tickCount);', decoded)
            self.assertIn('blend.offer(frame);\n                }', decoded)
            self.assertLess(decoded.index('blend.offer(frame);'), decoded.index(probe))
        self.assertEqual(live.count('Live.poses.println('), 1)
        self.assertIn(r'+pose+"\t"+frame.encode());', live)
        self.assertIn('pose.putLong("sampleTick", level().getGameTime());\n'
                      '        SyncMeter.ids.put(getId(),frame.source());\n'
                      '        entityData.set(POSE, pose);', sync)
        self.assertIn('if (level().isClientSide()) SyncMeter.decoded(getId(),level().getGameTime(),pose);', sync)

    def test_pose_markers_rejected(self):
        run = BASE / 'in-memory'
        original = CORPSE.read_text()
        for marker in ('receivedAt = tickCount;', 'entityData.set(POSE, pose);'):
            for text in (original.replace(marker, ''), original + marker):
                with (self.subTest(marker=marker, count=text.count(marker)),
                      patch.object(Path, 'read_text', return_value=text), patch.object(Path, 'write_text') as write):
                    self.assertRaisesRegex(ValueError, '观测点不唯一', sync_load.instrument_corpse, run)
                    if marker == 'receivedAt = tickCount;':
                        self.assertRaisesRegex(ValueError, '观测点不唯一', corpse_probe.instrument_live,
                                               CORPSE, run / CORPSE.name)
                    write.assert_not_called()

    def test_contacts_and_drag(self):
        contact = self.instrument(contact_probe)
        self.assertIn('doll.rig.position(doll.skeleton.root())', contact['RagdollPhysicsWorld.java'])
        self.assertEqual(contact['FrostfleeeSolver.java'].count('RagdollSolver.applied('), 1)
        drag = self.instrument(drag_probe)
        self.assertIn('rig.addVelocity(grip.part, delta, Vec3.ZERO);', drag['RagdollPhysicsWorld.java'])
        self.assertEqual(drag['FrostfleeeSolver.java'].count('RagdollSolver.measured('), 1)
        self.assertEqual(drag['LivingArmorCorpseRenderer.java'].count('Live.trace.println('), 2)

    def test_death(self):
        self.assertEqual(len({case[1] for case in death.CASES}), 14)
        self.assertEqual(death.CASES[15][1], 'GHASLIME_HATCHLING')
        for engine in placement.SCENES:
            for side in ('server', 'client'):
                with self.subTest(engine=engine, side=side):
                    files = self.instrument(death, engine, side)
                    self.assertIn(f'ENGINE = "{engine}"', files['Live.java'])
                    self.assertIn(f'SIDE = "{side}"', files['Live.java'])
                    world = files['RagdollPhysicsWorld.java']
                    self.assertIn('solver.getClass().getName()', world)
                    self.assertLess(world.index('solver.step();'), world.index('Live.solvers.println('))
                    self.assertEqual('tracking(mc)' in files['Driver.java'], side == 'server')
                    self.assertEqual(r'Live.connection+"\t"+getUUID());' in files[CORPSE.name], side == 'server')
                    self.assertEqual('body.measure(' in files['DeathRagdoll.java'], side == 'client')
                    self.assertEqual('tickets.println' in files['RagdollClients.java'], side == 'client')
                    self.assertEqual(files['LivingArmorCorpseRenderer.java'].count('Driver.watch('), 2)

    def test_local(self):
        for module in (placement, motion):
            for engine in placement.SCENES:
                with self.subTest(module=module.__name__, engine=engine):
                    files = self.instrument(module, engine, 'client')
                    self.assertIn('ddt ragdoll mode client', files['Live.java'])
                    self.assertIn('world.getClass().getName()', files['DeathRagdoll.java'])
                    self.assertEqual('motion.tsv' in files['Live.java'], module == motion)


if __name__ == '__main__':
    unittest.main()
