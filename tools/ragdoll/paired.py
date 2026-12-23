"""在固定提交的临时副本中运行森林游侠配对压测。"""
import argparse
import csv
import hashlib
import math
from pathlib import Path
import shlex
import statistics
import subprocess
import tarfile
import tempfile

ROOT = Path(__file__).resolve().parents[2]
BASE = 'bc47d04431f8e7789719085463e6d79c159eb6de'
JAVA = Path('src/ragdollDev/java/com/dawnduskterminal')
WORLD = JAVA / 'modules/creature/entity/RagdollPhysicsWorld.java'
TEST = JAVA / 'gametest/RangerCorpseTests.java'
POSE = WORLD.with_name('RangerRagdollPose.java')
PROBE = Path('tools/ragdoll/RagdollPhysicsProbe.java')
SCENES = (8, 32, 6, 8)
FIELDS = 'scene age tick_ns total_ns terrain_ns collision_ns solve_ns publish_ns active sleeping pairs inter active_mask'.split()

# 只在隔离副本中替换测试入口，复用原有的生成与死亡流程。
FIXTURE = '''
    @GameTest(template = "ddt_large", timeoutTicks = 2200)
    public static void paired(GameTestHelper helper) {
        for (int i = 0; i < 4; i++) {
            int scene = i;
            helper.runAfterDelay(10 + 520 * i, () -> setup(helper, scene));
        }
        helper.runAfterDelay(2090, () -> {
            for (String row : rows) System.out.println("DDT_SAMPLE " + row);
            helper.succeed();
        });
    }

    private static final java.util.List<String> rows = new java.util.ArrayList<>();
    private static int scene, age;
    private static long start;

    @net.neoforged.bus.api.SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void before(net.neoforged.neoforge.event.tick.ServerTickEvent.Pre event) {
        start = System.nanoTime();
        RagdollPhysicsWorld.measurement = null;
    }

    @net.neoforged.bus.api.SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void after(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        long tick = System.nanoTime() - start;
        if (RagdollPhysicsWorld.measurement == null) return;
        int warmup = scene < 2 ? 300 : 100;
        if (++age > warmup && age <= warmup + (scene < 2 ? 150 : 100)) {
            rows.add(scene + " " + age + " " + tick + " " + RagdollPhysicsWorld.measurement);
        }
    }

    private static void setup(GameTestHelper helper, int index) {
        scene = index;
        age = 0;
        org.ode4j.ode.internal.Misc.dRandSetSeed(591L);
        System.out.println("DDT_ORIGIN " + index + " " + helper.absolutePos(BlockPos.ZERO)
                + " seed=" + helper.getLevel().getSeed());
        for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 30, 1, 30)) helper.setBlock(pos, Blocks.STONE);
        int n = new int[]{8, 32, 6, 8}[index];
        if (index < 2) {
            for (int i = 0; i < n; i++) dropRanger(helper, 4.5 + i % 8 * 3, 2.1, 5.5 + i / 8 * 6, 0);
        } else {
            for (BlockPos pos : BlockPos.betweenClosed(14, 2, 13, 16, 5, 17)) {
                if (pos.getX() != 15 || pos.getZ() == 13 || pos.getZ() == 17) helper.setBlock(pos, Blocks.STONE);
            }
            for (int i = 0; i < n; i++) {
                dropRanger(helper, 15.5, 2.1 + 2.1 * (i / 3), 14.5 + i % 3, i % 2 * 180);
            }
        }
    }
'''


ENTITY = WORLD.with_name('RangerCorpseEntity.java')
MIXIN = Path('src/ragdollDev/java/com/dawnduskterminal/mixin/ragdoll/RagdollEntityMoveMixin.java')
MIXIN_JSON = Path('src/ragdollDev/resources/dawnduskterminal.ragdoll.mixins.json')
# 行为副本还携带只对开发源集生效的移动注入与阻力实现。
BEHAVIOR_FILES = (WORLD, POSE, TEST, ENTITY, MIXIN, MIXIN_JSON, Path('build.gradle'))

