package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.entity.FrostfleeeSolver;
import com.dawnduskterminal.modules.creature.entity.GhaslimeEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend.Kind;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import com.dawnduskterminal.modules.creature.entity.RagdollScene;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Mode;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.creature.entity.RagdollSolver;
import com.dawnduskterminal.modules.creature.entity.RapierSolver;
import com.dawnduskterminal.modules.creature.entity.StringEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaternionf;
import twilightforest.init.TFEntities;

import java.util.Map;
import java.util.function.IntToDoubleFunction;

@GameTestHolder("dawnduskterminaljoltrigs")
@PrefixGameTestTemplate(false)
public final class RagdollBackendTests {
    private static final Vec3 ORIGIN = new Vec3(0, 16, 0);

    @GameTest(template = "ddt_empty", batch = "ragdoll_backend_matrix")
    public static void registeredMobAdapters(GameTestHelper helper) {
        int ids = 0, cells = 0;
        var level = helper.getLevel();
        try (var jolt = RagdollBackend.JOLT.openServer(FMLPaths.GAMEDIR.get());
                var rapier = RagdollBackend.RAPIER.openServer(FMLPaths.GAMEDIR.get());
                var frostfleee = RagdollBackend.FROSTFLEEE.openServer(FMLPaths.GAMEDIR.get())) {
            String solver = "com.dawnduskterminal.modules.creature.jolt.isolated.JoltWorld";
            check(jolt.getClass().getName().equals(solver), "未使用 Jolt 求解器。");
            check(rapier.getClass() == RapierSolver.class, "未使用 Rapier 求解器。");
            check(frostfleee.getClass() == FrostfleeeSolver.class, "未使用 Frostfleee 求解器。");
            var world = Map.of(
                    RagdollBackend.JOLT, jolt, RagdollBackend.RAPIER, rapier, RagdollBackend.FROSTFLEEE, frostfleee);
            for (var entry : BuiltInRegistries.ENTITY_TYPE.entrySet()) {
                var id = entry.getKey().location();
                if (!id.getNamespace().equals(DawnDuskTerminal.MOD_ID)) continue;
                var entity = entry.getValue().create(level);
                check(entity != null && entity.getType() == entry.getValue(), "实体工厂未创建对应的实体：" + id);
                if (!(entity instanceof Mob mob)) continue;
                ids++;
                if (id.getPath().equals("string")) {
                    var string = (StringEntity) mob;
                    string.setVariant(false, 0.87f);
                    cells += sample(world, string, Kind.STRING_SMALL);
                    string.setVariant(true, 1.11f);
                    cells += sample(world, string, Kind.STRING_LARGE);
                } else {
                    Kind kind = switch (id.getPath()) {
                        case "forest_ranger" -> Kind.FOREST_RANGER;
                        case "living_armor" -> Kind.LIVING_ARMOR;
                        case "ghast_elite" -> Kind.GHAST_ELITE;
                        case "ghastfruity" -> Kind.GHAST_FRUITY;
                        case "ghayelliupiter" -> Kind.GHAYELLIUPITER;
                        case "ghasbigail" -> Kind.GHASBIGAIL;
                        case "ghaslime" -> Kind.GHASLIME;
                        case "ghaslime_hatchling" -> Kind.GHASLIME_HATCHLING;
                        case "virtual_image" -> Kind.VIRTUAL_IMAGE;
                        case "tower_ghast" -> Kind.TOWER_GHAST;
                        default -> throw new IllegalStateException("尚未核对新增生物：" + id);
                    };
                    cells += sample(world, mob, kind);
                    if (kind == Kind.GHASLIME) {
                        var slime = (GhaslimeEntity) mob;
                        for (int size : new int[] {1, 24, 25, 127}) {
                            slime.setSize(size, true);
                            check(
                                    slime.getBbWidth() == size * .5f
                                            && RagdollPhysicsWorld.supported(slime) == (size <= 24),
                                    "史莱姆实际宽度或死亡接管边界不符：" + size);
                        }
                    }
                }
            }
            check(ids == 11 && cells == 72, "生物注册数或核对项数不符：" + ids + "/" + cells);
            var zombie = EntityType.ZOMBIE.create(level);
            var loyal = TFEntities.LOYAL_ZOMBIE.get().create(level);
            cells += sample(world, zombie, Kind.ZOMBIE);
            cells += sample(world, loyal, Kind.LOYAL_ZOMBIE);
            check(cells == 84, "双端实际建体数不符：" + cells);
            loyal.setBaby(true);
            check(Kind.of(loyal) == null, "不得接管幼年忠诚僵尸。");
            loyal.setBaby(false);
            loyal.getAttribute(Attributes.SCALE).setBaseValue(.75);
            check(Kind.of(loyal) == null, "不得接管体型异常的忠诚僵尸。");
            zombie.setBaby(true);
            check(Kind.of(zombie) == null, "不得接管幼年僵尸。");
            zombie.setBaby(false);
            zombie.getAttribute(Attributes.SCALE).setBaseValue(1.5);
            check(Kind.of(zombie) == null, "不得接管体型异常的成年僵尸。");
            check(Kind.of(EntityType.ZOMBIE_VILLAGER.create(level)) == null, "不得按继承关系接管僵尸村民。");
        }
        DawnDuskTerminal.LOGGER.info("RAGDOLL_MATRIX ids={} variants={} cells={} zombies=2", ids, cells / 6, cells);
        helper.succeed();
    }

