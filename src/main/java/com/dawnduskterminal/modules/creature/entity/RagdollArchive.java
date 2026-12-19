package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton.Joint;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton.JointKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** 仅保存管理员选中的服务端姿态。按来源去重，未能恢复的原始记录仍参与下次存盘。 */
final class RagdollArchive extends SavedData {
    private static final Factory<RagdollArchive> FACTORY = new Factory<>(
            () -> new RagdollArchive(new CompoundTag()), (tag, registries) -> new RagdollArchive(tag), null);
    // Jolt 接地休眠帧仍有求解残差。以下归档容差按实测峰值向上取整，单位为弧度，不改变物理限位。
    private static final double HINGE_TOLERANCE = 0.012;
    private static final double UNIVERSAL_LOCKED_TOLERANCE = 0.018;
    private static final double UNIVERSAL_LIMIT_TOLERANCE = 0.007;
    private static final double RING_TOLERANCE = 1e-5;
    private final CompoundTag records;
    private final Set<String> invalid = new HashSet<>();

    RagdollArchive(CompoundTag records) {
        this.records = records;
    }

    static RagdollArchive get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "dawnduskterminal_corpses");
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        return tag.merge(records);
    }

    int size() {
        return records.size();
    }

    void clear() {
        if (records.isEmpty()) return;
        records.getAllKeys().clear();
        invalid.clear();
        setDirty();
    }

    void select(RagdollCorpseEntity corpse) {
        Frame frame = corpse.currentPose();
        String key = frame.source().toString();
        var engine = RagdollPhysicsWorld.boundEngine(corpse);
        if (engine == null || records.contains(key) || !valid(frame, engine))
            throw new IllegalStateException("duplicate or invalid corpse");
        var tag = new CompoundTag();
        tag.putInt("version", 2);
        tag.putString("dimension", corpse.level().dimension().location().toString());
        tag.putString("engine", engine.id());
        tag.putString("skeleton", frame.skeleton().id());
        tag.putUUID("corpse", corpse.getUUID());
        tag.put("pose", frame.encode());
        var items = new ListTag();
        for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            items.add(corpse.armor(slot).saveOptional(corpse.registryAccess()));
        }
        items.add(corpse.mainHandItem().saveOptional(corpse.registryAccess()));
        items.add(corpse.offhandItem().saveOptional(corpse.registryAccess()));
        tag.put("items", items);
        records.put(key, tag);
        setDirty();
    }

    void update(Frame frame, RagdollBackend engine) {
        String key = frame.source().toString();
        var tag = records.getCompound(key);
        if (invalid.contains(key) || !engine.id().equals(tag.getString("engine")) || !valid(frame, engine)) return;
        tag.put("pose", frame.encode());
        setDirty();
    }

    void forget(UUID source) {
        records.remove(source.toString());
        setDirty();
    }

    /** 未通过启动检查时不创建世界，不改写条目，也不尝试其他引擎。 */
    void restore(ServerLevel level) {
        if (records.isEmpty() || level.getServer().getLevel(level.dimension()) != level) return;
        var server = level.getServer();
        var settings = RagdollSettings.get(server);
        if (settings.mode() != RagdollSettings.Mode.SERVER) return;
        String dimension = level.dimension().location().toString();
        for (String key : List.copyOf(records.getAllKeys())) {
            var tag = records.getCompound(key);
            if (invalid.contains(key) || !dimension.equals(tag.getString("dimension"))) continue;
            if (tag.hasUUID("corpse") && level.getEntity(tag.getUUID("corpse")) != null) continue;
            var skeleton = skeleton(tag.getString("skeleton"));
            int version = tag.getInt("version");
            String engine = tag.getString("engine");
            RagdollBackend backend = backend(engine);
            if (!tag.contains("version", Tag.TAG_INT)
                    || !(version == 2
                            || version == 1 && RagdollBackend.JOLT.id().equals(engine))
                    || !tag.hasUUID("corpse")
                    || skeleton == null
                    || backend == null) {
                reject(level, key);
                continue;
            }
            RagdollSettings.Decision decision;
            try {
                decision = settings.direct(server, backend, skeleton);
            } catch (IllegalStateException unavailable) {
                continue;
            }
            Frame frame = decode(key, tag.getCompound("pose"), skeleton, backend);
            if (frame == null || !level.isInWorldBounds(BlockPos.containing(frame.root()))) {
                reject(level, key);
                continue;
            }
            if (!skeleton.withinTerrainBudget(frame.appearance())) {
                invalid.add(key);
                DawnDuskTerminal.LOGGER.warn("世界 {} 的尸体记录 {} 超出地形扫描预算，已保留原始数据。", level.dimension(), key);
                continue;
            }
            if (!loaded(level, frame)) continue;
            List<ItemStack> items;
            try {
                items = equipment(level, tag.getList("items", Tag.TAG_COMPOUND));
            } catch (RuntimeException invalidItem) {
                reject(level, key);
                continue;
            }
            if (items.size() != 6) {
                reject(level, key);
                continue;
            }
            // 同一区域的承重关系必须在首次步进前一并恢复。
            RagdollPhysicsWorld.restore(level, decision, skeleton, tag.getUUID("corpse"), frame, items, this);
        }
    }

    private static boolean loaded(ServerLevel level, Frame frame) {
        if (!level.isPositionEntityTicking(BlockPos.containing(frame.root()))) return false;
        for (var part : frame.parts()) {
            var pos = BlockPos.containing(frame.root().add(part.x(), part.y(), part.z()));
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return false;
        }
        return true;
    }

    private static List<ItemStack> equipment(ServerLevel level, ListTag stored) {
        if (stored.size() != 6) return List.of();
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < stored.size(); i++) {
            var entry = stored.getCompound(i);
            if (entry.isEmpty()) items.add(ItemStack.EMPTY);
            else ItemStack.parse(level.registryAccess(), entry).ifPresent(items::add);
        }
        return items;
    }

    static Frame decode(String key, CompoundTag pose, RagdollSkeleton skeleton) {
        return decode(key, pose, skeleton, RagdollBackend.JOLT);
    }

    private static Frame decode(String key, CompoundTag pose, RagdollSkeleton skeleton, RagdollBackend engine) {
        if (pose.getBoolean("large") != (skeleton == RagdollSkeleton.STRING_LARGE)
                || !pose.contains("x", Tag.TAG_DOUBLE)
                || !pose.contains("y", Tag.TAG_DOUBLE)
                || !pose.contains("z", Tag.TAG_DOUBLE)
                || !pose.contains("appearance", Tag.TAG_INT)) return null;
        Frame frame = Frame.decode(pose, skeleton);
        return frame != null && frame.source().toString().equals(key) && valid(frame, engine) ? frame : null;
    }

    private void reject(ServerLevel level, String key) {
        invalid.add(key);
        DawnDuskTerminal.LOGGER.warn("世界 {} 的尸体记录 {} 无效，已保留原始数据。", level.dimension(), key);
    }

    private static RagdollSkeleton skeleton(String id) {
        for (var kind : RagdollBackend.Kind.values()) {
            var skeleton = kind.serverSkeleton();
            if (skeleton != null && skeleton.id().equals(id)) return skeleton;
        }
        return null;
    }

    private static RagdollBackend backend(String id) {
        for (var backend : RagdollBackend.values()) {
            if (backend.id().equals(id)) return backend;
        }
        return null;
    }

    private static boolean valid(Frame frame, RagdollBackend engine) {
        var skeleton = frame.skeleton();
        int appearance = frame.appearance();
        if (skeleton == RagdollSkeleton.FOREST_RANGER) {
            if (ForestRangerEntity.Appearance.of(appearance).ordinal() != appearance) return false;
        } else if (skeleton == RagdollSkeleton.LIVING_ARMOR) {
            if (HumanoidAppearance.decode(appearance) == null) return false;
        } else if (skeleton == RagdollSkeleton.GHAST_FRUITY) {
            if (GhastFruityEntity.encodeAppearance(
                            GhastFruityEntity.heldBlockFromAppearance(appearance),
                            GhastFruityEntity.isIgnitedAppearance(appearance))
                    != appearance) return false;
        } else if (skeleton.id().equals(RagdollSkeleton.GHASLIME.id())) {
            if (appearance != skeleton.directAppearance()) return false;
        } else if (!skeleton.ring() && !skeleton.id().equals(RagdollSkeleton.VIRTUAL_IMAGE.id()) && appearance != 0) {
            return false;
        }
        var root = frame.parts().get(skeleton.root());
        if (root.x() != 0 || root.y() != 0 || root.z() != 0) return false;
        // 活动帧瞬时超限时保留上一帧，不将分离或越限的约束交给求解器。
        for (Joint joint : skeleton.joints()) {
            if (!(anchor(frame, joint.parent(), joint).distance(anchor(frame, joint.child(), joint)) < 0.1f)
                    || !validRotation(frame, joint, engine)) return false;
        }
        return true;
    }

    private static boolean validRotation(Frame frame, Joint joint, RagdollBackend engine) {
        var relative = new Quaternionf(frame.part(joint.parent()).rotation())
                .conjugate()
                .mul(frame.part(joint.child()).rotation());
        if (relative.w < 0) relative.mul(-1);
        var vector = new Vector3f(relative.x, relative.y, relative.z);
        // 与 JoltRig.join 一致：约束局部 X 轴为扭转轴，万向节以骨架第二轴扭转。
        var axes = joint.axes();
        var first = new Vector3f(axes.firstX, axes.firstY, axes.firstZ);
        var second = new Vector3f(axes.secondX, axes.secondY, axes.secondZ);
        if (joint.kind() == JointKind.RING) {
            var parent = frame.skeleton().bone(joint.parent());
            var child = frame.skeleton().bone(joint.child());
            first.set(child.x() - parent.x(), child.y() - parent.y(), 0).normalize();
            second.set(0, 0, 1);
        }
        if (engine == RagdollBackend.RAPIER) {
            // Rapier 的角限位按相对四元数在各个关节轴上的投影分别求角，不采用 Jolt 的摆扭分解。
            double x = 2 * Math.atan2(vector.dot(first), relative.w);
            double y = Math.abs(2 * Math.atan2(vector.dot(second), relative.w));
            double z = Math.abs(2 * Math.atan2(vector.dot(first.cross(second)), relative.w));
            if (joint.kind() == JointKind.HINGE) {
                return -x >= joint.limit1() - HINGE_TOLERANCE
                        && -x <= joint.limit2() + HINGE_TOLERANCE
                        && Math.max(y, z) <= HINGE_TOLERANCE;
            }
            double tolerance = joint.kind() == JointKind.RING ? RING_TOLERANCE : UNIVERSAL_LIMIT_TOLERANCE;
            return Math.abs(x) <= joint.limit1() + tolerance
                    && y <= joint.limit2() + tolerance
                    && z
                            <= (joint.kind() == JointKind.UNIVERSAL
                                    ? UNIVERSAL_LOCKED_TOLERANCE
                                    : joint.limit2() + tolerance);
        }
        var twistAxis = joint.kind() == JointKind.UNIVERSAL ? second : first;
        var swingAxis = joint.kind() == JointKind.UNIVERSAL ? first : second;
        double x = vector.dot(twistAxis);
        double y = vector.dot(swingAxis);
        double z = vector.dot(twistAxis.cross(swingAxis));
        double w = relative.w;
        // Jolt 将相对旋转分解为 swing × twist。摆动达到半周时无法唯一分解，且已超出所有骨架的限位。
        double norm = w * w + x * x;
        if (!(norm > 0)) return false;
        double twist = 2 * Math.atan2(x, w);
        double swingY = 2 * Math.atan2(Math.abs(w * y - x * z), norm);
        double swingZ = 2 * Math.atan2(Math.abs(w * z + x * y), norm);
        return switch (joint.kind()) {
            // 骨架表记录父段相对子段的铰链角，与上述相对旋转的方向相反。
            case HINGE ->
                -twist >= joint.limit1() - HINGE_TOLERANCE
                        && -twist <= joint.limit2() + HINGE_TOLERANCE
                        && Math.max(swingY, swingZ) <= HINGE_TOLERANCE;
            case UNIVERSAL ->
                Math.abs(twist) <= joint.limit2() + UNIVERSAL_LIMIT_TOLERANCE
                        && swingY <= joint.limit1() + UNIVERSAL_LIMIT_TOLERANCE
                        && swingZ <= UNIVERSAL_LOCKED_TOLERANCE;
            case BALL ->
                Math.abs(twist) <= joint.limit1() + UNIVERSAL_LIMIT_TOLERANCE
                        && Math.max(swingY, swingZ) <= joint.limit2() + UNIVERSAL_LIMIT_TOLERANCE;
            // 弦环使用 Jolt 的金字塔限位，两个摆动角分别受限。
            case RING ->
                Math.abs(twist) <= joint.limit1() + RING_TOLERANCE
                        && Math.max(swingY, swingZ) <= joint.limit2() + RING_TOLERANCE;
        };
    }

    private static Vector3f anchor(Frame frame, Segment segment, Joint joint) {
        var bone = frame.skeleton().bone(segment);
        var part = frame.part(segment);
        return new Vector3f(joint.x() - bone.x(), joint.y() - bone.y(), joint.z() - bone.z())
                .rotate(part.rotation())
                .add(part.x(), part.y(), part.z());
    }
}