# 质心与半径按原质量加权，胶囊圆柱长度由原轴向总跨度扣除两个端帽得到。
ARMS8 = {
    ENTITY: [
        ('0.215F, 1.30F, 0),\n        LEFT_FOREARM("LeftForeArm", -0.32F, 1.02F', '0.26F, 1.18F'),
        ('0.215F, 1.30F, 0),\n        RIGHT_FOREARM("RightForeArm", 0.32F, 1.02F', '0.26F, 1.18F'),
    ],
    WORLD: [
        ('            join(Segment.LEFT_ARM, Segment.LEFT_FOREARM, -0.26F, 1.17F, true, false);\n', ''),
        ('            join(Segment.RIGHT_ARM, Segment.RIGHT_FOREARM, 0.26F, 1.17F, true, false);\n', ''),
        ('case LEFT_ARM, RIGHT_ARM, LEFT_SHIN, RIGHT_SHIN -> 0.075;',
         'case LEFT_SHIN, RIGHT_SHIN -> 0.075;'),
        ('case LEFT_FOREARM, RIGHT_FOREARM -> 0.065;', 'case LEFT_ARM, RIGHT_ARM -> 0.070714;'),
        ('case LEFT_ARM, RIGHT_ARM, LEFT_FOREARM, RIGHT_FOREARM -> 0.16;',
         'case LEFT_ARM, RIGHT_ARM -> 0.45761;'),
        ('case LEFT_ARM, RIGHT_ARM -> 0.6;\n                case LEFT_FOREARM, RIGHT_FOREARM -> 0.45;',
         'case LEFT_ARM, RIGHT_ARM -> 1.05;'),
        ('case LEFT_ARM, LEFT_FOREARM ->', 'case LEFT_ARM ->'),
        ('case RIGHT_ARM, RIGHT_FOREARM ->', 'case RIGHT_ARM ->'),
    ],
    PROBE: [
        ('DBody arm = capsule(tag, armX, y, z + 0.08, 0.072, 0.18, 0.6, vx);',
         'DBody arm = capsule(tag, armX, y, z - 0.03142857, 0.066857, 0.433286, 1.05, vx);'),
        ('                DBody forearm = capsule(tag, armX, y, z - 0.18, 0.06, 0.17, 0.45, vx);\n', ''),
        ('                hinge(arm, forearm, armX, y, z - 0.05, -0.12, 1.7);\n', ''),
    ],
}
ITER32 = {p: [('setQuickStepNumIterations(48)', 'setQuickStepNumIterations(32)')] for p in (WORLD, PROBE)}


SLEEP_SKIP = {WORLD: [
    ('        for (int i = 0; i < SUBSTEPS; i++) {', '''        int steps = corpses.stream().allMatch(Doll::isSleeping) ? 0 : SUBSTEPS;
        for (int i = 0; i < steps; i++) {'''),
    ('                boxes.add(geom);', '''                wakeTouching(geom.getAABB());
                boxes.add(geom);'''),
]}

SLEEP_TESTS = '''    @GameTest(template = "ddt_empty", batch = "ragdoll_insert", timeoutTicks = 260)
    public static void newTerrainLiftsSleepingCorpse(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        ForestRangerEntity source = dropRanger(helper, 7.5, 2.05, 8.2, 180);
        whenSleeping(helper, source, corpse -> {
            double y = corpse.currentPose().root().y;
            setFloor(helper, 2, Blocks.STONE_SLAB);
            helper.runAfterDelay(25, () -> {
                double rise = corpse.currentPose().root().y - y;
                helper.assertTrue(!corpse.isRemoved() && rise >= 0.35, "新增半砖后躯干应上升至少 0.35 格，实际：" + rise);
                helper.succeed();
                corpse.discard();
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_idle", timeoutTicks = 520)
    public static void sleepingCorpsePublishesAndExpires(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        ForestRangerEntity source = dropRanger(helper, 7.5, 2.05, 8.2, 180);
        helper.runAtTickTime(300, () -> {
            RangerCorpseEntity corpse = corpseFor(helper, source);
            helper.assertTrue(RagdollPhysicsWorld.isSleeping(corpse), "尸体应已进入物理休眠");
            RangerCorpseEntity late = new RangerCorpseEntity(RangerCorpse.TYPE.get(), helper.getLevel());
            late.getEntityData().assignValues(corpse.getEntityData().getNonDefaultValues());
            helper.assertTrue(corpse.currentPose().still() && corpse.currentPose().equals(late.interpolatedPose(0)),
                    "休眠后应发布静止姿态，迟到观察者应直接恢复该姿态");
            helper.runAtTickTime(500, () -> helper.assertTrue(!corpse.isRemoved()
                    && RagdollPhysicsWorld.isSleeping(corpse), "寿命届满前尸体应仍在休眠"));
            helper.runAtTickTime(501, () -> {
                helper.assertTrue(corpse.isRemoved(), "全程静止的尸体应在寿命满 500 刻时移除");
                helper.succeed();
            });
        });
    }

'''