    private static int sample(Map<RagdollBackend, RagdollSolver> worlds, Mob mob, Kind kind) {
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        check(RagdollPhysicsWorld.supported(mob) && Kind.of(mob) == kind, "生物与骨架类型不符：" + id + " / " + kind);
        int cells = 0;
        for (var backend : RagdollBackend.values()) {
            check(
                    backend.defaultMode() == (backend == RagdollBackend.JOLT ? Mode.SERVER : Mode.CLIENT),
                    "旧指令默认端不符：" + backend);
            for (var mode : new Mode[] {Mode.CLIENT, Mode.SERVER}) {
                String label = id + " / " + kind + " / " + backend + " / " + mode;
                boolean routed = route(backend, mode, kind);
                check(backend.supports(mode), "缺少求解端：" + label);
                boolean declared = backend.capabilities(mode).skeletons().contains(kind);
                check(declared && routed, "后端声明或路由与基线不符：" + label);
                var world = worlds.get(backend);
                Sample result;
                try {
                    if (kind == Kind.GHASLIME) {
                        var slime = (GhaslimeEntity) mob;
                        slime.setSize(2, true);
                        result = probe(world, backend, mode, slime, kind);
                        slime.setSize(4, true);
                        var large = probe(world, backend, mode, slime, kind);
                        check(Math.abs(large.width - 2 * result.width) < 1e-5, "大型史莱姆宽度不符：" + label);
                    } else {
                        result = probe(world, backend, mode, mob, kind);
                    }
                } catch (RuntimeException failure) {
                    DawnDuskTerminal.LOGGER.error("适配器验证失败：{}。", label, failure);
                    throw failure;
                }
                check(result.parts > 0, "正规路由未创建刚体：" + label);
                DawnDuskTerminal.LOGGER.info(
                        "RAGDOLL_CELL {} declared={} routed={} parts={} adapterOnly={}",
                        label,
                        declared,
                        routed,
                        result.parts,
                        !routed);
                cells++;
            }
        }
        return cells;
    }

    private static boolean route(RagdollBackend backend, Mode mode, Kind kind) {
        Mode actual;
        try {
            actual = backend.requireRoute(mode, kind, mode == Mode.SERVER && kind.serverSkeleton() != null);
        } catch (IllegalStateException rejected) {
            return false;
        }
        check(actual == mode, "路由切换了求解端：" + kind + " / " + backend);
        return true;
    }

