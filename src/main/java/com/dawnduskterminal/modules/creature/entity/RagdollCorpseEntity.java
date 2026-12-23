package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.client.RagdollDragClient;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class RagdollCorpseEntity extends Entity {
    private static final EntityDataAccessor<CompoundTag> POSE =
            SynchedEntityData.defineId(RagdollCorpseEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> ARMOR =
            SynchedEntityData.defineId(RagdollCorpseEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> HAND_ITEMS =
            SynchedEntityData.defineId(RagdollCorpseEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final int FLOATS_PER_PART = 7;
    private static final double BOUNDS_MARGIN = 0.3;
    private static final ThreadLocal<RagdollSkeleton> CONSTRUCTING = new ThreadLocal<>();
    public static final int SNAPSHOT_INTERVAL = 2;
    public static final int LIFE_TICKS = 20 * 25;

    /**
     * 尸体的一段。段名是全系统共用的角色标识，段序号由所属骨架的声明顺序给出，
     * 因此不同体型的段数与段序互不相干。人形的十段与大恶魂的二十二段在同一套类型下表达。
     */
    public record Segment(String name) {
        /** 人形躯干：根段。 */
        public static final Segment TORSO = new Segment("torso");

        public static final Segment HEAD = new Segment("head");
        public static final Segment LEFT_ARM = new Segment("left_arm");
        public static final Segment LEFT_FOREARM = new Segment("left_forearm");
        public static final Segment RIGHT_ARM = new Segment("right_arm");
        public static final Segment RIGHT_FOREARM = new Segment("right_forearm");
        public static final Segment LEFT_THIGH = new Segment("left_thigh");
        public static final Segment LEFT_SHIN = new Segment("left_shin");
        public static final Segment RIGHT_THIGH = new Segment("right_thigh");
        public static final Segment RIGHT_SHIN = new Segment("right_shin");

        /** 大恶魂躯干：根段，对应模型骨 {@code thehead}。 */
        public static final Segment BODY = new Segment("body");

        public static final Segment LEFT_TENTACLE_1 = new Segment("left_tentacle_1");
        public static final Segment LEFT_TENTACLE_2 = new Segment("left_tentacle_2");
        public static final Segment LEFT_TENTACLE_3 = new Segment("left_tentacle_3");
        public static final Segment RIGHT_TENTACLE_1 = new Segment("right_tentacle_1");
        public static final Segment RIGHT_TENTACLE_2 = new Segment("right_tentacle_2");
        public static final Segment RIGHT_TENTACLE_3 = new Segment("right_tentacle_3");
        public static final Segment LEG_MIDDLE_1 = new Segment("leg_middle_1");
        public static final Segment LEG_MIDDLE_2 = new Segment("leg_middle_2");
        public static final Segment LEG_MIDDLE_3 = new Segment("leg_middle_3");
        public static final Segment LEG_FRONT_LEFT_1 = new Segment("leg_front_left_1");
        public static final Segment LEG_FRONT_LEFT_2 = new Segment("leg_front_left_2");
        public static final Segment LEG_FRONT_LEFT_3 = new Segment("leg_front_left_3");
        public static final Segment LEG_FRONT_RIGHT_1 = new Segment("leg_front_right_1");
        public static final Segment LEG_FRONT_RIGHT_2 = new Segment("leg_front_right_2");
        public static final Segment LEG_FRONT_RIGHT_3 = new Segment("leg_front_right_3");
        public static final Segment LEG_BACK_LEFT_1 = new Segment("leg_back_left_1");
        public static final Segment LEG_BACK_LEFT_2 = new Segment("leg_back_left_2");
        public static final Segment LEG_BACK_LEFT_3 = new Segment("leg_back_left_3");
        public static final Segment LEG_BACK_RIGHT_1 = new Segment("leg_back_right_1");
        public static final Segment LEG_BACK_RIGHT_2 = new Segment("leg_back_right_2");
        public static final Segment LEG_BACK_RIGHT_3 = new Segment("leg_back_right_3");

        /** 恶果的飘带：六组各三段，段名与几何骨名一致。 */
        public static final Segment RIBBON_1 = new Segment("ribbon_1");

        public static final Segment RIBBON_2 = new Segment("ribbon_2");
        public static final Segment RIBBON_4 = new Segment("ribbon_4");
        public static final Segment RIBBON_5 = new Segment("ribbon_5");
        public static final Segment RIBBON_6 = new Segment("ribbon_6");
        public static final Segment RIBBON_8 = new Segment("ribbon_8");
        public static final Segment RIBBON_9 = new Segment("ribbon_9");
        public static final Segment RIBBON_10 = new Segment("ribbon_10");
        public static final Segment RIBBON_12 = new Segment("ribbon_12");
        public static final Segment RIBBON_13 = new Segment("ribbon_13");
        public static final Segment RIBBON_14 = new Segment("ribbon_14");
        public static final Segment RIBBON_16 = new Segment("ribbon_16");
        public static final Segment RIBBON_17 = new Segment("ribbon_17");
        public static final Segment RIBBON_18 = new Segment("ribbon_18");
        public static final Segment RIBBON_20 = new Segment("ribbon_20");
        public static final Segment RIBBON_21 = new Segment("ribbon_21");
        public static final Segment RIBBON_22 = new Segment("ribbon_22");
        public static final Segment RIBBON_24 = new Segment("ribbon_24");

        @Override
        public String toString() {
            return name;
        }
    }

    public record Part(float x, float y, float z, Quaternionfc rotation) {}

    public record Frame(
            RagdollSkeleton skeleton, Vec3 root, List<Part> parts, UUID source, int appearance, boolean still) {
        CompoundTag encode() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("source", source);
            tag.putInt("appearance", appearance);
            if (skeleton.ring()) tag.putBoolean("large", skeleton.size() == 12);
            tag.putBoolean("still", still);
            tag.putDouble("x", root.x);
            tag.putDouble("y", root.y);
            tag.putDouble("z", root.z);
            int[] values = new int[parts.size() * FLOATS_PER_PART];
            int j = 0;
            for (Part part : parts) {
                values[j++] = Float.floatToIntBits(part.x);
                values[j++] = Float.floatToIntBits(part.y);
                values[j++] = Float.floatToIntBits(part.z);
                values[j++] = Float.floatToIntBits(part.rotation.x());
                values[j++] = Float.floatToIntBits(part.rotation.y());
                values[j++] = Float.floatToIntBits(part.rotation.z());
                values[j++] = Float.floatToIntBits(part.rotation.w());
            }
            tag.putIntArray("parts", values);
            return tag;
        }

        /** 解出同步帧；段数与本骨架不符或任一数值越界时返回 {@code null}。 */
        static Frame decode(CompoundTag tag, RagdollSkeleton skeleton) {
            if (!tag.contains("appearance", Tag.TAG_INT) || (tag.getBoolean("large") && !skeleton.ring())) return null;
            if (skeleton == RagdollSkeleton.STRING_SMALL && tag.getBoolean("large"))
                skeleton = RagdollSkeleton.STRING_LARGE;
            skeleton = skeleton.forAppearance(tag.getInt("appearance"));
            if (skeleton == null) return null;
            int[] values = tag.getIntArray("parts");
            Vec3 root = new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
            if (values.length != skeleton.size() * FLOATS_PER_PART
                    || !tag.hasUUID("source")
                    || !finiteWithin(root.x, 30_000_100)
                    || !finiteWithin(root.y, 30_000_100)
                    || !finiteWithin(root.z, 30_000_100)) {
                return null;
            }
            List<Part> parts = new ArrayList<>();
            for (int i = 0; i < values.length; i += FLOATS_PER_PART) {
                float x = Float.intBitsToFloat(values[i]);
                float y = Float.intBitsToFloat(values[i + 1]);
                float z = Float.intBitsToFloat(values[i + 2]);
                Quaternionf rotation = new Quaternionf(
                        Float.intBitsToFloat(values[i + 3]),
                        Float.intBitsToFloat(values[i + 4]),
                        Float.intBitsToFloat(values[i + 5]),
                        Float.intBitsToFloat(values[i + 6]));
                float length = rotation.lengthSquared();
                // 段偏移的上限取骨架跨度：大恶魂的触手尖端离根十格以上。
                double offset = skeleton.reach() + 1;
                if ((i == 0 && (x != 0 || y != 0 || z != 0))
                        || !finiteWithin(x, offset)
                        || !finiteWithin(y, offset)
                        || !finiteWithin(z, offset)
                        || !(length > 0.9F && length < 1.1F)) {
                    return null;
                }
                parts.add(new Part(x, y, z, rotation.normalize()));
            }
            return new Frame(
                    skeleton,
                    root,
                    List.copyOf(parts),
                    tag.getUUID("source"),
                    tag.getInt("appearance"),
                    tag.getBoolean("still"));
        }

        private static boolean finiteWithin(double value, double limit) {
            return Math.abs(value) <= limit;
        }

        public Part part(Segment segment) {
            return parts.get(skeleton.index(segment));
        }
    }

    private final RagdollSkeleton skeleton;
    private AABB[] segmentBounds;
    private List<VoxelShape> collisionShapes;
    private List<VoxelShape> liveCollisionShapes;
    private final PoseBlend blend = new PoseBlend();
    private ItemStack[] armor;
    private ItemStack mainHand = ItemStack.EMPTY;
    private ItemStack offhand = ItemStack.EMPTY;
    private int receivedAt;
    private boolean corpseContact;

    /**
     * 骨架由注册该实体类型时传入的工厂给定，两端由同一份常量表构造，因此无需另行同步体型。
     */
    public RagdollCorpseEntity(EntityType<? extends RagdollCorpseEntity> type, Level level, RagdollSkeleton skeleton) {
        super(type, level);
        this.skeleton = skeleton;
        setBoundingBox(makeBoundingBox());
    }

    // Entity 构造期 makeBoundingBox 早于字段初始化 这里按无帧处理
    private Frame latest() {
        return blend == null ? null : blend.latest();
    }

    /** 供实体类型工厂调用：Entity 构造期间字段尚未赋值，静态包围盒由本线程暂存。 */
    public static RagdollCorpseEntity create(
            EntityType<? extends RagdollCorpseEntity> type, Level level, RagdollSkeleton skeleton) {
        RagdollSkeleton previous = CONSTRUCTING.get();
        CONSTRUCTING.set(skeleton);
        try {
            return new RagdollCorpseEntity(type, level, skeleton);
        } finally {
            if (previous == null) {
                CONSTRUCTING.remove();
            } else {
                CONSTRUCTING.set(previous);
            }
        }
    }

    public RagdollSkeleton skeleton() {
        Frame latest = latest();
        return latest == null ? skeleton : latest.skeleton;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(POSE, new CompoundTag());
        builder.define(ARMOR, new CompoundTag());
        builder.define(HAND_ITEMS, new CompoundTag());
    }

    void publish(Frame frame) {
        CompoundTag pose = frame.encode();
        pose.putLong("sampleTick", level().getGameTime());
        entityData.set(POSE, pose);
    }

    /** 把来源生物的四件护甲写入同步数据，供客户端按同体型渲染。 */
    void publishArmor(List<ItemStack> slots) {
        ListTag list = new ListTag();
        for (ItemStack stack : slots) {
            list.add(stack.isEmpty() ? new CompoundTag() : stack.saveOptional(registryAccess()));
        }
        CompoundTag tag = new CompoundTag();
        tag.put("slots", list);
        entityData.set(ARMOR, tag);
    }

    /** 把来源生物的主手与副手物品写入同步数据，供客户端按物理段渲染。 */
    void publishHandItems(ItemStack mainHand, ItemStack offhand) {
        CompoundTag tag = new CompoundTag();
        tag.put("main", mainHand.isEmpty() ? new CompoundTag() : mainHand.saveOptional(registryAccess()));
        tag.put("off", offhand.isEmpty() ? new CompoundTag() : offhand.saveOptional(registryAccess()));
        entityData.set(HAND_ITEMS, tag);
    }

    public ItemStack mainHandItem() {
        return mainHand;
    }

    public ItemStack offhandItem() {
        return offhand;
    }

    /** 头、胸、腿、脚四件，缺件为空栈。 */
    public ItemStack armor(EquipmentSlot slot) {
        if (armor == null) return ItemStack.EMPTY;
        int index = switch (slot) {
            case HEAD -> 0;
            case CHEST -> 1;
            case LEGS -> 2;
            case FEET -> 3;
            default -> -1;
        };
        return index < 0 ? ItemStack.EMPTY : armor[index];
    }

    public Frame currentPose() {
        return blend.latest();
    }

    void markCorpseContact() {
        corpseContact = true;
    }

    public boolean hadCorpseContact() {
        return corpseContact;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (POSE.equals(key)) {
            CompoundTag pose = entityData.get(POSE);
            Frame frame = Frame.decode(pose, skeleton);
            if (frame != null) {
                if (level().isClientSide && pose.contains("sampleTick", Tag.TAG_LONG)) {
                    blend.offer(frame, pose.getLong("sampleTick"), tickCount);
                } else {
                    blend.offer(frame);
                }
                setBoundingBox(makeBoundingBox());
                segmentBounds = null;
                collisionShapes = null;
                receivedAt = tickCount;
            }
        } else if (ARMOR.equals(key)) {
            armor = decodeArmor(entityData.get(ARMOR));
        } else if (HAND_ITEMS.equals(key)) {
            CompoundTag tag = entityData.get(HAND_ITEMS);
            mainHand = decodeItem(tag.getCompound("main"));
            offhand = decodeItem(tag.getCompound("off"));
        }
    }

    private ItemStack decodeItem(CompoundTag tag) {
        return tag.isEmpty() ? ItemStack.EMPTY : ItemStack.parseOptional(registryAccess(), tag);
    }

    private ItemStack[] decodeArmor(CompoundTag tag) {
        ItemStack[] slots = new ItemStack[] {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
        ListTag list = tag.getList("slots", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), slots.length); i++) {
            CompoundTag entry = list.getCompound(i);
            if (!entry.isEmpty()) slots[i] = ItemStack.parseOptional(registryAccess(), entry);
        }
        return slots;
    }

    // 仅对自主移动施加阻力。客户端处理本地玩家预测，服务端不对收到的位置包再次减速。
    public static Vec3 resist(Entity actor, Vec3 move) {
        if (actor instanceof RagdollCorpseEntity
                || !actor.isAlive()
                || actor.noPhysics
                || actor.isSpectator()
                || actor.isPassenger()
                || actor instanceof LivingEntity living && living.isSleeping()
                || !(actor instanceof LivingEntity || actor.isPushable() || actor.canBeCollidedWith())
                || !(move.lengthSqr() > 1e-6 && move.lengthSqr() <= 0.36)) return move;
        boolean client = actor.level().isClientSide;
        if (client) {
            if (!(actor instanceof Player player && player.isLocalPlayer())) return move;
        } else if (!RagdollPhysicsWorld.hasCorpses(actor.level())) return move;
        AABB box = actor.getBoundingBox();
        AABB swept = box.expandTowards(move);
        var nearby = actor.level().getEntitiesOfClass(RagdollCorpseEntity.class, swept.inflate(2));
        if (!nearby.isEmpty() && !client && !(actor instanceof Player)) RagdollPhysicsWorld.recordMove(actor);
        double speed = move.horizontalDistance();
        if (speed < 0.001) return move;
        double dragLoad = -1;
        double contactLoad = -1;
        if (client) {
            int draggedId = RagdollDragClient.draggedEntityId();
            Entity dragged = draggedId < 0 ? null : actor.level().getEntity(draggedId);
            if (dragged instanceof RagdollCorpseEntity corpse) {
                Frame pose = corpse.latest();
                if (pose != null) {
                    int part = RagdollDragClient.draggedPart(corpse);
                    if (part >= 0 && part < pose.skeleton().size()) {
                        dragLoad = pose.skeleton().load(part);
                    }
                }
            }
        }
        if (!nearby.isEmpty()) {
            for (var corpse : nearby) {
                Frame pose = corpse.latest();
                if (pose == null) continue;
                AABB[] bounds = corpse.boundsBySegment();
                for (int index = 0; index < bounds.length; index++) {
                    AABB part = bounds[index];
                    if (!swept.intersects(part) || box.minY >= part.maxY || box.maxY <= part.minY) continue;
                    // 玩家站在该段质心上方时视为踩在其上，不施加移动减速。
                    double centerY = pose.root().y + pose.parts().get(index).y();
                    if (box.minY > centerY) continue;
                    double gapX = Math.max(part.minX - box.maxX, box.minX - part.maxX);
                    double gapZ = Math.max(part.minZ - box.maxZ, box.minZ - part.maxZ);
                    // 只削减越过接触面的法向分量；多段或多具重叠时取负载最大的一段，不累乘。
                    boolean crossed = false;
                    if (gapX >= gapZ) {
                        if ((part.minX + part.maxX - box.minX - box.maxX) * move.x > 0)
                            crossed = Math.abs(move.x) - Math.max(0, gapX) > 0;
                    } else if ((part.minZ + part.maxZ - box.minZ - box.maxZ) * move.z > 0) {
                        crossed = Math.abs(move.z) - Math.max(0, gapZ) > 0;
                    }
                    if (crossed) {
                        contactLoad = Math.max(contactLoad, pose.skeleton().load(index));
                    }
                }
            }
        }
        // 推挤设速度下限，拖拽不加下限，保证推着大型遗体行走而不会被粘死。
        double dragFactor = dragLoad < 0 ? 1.0 : Math.clamp(1.0 - dragLoad / RagdollSkeleton.LOAD_CAPACITY, 0.0, 1.0);
        double contactFactor = contactLoad < 0
                ? 1.0
                : Math.max(
                        Math.clamp(1.0 - contactLoad / RagdollSkeleton.LOAD_CAPACITY, 0.0, 1.0),
                        RagdollSkeleton.PUSH_FACTOR_FLOOR);
        double factor = Math.min(dragFactor, contactFactor);
        if (factor >= 1.0) return move;
        return new Vec3(move.x * factor, move.y, move.z * factor);
    }

    void setLiveCollisionShapes(List<VoxelShape> shapes) {
        liveCollisionShapes = shapes;
    }

    /** 各段实际碰撞形状。服务端取刚体实时姿态，客户端取最近一次网络姿态。 */
    public List<VoxelShape> collisionShapes() {
        if (liveCollisionShapes != null) return liveCollisionShapes;
        Frame latest = latest();
        if (latest == null) return List.of();
        if (collisionShapes != null) return collisionShapes;
        List<Vec3> centers = new ArrayList<>(latest.parts().size());
        List<Quaternionf> rotations = new ArrayList<>(latest.parts().size());
        for (Part part : latest.parts()) {
            centers.add(latest.root.add(part.x, part.y, part.z));
            rotations.add(new Quaternionf(part.rotation));
        }
        collisionShapes = buildCollisionShapes(latest.skeleton, centers, rotations);
        return collisionShapes;
    }

    static List<VoxelShape> buildCollisionShapes(
            RagdollSkeleton skeleton, List<Vec3> centers, List<Quaternionf> rotations) {
        List<VoxelShape> shapes = new ArrayList<>(centers.size());
        for (int index = 0; index < centers.size(); index++) {
            Segment segment = skeleton.segment(index);
            if (skeleton.bone(segment).shape() instanceof RagdollSkeleton.Box box) {
                shapes.add(RagdollCollisionShape.box(
                        centers.get(index), rotations.get(index), box.width(), box.height(), box.depth()));
            } else {
                RagdollSkeleton.Capsule capsule =
                        (RagdollSkeleton.Capsule) skeleton.bone(segment).shape();
                shapes.add(RagdollCollisionShape.capsule(
                        centers.get(index), rotations.get(index), capsule.radius(), capsule.length(), capsule.roll()));
            }
        }
        return List.copyOf(shapes);
    }

    private AABB[] boundsBySegment() {
        if (segmentBounds != null) return segmentBounds;
        Frame latest = latest();
        segmentBounds = new AABB[latest.parts().size()];
        for (int index = 0; index < latest.parts().size(); index++) {
            segmentBounds[index] = partBound(latest, index);
        }
        return segmentBounds;
    }

    /** 当前同步帧中一段的轴对齐包围盒，取该段碰撞形状旋转后的外接盒。 */
    public static AABB partBound(Frame frame, int index) {
        Part part = frame.parts().get(index);
        Vec3 center = frame.root().add(part.x(), part.y(), part.z());
        Vector3f half =
                shapeHalf(frame.skeleton().bone(frame.skeleton().segment(index)).shape(), part.rotation());
        return new AABB(center, center).inflate(half.x, half.y, half.z);
    }

    /** 拖拽高亮与实体拾取所用的显示包围盒：恶魂系取渲染几何占位，其余骨架回落到碰撞形状。 */
    public static AABB partDisplayBound(Frame frame, int index) {
        AABB display = RagdollDisplayGeometry.bound(frame, index);
        return display != null ? display : partBound(frame, index);
    }

    private static Vector3f shapeHalf(RagdollSkeleton.Shape shape, Quaternionfc q) {
        if (shape instanceof RagdollSkeleton.Box box) {
            return new Vector3f((float) box.width() / 2, 0, 0)
                    .rotate(q)
                    .absolute()
                    .add(new Vector3f(0, (float) box.height() / 2, 0).rotate(q).absolute())
                    .add(new Vector3f(0, 0, (float) box.depth() / 2).rotate(q).absolute());
        }
        RagdollSkeleton.Capsule capsule = (RagdollSkeleton.Capsule) shape;
        float r = (float) capsule.radius();
        return new Vector3f(0, (float) capsule.length() / 2, 0)
                .rotateZ((float) capsule.roll())
                .rotate(q)
                .absolute()
                .add(r, r, r);
    }

    private static AABB poseBounds(Frame frame) {
        if (frame == null || frame.parts().isEmpty()) return null;
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;
        for (int index = 0; index < frame.parts().size(); index++) {
            AABB box = partDisplayBound(frame, index);
            minX = Math.min(minX, box.minX);
            minY = Math.min(minY, box.minY);
            minZ = Math.min(minZ, box.minZ);
            maxX = Math.max(maxX, box.maxX);
            maxY = Math.max(maxY, box.maxY);
            maxZ = Math.max(maxZ, box.maxZ);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static AABB skeletonBounds(RagdollSkeleton skeleton) {
        RagdollSkeleton.Bone root = skeleton.bone(skeleton.root());
        Quaternionf identity = new Quaternionf();
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;
        RagdollDisplayGeometry.Box[] display = RagdollDisplayGeometry.table(skeleton);
        for (int index = 0; index < skeleton.size(); index++) {
            RagdollSkeleton.Bone bone = skeleton.bone(index);
            Vec3 center = new Vec3(bone.x() - root.x(), bone.y() - root.y(), bone.z() - root.z());
            Vector3f half;
            if (display != null && index < display.length && display[index] != null) {
                RagdollDisplayGeometry.Box table = display[index];
                center = center.add(table.offsetX(), table.offsetY(), table.offsetZ());
                half = new Vector3f((float) table.halfX(), (float) table.halfY(), (float) table.halfZ());
            } else {
                half = shapeHalf(bone.shape(), identity);
            }
            AABB box = new AABB(center, center).inflate(half.x, half.y, half.z);
            minX = Math.min(minX, box.minX);
            minY = Math.min(minY, box.minY);
            minZ = Math.min(minZ, box.minZ);
            maxX = Math.max(maxX, box.maxX);
            maxY = Math.max(maxY, box.maxY);
            maxZ = Math.max(maxZ, box.maxZ);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    @Override
    public void tick() {
        super.tick();
        Frame latest = latest();
        Frame older = blend == null ? null : blend.older();
        if (!level().isClientSide || latest == null || latest.still || !latest.skeleton.floating()) return;
        if (tickCount - receivedAt > SNAPSHOT_INTERVAL || older == null || older == latest) return;
        if (!(latest.skeleton.bone(0).shape() instanceof RagdollSkeleton.Box box)) return;
        Vec3 movement = latest.root.subtract(older.root).scale(1.0 / SNAPSHOT_INTERVAL);
        floatingParticles(level(), latest.root, movement, new Vec3(box.width(), box.height(), box.depth()).scale(.5));
    }

    public static void floatingParticles(Level level, Vec3 center, Vec3 movement, Vec3 half) {
        if (!level.isClientSide || movement.lengthSqr() == 0) return;
        for (int i = 0; i < Math.ceil(half.x); i++) {
            level.addParticle(
                    DustParticleOptions.REDSTONE,
                    center.x + (level.random.nextDouble() - .5) * half.x * 1.6,
                    center.y + half.y * .65,
                    center.z + (level.random.nextDouble() - .5) * half.z * 1.6,
                    -movement.x * .2,
                    .06,
                    -movement.z * .2);
        }
    }

    public Frame interpolatedPose(float partialTick) {
        return blend.at(tickCount + partialTick);
    }

    static final class PoseBlend {
        private static final int PLAYBACK_DELAY = SNAPSHOT_INTERVAL + 1;
        private static final int MAX_LEAD = PLAYBACK_DELAY + 1;

        private record Sample(Frame frame, long tick) {}

        private final List<Sample> samples = new ArrayList<>();
        // end 是队尾姿态在客户端的显示时刻，首段起点由首次渲染确定。
        private float end;
        private Frame older;
        private Frame latest;
        private Frame from;
        private Frame to;
        private float start = Float.NaN;
        private boolean pending;

        Frame latest() {
            return latest;
        }

        Frame older() {
            return older;
        }

        boolean offer(Frame frame) {
            return offer(frame, -1, 0);
        }

        boolean offer(Frame frame, long sampleTick, int clock) {
            Frame before = latest;
            boolean timed = sampleTick >= 0;
            boolean wasTimed = !samples.isEmpty();
            boolean reset = before == null
                    || !before.source.equals(frame.source)
                    || before.appearance != frame.appearance
                    || !before.skeleton.id().equals(frame.skeleton.id())
                    || timed != wasTimed;
            older = reset ? frame : before;
            latest = frame;
            if (reset) {
                samples.clear();
                from = to = timed ? null : frame;
                start = Float.NaN;
                pending = false;
            }
            if (timed) {
                enqueue(new Sample(frame, sampleTick), clock);
            } else {
                pending = !reset;
            }
            return reset;
        }

        private void restart(float clock) {
            samples.clear();
            start = Float.NaN;
            end = clock + PLAYBACK_DELAY;
        }

        private void enqueue(Sample next, int clock) {
            Sample previous = samples.isEmpty() ? null : samples.getLast();
            long gap = previous == null ? 0 : next.tick - previous.tick;
            if (previous == null || gap < 0 || (gap > MAX_LEAD && !previous.frame.still)) {
                restart(clock);
            } else if (gap == 0) {
                samples.set(samples.size() - 1, next);
                return;
            } else if (clock > end || (previous.frame.still && gap > SNAPSHOT_INTERVAL)) {
                // 缓冲耗尽或休眠结束时，仅从上一姿态回放一次常规运动，不重演静止期。
                restart(clock);
                samples.add(new Sample(previous.frame, next.tick - SNAPSHOT_INTERVAL));
            } else {
                // 收包时只有整刻时钟，限制积压时保留渲染的刻内相位。
                end += gap;
                if (Math.floor(end) > clock + MAX_LEAD) end = clock + MAX_LEAD;
            }
            samples.add(next);
            // 整刻差恰好达到上限时，当前段仍可能因刻内相位而尚未播完。
            while (samples.size() > 1 && next.tick - samples.get(1).tick > MAX_LEAD) {
                samples.removeFirst();
                start = end - (next.tick - samples.getFirst().tick);
            }
        }

        Frame at(float clock) {
            if (!samples.isEmpty()) return replay(clock);
            if (latest == null) return null;
            if (pending) {
                Frame shown = from == null ? latest : sample(clock);
                from = shown;
                to = latest;
                start = clock;
                pending = false;
            }
            return sample(clock);
        }

        private Frame replay(float clock) {
            if (clock < start - 1 || end >= clock + MAX_LEAD + 1) {
                Sample newest = samples.getLast();
                restart(clock);
                samples.add(newest);
            }
            if (samples.size() == 1) return latest;
            if (Float.isNaN(start)) {
                // 首段立即起步并多用一刻建立缓冲。离屏过久时按原时限追赶。
                start = Math.min(clock, end - SNAPSHOT_INTERVAL);
                if (samples.size() == 2 && start == clock) end = Math.max(end, clock + PLAYBACK_DELAY);
            }
            while (samples.size() > 1) {
                Sample target = samples.get(1);
                float due = end - (samples.getLast().tick - target.tick);
                if (clock < due) {
                    Frame first = samples.getFirst().frame;
                    if (clock <= start) return first;
                    return interpolate(first, target.frame, (clock - start) / (due - start));
                }
                samples.removeFirst();
                start = due;
            }
            return latest;
        }

        private Frame sample(float clock) {
            if (from == null) return latest;
            if (from == to) return to;
            if (Float.isNaN(start)) return to;
            float alpha = Math.clamp((clock - start) / SNAPSHOT_INTERVAL, 0.0F, 1.0F);
            if (alpha <= 0.0F) return from;
            if (alpha >= 1.0F) return to;
            return interpolate(from, to, alpha);
        }

        private static Frame interpolate(Frame a, Frame b, float alpha) {
            List<Part> parts = new ArrayList<>(b.parts.size());
            for (int i = 0; i < b.parts.size(); i++) {
                Part from = a.parts.get(i);
                Part to = b.parts.get(i);
                Vector3f offset = new Vector3f(from.x, from.y, from.z).lerp(new Vector3f(to.x, to.y, to.z), alpha);
                parts.add(new Part(
                        offset.x, offset.y, offset.z, from.rotation.slerp(to.rotation, alpha, new Quaternionf())));
            }
            return new Frame(b.skeleton, a.root.lerp(b.root, alpha), List.copyOf(parts), b.source, b.appearance, false);
        }
    }

    /**
     * 按当前姿态各段的实际位置与碰撞形状求外接盒，再加 0.3 格余量。
     *
     * <p>{@code Entity} 的构造函数在建位时就会调用本方法，此刻姿态字段为空，
     * 由工厂暂存的骨架取站立姿态的静态包围盒兜底。
     */
    @Override
    protected AABB makeBoundingBox() {
        Frame latest = latest();
        if (latest != null) {
            AABB pose = poseBounds(latest);
            if (pose != null) return pose.inflate(BOUNDS_MARGIN);
        }
        RagdollSkeleton active = skeleton != null ? skeleton : CONSTRUCTING.get();
        if (active != null) return skeletonBounds(active).move(position()).inflate(BOUNDS_MARGIN);
        return super.makeBoundingBox();
    }

    // 物理绑定和归档均属于原世界，跨维复制实体时不会随之迁移。
    @Override
    public boolean canChangeDimensions(Level oldLevel, Level newLevel) {
        return oldLevel == level() && newLevel == level() && super.canChangeDimensions(oldLevel, newLevel);
    }

    @Override
    public boolean teleportTo(
            ServerLevel level,
            double x,
            double y,
            double z,
            Set<RelativeMovement> relativeMovements,
            float yRot,
            float xRot) {
        if (level != level()) return false;
        return super.teleportTo(level, x, y, z, relativeMovements, yRot, xRot);
    }

    @Override
    @Nullable
    public Entity changeDimension(DimensionTransition transition) {
        if (transition.newLevel() != level()) return null;
        return super.changeDimension(transition);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    /** 尸体需要可被准星拾取，左键与右键交互才能送达；弹射物仍不与其碰撞。 */
    @Override
    public boolean isPickable() {
        return latest() != null && !isRemoved();
    }

    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    /**
     * 右键交互：主手交互、主手空手且非旁观者时生效。
     *
     * <p>客户端以本次交互为按住拖拽的起点，随后按刻发送心跳；主手有物品时返回 PASS。
     */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty() || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        if (level().isClientSide) {
            if (player.isLocalPlayer()) RagdollDragClient.begin(this);
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer)) {
            return InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