OVERLAP = '''    private Set<BlockPos> previous = new HashSet<>();
    private final Set<BlockPos> changed = new HashSet<>();
    private final Set<DGeom> inserted = new HashSet<>();

    private double penetration(Doll doll, DGeom obstacle) {
        double depth = 0;
        for (DBody part : doll.bodies) {
            DGeom geom = part.getFirstGeom();
            if (geom.getAABB().isDisjoint(obstacle.getAABB())) continue;
            int count = OdeHelper.collide(geom, obstacle, CONTACT_LIMIT, buffer.getGeomBuffer());
            for (int i = 0; i < count; i++) depth = Math.max(depth, buffer.get(i).geom.depth);
        }
        return depth;
    }

    private void resolveChanges() {
        if (changed.isEmpty()) return;
        for (BlockPos pos : changed) {
            Terrain current = terrain.get(pos);
            if (current != null) inserted.addAll(current.boxes);
        }
        for (Doll doll : corpses) {
            for (DGeom obstacle : inserted) {
                if (penetration(doll, obstacle) > 0.04) {
                    escape(doll);
                    break;
                }
            }
        }
        inserted.clear();
        changed.clear();
    }

    // 以 1/32 格为步长。横向移动时留出少量离地间隙，防止原有接触阻断脱离。
    private static final Vec3[] AXES = {new Vec3(0, 1, 0), new Vec3(0, -1, 0),
            new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1)};

    private void escape(Doll doll) {
        Vec3[] start = new Vec3[doll.bodies.length];
        for (int i = 0; i < start.length; i++) start[i] = vector(doll.bodies[i].getPosition());
        DAABB old = doll.bounds();
        boolean[] blocked = new boolean[AXES.length];
        boolean accepted = false;
        doll.probing = true;
        try {
            for (int step = 1; step <= 40; step++) {
                for (int dir = 0; dir < AXES.length; dir++) {
                    if (blocked[dir]) continue;
                    Vec3 move = AXES[dir].scale(step / 32.0).add(0, dir < 2 ? 0 : 0.015625, 0);
                    if (!knownDestination(old, move) || !level.isPositionEntityTicking(BlockPos.containing(start[0].add(move)))) {
                        blocked[dir] = true;
                        continue;
                    }
                    translate(doll, start, move);
                    doll.spawnBlocked = doll.pathBlocked = false;
                    for (DBody part : doll.bodies) {
                        OdeHelper.spaceCollide2(part.getFirstGeom(), space, doll, checkSpawnContact);
                        if (doll.pathBlocked) break;
                    }
                    blocked[dir] = doll.pathBlocked;
                    if (!doll.spawnBlocked) {
                        accepted = true;
                        wakeTouching(old);
                        for (DBody part : doll.bodies) part.enable();
                        return;
                    }
                }
            }
            System.err.println("DDT_NO_ESCAPE " + start[0]);
        } finally {
            if (!accepted) translate(doll, start, Vec3.ZERO);
            doll.probing = doll.pathBlocked = doll.spawnBlocked = false;
        }
    }

    private static void translate(Doll doll, Vec3[] start, Vec3 move) {
        for (int i = 0; i < start.length; i++) {
            Vec3 point = start[i].add(move);
            doll.bodies[i].setPosition(point.x, point.y, point.z);
        }
    }

    private boolean knownDestination(DAABB box, Vec3 move) {
        for (BlockPos pos : BlockPos.betweenClosed(
                Mth.floor(box.getMin0() + move.x), Mth.floor(box.getMin1() + move.y) - 1, Mth.floor(box.getMin2() + move.z),
                Mth.floor(box.getMax0() + move.x), Mth.floor(box.getMax1() + move.y), Mth.floor(box.getMax2() + move.z))) {
            if (!nearby.contains(pos) || loadedBlocks.chunk(pos) == null) return false;
        }
        return true;
    }

'''

