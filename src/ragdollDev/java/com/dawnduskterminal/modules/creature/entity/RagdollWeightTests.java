package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("dawnduskterminalragdoll")
@PrefixGameTestTemplate(false)
public final class RagdollWeightTests {
    private RagdollWeightTests() {}

    @GameTest(template = "ddt_empty", batch = "ragdoll_weight")
    public static void weightFactorsFollowSkeletonMass(GameTestHelper helper) {
        double ranger = RagdollSkeleton.FOREST_RANGER.speedFactor(0);
        double armor = RagdollSkeleton.LIVING_ARMOR.speedFactor(0);
        double fruity = RagdollSkeleton.GHAST_FRUITY.speedFactor(0);
        double mother = RagdollSkeleton.GHAYELLIUPITER.speedFactor(0);
        helper.assertTrue(ranger > 0.65 && ranger < 0.72, "森林游侠系数异常：" + ranger);
        helper.assertTrue(armor > 0.48 && armor < 0.58, "活体盔甲系数异常：" + armor);
        helper.assertTrue(fruity > 0.92 && fruity < 0.98, "恶果系数异常：" + fruity);
        helper.assertTrue(mother >= 0.0 && mother < 0.1, "母体系数异常：" + mother);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_weight")
    public static void dragPointAllowsTwelveBlocks(GameTestHelper helper) {
        Vec3 eye = new Vec3(0, 2, 0);
        Vec3 look = new Vec3(1, 0, 0);
        helper.assertTrue(RagdollPhysicsWorld.dragPoint(eye, look, eye.add(9, 0, 0)) != null, "超过 5 格仍应保持拖拽");
        helper.assertTrue(RagdollPhysicsWorld.dragPoint(eye, look, eye.add(12, 0, 0)) != null, "12 格边界应保持拖拽");
        helper.assertTrue(RagdollPhysicsWorld.dragPoint(eye, look, eye.add(12.01, 0, 0)) == null, "超过 12 格应松手");
        helper.succeed();
    }
}
