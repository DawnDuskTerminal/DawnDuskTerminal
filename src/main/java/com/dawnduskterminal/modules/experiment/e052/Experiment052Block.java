package com.dawnduskterminal.modules.experiment.e052;

import com.dawnduskterminal.modules.experiment.mixin.Experiment052TicksAccessor;
import com.dawnduskterminal.registry.SoundRegistry;
import com.dawnduskterminal.world.CarminiteBlast;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.SavedTick;

import java.util.ArrayList;
import java.util.List;

/**
 * 试验物品 052 摆下来的样子：照砷铅铁反应堆做的那颗方雷
 *
 * <p>收到<b>任意一个</b>红石信号就点火：状态换成 {@code active}（模型换 {@code experiment_052_glow}、
 * 发 15 级光），放一声 {@code experiment_052_ignite}，然后 {@value #FUSE_TICKS} tick（3 秒）后炸开
 *
 * <p>点着之后断电也停不下来：状态已经是 {@code active}，这里没有「信号没了就取消」的分支，
 * 与砷铅铁反应堆一样，点着以后只剩倒计时
 *
 * <p>爆炸本体在 {@link CarminiteBlast#large}：威力 8、破坏方块，粒子与音效都换成
 * {@code particle_carminite_effect} 与 {@code experiment_052_explode}，一颗原版爆炸粒子都没有；
 * 炸完再甩出 0~{@value #MAX_SHRAPNEL} 个 {@link CarminiteShrapnelEntity}
 *
 * <p>触发只认「从没点着变成点着」这一次：{@link #neighborChanged} 会连着来好几轮，
 * {@link #onPlace} 还会在摆下的那一刻再问一次（摆在一片已经通着电的位置上应当立刻点火）
 */
public class Experiment052Block extends Block {
    public static final String ACTIVE_NAME = "active";

    /** 点着的那一版：换模型、发 15 级光 */
    public static final BooleanProperty ACTIVE = BooleanProperty.create(ACTIVE_NAME);

    /** 红石信号进来之后等多久炸：3 秒 */
    public static final int FUSE_TICKS = 60;

    /** 一次爆炸最多甩出几个射弹 */
    public static final int MAX_SHRAPNEL = 15;