OVERLAP_EDITS = [
    ('private final Set<BlockPos> nearby = new HashSet<>();', 'private Set<BlockPos> nearby = new HashSet<>();'),
    ('        nearby.clear();\n        pending.forEach', '''        Set<BlockPos> reuse = previous;
        previous = nearby;
        nearby = reuse;
        nearby.clear();
        pending.forEach'''),
    ('            removeTerrain(entry.getValue());\n            return true;\n        });', '''            removeTerrain(entry.getValue());
            return true;
        });
        resolveChanges();'''),
    ('            terrain.put(pos.immutable(), new Terrain(shape, boxes));', '''            terrain.put(pos.immutable(), new Terrain(shape, boxes));
            if (previous.contains(pos)) changed.add(pos.immutable());'''),
    ('    private void removeTerrain(', OVERLAP + '    private void removeTerrain('),
    ('        private boolean spawnBlocked;', '        private boolean spawnBlocked, probing, pathBlocked;'),
    ('if (doll.spawnBlocked || first.getData()', 'if ((doll.probing ? doll.pathBlocked : doll.spawnBlocked) || first.getData()'),
    ('                doll.spawnBlocked = true;', '''                doll.spawnBlocked = true;
                if (doll.probing && !inserted.contains(first) && !inserted.contains(second)) doll.pathBlocked = true;'''),
]

OVERLAP_CHECKS = '''    public static double maxOverlap(RangerCorpseEntity entity, boolean bodies) {
        RagdollPhysicsWorld scene = WORLDS.get(entity.level());
        Doll doll = findDoll(entity);
        if (doll == null) throw new IllegalStateException("未找到尸体");
        double depth = 0;
        if (bodies) {
            for (Doll other : scene.corpses) {
                if (other == doll) continue;
                for (DBody part : other.bodies) depth = Math.max(depth, scene.penetration(doll, part.getFirstGeom()));
            }
        } else {
            for (Terrain block : scene.terrain.values()) {
                for (DGeom box : block.boxes) depth = Math.max(depth, scene.penetration(doll, box));
            }
        }
        return depth;
    }

'''

