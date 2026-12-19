package com.dawnduskterminal.modules.creature.jolt.isolated;

import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.creature.entity.RagdollSolver;
import com.github.stephengold.joltjni.AaBox;
import com.github.stephengold.joltjni.AllHitCollideShapeBodyCollector;
import com.github.stephengold.joltjni.AllHitCollideShapeCollector;
import com.github.stephengold.joltjni.Body;
import com.github.stephengold.joltjni.BodyCreationSettings;
import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.BoxShape;
import com.github.stephengold.joltjni.BroadPhaseLayerFilter;
import com.github.stephengold.joltjni.BroadPhaseLayerInterfaceTable;
import com.github.stephengold.joltjni.CollideShapeResult;
import com.github.stephengold.joltjni.CollideShapeSettings;
import com.github.stephengold.joltjni.JobSystemSingleThreaded;
import com.github.stephengold.joltjni.Jolt;
import com.github.stephengold.joltjni.JoltPhysicsObject;
import com.github.stephengold.joltjni.ObjectLayerFilter;
import com.github.stephengold.joltjni.ObjectLayerPairFilterTable;
import com.github.stephengold.joltjni.ObjectVsBroadPhaseLayerFilterTable;
import com.github.stephengold.joltjni.PhysicsSettings;
import com.github.stephengold.joltjni.PhysicsSystem;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RMat44;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.TempAllocatorMalloc;
import com.github.stephengold.joltjni.enumerate.EActivation;
import com.github.stephengold.joltjni.enumerate.EMotionType;
import com.github.stephengold.joltjni.readonly.ConstShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 每个求解端的每个世界独占一个 ReleaseDp 场景。原生对象按创建顺序的逆序销毁，工厂最后释放。 */
final class JoltWorld implements RagdollSolver {
    static final int STATIC = 0;
    static final int DYNAMIC = 1;
    static final float SLOP = 0.003f;
    private static final int STEPS_PER_SECOND = 60;
    private static final Quat IDENTITY = new Quat(0, 0, 0, 1);
    private static final com.github.stephengold.joltjni.Vec3 SCALE = new com.github.stephengold.joltjni.Vec3(1, 1, 1);
    private final ArrayDeque<Runnable> cleanup = new ArrayDeque<>();
    private final JobSystemSingleThreaded jobs;
    private final TempAllocatorMalloc allocator;
    private final CollideShapeSettings query;
    private final AllHitCollideShapeCollector hits;
    private final AllHitCollideShapeBodyCollector candidates;
    private final AaBox envelope;
    private final Runnable release;
    private final Map<Integer, Part> parts = new HashMap<>();
    private final Map<Integer, AABB> terrain = new HashMap<>();
    private final JoltTerrain blocks = new JoltTerrain(this::install);
    private final Set<JoltRig> rigs = new LinkedHashSet<>();
    private Vec3 origin;
    private int nextGroup;
    private int collisionSteps = 1;
    final PhysicsSystem system;
    final BodyInterface bodies;

    record Part(JoltRig rig, int index) {}

    JoltWorld(Runnable release) {
        this.release = release;
        try {
            jobs = own(new JobSystemSingleThreaded(Jolt.cMaxPhysicsJobs));
            allocator = own(new TempAllocatorMalloc());
            query = own(new CollideShapeSettings());
            hits = own(new AllHitCollideShapeCollector());
            candidates = own(new AllHitCollideShapeBodyCollector());
            envelope = own(new AaBox());
            var layers = own(new BroadPhaseLayerInterfaceTable(2, 2));
            layers.mapObjectToBroadPhaseLayer(STATIC, STATIC);
            layers.mapObjectToBroadPhaseLayer(DYNAMIC, DYNAMIC);
            var pairs = own(new ObjectLayerPairFilterTable(2));
            pairs.enableCollision(DYNAMIC, STATIC);
            pairs.enableCollision(DYNAMIC, DYNAMIC);
            var broad = own(new ObjectVsBroadPhaseLayerFilterTable(layers, 2, pairs, 2));
            system = own(new PhysicsSystem());
            system.init(16384, 0, 32768, 16384, layers, broad, pairs);
            system.setGravity(0, -9.81f, 0);
            try (var settings = new PhysicsSettings()) {
                settings.setNumVelocitySteps(10);
                settings.setNumPositionSteps(8);
                settings.setPenetrationSlop(SLOP);
                // 默认 20 毫米的预测距离可使锐边盒与大平面的分离法向反转，位置修正反而将盒推入地面。
                settings.setSpeculativeContactDistance(SLOP);
                system.setPhysicsSettings(settings);
            }
            bodies = own(system.getBodyInterface());
        } catch (RuntimeException | Error failure) {
            cleanup.forEach(Runnable::run);
            throw failure;
        }
    }

