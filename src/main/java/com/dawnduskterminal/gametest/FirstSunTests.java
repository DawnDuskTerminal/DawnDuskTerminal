package com.dawnduskterminal.gametest;

import com.dawnduskterminal.registry.ModAttachments;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class FirstSunTests {
    private FirstSunTests() {}

    @GameTest(template = "ddt_empty")
    public static void firstVisitPersistsPerPlayerAcrossReloadAndDeath(GameTestHelper helper) {
        var visited = ModAttachments.VISITED_POLAR_DAWN.get();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var other = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertFalse(player.getData(visited), "新玩家不应已有极昼到访记录。");
        player.setData(visited, true);
        helper.assertFalse(other.getData(visited), "其他玩家不应共享极昼到访记录。");

        var restored = helper.makeMockPlayer(GameType.SURVIVAL);
        restored.load(player.saveWithoutId(new CompoundTag()));
        helper.assertTrue(restored.getData(visited), "重新加载玩家数据后应保留极昼到访记录。");

        var respawned = helper.makeMockPlayer(GameType.SURVIVAL);
        respawned.copyAttachmentsFrom(restored, true);
        helper.assertTrue(respawned.getData(visited), "玩家死亡并重生后应保留极昼到访记录。");
        helper.succeed();
    }
}
