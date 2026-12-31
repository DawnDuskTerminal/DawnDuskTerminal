package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.modules.ysm.TestGhast592Ysm;
import com.dawnduskterminal.modules.ysm.TowerGhastYsm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/** 从活体模型复制本地布偶所需的骨骼显隐与缩放。 */
final class CorpseModels {
    // 静态绑定不运行 pre_parallel0 和 pre_parallel2，须排除默认人形未显示的服装、发型与表情。
    private static final Set<String> TOWER_ALTERNATES = Set.of(
            "bra",
            "Tri",
            "Hat",
            "LeftTear",
            "RightTear",
            "X",
            "laugh",
            "v",
            "delta",
            "Read",
            "w",
            "p",
            "ForeType2",
            "Bung");

    private CorpseModels() {}

    static AnimatedGeoModel local(AnimatedGeoModel source, @Nullable YsmModel binding) {
        var skeleton = new AnimatedGeoModel(source.geoModel());
        for (var bone : skeleton.bones().values()) {
            var original = source.bones().get(bone.getName());
            bone.setHidden(original.isHidden(), original.childBonesAreHiddenToo());
            bone.setCubesHidden(original.cubesAreHidden());
            bone.setScale(original.getScale());
            // 接管后不再执行活体的表情控制，默认隐藏项优先于新几何和攻击末帧的可见性。
            if (binding != null && binding.hiddenBones().contains(bone.getName())) bone.setHidden(true);
        }
        if (binding == TowerGhastYsm.MAIN) bindTower(skeleton);
        if (binding == TestGhast592Ysm.MAIN) TestGhast592Pose.bindCorpse(skeleton);
        return skeleton;
    }

    static void bindTower(AnimatedGeoModel model) {
        // 预览、死亡特效和其他形态使用独立根节点，不能绑定到人形躯干。
        for (var root : model.topLevelBones()) {
            if (!root.getName().equals("Root")) root.setHidden(true);
        }
        // 首次绘制可能迟于 death 片段的末帧，该帧会将 AllBody 缩至零。
        var body = model.bones().get("AllBody");
        if (body != null) body.setScale(1, 1, 1);
        for (var bone : model.bones().values()) {
            if (TOWER_ALTERNATES.contains(bone.getName()) || bone.getName().startsWith("ysmGlow")) bone.setHidden(true);
        }
    }
}