    public Experiment052Block(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    /**
     * 摆到一片已经通着电的位置上要立刻点火
     *
     * <p>只在这一格原本不是本方块时才问（{@code oldState} 判断）：点火那一下自己也会走 {@code onPlace}，
     * 不挡的话会重入
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide || oldState.is(this)) {
            return;
        }
        tryIgnite(state, level, pos);
    }

    @Override
    protected void neighborChanged(
            BlockState state, Level level, BlockPos pos, Block fromBlock, BlockPos fromPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, fromBlock, fromPos, movedByPiston);
        if (level.isClientSide) {
            return;
        }
        tryIgnite(state, level, pos);
    }

    /**
     * 有信号就点火
     *
     * <p>{@code state} 取的是最新的那版（{@code BlockStateBase} 在调用前现取），所以「已经点着」
     * 在这一行就挡住了，同一个方块只会安排一次引信。信号从哪一面来都算，红石粉、红石块、
     * 贴面拉杆、中继器走的都是 {@link Level#hasNeighborSignal}
     */
    private void tryIgnite(BlockState state, Level level, BlockPos pos) {
        if (state.getValue(ACTIVE) || !level.hasNeighborSignal(pos)) {
            return;
        }
        level.setBlockAndUpdate(pos, state.setValue(ACTIVE, true));
        level.playSound(null, pos, SoundRegistry.EXPERIMENT_052_IGNITE.get(), SoundSource.BLOCKS, 2.0F, 1.0F);
        scheduleFuse(level, pos, FUSE_TICKS, false);
    }

    public void chainIgnite(ServerLevel level, BlockPos pos, int delay) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(this)) {
            return;
        }
        boolean active = state.getValue(ACTIVE);
        if (!active) {
            level.setBlock(pos, state.setValue(ACTIVE, true), Block.UPDATE_CLIENTS);
        }
        scheduleFuse(level, pos, delay, active);
    }

    private void scheduleFuse(Level level, BlockPos pos, int delay, boolean active) {
        LevelChunk chunk = level.getChunkAt(pos);
        LevelChunkTicks<Block> ticks = (LevelChunkTicks<Block>) chunk.getBlockTicks();
        if (ticks.hasScheduledTick(pos, this)) {
            // 新点火须替换拆除前的计划，已点亮的引信则只可缩短。
            long deadline = level.getGameTime() + delay;
            ticks.removeIf(tick ->
                    tick.type() == this && tick.pos().equals(pos) && (!active || tick.triggerTick() > deadline));
            if (ticks.hasScheduledTick(pos, this)) {
                if (updatePendingFuse(ticks, pos, delay, active)) {
                    chunk.setUnsaved(true);
                }
                return;
            }
        } else if (active && level.getBlockTicks().willTickThisTick(pos, this)) {
            return;
        }
        level.scheduleTick(pos, this, delay);
        chunk.setUnsaved(true);
    }

    /** 未解包的计划刻以相对延迟保存。原位替换不改变去重索引及解包顺序。 */
    public boolean updatePendingFuse(LevelChunkTicks<Block> ticks, BlockPos pos, int delay, boolean active) {
        Experiment052TicksAccessor accessor = (Experiment052TicksAccessor) ticks;
        List<SavedTick<Block>> pending = accessor.ddt$getPendingTicks();
        if (pending == null) {
            return false;
        }
        for (int i = 0; i < pending.size(); i++) {
            SavedTick<Block> tick = pending.get(i);
            if (tick.type() == this && tick.pos().equals(pos)) {
                if (tick.delay() == delay || (active && tick.delay() < delay)) {
                    return false;
                }
                List<SavedTick<Block>> copy = new ArrayList<>(pending);
                copy.set(i, new SavedTick<>(this, tick.pos(), delay, tick.priority()));
                accessor.ddt$setPendingTicks(List.copyOf(copy));
                return true;
            }
        }
        return false;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // 本轮已出队的旧刻无法撤回；同址存在新计划时应由新计划引爆。
        if (!state.getValue(ACTIVE) || level.getBlockTicks().hasScheduledTick(pos, this)) {
            return;
        }
        detonate(level, pos);
    }

    /** 炸：先撤掉方块，再把 052 那一整份后果（{@link #detonateAt}）摊出去 */
    private void detonate(ServerLevel level, BlockPos pos) {
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 0.5D;
        double z = pos.getZ() + 0.5D;
        level.removeBlock(pos, false);
        detonateAt(level, x, y, z);
    }

    /**
     * 052 爆炸的全部后果，落在什么位置由调用方决定
     *
     * <p>抽出来是为了让持块变体（{@code GhastFruityEntity.HeldBlock#EXPERIMENT_052}）炸的和方块一模一样：
     * 主爆炸（{@link CarminiteBlast#large}，含粒子、音效、连锁与刷新群系）在前，
     * 再甩出 0~{@value #MAX_SHRAPNEL} 个 {@link CarminiteShrapnelEntity}
     *
     * <p>射弹排在爆炸之后：先炸掉方块，碎片才不会被自己的爆炸推歪
     */
    public static void detonateAt(ServerLevel level, double x, double y, double z) {
        detonateAt(level, x, y, z, null);
    }

    public static void detonateAt(
            ServerLevel level,
            double x,
            double y,
            double z,
            @javax.annotation.Nullable net.minecraft.world.entity.LivingEntity owner) {
        CarminiteBlast.large(level, x, y, z, owner);
        launchShrapnel(level, x, y, z, owner);
    }

    /** 近战与符文爆炸分别结算。仅主爆炸期间暂时解除本次直接命中目标的受击冷却。 */
    public static void detonateOnMeleeHit(ServerLevel level, Player owner, LivingEntity target) {
        var center = target.getBoundingBox().getCenter();
        // 原版先计算爆心指向眼位的方向。零向量会使伤害和击退一并跳过。
        // 眼位与身体中心重合时将爆心略微下移，保留原版伤害计算与爆炸保护。
        if (center.distanceToSqr(target.getEyePosition()) < 1.0E-10) {
            center = center.add(0.0, -1.0E-5, 0.0);
        }
        int cooldown = target.invulnerableTime;
        target.invulnerableTime = 0;
        try {
            CarminiteBlast.large(level, center.x, center.y, center.z, owner);
        } finally {
            target.invulnerableTime = Math.max(cooldown, target.invulnerableTime);
        }
        launchShrapnel(level, center.x, center.y, center.z, owner);
    }

    /** 0~15 个射弹，初速方向与快慢都由实体自己摇 */
    private static void launchShrapnel(
            ServerLevel level,
            double x,
            double y,
            double z,
            @javax.annotation.Nullable net.minecraft.world.entity.LivingEntity owner) {
        int count = Mth.nextInt(level.getRandom(), 0, MAX_SHRAPNEL);
        for (int i = 0; i < count; i++) {
            CarminiteShrapnelEntity.launch(level, x, y, z, owner);
        }
    }
}