    private <T extends JoltPhysicsObject> T own(T object) {
        cleanup.push(object::close);
        return object;
    }

    @Override
    public Rig create(RagdollSkeleton skeleton, Vec3 center, Quaternionf facing, Vec3 velocity, Vec3 spin) {
        var rig = new JoltRig(this, skeleton);
        rigs.add(rig);
        try {
            rig.initialize(++nextGroup, center, facing, velocity, spin);
            return rig;
        } catch (RuntimeException | Error failure) {
            rig.close();
            throw failure;
        }
    }

    // 宽相仍使用单精度。以场景首个位置所在的方块为水平原点，减小远处接触排序和积分的舍入误差。
    // 原点在整个场景内固定，所有刚体、地形、查询及施力点共用同一个双精度坐标系。
    RVec3 localPosition(Vec3 point) {
        if (origin == null) origin = new Vec3(Math.floor(point.x), 0, Math.floor(point.z));
        return new RVec3(point.x - origin.x, point.y, point.z - origin.z);
    }

    Vec3 worldPosition(RVec3 point) {
        return origin.add(point.xx(), point.yy(), point.zz());
    }

    static Vec3 vector(com.github.stephengold.joltjni.Vec3 v) {
        return new Vec3(v.getX(), v.getY(), v.getZ());
    }

    Body add(BodyCreationSettings settings, Part part) {
        return add(settings, part, EActivation.Activate);
    }

    private Body add(BodyCreationSettings settings, Part part, EActivation activation) {
        Body body = bodies.createBody(settings);
        if (body == null) throw new IllegalStateException("Jolt 刚体容量不足。");
        int id = body.getId();
        try {
            bodies.addBody(body, activation);
            if (part != null) parts.put(id, part);
            return body;
        } catch (RuntimeException | Error failure) {
            remove(body);
            throw failure;
        }
    }

    void remove(Body body) {
        int id = body.getId();
        parts.remove(id);
        terrain.remove(id);
        if (bodies.isAdded(id)) bodies.removeBody(id);
        bodies.destroyBody(id);
        body.close();
    }

    void removed(JoltRig rig, AABB bounds) {
        rigs.remove(rig);
        if (bounds != null) wake(bounds);
    }

    private void wake(AABB changed) {
        AABB region = changed.inflate(0.02);
        for (JoltRig rig : rigs) {
            if (rig.sleeping() && region.intersects(rig.bounds())) rig.wake();
        }
    }

    private static BoxShape box(AABB box) {
        return new BoxShape((float) box.getXsize() / 2, (float) box.getYsize() / 2, (float) box.getZsize() / 2, 0);
    }

    @Override
    public Runnable terrain(AABB box) {
        return blocks.add(box, () -> wake(box));
    }

    private Runnable install(AABB box) {
        try (var shape = box(box);
                var settings = new BodyCreationSettings(
                        shape, localPosition(box.getCenter()), IDENTITY, EMotionType.Static, STATIC)) {
            settings.setFriction(0.12f);
            Body body = add(settings, null, EActivation.DontActivate);
            terrain.put(body.getId(), box);
            return () -> remove(body);
        }
    }

