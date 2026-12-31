package com.dawnduskterminal.modules.experiment.e095;

import com.dawnduskterminal.modules.experiment.e095.network.JukeboxRequiemPayload;
import com.dawnduskterminal.modules.experiment.registry.DataComponentRegistry;
import com.dawnduskterminal.modules.experiment.registry.JukeboxSongRegistry;
import com.dawnduskterminal.registry.DamageTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * 试验物品 095（镇魂曲）放进唱片机之后的那一段
 *
 * <p>与手持那一版同源不同锚：手持版挂在施放者身上（{@link RequiemProcess}），这里挂在方块上。
 * 唱片机每 tick 会 tick 一次方块实体，实体的 {@code tick} 就是这一段唯一的推进点，
 * 见 {@code mixin/JukeboxBlockEntityMixin}；曲子放完、物品被取走、方块被拆，{@code isPlaying()} 一断就自然收场
 *
 * <p>每 tick 做的事：32 格内除投入者以外的活物各挨一次
 * {@code 0.5 × (32 - 距离)} 的伤害（伤害源不带施放者，死亡信息走
 * {@code death.attack.experiment_095}）；每 {@value RequiemProcess#RING_INTERVAL} tick 从机箱中心甩出一圈音符；
 * 每 {@value RequiemProcess#CHARGE_INTERVAL} tick 扣 1 点耐久。扣法与手持版一样是每秒 1 点，
 * 于是 {@value Experiment095Item#DURABILITY} 点耐久正好 5 分钟，与 {@code jukebox_song} 的 300 秒对得上
 *
 * <p>放入后立即造成伤害，未结算的播放时间随物品保存。
 *
 * <p>耐久扣到 0 就在原地把物品毁掉（不掉落）：原版唱片机里没有会对着物品调用
 * {@code hurtAndBreak} 的东西，这一处必须自己来，碎掉之后还要把曲子停掉、把 {@code HAS_RECORD}
 * 放回 false，否则客户端那支循环音会一直响下去
 */
public final class JukeboxRequiem {
    /** 唱片机每 tick 走一次伤害与粒子，与手持版同一个半径 */
    public static final double RADIUS = RequiemProcess.RADIUS;

    /**
     * 方块实体每 tick 调一次
     *
     * <p>先认物品再认曲子：组件可以被数据包改掉，物品本身仍是 095，就按 095 的规格走
     */
    public static void tick(ServerLevel level, BlockPos pos, JukeboxBlockEntity jukebox) {
        if (!jukebox.getSongPlayer().isPlaying()) {
            return;
        }
        long ticks = jukebox.getSongPlayer().getTicksSinceSongStarted();
        ItemStack stack = jukebox.getTheItem();
        if (stack.getItem() instanceof Experiment095Item) {
            Vec3 centre = Vec3.atCenterOf(pos);
            strike(level, pos, centre, ownerOf(stack));
            if (ticks % RequiemProcess.RING_INTERVAL == 0L) {
                RequiemProcess.emitRing(level, centre.x, centre.y, centre.z);
            }
            // 在下一刻开始时结算上一周期。只更新物品组件并标记区块待保存，不逐刻通知比较器。
            int played = stack.getOrDefault(DataComponentRegistry.REQUIEM_PLAYED_TICKS, 0);
            boolean due = played == RequiemProcess.CHARGE_INTERVAL;
            stack.set(DataComponentRegistry.REQUIEM_PLAYED_TICKS, due ? 1 : played + 1);
            level.getChunkAt(pos).setUnsaved(true);
            if (due) {
                charge(level, pos, jukebox, stack);
            }
        }
        // 客户端按曲目接管播放，其他物品也可通过数据组件选用镇魂曲。
        if (ticks % 20L != 0L) {
            return;
        }
        JukeboxRequiemPayload snapshot = JukeboxRequiemPayload.snapshot(jukebox);
        if (snapshot == null) {
            return;
        }
        Vec3 centre = Vec3.atCenterOf(pos);
        for (var player : level.players()) {
            if (player.distanceToSqr(centre) <= 64.0D * 64.0D
                    && player.connection.hasChannel(JukeboxRequiemPayload.TYPE)) {
                PacketDistributor.sendToPlayer(player, snapshot);
            }
        }
    }

    /**
     * 物品进宫之前的那一下：给这一件物品摇一支曲子
     *
     * <p>唱片机只认物品上的 {@code minecraft:jukebox_playable} 组件，组件本身是物品定义里的静态值，
     * 不给每件物品单独摇曲子就永远只有同一支。摇在「装进方块实体」这一刻，随物品存档，
     * 所以取出来、再放进去，听到的还是放进去时那一支
     *
     * <p>投入者是另一个组件（{@link com.dawnduskterminal.modules.experiment.registry.DataComponentRegistry#REQUIEM_OWNER}），
     * 记在物品上，这里不碰：漏斗投料没有投入者，但物品自己记得上一位主人，
     * 场照样对他免疫，所以这里既不清也不写
     */
    public static void onTheItemSet(JukeboxBlockEntity jukebox, ItemStack stack) {
        if (!(jukebox.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!(stack.getItem() instanceof Experiment095Item)) {
            return;
        }
        stack.set(DataComponents.JUKEBOX_PLAYABLE, JukeboxSongRegistry.random(level.getRandom()));
    }

    /** 某个方块实体里那一段还该不该继续：曲子还在放、物品还是 095 */
    public static boolean isRunning(JukeboxBlockEntity jukebox) {
        return jukebox.getTheItem().getItem() instanceof Experiment095Item
                && jukebox.getSongPlayer().isPlaying();
    }

    /**
     * 投入者：从物品自己的组件上读，没有组件就是 {@code null}
     *
     * <p>读物品而不是读方块实体，所以物品被取出来、掉在地上、被漏斗吸走再塞进别的唱片机，
     * 主人依然认得出
     */
    @Nullable
    public static UUID ownerOf(ItemStack stack) {
        return stack.get(DataComponentRegistry.REQUIEM_OWNER);
    }

    /**
     * 一 tick 的施压：每 tick 都试，实际节拍交给原版那 0.5 秒无敌帧
     *
     * <p>与手持版同一个做法（066 那本恶魂陷阱书也是），不往 {@code bypasses_cooldown} 里挤
     */
    private static void strike(ServerLevel level, BlockPos pos, Vec3 centre, @Nullable UUID owner) {
        DamageSource source = level.damageSources().source(DamageTypeRegistry.EXPERIMENT_095);
        AABB search = new AABB(pos).inflate(RADIUS);
        List<LivingEntity> targets =
                level.getEntitiesOfClass(LivingEntity.class, search, other -> isTarget(other, owner));
        for (LivingEntity target : targets) {
            float damage = RequiemProcess.damageAt(centre.distanceTo(target.position()));
            if (damage <= 0.0F) {
                continue;
            }
            target.hurt(source, damage);
        }
    }

    /** 「除投入者以外的所有生物」：投入者、已经倒下与旁观者之外都算 */
    private static boolean isTarget(LivingEntity other, @Nullable UUID owner) {
        return other.isAlive() && !other.isSpectator() && (owner == null || !owner.equals(other.getUUID()));
    }

    /** 每秒扣 1 点；扣到 0 就在原地毁掉，不留掉落物 */
    private static void charge(ServerLevel level, BlockPos pos, JukeboxBlockEntity jukebox, ItemStack stack) {
        // 碎之前留一份非空副本，粒子选项要它
        ItemStack worn = stack.copyWithCount(1);
        stack.hurtAndBreak(1, level, (LivingEntity) null, item -> {});
        jukebox.setChanged();
        if (!stack.isEmpty()) {
            return;
        }
        jukebox.setTheItem(ItemStack.EMPTY);
        level.playSound(
                null,
                pos,
                SoundEvents.ITEM_BREAK,
                SoundSource.BLOCKS,
                0.9F,
                0.9F + level.getRandom().nextFloat() * 0.2F);
        level.sendParticles(
                new ItemParticleOption(ParticleTypes.ITEM, worn),
                pos.getX() + 0.5D,
                pos.getY() + 0.8D,
                pos.getZ() + 0.5D,
                8,
                0.2D,
                0.2D,
                0.2D,
                0.05D);
    }

    private JukeboxRequiem() {}
}
