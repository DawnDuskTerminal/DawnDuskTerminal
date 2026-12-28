package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.modules.equipment.item.SmashParticles;
import com.dawnduskterminal.modules.terrain.content.CanopyFrost;
import com.dawnduskterminal.registry.ModDamageTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GreatHornTests {
    @GameTest(template = "ddt_empty")
    public static void greatHornDamageFollowsCrumbling(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 start = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(7, 4, 4)));
        player.moveTo(start.x, start.y, start.z, 0.0F, 0.0F);
        ItemStack horn = new ItemStack(Weapons.GREAT_HORN.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, horn);
        horn.use(level, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.isUsingItem() && horn.getUseAnimation() == UseAnim.NONE, "持续使用大号角时应保持普通持物姿势。");

        // 视线前方三格的中心方块为 (7, 5, 7)。在立方体的对角及边界外各放置一只羊。
        var near = helper.spawnWithNoFreeWill(EntityType.SHEEP, 5, 3, 5);
        var far = helper.spawnWithNoFreeWill(EntityType.SHEEP, 9, 7, 9);
        var outside = helper.spawnWithNoFreeWill(EntityType.SHEEP, 10, 5, 7);

        // 原型在随机判定之前发出破坏事件。以事件核对粉碎范围，避免测试依赖粉碎概率。
        var first = helper.absolutePos(new BlockPos(5, 7, 5));
        var last = helper.absolutePos(new BlockPos(9, 3, 9));
        var beyond = helper.absolutePos(new BlockPos(10, 3, 9));
        Set<BlockPos> visited = new HashSet<>();
        Consumer<BlockEvent.BreakEvent> listener = event -> {
            if (event.getPlayer() == player) {
                visited.add(event.getPos().immutable());
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, listener);
        try {
            for (BlockPos pos : Set.of(first, last, beyond)) {
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            }
            int remaining = player.getUseItemRemainingTicks();
            horn.onUseTick(level, player, remaining);
            helper.assertTrue(visited.equals(Set.of(first, last)), "粉碎范围应包含两端的方块，并止于边界。");
            helper.assertTrue(near.getHealth() == 5.0F && far.getHealth() == 5.0F, "范围内的两只羊均应受到 3 点伤害。");
            var source = far.getLastDamageSource();
            helper.assertTrue(
                    source != null && source.is(ModDamageTypes.GREAT_HORN) && source.getEntity() == player,
                    "伤害来源应为大号角，并保留吹奏者。");
            visited.clear();
            for (int elapsed = 1; elapsed < 5; elapsed++) {
                horn.onUseTick(level, player, remaining - elapsed);
            }
            helper.assertTrue(visited.isEmpty() && near.getHealth() == 5.0F, "两次粉碎之间不应造成额外伤害。");
            horn.onUseTick(level, player, remaining - 5);
            helper.assertTrue(
                    visited.equals(Set.of(first, last)) && near.getHealth() == 2.0F && far.getHealth() == 2.0F,
                    "第 5 刻再次粉碎时，前一次受击的无敌时间不应抵消伤害。");
            visited.clear();
            horn.onUseTick(level, player, 10);
            helper.assertTrue(visited.isEmpty() && near.getHealth() == 2.0F, "最后 10 刻应停止粉碎和伤害。");
            helper.assertTrue(outside.getHealth() == outside.getMaxHealth(), "粉碎范围外的生物不应受伤。");
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
            player.stopUsingItem();
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void greatHornPlaysStoneBreakOnlyOnHit(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(helper.absoluteVec(new Vec3(7.5, 4, 4.5)), 0, 0);
        var horn = new ItemStack(Weapons.GREAT_HORN.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, horn);
        horn.use(level, player, InteractionHand.MAIN_HAND);
        int remaining = player.getUseItemRemainingTicks();
        var sounds = new ArrayList<BlockPos>();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getLevel() == level
                    && event.getSound() != null
                    && event.getSound().value() == SoundEvents.STONE_BREAK) {
                sounds.add(BlockPos.containing(event.getPosition()));
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listener);
        try {
            horn.onUseTick(level, player, remaining);
            helper.assertTrue(sounds.isEmpty(), "范围内没有生物时不应播放石头破坏声。");
            var sheep = helper.spawnWithNoFreeWill(EntityType.SHEEP, 7, 4, 7);
            sheep.setInvulnerable(true);
            horn.onUseTick(level, player, remaining - 5);
            helper.assertTrue(sounds.isEmpty(), "未能造成伤害时不应触发命中效果。");
            sheep.setInvulnerable(false);
            horn.onUseTick(level, player, remaining - 10);
            helper.assertTrue(sounds.equals(List.of(sheep.getOnPos().above())), "命中生物时应在目标处播放一次石头破坏声。");
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
            player.stopUsingItem();
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void greatHornKeepsSmashPatternInAir(GameTestHelper helper) {
        var ground = smashPattern(helper, Blocks.STONE, Blocks.STONE);
        var canopy = CanopyFrost.FROZEN_CANOPY.get();
        helper.assertTrue(ground.size() == 180, "命中单一目标时应产生完整的尘柱和外环。");
        helper.assertTrue(ground.equals(smashPattern(helper, Blocks.AIR, canopy)), "空中命中的粒子轨迹应与原版重锤一致。");
        helper.assertTrue(ground.equals(smashPattern(helper, Blocks.BARRIER, canopy)), "不可见方块不应改变重锤粒子的形状。");
        helper.succeed();
    }

    private record Dust(Vec3 pos, Vec3 velocity) {}

    /** 固定随机种子，逐颗比较原版重锤和替换材质后的粒子位置与初速度。 */
    private static List<Dust> smashPattern(GameTestHelper helper, Block surface, Block material) {
        var dust = new ArrayList<Dust>();
        var random = RandomSource.create(425L);
        var level = (LevelAccessor) Proxy.newProxyInstance(
                LevelAccessor.class.getClassLoader(),
                new Class<?>[] {LevelAccessor.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getRandom" -> random;
                    case "getBlockState" -> surface.defaultBlockState();
                    case "addParticle" -> {
                        var particle = (BlockParticleOption) args[0];
                        helper.assertTrue(
                                particle.getType() == ParticleTypes.DUST_PILLAR
                                        && particle.getState().is(material),
                                "重锤粉尘应使用落点材质，无法取用时应改用凝固的苍穹。");
                        dust.add(new Dust(
                                new Vec3((double) args[1], (double) args[2], (double) args[3]),
                                new Vec3((double) args[4], (double) args[5], (double) args[6])));
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        SmashParticles.spawn(level, new BlockPos(4, 6, 8), 180);
        return dust;
    }
}