    @Override
    public void step() {
        blocks.flush();
        // Jolt 窄相在首次触碰时可能只激活受撞的一段，导致同一子步没有脚底的支撑约束。
        // 在构造接触岛前按真实交叠唤醒整条承重链，不依赖宽相包围盒。
        if (rigs.size() > 1 && rigs.stream().anyMatch(JoltRig::sleeping)) {
            var active = new ArrayDeque<JoltRig>();
            for (var rig : rigs) if (!rig.sleeping()) active.add(rig);
            while (!active.isEmpty()) {
                for (var contact : active.removeFirst().obstacles()) {
                    if (contact.other() instanceof JoltRig other && other.sleeping()) {
                        other.wake();
                        active.add(other);
                    }
                }
            }
        }
        for (var rig : rigs) rig.dampRolling();
        // 推压或集中载荷可通过关节迅速传给其他分段。细分碰撞检测，不增加模拟时间。
        int error = system.update(1f / STEPS_PER_SECOND, collisionSteps, allocator, jobs);
        collisionSteps = 1;
        if (error != 0) throw new IllegalStateException("Jolt 步进失败：" + error);
    }

    // 查询结果中的接触点相对双精度基点，绝不能直接把世界坐标转换为 float。
    private List<CollideShapeResult> query(ConstShape shape, RMat44 transform, RVec3 origin) {
        blocks.flush();
        hits.reset();
        system.getNarrowPhaseQuery().collideShape(shape, SCALE, transform, query, origin, hits);
        return hits.getHits();
    }

    // 仅用于步进后的互撞标记。以原查询的质心、形状和尺度逐段外扩，再合并为一次场景宽相查询。
    boolean mayContact(JoltRig rig, Body[] source) {
        blocks.flush();
        float distance = query.getMaxSeparationDistance();
        if (!Float.isFinite(distance) || distance < 0 || (distance > 0 && distance < Float.MIN_NORMAL)) return true;
        var margin = new com.github.stephengold.joltjni.Vec3(distance, distance, distance);
        var min = new com.github.stephengold.joltjni.Vec3();
        var max = new com.github.stephengold.joltjni.Vec3();
        envelope.setEmpty();
        for (Body body : source) {
            try (var shape = body.getShape();
                    var transform = body.getCenterOfMassTransform();
                    var box = shape.getWorldSpaceBounds(transform, SCALE)) {
                if (!validBounds(box, min, max)) return true;
                if (distance > 0) {
                    box.expandBy(margin);
                    if (!validBounds(box, min, max)) return true;
                }
                envelope.encapsulate(box);
            }
        }
        if (!validBounds(envelope, min, max)) return true;
        // 严格外包可使相切者进入精查。若相邻值溢出或进入非正规数范围，直接精查。
        min.set(Math.nextDown(min.getX()), Math.nextDown(min.getY()), Math.nextDown(min.getZ()));
        max.set(Math.nextUp(max.getX()), Math.nextUp(max.getY()), Math.nextUp(max.getZ()));
        if (!normal(min) || !normal(max)) return true;
        envelope.setMin(min);
        envelope.setMax(max);
        candidates.reset();
        try (var broadPhaseFilter = new BroadPhaseLayerFilter();
                var objectFilter = new ObjectLayerFilter()) {
            system.getBroadPhaseQuery().collideAaBox(envelope, candidates, broadPhaseFilter, objectFilter);
        }
        for (int i = 0, n = candidates.countHits(); i < n; i++) {
            Part part = parts.get(candidates.get(i));
            if (part != null && part.rig != rig) return true;
        }
        return false;
    }

    private static boolean validBounds(
            AaBox box, com.github.stephengold.joltjni.Vec3 min, com.github.stephengold.joltjni.Vec3 max) {
        box.getMin(min);
        box.getMax(max);
        return normal(min)
                && normal(max)
                && min.getX() < max.getX()
                && min.getY() < max.getY()
                && min.getZ() < max.getZ();
    }

    private static boolean normal(com.github.stephengold.joltjni.Vec3 point) {
        return normal(point.getX()) && normal(point.getY()) && normal(point.getZ());
    }

    private static boolean normal(float value) {
        return Float.isFinite(value) && Math.abs(value) >= Float.MIN_NORMAL;
    }

    double overlap(JoltRig rig, int index, Body body, boolean corpses, boolean placement) {
        double depth = 0;
        for (var hit : query(body.getShape(), body.getCenterOfMassTransform(), body.getPosition())) {
            Part other = parts.get(hit.getBodyId2());
            if (other != null && other.rig == rig) {
                if (!placement || !rig.collides(index, other.index)) continue;
            } else if (!placement && corpses != (other != null)) {
                continue;
            }
            depth = Math.max(depth, hit.getPenetrationDepth());
        }
        return depth;
    }