OVERLAP_TESTS = '''    @GameTest(template = "ddt_empty", batch = "escape_side", timeoutTicks = 260)
    public static void sideInsertion(GameTestHelper helper) {
        checkWall(helper, false);
    }

    @GameTest(template = "ddt_empty", batch = "escape_roof", timeoutTicks = 260)
    public static void lowCeiling(GameTestHelper helper) {
        checkWall(helper, true);
    }

    private static void checkWall(GameTestHelper helper, boolean roof) {
        setFloor(helper, 1, Blocks.STONE);
        ForestRangerEntity source = dropRanger(helper, 7.25, 2.05, 8.2, 180);
        whenSleeping(helper, source, corpse -> {
            Vec3 before = corpse.currentPose().root();
            if (roof) {
                for (BlockPos p : BlockPos.betweenClosed(4, 3, 4, 10, 3, 10)) {
                    helper.setBlock(p, Blocks.STONE_SLAB.defaultBlockState().setValue(
                            net.minecraft.world.level.block.SlabBlock.TYPE,
                            net.minecraft.world.level.block.state.properties.SlabType.TOP));
                }
            }
            for (int z = 4; z <= 10; z++) helper.setBlock(new BlockPos(7, 2, z), Blocks.STONE);
            helper.runAfterDelay(25, () -> {
                Vec3 after = corpse.currentPose().root();
                helper.assertTrue(!corpse.isRemoved() && before.x - after.x > 0.25 && after.y - before.y < 0.35,
                        "新增侧墙后应向较近的空侧脱离：" + after.subtract(before));
                helper.assertTrue(RagdollPhysicsWorld.maxOverlap(corpse, false) < 0.04, "不得穿透地形或顶板");
                if (roof) helper.assertTrue(RagdollPhysicsWorld.physicsBounds(corpse).maxY
                        < helper.absolutePos(new BlockPos(7, 3, 7)).getY() + 0.54, "不得越过顶板");
                helper.succeed();
                corpse.discard();
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "escape_closed", timeoutTicks = 260)
    public static void closedSpace(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        ForestRangerEntity source = dropRanger(helper, 7.5, 2.05, 8.2, 180);
        whenSleeping(helper, source, corpse -> {
            Vec3 before = corpse.currentPose().root();
            for (int y = 2; y <= 4; y++) setFloor(helper, y, Blocks.STONE);
            for (long tick = helper.getTick() + 1; tick <= helper.getTick() + 25; tick++) {
                helper.runAtTickTime(tick, () -> helper.assertTrue(!corpse.isRemoved()
                        && corpse.currentPose().root().distanceTo(before) < 1.25, "封闭空间内不得删除或弹飞尸体"));
            }
            helper.runAfterDelay(26, () -> {
                helper.succeed();
                corpse.discard();
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "escape_stack", timeoutTicks = 510)
    public static void stackedInsertion(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        for (BlockPos pos : BlockPos.betweenClosed(6, 2, 6, 8, 4, 8)) {
            if (pos.getX() != 7 || pos.getZ() != 7) helper.setBlock(pos, Blocks.GLASS);
        }
        helper.setBlock(new BlockPos(7, 2, 7),
                Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.SOUTH));
        ForestRangerEntity a = dropRanger(helper, 7.5, 2.67, 7.30, 180);
        helper.runAtTickTime(100, () -> {
            ForestRangerEntity b = dropRanger(helper, 7.5, 3.60, 7.65, 0);
            helper.runAtTickTime(470, () -> {
                RangerCorpseEntity lower = corpseFor(helper, a), upper = corpseFor(helper, b);
                assertSleepingStack(helper, lower, upper, upper.currentPose().root());
                helper.setBlock(new BlockPos(7, 2, 7), Blocks.STONE);
                for (long t = 471; t <= 495; t++) {
                    helper.runAtTickTime(t, () -> {
                        double depth = RagdollPhysicsWorld.maxOverlap(lower, true);
                        helper.assertTrue(!upper.isRemoved() && !lower.isRemoved() && depth < 0.04,
                                "新增支撑不得引起尸体间深度重叠，实际：" + depth);
                    });
                }
                helper.runAtTickTime(496, () -> {
                    helper.succeed();
                    lower.discard();
                    upper.discard();
                });
            });
        });
    }

'''

# 仅在压测副本记录每刻的实际调用次数，不以计时值反推是否跳过。
CALL_FIELDS = ['skipped', 'collide_calls', 'solve_calls']


def replace(path, text, edits):
    for old, new in edits:
        if text.count(old) != 1:
            raise ValueError(f'{path}: 无法唯一定位 {old}')
        text = text.replace(old, new)
    return text


def patch(path, edits):
    path.write_text(replace(path, path.read_text(), edits))


def prepare(directory, edits, behavior, count_calls, worktree=False):
    directory.mkdir()
    with subprocess.Popen(['git', 'archive', '--format=tar', BASE], cwd=ROOT, stdout=subprocess.PIPE) as proc:
        with tarfile.open(fileobj=proc.stdout, mode='r|') as archive:
            archive.extractall(directory, filter='data')
        if proc.wait():
            raise RuntimeError('无法导出基线提交')
    if worktree:
        # 压测两侧使用同一份基线夹具，只有行为回归需要工作树测试。
        # 移动注入只随行为副本导出：基线代码没有阻力入口，压测场景也不含移动实体。
        for path in BEHAVIOR_FILES if behavior else (WORLD, POSE):
            (directory / path).parent.mkdir(parents=True, exist_ok=True)
            (directory / path).write_bytes((ROOT / path).read_bytes())
    for path, changes in edits.items():
        patch(directory / path, changes)
    if behavior:
        return
    patch(directory / 'build.gradle', [('structure/ddt_empty.nbt', 'structure/ddt_large.nbt')])
    test = directory / TEST
    source = test.read_text()
    source = source[:source.index('    @GameTest(')] + FIXTURE + source[source.index('    private static ForestRangerEntity dropRanger'):]
    test.write_text(source.replace('@GameTestHolder(', '@net.neoforged.fml.common.EventBusSubscriber(modid="dawnduskterminal")\n@GameTestHolder('))
    world = directory / WORLD
    world.write_text(instrument_world(world.read_text(), count_calls, worktree))


