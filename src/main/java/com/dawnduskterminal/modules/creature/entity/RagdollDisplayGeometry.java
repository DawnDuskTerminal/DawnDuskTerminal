package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Map;

/**
 * 恶魂系遗体的显示占位表。
 *
 * <p>拖拽高亮与实体拾取盒按渲染几何的实际占位绘制，物理碰撞形状仍沿用 {@link RagdollSkeleton} 的 {@code Shape}。
 * 采用显示表而不改动骨架尺寸的依据如下：
 *
 * <ul>
 *   <li>渲染几何含有明确不参与碰撞的外廓：精英恶魂、恶果与无人机的头部或主体有一圈下摆，母体还有外筒躯干与
 *       下段中柱。若把骨架扩到这些外廓，惯性、接触与支撑都会变化，堆叠和休眠用例随之失稳。</li>
 *   <li>部分骨架段刻意简化：精英恶魂的触手胶囊沿竖直方向而模型沿水平方向；恶果与无人机的飘带根段只取模型
 *       枢轴以下的长度；母体的腿部节长按像素取整，第三、四节的偏移与模型相差四分之一格；高塔恶魂沿用 0.7 倍
 *       游侠骨架，模型却带有宽大的头发、衣摆与袖片。</li>
 *   <li>母体的外筒躯干在渲染器中归入首段，但骨架没有对应骨段；若补齐需增加段数，改变存档段序与重载校验。</li>
 * </ul>
 *
 * <p>各项数值取自各渲染器使用的模型立方体像素除以 16，按渲染器的骨段归属汇总后扣除骨架骨点偏移，
 * 记录为段局部坐标系中的中心偏移与三轴半尺寸。未列出的段沿用碰撞形状，因此 GhastSlime 及其幼体无需表项。
 */
final class RagdollDisplayGeometry {
    /** 段局部坐标系中的显示盒：中心偏移与三轴半尺寸，单位为格。 */
    record Box(double offsetX, double offsetY, double offsetZ, double halfX, double halfY, double halfZ) {}

    private static final Map<RagdollSkeleton, Box[]> TABLES = Map.of(
            RagdollSkeleton.GHAST_ELITE, elite(),
            RagdollSkeleton.GHAST_FRUITY, fruity(),
            RagdollSkeleton.GHASBIGAIL, bigail(),
            RagdollSkeleton.GHAYELLIUPITER, carrier(),
            RagdollSkeleton.TOWER_GHAST, towerGhast());

    private RagdollDisplayGeometry() {}

    /** 返回该骨架的显示表；未配置显示表的骨架返回 {@code null}，调用方回落到物理碰撞形状。 */
    static Box[] table(RagdollSkeleton skeleton) {
        return TABLES.get(skeleton);
    }

    /** 返回当前姿态下第 {@code index} 段的显示包围盒；该段没有显示表项时返回 {@code null}。 */
    static AABB bound(Frame frame, int index) {
        Box[] boxes = TABLES.get(frame.skeleton());
        if (boxes == null || index < 0 || index >= boxes.length) return null;
        Box box = boxes[index];
        if (box == null) return null;
        Part part = frame.parts().get(index);
        Vec3 base = frame.root().add(part.x(), part.y(), part.z());
        Vector3f offset = new Vector3f((float) box.offsetX(), (float) box.offsetY(), (float) box.offsetZ())
                .rotate(part.rotation());
        Vec3 center = base.add(offset.x, offset.y, offset.z);
        Vector3f half = new Vector3f((float) box.halfX(), 0, 0)
                .rotate(part.rotation())
                .absolute()
                .add(new Vector3f(0, (float) box.halfY(), 0)
                        .rotate(part.rotation())
                        .absolute())
                .add(new Vector3f(0, 0, (float) box.halfZ())
                        .rotate(part.rotation())
                        .absolute());
        return new AABB(
                center.x - half.x,
                center.y - half.y,
                center.z - half.z,
                center.x + half.x,
                center.y + half.y,
                center.z + half.z);
    }

    private static Box box(double offsetX, double offsetY, double offsetZ, double halfX, double halfY, double halfZ) {
        return new Box(offsetX, offsetY, offsetZ, halfX, halfY, halfZ);
    }

    private static Box centered(double halfX, double halfY, double halfZ) {
        return box(0, 0, 0, halfX, halfY, halfZ);
    }

    /**
     * 精英恶魂：头部含下方三格下摆，头盒由 8 格高扩为 11 格并下移 1.5 格；
     * 触手立方体为 44×32×32、43.4×31.4×31.4、42.8×30.8×30.8 像素，长轴沿 X 轴，第三段骨点比模型中心低 0.05 格。
     * 五条腿的胶囊与模型立方体逐段一致，沿用碰撞形状。
     */
    private static Box[] elite() {
        Box[] boxes = new Box[22];
        boxes[0] = box(0, -1.5, 0, 4.0, 5.5, 4.0);
        boxes[1] = centered(1.375, 1.0, 1.0);
        boxes[2] = centered(1.35625, 0.98125, 0.98125);
        boxes[3] = box(0, 0.05, 0, 1.3375, 0.9625, 0.9625);
        boxes[4] = centered(1.375, 1.0, 1.0);
        boxes[5] = centered(1.35625, 0.98125, 0.98125);
        boxes[6] = box(0, 0.05, 0, 1.3375, 0.9625, 0.9625);
        return boxes;
    }