    void load(Body body, Vec3 point, double weight, double mass) {
        var local = localPosition(point);
        body.addForce(0, (float) -weight, 0, local.xx(), local.yy(), local.zz());
        // 半隐式积分下，单次由外载新增的自由位移为 F·dt²/m。按同段累计载荷将其限制在预测间隙内。
        double acceleration = Math.abs(body.getAccumulatedForce().getY()) / mass;
        int steps = (int) Math.ceil(Math.sqrt(acceleration / SLOP) / STEPS_PER_SECOND);
        collisionSteps = Math.max(collisionSteps, steps);
    }

    /** 仅限制推压新增的法向冲量。已有速度、旋转及关节传力仍由求解器处理。 */
    Vec3 limitPush(Body body, Vec3 impulse, double mass, double speed) {
        // 正面未遇障碍的分段也可经关节将相邻分段推入墙内。
        if (speed > SLOP * STEPS_PER_SECOND) collisionSteps = Math.max(collisionSteps, 2);
        // 离散步进前尚无穿透时，允许分段走完至地形的实际间隙，不把预测接触当成支撑。
        query.setMaxSeparationDistance((float) (speed / STEPS_PER_SECOND));
        try {
            for (var hit : query(body.getShape(), body.getCenterOfMassTransform(), body.getPosition())) {
                if (!terrain.containsKey(hit.getBodyId2())) continue;
                Vec3 axis = vector(hit.getPenetrationAxis());
                // 窄相返回的轴长可能小于 Minecraft 的向量归一化下限。
                if (axis.lengthSqr() == 0) continue;
                Vec3 normal = axis.scale(1 / axis.length());
                double gap = Math.max(0, -hit.getPenetrationDepth());
                double excess = impulse.dot(normal) - gap * STEPS_PER_SECOND * mass;
                if (excess > 0) {
                    collisionSteps = Math.max(collisionSteps, 2);
                    impulse = impulse.subtract(normal.scale(excess));
                }
            }
            return impulse;
        } finally {
            query.setMaxSeparationDistance(0);
        }
    }

    void obstacles(JoltRig rig, Body body, List<Obstacle> result) {
        for (var hit : query(body.getShape(), body.getCenterOfMassTransform(), body.getPosition())) {
            int id = hit.getBodyId2();
            Part other = parts.get(id);
            if (hit.getPenetrationDepth() <= 0 || (other != null && other.rig == rig)) continue;
            result.add(new Obstacle(
                    other == null ? null : other.rig,
                    terrain.get(id),
                    vector(hit.getPenetrationAxis()).normalize(),
                    hit.getPenetrationDepth()));
        }
    }

    @Override
    public List<Contact> contacts(AABB box) {
        List<Contact> result = new ArrayList<>();
        Vec3 center = box.getCenter();
        RVec3 origin = localPosition(center);
        try (var shape = box(box)) {
            for (var hit : query(shape, RMat44.sRotationTranslation(IDENTITY, origin), origin)) {
                Part part = parts.get(hit.getBodyId2());
                if (part == null || hit.getPenetrationDepth() <= 0) continue;
                Vec3 point = center.add(vector(hit.getContactPointOn2()));
                Vec3 normal = vector(hit.getPenetrationAxis()).normalize();
                Vec3 velocity = vector(bodies.getPointVelocity(hit.getBodyId2(), localPosition(point)));
                result.add(new Contact(part.rig, part.index, point, normal, velocity));
            }
        }
        return result;
    }

    @Override
    public void close() {
        if (cleanup.isEmpty()) return;
        try {
            // 失败路径中姿态可能已经无效。销毁整个场景时不再读取边界，也不唤醒其他分段。
            try {
                for (JoltRig rig : List.copyOf(rigs)) rig.destroy();
            } finally {
                system.removeAllConstraints();
                system.destroyAllBodies();
            }
            if (system.getNumBodies() != 0 || !parts.isEmpty()) throw new IllegalStateException("Jolt 仍有未释放的刚体。");
        } finally {
            try {
                while (!cleanup.isEmpty()) cleanup.pop().run();
            } finally {
                release.run();
            }
        }
    }
}