def instrument_world(source, count_calls, worktree):
    source = replace(WORLD, source, [('int LIMIT = 8;', 'int LIMIT = 32;'),
        ('    private void tick() {', '''    public static String measurement;
    private int pairs, inter;
    private void tick() {
        long start = System.nanoTime(), collision = 0, solve = 0;
        pairs = inter = 0;'''),
        ('        updateTerrain();', '''        long t = System.nanoTime();
        updateTerrain();
        long terrainTime = System.nanoTime() - t;'''),
        ('space.collide(null, collide);', '''t = System.nanoTime();
                space.collide(null, collide);
                long end = System.nanoTime();
                collision += end - t;
                t = end;'''),
        ('contacts.empty();', 'solve += System.nanoTime() - t;\n                contacts.empty();'),
        ('        for (Doll doll : corpses) {\n            doll.publish();\n        }', '''        t = System.nanoTime();
        for (Doll doll : corpses) doll.publish();
        long end = System.nanoTime(), mask = 0;
        for (int i = 0; i < corpses.size(); i++) if (!corpses.get(i).isSleeping()) mask |= 1L << i;
        int active = Long.bitCount(mask);
        measurement = (end - start) + " " + terrainTime + " " + collision + " " + solve + " " + (end - t)
                + " " + active + " " + (corpses.size() - active) + " " + pairs + " " + inter + " " + mask;'''),
        ('if (count > 0 && a != null && b != null && first.getData() != second.getData()) {', '''if (count > 0) pairs++;
        if (count > 0 && a != null && b != null && first.getData() != second.getData()) {
            inter++;''')])


    if count_calls:
        source = replace(WORLD, source, [
            ('pairs = inter = 0;', 'pairs = inter = 0;\n        int collideCalls = 0, solveCalls = 0;'),
            ('space.collide(null, collide);', 'collideCalls++;\n                space.collide(null, collide);'),
            ('if (!world.quickStep(STEP))', 'solveCalls++;\n                if (!world.quickStep(STEP))'),
            ('+ " " + mask;', '+ " " + mask + " " + skipped + " " + collideCalls + " " + solveCalls;'),
            ('        updateTerrain();', '        updateTerrain();\n        int skipped = 0;'),
        ])
        if worktree:
            loop = '        for (int i = 0; i < steps; i++) {'
            source = replace(WORLD, source, [(loop, '        skipped = steps == 0 ? 1 : 0;\n' + loop)])
    return source


def summarize(path, count_calls):
    with path.open() as f:
        reader = csv.reader(f, delimiter='\t')
        columns = FIELDS + CALL_FIELDS if count_calls else FIELDS
        if next(reader, None) != columns:
            raise ValueError(f'{path}: 原始数据列不匹配')
        rows = [dict(zip(columns, map(int, row), strict=True)) for row in reader]
    if len(rows) != 500:
        raise ValueError(f'{path}: 预期 500 刻，实际 {len(rows)}')
    for scene, count in enumerate(SCENES):
        samples = [r for r in rows if r['scene'] == scene]
        ages = range(301, 451) if scene < 2 else range(101, 201)
        if [r['age'] for r in samples] != list(ages):
            raise ValueError(f'{path}: 场景 {scene} 采样窗口不完整')
        mask = (1 << count) - 1
        for r in samples:
            skipped = r.get('skipped', 0)
            if count_calls:
                calls = (r['collide_calls'], r['solve_calls'])
                if skipped == 1:
                    if (not path.stem.endswith('-skip') or calls != (0, 0) or r['active'] or r['pairs']
                            or r['collision_ns'] or r['solve_ns']):
                        raise ValueError(f'{path}: 无效的跳过记录 {r}')
                elif skipped != 0 or calls != (3, 3):
                    raise ValueError(f'{path}: 子步调用次数错误 {r}')
            if (r['active'] + r['sleeping'] != count or r['active_mask'].bit_count() != r['active']
                    or not 0 <= r['active_mask'] < 1 << count
                    or not 0 < r['total_ns'] <= r['tick_ns'] or not 0 <= r['inter'] <= r['pairs']
                    or min(r['terrain_ns'], r['publish_ns']) <= 0
                    or (not skipped and min(r['collision_ns'], r['solve_ns']) <= 0)):
                raise ValueError(f'{path}: 无效采样 {r}')
            mask &= r['active_mask']
        contact = sum(r['inter'] > 0 for r in samples)
        active = sum(r['active'] == count for r in samples)
        valid = (contact == 0 and all(r['active'] == 0 for r in samples)
                 if scene < 2 else contact == active == len(samples))
        totals = [sum(r[k] for r in samples) for k in CALL_FIELDS] if count_calls else []
        if count_calls and path.stem.endswith('-skip') and scene < 2:
            valid &= totals[0] == len(samples)
        p95 = [sorted(r[k] for r in samples)[math.ceil(.95 * len(samples)) - 1] / 1e6 for k in FIELDS[2:8]]
        medians = [statistics.median(r[k] for r in samples) for k in FIELDS[8:12]]
        yield [path.stem, scene, *p95, *medians, mask.bit_count(), contact, active,
               sum(r['tick_ns'] > 50_000_000 for r in samples), len(samples), *totals, '有效' if valid else '未验证']


