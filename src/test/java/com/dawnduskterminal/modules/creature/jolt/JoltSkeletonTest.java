package com.dawnduskterminal.modules.creature.jolt;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.creature.entity.RagdollSolver;
import com.dawnduskterminal.modules.creature.entity.RagdollSolver.Rig;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 模型文件中的骨点独立于服务端骨架表。按 GeoBuilder 的 X 轴约定核对，不能只检查名字存在。 */
final class JoltSkeletonTest {
    static void check() {
        for (double x : new double[] {0, 1_000_000.173, 29_999_000.173}) checkStack(x);
        // 实机中死亡前的转身会传入绕竖轴的角速度。仅在静止绑定姿势下试放无法发现长肢持续折叠。
        checkSupport(0, RagdollSkeleton.GHAYELLIUPITER, 24, 4.00878f, -1.4);
        checkSupport(0, RagdollSkeleton.GHASBIGAIL, 4, 2.7f, -Math.PI * .3);
        checkSupport(0, RagdollSkeleton.GHAST_FRUITY, 2, 1.8f, -Math.PI * .2);
        // 两次服务端死亡首帧的原始四元数与继承转速。不得从取整的朝向角重建。
        boolean normal = checkFruityDeath(0, new Quaternionf(0, 0.9985161f, 0, 0.05445759f), -2.179392f, 0.15460908f);
        boolean held = checkFruityDeath(2, new Quaternionf(0, 0.99873304f, 0, 0.050321996f), -2.0137193f, 0.14294545f);
        require(normal && held, "恶果休眠过迟：普通=" + normal + "，持块=" + held);
        checkSlimeWindow();
        for (String model : List.of("ghastfruity", "ghastfruity_hasblock"))
            checkModel(model, RagdollSkeleton.GHAST_FRUITY, 1);
        checkModel("ghast_elite", RagdollSkeleton.GHAST_ELITE, 1);
        checkModel("ghayelliupiter", RagdollSkeleton.GHAYELLIUPITER, 1);
        checkModel("ghasbigail", RagdollSkeleton.GHASBIGAIL, 1);
        checkModel("virtual_image", RagdollSkeleton.VIRTUAL_IMAGE, 0.9375f);
        for (var skeleton : List.of(RagdollSkeleton.STRING_SMALL, RagdollSkeleton.STRING_LARGE)) {
            var geo = bones(skeleton.id());
            require(skeleton.size() == skeleton.joints().size(), "闭环关节数不符。");
            for (int i = 0; i < skeleton.size(); i++) {
                var bone = skeleton.bone(i);
                var joint = skeleton.joints().get(i);
                require(
                        joint.parent().equals(bone.segment())
                                && joint.child().equals(skeleton.segment((i + 1) % skeleton.size())),
                        "闭环未首尾相接。");
                var cube = geo.get(bone.bone()).getAsJsonArray("cubes").get(0).getAsJsonObject();
                double length = cube.getAsJsonArray("size").get(1).getAsDouble() / 16;
                require(Math.abs(((RagdollSkeleton.Capsule) bone.shape()).length() - length) < 0.00001, "弦长不符。");
            }
        }
        for (var skeleton : List.of(
                RagdollSkeleton.GHAST_FRUITY,
                RagdollSkeleton.GHAST_ELITE,
                RagdollSkeleton.GHASBIGAIL,
                RagdollSkeleton.GHAYELLIUPITER)) {
            try (var world = JoltRuntime.openWorld(Path.of("cache"));
                    var rig = world.create(skeleton, new Vec3(0, 20, 0), new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
                var initial = rig.position(0);
                for (int i = 0; i < 30; i++) world.step();
                double drop = initial.y - rig.position(0).y;
                // 0.5 秒内以 9% 重力、每秒 0.9 的线性阻尼下落约 0.096 格。
                require(drop > .093 && drop < .101 && !rig.sleeping(), "缓降加速度不符：" + drop);
                for (int i = 1; i < skeleton.size(); i++) {
                    var bone = skeleton.bone(i);
                    require(Math.abs(20 + bone.y() - rig.position(i).y - drop) < 0.001, "无接触时出现不等加速：" + bone.bone());
                }
                int tip = 3;
                var stimulus = skeleton == RagdollSkeleton.GHAST_ELITE ? new Vec3(0, -8, 0) : new Vec3(4, 0, 0);
                rig.addVelocity(tip, stimulus, Vec3.ZERO);
                for (int i = 0; i < 5; i++) world.step();
                float relative = rig.rotation(0).invert().mul(rig.rotation(tip)).angle();
                require(relative > 0.01, "外力未能使末段摆动：" + relative);
                System.out.println("JOLT_FREE " + skeleton.id() + " drop=" + drop + " tipSwing=" + relative);
            }
        }
    }

    private static boolean checkFruityDeath(int appearance, Quaternionf facing, float rate, float secondFrameW) {
        var skeleton = RagdollSkeleton.GHAST_FRUITY.forAppearance(appearance);
        require(skeleton == RagdollSkeleton.GHAST_FRUITY && skeleton.size() == 19 && skeleton.root() == 0, "恶果骨架不符。");
        Vec3 origin = new Vec3(.5, 102, .5);
        try (var world = JoltRuntime.openWorld(Path.of("cache"))) {
            Map<AABB, Runnable> floor = new LinkedHashMap<>();
            updateFloor(world, floor, origin, skeleton.spawn());
            try (var rig = world.create(skeleton, origin, facing, Vec3.ZERO, Vec3.ZERO)) {
                for (int i = 0; i < skeleton.size(); i++) {
                    var bone = skeleton.bone(i);
                    var offset = new Vector3f(bone.x(), bone.y(), bone.z()).rotate(facing);
                    rig.place(i, origin.add(offset.x, offset.y, offset.z), facing);
                }
                require(rig.clearPlacement(), "恶果初始位置重叠。");
                inheritYaw(skeleton, rig, rate);
                double start = rig.position(0).y;
                require(start == 102.75 && RagdollCorpseEntity.SNAPSHOT_INTERVAL == 2, "恶果首帧或发布间隔不符。");
                int drop = -1, touch = -1, sleep = -1;
                boolean dropRest = false, touchRest = false;
                double peak = 0, drift = 0;
                Vec3[] rest = new Vec3[skeleton.size()];
                Quaternionf[] rotations = new Quaternionf[skeleton.size()];
                for (int age = 0; age < 280; age++) {
                    Vec3 root = rig.position(0);
                    updateFloor(world, floor, root, skeleton.terrain());
                    if (!rig.sleeping()) {
                        // 活动姿态在刻首发布，物理边界和休眠状态在第三个子步后读取。
                        if (age == 2) require(Math.abs(rig.rotation(0).w - secondFrameW) < 1e-5, "未保留死亡自转。");
                        if (age % RagdollCorpseEntity.SNAPSHOT_INTERVAL == 0 && drop < 0 && root.y < start - .5)
                            drop = age;
                        for (int step = 0; step < 3; step++) world.step();
                    }
                    boolean sleeping = rig.sleeping();
                    if (touch < 0 && rig.bounds().minY <= 100.003) touch = age;
                    double overlap = rig.overlap(false);
                    peak = Math.max(peak, overlap);
                    if (age == drop + 200) dropRest = sleeping && overlap < .04;
                    if (age == touch + 200) touchRest = sleeping && overlap < .04;
                    if (sleep < 0 && sleeping) {
                        sleep = age;
                        for (int i = 0; i < rest.length; i++) {
                            rest[i] = rig.position(i);
                            rotations[i] = rig.rotation(i);
                        }
                    }
                    if (sleep >= 0) {
                        require(sleeping, "支撑未变时恶果意外唤醒。");
                        for (int i = 0; i < rest.length; i++) {
                            drift = Math.max(drift, rest[i].distanceTo(rig.position(i)));
                            require(rotations[i].equals(rig.rotation(i)), "休眠后的恶果仍在旋转。");
                        }
                    }
                }
                require(drop == 26 && touch == 28, "恶果下降或触地时刻不符：" + drop + "/" + touch);
                require(peak > 0 && peak < .04 && drift == 0, "恶果未真实接地、穿透过深或发生漂移。");
                double height = rig.position(0).y;
                floor.values().forEach(Runnable::run);
                require(!rig.sleeping(), "撤地后恶果未唤醒。");
                for (int step = 0; step < 26 * 3; step++) world.step();
                double fall = height - rig.position(0).y;
                require(!rig.sleeping() && fall > .5, "撤地后恶果未继续下落：" + fall);
                System.out.printf(
                        "JOLT_FRUITY appearance=%d rate=%s drop=%d touch=%d sleep=%d drop+200=%b touch+200=%b peak=%s drift=%s fall=%s%n",
                        appearance, rate, drop, touch, sleep, dropRest, touchRest, peak, drift, fall);
                // 两个现场样本还须在 280 刻寿命内为重连预留至少 5 秒。实际重连和画面由双客户端测试验证。
                return dropRest && touchRest && sleep >= touch && sleep <= 280 - 100;
            }
        }
    }

    private static void updateFloor(
            RagdollSolver world, Map<AABB, Runnable> floor, Vec3 center, RagdollSkeleton.TerrainWindow window) {
        int x = (int) Math.floor(center.x), z = (int) Math.floor(center.z), radius = window.radius();
        require(center.y - window.below() < 100 && center.y + window.above() >= 99, "地面超出采样范围。");
        for (int j = z - radius; j <= z + radius; j++) {
            for (int i = x - radius; i <= x + radius; i++) {
                floor.computeIfAbsent(new AABB(i, 99, j, i + 1, 100, j + 1), world::terrain);
            }
        }
        floor.entrySet().removeIf(entry -> {
            var box = entry.getKey();
            if (Math.abs(box.minX - x) <= radius && Math.abs(box.minZ - z) <= radius) return false;
            entry.getValue().run();
            return true;
        });
    }

    // 对应 Doll.inheritMotion：沿关节传递自转速度，再扣除整具质心的平移速度。
    private static void inheritYaw(RagdollSkeleton skeleton, Rig rig, float rate) {
        Vec3 spin = new Vec3(0, rate, 0);
        Vec3[] linear = new Vec3[skeleton.size()];
        linear[0] = Vec3.ZERO;
        for (var joint : skeleton.joints()) {
            int a = skeleton.index(joint.parent()), b = skeleton.index(joint.child());
            linear[b] = linear[a].add(spin.cross(rig.position(b).subtract(rig.position(a))));
        }
        double mass = 0;
        Vec3 momentum = Vec3.ZERO;
        for (int i = 0; i < linear.length; i++) {
            double weight = skeleton.bone(i).shape().mass();
            momentum = momentum.add(linear[i].scale(weight));
            mass += weight;
        }
        Vec3 mean = momentum.scale(1 / mass);
        for (int i = 0; i < linear.length; i++) rig.addVelocity(i, linear[i].subtract(mean), spin);
    }

    private static void checkStack(double x) {
        checkSupport(x, RagdollSkeleton.GHAYELLIUPITER, 24, 0, 0);
        checkSupport(x, RagdollSkeleton.GHASBIGAIL, 4, 0, 0);
        var skeleton = RagdollSkeleton.GHAST_ELITE;
        Vec3 origin = new Vec3(x, -58, -x);
        try (var world = JoltRuntime.openWorld(Path.of("cache"))) {
            world.terrain(new net.minecraft.world.phys.AABB(-14, -1, -14, 15, 0, 15).move(origin));
            var lower = world.create(
                    skeleton,
                    origin.add(-0.5, 18, 0.5),
                    new Quaternionf().rotationY((float) Math.PI),
                    Vec3.ZERO,
                    Vec3.ZERO);
            // 悬浮体的终端速度约为每秒 0.98 格，首段与末段落程分别约为 9 格和 17 格。
            for (int i = 0; i < 260 * 3; i++) world.step();
            require(lower.sleeping() && Math.abs(lower.bounds().minY - origin.y) < 0.02, "下层未接地休眠：" + lower.bounds());
            Vec3 before = lower.position(0);
            var upper = world.create(skeleton, origin.add(1.5, 38, 0.5), new Quaternionf(), Vec3.ZERO, Vec3.ZERO);
            require(upper.clearPlacement(), "上层投放位置重叠。");
            boolean woken = false;
            double response = 0;
            for (int i = 0; i < 360 * 3; i++) {
                world.step();
                if (!lower.sleeping()) {
                    woken = true;
                    response = Math.max(response, lower.position(0).distanceTo(before));
                }
            }
            require(woken && response > 0.001, "上层未向休眠的下层传递冲量。");
            require(
                    lower.sleeping() && upper.sleeping() && upper.overlap(true) > 0 && upper.overlap(true) < 0.02,
                    "堆叠未形成真实接触并休眠。");
            require(upper.bounds().minY > origin.y + 1 && upper.overlap(false) == 0, "上层直接接触地面。");
            double height = upper.position(0).y;
            lower.close();
            for (int i = 0; i < 26 * 3; i++) world.step();
            double drop = height - upper.position(0).y;
            require(!upper.sleeping() && drop > 0.5, "移除下层后上层未下落：" + drop);
            for (int i = 26 * 3; i < 450 * 3; i++) world.step();
            require(upper.sleeping() && Math.abs(upper.bounds().minY - origin.y) < 0.02, "上层未重新接地休眠。");
            System.out.println("JOLT_STACK x=" + x + " lowerResponse=" + response + " upperDrop=" + drop);
        }
    }

    private static void checkSlimeWindow() {
        var skeleton = RagdollSkeleton.GHASLIME.forAppearance(24);
        var window = skeleton.terrain();
        int side = 2 * window.radius() + 1;
        require(side * side * (window.above() + window.below() + 1) <= 25 * 25 * 25, "史莱姆地形预算超限。");
        try (var world = JoltRuntime.openWorld(Path.of("cache"));
                var rig = world.create(skeleton, Vec3.ZERO, new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
            for (var axis : List.of(new Vector3f(1, 0, 0), new Vector3f(0, 1, 0), new Vector3f(0, 0, 1))) {
                // 将立方体的体对角线依次转到三个坐标轴，检查最远顶点之外仍有一格采样余量。
                rig.place(0, Vec3.ZERO, new Quaternionf().rotationTo(new Vector3f(1, 1, 1).normalize(), axis));
                var box = rig.bounds().inflate(1);
                require(
                        box.minX >= -window.radius()
                                && box.maxX <= window.radius()
                                && box.minZ >= -window.radius()
                                && box.maxZ <= window.radius()
                                && box.minY >= -window.below()
                                && box.maxY <= window.above(),
                        "史莱姆旋转后超出地形窗口：" + box);
            }
        }
    }

    private static void checkSupport(double x, RagdollSkeleton skeleton, int height, float yaw, double rate) {
        Vec3 origin = new Vec3(x, 0, -x);
        try (var world = JoltRuntime.openWorld(Path.of("cache"))) {
            var remove = world.terrain(new net.minecraft.world.phys.AABB(-16, -1, -16, 16, 0, 16).move(origin));
            try (var rig = world.create(
                    skeleton,
                    origin.add(0, height, 0),
                    new Quaternionf().rotationY((180 - yaw) * (float) (Math.PI / 180)),
                    Vec3.ZERO,
                    new Vec3(0, rate, 0))) {
                double clearance = skeleton == RagdollSkeleton.GHAST_FRUITY ? .6 : 1;
                require(rig.clearPlacement() && rig.bounds().minY > clearance, "飞行骨架的初始试放失败：" + skeleton.id());
                for (int step = 0; step < 200 * 3; step++) world.step();
                require(rig.sleeping() && Math.abs(rig.bounds().minY) < .02, "飞行骨架未接地休眠：" + skeleton.id());
                double rest = rig.position(0).y;
                remove.run();
                for (int step = 0; step < 26 * 3; step++) world.step();
                require(!rig.sleeping() && rest - rig.position(0).y > .5, "飞行骨架在撤地后未继续下落：" + skeleton.id());
            }
        }
    }

    private static void checkModel(String model, RagdollSkeleton skeleton, float scale) {
        var geo = bones(model);
        require(geo.containsKey(skeleton.bone(0).bone()), "模型缺少根段。");
        for (var joint : skeleton.joints()) {
            var child = skeleton.bone(joint.child());
            var node = geo.get(child.bone());
            require(node != null && node.has("cubes"), "模型缺少分段：" + child.bone());
            var pivot = node.getAsJsonArray("pivot");
            var expected = new Vec3(
                            -pivot.get(0).getAsDouble(),
                            pivot.get(1).getAsDouble(),
                            pivot.get(2).getAsDouble())
                    .scale(scale / 16);
            require(
                    expected.distanceTo(new Vec3(joint.x(), joint.y(), joint.z())) < 1e-5,
                    model + " 骨点不符：" + child.bone() + " " + expected);
        }
        System.out.println("JOLT_MODEL " + model + " segments=" + skeleton.size());
    }

    private static Map<String, JsonObject> bones(String model) {
        var stream = JoltSkeletonTest.class.getResourceAsStream("/assets/dawnduskterminal/geo/" + model + ".geo.json");
        if (stream == null) throw new AssertionError(model);
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            var geo = JsonParser.parseReader(reader)
                    .getAsJsonObject()
                    .getAsJsonArray("minecraft:geometry")
                    .get(0)
                    .getAsJsonObject();
            var bones = new HashMap<String, JsonObject>();
            for (var item : geo.getAsJsonArray("bones")) {
                var node = item.getAsJsonObject();
                bones.put(node.get("name").getAsString(), node);
            }
            return bones;
        } catch (java.io.IOException failure) {
            throw new AssertionError(model, failure);
        }
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
