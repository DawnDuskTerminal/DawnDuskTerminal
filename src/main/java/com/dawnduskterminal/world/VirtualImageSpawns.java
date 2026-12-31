package com.dawnduskterminal.world;

import com.dawnduskterminal.modules.creature.virtualimage.VirtualImageEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

/**
 * 虚像的自然生成只认「怪物表里写了它」的群系
 *
 * <h2>为什么还要一道否决</h2>
 *
 * <p>群系刷怪表只能写「哪个群系、多少权重」，它本身没有「脚下必须是霞草」这一条；
 * 反过来，原版那趟横向游走会让「选中这个生物的那一格」与「实体最终站上去的那一格」不是同一格，
 * 于是两处判据各自成立、合起来却可能落在另一格霞草上。这里把最后的落点位置按群系再问一次：
 * 落点群系的 {@code monster} 表里没有虚像，这一下就判 {@code FAIL}
 *
 * <h2>只拦 {@link MobSpawnType#NATURAL}</h2>
 *
 * <p>刷怪蛋、{@code /summon} 与结构刷怪笼是玩家自己摆的，不该被群系卡住；
 * 回放虚像由玩家死亡触发，直接 {@code addFreshEntity}，不走这里。
 *
 * <p>判据与 {@link VirtualImageEntity#isNaturalSpawnBiome} 同一个函数，因此群系名单仍只有
 * {@code worldgen/biome/*} 那一处
 */
public final class VirtualImageSpawns {
    private VirtualImageSpawns() {}

    public static void onPositionCheck(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL || !(event.getEntity() instanceof VirtualImageEntity image)) {
            return;
        }
        if (!VirtualImageEntity.isNaturalSpawnBiome(event.getLevel(), image.blockPosition())) {
            // Result 只有 SUCCEED / DEFAULT / FAIL：FAIL 就是「这一下不许生成」
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }
}