def report(out):
    files = sorted(out.glob('run-*.tsv'))
    count_calls = any(p.stem.endswith('-skip') for p in files)
    versions = ('arms10', 'arms8') if any('arms' in p.stem for p in files) else ('48', '32')
    if count_calls:
        versions = ('base', 'skip')
    expected = {f'run-{i}-{n}' for i in range(1, len(files) // 2 + 1) for n in versions}
    if not files or {p.stem for p in files} != expected:
        raise ValueError('配对数据不完整')
    data = [row for path in files for row in summarize(path, count_calls)]
    extra = CALL_FIELDS if count_calls else []
    with (out / 'summary.tsv').open('w') as f:
        writer = csv.writer(f, delimiter='\t', lineterminator='\n')
        writer.writerow(['run', 'scene', *[k[:-3] + '_p95_ms' for k in FIELDS[2:8]], *FIELDS[8:12],
                         'always_active', 'contact_ticks', 'fully_active_ticks', 'over50', 'ticks', *extra, 'status'])
        writer.writerows(data)
    if any(row[-1] != '有效' for row in data):
        raise SystemExit('密集活动、休眠或隔离条件未满足，详见 summary.tsv，不得据此比较性能')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--rounds', type=int, default=1)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--summarize', type=Path)
    mode.add_argument('--prepare-behavior', action='store_true', help='仅导出未插桩的行为验证副本')
    parser.add_argument('--candidate', choices=('iter32', 'arms8', 'sleep-skip', 'overlap-fix', 'stack-escape'), default='iter32')
    args = parser.parse_args()
    if args.summarize:
        return report(args.summarize)
    if args.rounds < 1:
        parser.error('轮数必须大于零')
    out = Path(tempfile.mkdtemp(prefix='ddt-ragdoll-pair-'))
    print(out, flush=True)
    versions, edits = (('arms10', 'arms8'), ARMS8) if args.candidate == 'arms8' else (('48', '32'), ITER32)
    sleep = args.candidate in ('sleep-skip', 'overlap-fix', 'stack-escape')
    count_calls = sleep and not args.prepare_behavior
    worktree = args.candidate == 'stack-escape'
    if worktree:
        versions, edits = ('base', 'skip'), {}
    elif sleep:
        versions = ('base', 'skip')
        if args.prepare_behavior:
            marker = '    private static void setFloor('
            edits = {**SLEEP_SKIP, TEST: [(marker, SLEEP_TESTS + marker)]}
        else:
            loop, replacement = SLEEP_SKIP[WORLD][0]
            measured = replacement.replace('        for (', '        skipped = steps == 0 ? 1 : 0;\n        for (')
            edits = {WORLD: [(loop, measured), *SLEEP_SKIP[WORLD][1:]]}
    if args.candidate == 'overlap-fix':
        edits[WORLD] = edits[WORLD] + OVERLAP_EDITS
        if args.prepare_behavior:
            edits[WORLD].append(('    private void resolveChanges()', OVERLAP_CHECKS + '    private void resolveChanges()'))
            check = '                double rise = corpse.currentPose().root().y - y;'
            tests = SLEEP_TESTS.replace(check, check + '''
                double depth = RagdollPhysicsWorld.maxOverlap(corpse, false);
                System.out.println("DDT_SLAB rise=" + rise + " depth=" + depth);
                helper.assertTrue(depth < 0.04, "半砖残余穿透过深：" + depth);''')
            edits[TEST] = [(marker, tests + OVERLAP_TESTS + marker)]
    prepare(out / versions[0], {}, args.prepare_behavior, count_calls)
    prepare(out / versions[1], edits, args.prepare_behavior, count_calls, worktree)
    with (out / 'commands.txt').open('w') as log:
        print(BASE, args.candidate, 'behavior' if args.prepare_behavior else 'ODE seed=591', file=log)
        if worktree:
            pose = (out / versions[1] / POSE).read_bytes()
            if (out / versions[0] / POSE).exists() or pose != (ROOT / POSE).read_bytes():
                raise ValueError(f'姿态副本差异超出范围：{POSE}')
            print(POSE, 'absent', hashlib.sha256(pose).hexdigest(), file=log)
        files = (WORLD, ENTITY, TEST, PROBE, *BEHAVIOR_FILES)
        for p in dict.fromkeys(files):
            if not (out / versions[1] / p).exists():
                # 压测副本不导出仅属于开发运行的行为文件。
                continue
            a = (out / versions[0] / p).read_bytes() if (out / versions[0] / p).exists() else b''
            b = (out / versions[1] / p).read_bytes()
            if p in BEHAVIOR_FILES and p not in (WORLD, PROBE):
                # 开发专用文件直接取自工作树，逐字节核对候选。
                if b != (ROOT / p).read_bytes():
                    raise ValueError(f'行为副本差异超出范围：{p}')
                print(p, hashlib.sha256(a).hexdigest(), hashlib.sha256(b).hexdigest(), file=log)
                continue
            # 压测入口替换后，两版测试文件仍须逐字节一致。
            if worktree and (p == WORLD or (p == TEST and args.prepare_behavior)):
                original = subprocess.check_output(['git', 'show', f'{BASE}:{p}'], cwd=ROOT)
                current = (ROOT / p).read_bytes()
                if args.prepare_behavior:
                    baseline, expected = original, current
                else:
                    baseline = instrument_world(original.decode(), count_calls, False).encode()
                    expected = instrument_world(current.decode(), count_calls, True).encode()
                if a != baseline:
                    raise ValueError(f'基线副本差异超出范围：{p}')
            elif p in edits:
                expected = replace(p, a.decode(), edits[p]).encode()
            else:
                expected = a
            if expected != b:
                raise ValueError(f'副本差异超出范围：{p}')
            print(p, hashlib.sha256(a).hexdigest(), hashlib.sha256(b).hexdigest(), file=log)
        if args.prepare_behavior:
            return
        for i in range(args.rounds):
            for n in (versions if i % 2 == 0 else versions[::-1]):
                stem = f'run-{i+1}-{n}'
                cmd = ['./gradlew', 'runGameTestServer', '--offline', '-Pddt_ragdoll_dev=true',
                       f'-Pgametest_directory={out / stem}', '--console=plain']
                print('cd', shlex.quote(str(out / str(n))), '&&', shlex.join(cmd), file=log, flush=True)
                logfile = out / (stem + '.log')
                print(logfile, flush=True)
                with logfile.open('w') as f:
                    subprocess.run(cmd, cwd=out / str(n), stdout=f, stderr=subprocess.STDOUT, check=True)
                with (out / (stem + '.tsv')).open('w') as f:
                    writer = csv.writer(f, delimiter='\t', lineterminator='\n')
                    writer.writerow(FIELDS + CALL_FIELDS if count_calls else FIELDS)
                    for line in logfile.read_text().splitlines():
                        if 'DDT_SAMPLE ' in line:
                            writer.writerow(line.split('DDT_SAMPLE ')[1].split())
    report(out)


if __name__ == '__main__':
    main()