    private record Sample(int parts, double width) {}

    private static Sample probe(RagdollSolver world, RagdollBackend backend, Mode mode, Mob mob, Kind kind) {
        int size = mob instanceof GhaslimeEntity slime ? slime.getSize() : 0;
        var result = mode == Mode.SERVER ? server(world, backend, kind, size) : local(backend, mob, kind, size);
        if (kind == Kind.GHASLIME || kind == Kind.GHASLIME_HATCHLING) {
            check(result.parts == 1 && Math.abs(result.width - mob.getBbWidth()) < 1e-5, "头部尺寸不符：" + kind + "/" + size);
        }
        return result;
    }

    private static Sample server(RagdollSolver world, RagdollBackend backend, Kind kind, int size) {
        var skeleton = kind.serverSkeleton();
        var expected = switch (kind) {
            case FOREST_RANGER -> RagdollSkeleton.FOREST_RANGER;
            case LIVING_ARMOR, ZOMBIE, LOYAL_ZOMBIE -> RagdollSkeleton.LIVING_ARMOR;
            case GHAST_ELITE -> RagdollSkeleton.GHAST_ELITE;
            case GHAST_FRUITY -> RagdollSkeleton.GHAST_FRUITY;
            case GHAYELLIUPITER -> RagdollSkeleton.GHAYELLIUPITER;
            case GHASBIGAIL -> RagdollSkeleton.GHASBIGAIL;
            case GHASLIME -> RagdollSkeleton.GHASLIME;
            case GHASLIME_HATCHLING -> RagdollSkeleton.GHASLIME_HATCHLING;
            case VIRTUAL_IMAGE -> RagdollSkeleton.VIRTUAL_IMAGE;
            case STRING_SMALL -> RagdollSkeleton.STRING_SMALL;
            case STRING_LARGE -> RagdollSkeleton.STRING_LARGE;
            case TOWER_GHAST -> RagdollSkeleton.TOWER_GHAST;
        };
        check(skeleton == expected, "服务端骨架与基线不符：" + kind);
        check(skeleton != null && RagdollPhysicsWorld.corpseType(skeleton) != null, "缺少遗体注册项：" + kind);
        var rig = kind == Kind.GHASLIME ? skeleton.forAppearance(size) : skeleton;
        double width = 0;
        if (kind == Kind.GHASLIME || kind == Kind.GHASLIME_HATCHLING) {
            check(rig.bone(0).bone().equals("head") && rig.joints().isEmpty(), "单段骨架应仅绑定头部：" + kind);
            width = ((RagdollSkeleton.Box) rig.bone(0).shape()).width();
        }
        AABB bounds;
        try (var body = world.create(rig, ORIGIN, new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
            fall(
                    () -> {
                        for (int substep = 0; substep < 3; substep++) world.step();
                    },
                    body,
                    rig.size(),
                    i -> rig.bone(i).shape().mass(),
                    backend,
                    Mode.SERVER,
                    kind,
                    size);
            bounds = body.bounds();
            check(!world.contacts(bounds).isEmpty(), backend + " 未登记刚体：" + kind);
        }
        check(world.contacts(bounds).isEmpty(), backend + " 未释放刚体：" + kind);
        return new Sample(rig.size(), width);
    }

    private static Sample local(RagdollBackend backend, Mob mob, Kind kind, int size) {
        var rig = RagdollRig.forMob(mob);
        int count = switch (kind) {
            case FOREST_RANGER, TOWER_GHAST -> 10;
            case LIVING_ARMOR, VIRTUAL_IMAGE, ZOMBIE, LOYAL_ZOMBIE -> 6;
            case GHAST_ELITE -> 22;
            case GHAST_FRUITY, GHASBIGAIL -> 19;
            case GHAYELLIUPITER -> 35;
            case GHASLIME, GHASLIME_HATCHLING -> 1;
            case STRING_SMALL -> 8;
            case STRING_LARGE -> 12;
            default -> throw new IllegalArgumentException(kind.name());
        };
        check(rig.parts.size() == count, "本地骨架分段数与基线不符：" + kind);
        if (count == 1) {
            check(rig.names.getOrDefault("head", -1) == 0 && rig.joints.isEmpty(), "本地单段骨架应仅绑定头部：" + kind);
        }
        rig.spawn(ORIGIN, Vec3.ZERO, mob.yBodyRot);
        var cache = FMLPaths.GAMEDIR.get().resolve("ddt-" + backend.id());
        try (var scene = LocalRagdollScene.open(backend, (bounds, out) -> {}, cache)) {
            var expected = switch (backend) {
                case JOLT -> JoltLocalScene.class;
                case RAPIER -> RapierScene.class;
                case FROSTFLEEE -> FrostfleeeScene.class;
            };
            check(scene.getClass() == expected, "本地求解器与所选后端不符：" + backend);
            try (var pose = scene.add(rig)) {
                fall(scene::step, pose, count, i -> rig.parts.get(i).mass, backend, Mode.CLIENT, kind, size);
                check(!pose.failed() && !scene.empty(), "本地建体失败：" + kind);
            }
            check(scene.empty(), "本地场景未释放刚体：" + kind);
        }
        return new Sample(count, rig.parts.getFirst().half.x * 2);
    }

    private record Heights(double mean, double centerOfMass) {}

    private static void fall(
            Runnable advanceTick,
            RagdollScene.Pose pose,
            int count,
            IntToDoubleFunction mass,
            RagdollBackend backend,
            Mode mode,
            Kind kind,
            int size) {
        var initial = heights(pose, count, mass);
        for (int tick = 0; tick < 8; tick++) advanceTick.run();
        var end = heights(pose, count, mass);
        double meanDrop = initial.mean - end.mean;
        double centerDrop = initial.centerOfMass - end.centerOfMass;
        DawnDuskTerminal.LOGGER.info(
                "RAGDOLL_FALL {} {} {} size={} ticks=8 mean={} center={}",
                kind,
                backend,
                mode,
                size,
                meanDrop,
                centerDrop);
        boolean flying = switch (kind) {
            case GHAST_ELITE, GHAST_FRUITY, TOWER_GHAST, GHAYELLIUPITER, GHASBIGAIL, GHASLIME_HATCHLING -> true;
            default -> false;
        };
        // 八刻内阻力不能忽略。用线性阻尼运动方程的解析位移还原重力倍率，保留子步积分误差范围。
        double gravity = backend == RagdollBackend.FROSTFLEEE ? 32 : 9.81;
        double distance = flying ? (0.4 + Math.expm1(-0.9 * 0.4) / 0.9) / 0.9 : 0.5 * 0.4 * 0.4;
        double ratio = centerDrop / (gravity * distance);
        String detail = "分段平均下落量为 " + meanDrop + " 格，质心下落量为 " + centerDrop + " 格。";
        if (flying) {
            check(ratio > 0.087 && ratio < 0.096, "飞行恶魂的重力应为普通重力的 9%。" + detail);
        } else {
            check(centerDrop > 0.1 && ratio > 0.8 && ratio < 1.06, "普通重力下八刻的质心下落量异常。" + detail);
        }
    }

    private static Heights heights(RagdollScene.Pose pose, int count, IntToDoubleFunction mass) {
        double sum = 0, weighted = 0, total = 0;
        for (int i = 0; i < count; i++) {
            var position = pose.position(i);
            var rotation = pose.rotation(i);
            boolean valid = Double.isFinite(position.lengthSqr()) && Math.abs(rotation.lengthSquared() - 1) < 1e-4;
            check(valid, "分段姿态无效：" + i);
            double weight = mass.applyAsDouble(i);
            sum += position.y;
            weighted += position.y * weight;
            total += weight;
        }
        return new Heights(sum / count, weighted / total);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