    /**
     * 恶果：主体由 24 像素立方体与下方 12 像素下摆组成，两种持块几何的前飘带归入主体，故取并集。
     * 十八段飘带的立方体均为 4.5×7.5×4.5 像素，模型中心比骨点在 Z 轴高 1.5 像素；
     * 每组首段另含枢轴上方 2.25 像素，骨架根段只覆盖枢轴以下，故再向 Y 轴偏 1.125 像素。
     */
    private static Box[] fruity() {
        Box[] boxes = new Box[19];
        boxes[0] = box(0, -0.375, -0.1640625, 1.125, 1.125, 0.9140625);
        double half = 4.5 / 32.0;
        double vertical = 7.5 / 32.0;
        for (int index = 1; index < boxes.length; index++) {
            boolean root = (index - 1) % 3 == 0;
            boxes[index] = box(0, root ? 0.0703125 : 0, 0.09375, half, vertical, half);
        }
        return boxes;
    }

    /**
     * 无人机：主体由 40 像素立方体与下方 20 像素下摆组成。
     * 飘带立方体宽厚 7.5 像素，模型中心比骨点在 Z 轴高 2.5 像素；
     * 前四组首段为 7.5 像素立方体，末两组首段为 10 像素高，后两段均为 12.5 像素高。
     */
    private static Box[] bigail() {
        Box[] boxes = new Box[19];
        boxes[0] = box(0, -0.625, 0, 1.25, 1.875, 1.25);
        double half = 7.5 / 32.0;
        double middle = 12.5 / 32.0;
        for (int index = 1; index < boxes.length; index++) {
            int group = (index - 1) / 3;
            boolean root = (index - 1) % 3 == 0;
            double offsetY;
            double halfY;
            if (!root) {
                offsetY = 0;
                halfY = middle;
            } else if (group < 4) {
                offsetY = -0.0078125;
                halfY = 7.5 / 32.0;
            } else {
                offsetY = 0.0703125;
                halfY = 10.0 / 32.0;
            }
            boxes[index] = box(0, offsetY, 0.15625, half, halfY, half);
        }
        return boxes;
    }

    /**
     * 母体：首段同时承担 8×7×8 格头部、下方 3 格头部下摆、8 格宽的外筒躯干与下摆，合并为 8×11.25×8 格；
     * 中段中柱模型高 6.5 格，比骨架高 3.25 格；下段中柱模型宽 1.5 格，比骨架宽 0.5 格；
     * 前线左腿第三节与第四节按像素短 4 像素，模型中心相应上移 0.125 与 0.25 格。
     * 其余手臂与腿部盒与模型逐段一致，沿用碰撞形状。
     */
    private static Box[] carrier() {
        Box[] boxes = new Box[35];
        boxes[0] = box(0, -2.125, 0, 4.0, 5.625, 4.0);
        boxes[13] = box(0, -1.625, 0, 1.75, 3.25, 1.75);
        boxes[14] = centered(0.75, 2.0, 0.75);
        boxes[17] = box(0, 0.125, 0, 0.5, 1.25, 0.5);
        boxes[18] = box(0, 0.25, 0, 0.5, 1.375, 0.5);
        return boxes;
    }

    /**
     * 高塔恶魂：模型为缩放 0.7 的 YSM 人形，头发、衣摆与袖片使各段占位远大于 0.7 倍游侠骨架。
     * 数值为各骨段在绑定姿态下的渲染几何外接盒，已按 0.7 缩放并扣除骨架骨点偏移；
     * 按游侠骨架的段序排列：躯干、头、左右上臂、左右前臂、左右大腿、左右小腿。
     */
    private static Box[] towerGhast() {
        Box[] boxes = new Box[10];
        boxes[0] = box(0, 0.6398, 0.2292, 0.7017, 1.8884, 1.1922);
        boxes[1] = box(0, 0.4492, -0.0715, 1.7996, 0.7459, 1.8742);
        boxes[2] = box(-0.3955, 0.4096, -0.3706, 0.5694, 0.584, 0.4776);
        boxes[3] = box(-0.0384, -0.1208, 0.1534, 0.2084, 0.3947, 0.245);
        boxes[4] = box(0.3955, 0.4096, -0.3706, 0.5694, 0.584, 0.4776);
        boxes[5] = box(0.0384, -0.1208, 0.1534, 0.2084, 0.3947, 0.245);
        boxes[6] = box(-0.0215, 0.7715, -0.4418, 0.2397, 1.0193, 0.5459);
        boxes[7] = box(0.0045, 0.0473, -0.0479, 0.0895, 0.2498, 0.1337);
        boxes[8] = box(0.0215, 0.7715, -0.4418, 0.2397, 1.0193, 0.5459);
        boxes[9] = box(-0.0045, 0.0473, -0.0479, 0.0895, 0.2498, 0.1337);
        return boxes;
    }
}
