package com.dawnduskterminal.modules.fluid.fluid;

import com.dawnduskterminal.modules.fluid.block.WaterfallBlock;
import com.dawnduskterminal.modules.fluid.content.Canocan;
import com.dawnduskterminal.modules.fluid.content.PassionateTwilight;
import com.dawnduskterminal.modules.fluid.enums.WaterfallFluid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.LavaFluid;
import net.neoforged.neoforge.fluids.FluidType;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * 「热情的暮光」流体。复用 minecraft:lava 的*属性*，但有意砍掉一切岩浆式*行为*：
 *
 * <ul>
 *   <li><b>不点燃生物</b>：{@code PassionateTwilightBlock.entityInside} 不再调 {@code lavaHurt()}。
 *       （原版只会点燃 {@code NeoForgeMod.LAVA_TYPE} 里的实体，而本流体有自己的 {@link FluidType}，
 *       所以没有第二条燃烧路径）</li>
 *   <li><b>不引燃方块</b>：原版蔓延火焰的 {@code LavaFluid.randomTick} 没有被覆写，因此走基类
 *       {@code Fluid.randomTick} 的空实现
 *   <li><b>不放岩浆粒子</b>：没有 {@code ParticleTypes.LAVA} / {@code LAVA_POP} / {@code LAVA_AMBIENT}
 *       动画，没有 {@code DRIPPING_LAVA} 滴落粒子，也没有 {@code LevelEvent.LAVA_FIZZ} 的方块销毁效果</li>
 * </ul>
 */
public abstract class PassionateTwilightFluid extends FlowingFluid {
    public static final float MIN_LEVEL_CUTOFF = LavaFluid.MIN_LEVEL_CUTOFF;

    @Override
    public FluidType getFluidType() {
        return PassionateTwilight.FLUID_TYPE.value();
    }

    @Override
    public Fluid getFlowing() {
        return PassionateTwilight.FLOWING.get();
    }

    @Override
    public Fluid getSource() {
        return PassionateTwilight.SOURCE.get();
    }

    @Override
    public Item getBucket() {
        return Canocan.SCORCHING_BUCKET.get();
    }

    @Override
    @Nullable
    public ParticleOptions getDripParticle() {
        return null;
    }

    /**
     * 在玩家附近播放岩浆的环境音，但不放岩浆粒子。这是 {@link LavaFluid#animateTick} 的音频那一半，本流
     * 体有意只留下它
     */
    @Override
    public void animateTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
        BlockPos above = pos.above();
        if (level.getBlockState(above).isAir() && !level.getBlockState(above).isSolidRender(level, above)) {
            if (random.nextInt(100) == 0) {
                double x = pos.getX() + random.nextDouble();
                double y = pos.getY() + 1.0;
                double z = pos.getZ() + random.nextDouble();
                level.playLocalSound(
                        x,
                        y,
                        z,
                        SoundEvents.LAVA_POP,
                        SoundSource.BLOCKS,
                        0.2F + random.nextFloat() * 0.2F,
                        0.9F + random.nextFloat() * 0.15F,
                        false);
            }
            if (random.nextInt(200) == 0) {
                level.playLocalSound(
                        pos.getX(),
                        pos.getY(),
                        pos.getZ(),
                        SoundEvents.LAVA_AMBIENT,
                        SoundSource.BLOCKS,
                        0.2F + random.nextFloat() * 0.2F,
                        0.9F + random.nextFloat() * 0.15F,
                        false);
            }
        }
    }

    @Override
    protected void beforeDestroyingBlock(LevelAccessor level, BlockPos pos, BlockState state) {
        // 有意留空。原版岩浆在这里触发 LevelEvent.LAVA_FIZZ (1501)，客户端会把它变成岩浆熄灭音加烟雾
        // 粒子，两者都是本流体不能产生的岩浆效果。FlowingFluid 把本方法声明为抽象，所以不能直接去掉
    }

    /**
     * 复制自 {@link LavaFluid#getSlopeFindDistance}
     */
    @Override
    public int getSlopeFindDistance(LevelReader level) {
        return level.dimensionType().ultraWarm() ? 4 : 2;
    }

    /**
     * 复制自 {@link LavaFluid#createLegacyBlock}，只是换成自己的方块
     */
    @Override
    public BlockState createLegacyBlock(FluidState state) {
        return PassionateTwilight.BLOCK.get().defaultBlockState().setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
    }

    /**
     * 复制自 {@link LavaFluid#isSame}，只是换成自己的两种流体
     */
    @Override
    public boolean isSame(Fluid fluid) {
        return fluid == PassionateTwilight.SOURCE.get() || fluid == PassionateTwilight.FLOWING.get();
    }

    /**
     * 复制自 {@link LavaFluid#getDropOff}
     */
    @Override
    public int getDropOff(LevelReader level) {
        return level.dimensionType().ultraWarm() ? 1 : 2;
    }

    /**
     * 复制自 {@link LavaFluid#canBeReplacedWith}
     */
    @Override
    public boolean canBeReplacedWith(
            FluidState state, BlockGetter level, BlockPos pos, Fluid fluid, Direction direction) {
        return state.getHeight(level, pos) >= MIN_LEVEL_CUTOFF
                && fluid.defaultFluidState().is(FluidTags.WATER);
    }

    /**
     * 复制自 {@link LavaFluid#getTickDelay}
     */
    @Override
    public int getTickDelay(LevelReader level) {
        return level.dimensionType().ultraWarm() ? 10 : 30;
    }

    /**
     * 复制自 {@link LavaFluid#getSpreadDelay}
     */
    @Override
    public int getSpreadDelay(Level level, BlockPos pos, FluidState oldState, FluidState newState) {
        int delay = this.getTickDelay(level);
        if (!oldState.isEmpty()
                && !newState.isEmpty()
                && !oldState.getValue(FALLING)
                && !newState.getValue(FALLING)
                && newState.getHeight(level, pos) > oldState.getHeight(level, pos)
                && level.getRandom().nextInt(4) != 0) {
            delay *= 4;
        }
        return delay;
    }

    /**
     * 原版 {@code FlowingFluid} 把这个方法声明成抽象，必须实现。NeoForge 的源生成路径查的是
     * {@code FluidType.canConvertToSource}，两处都保持 false，不能再出现流体侧读岩浆规则 类型侧写 false 的矛盾
     */
    @Override
    protected boolean canConvertToSource(Level level) {
        return false;
    }

    @Override
    protected boolean isRandomlyTicking() {
        // 本流体没覆写 randomTick（基类空实现），开着只会每 tick 白排一次随机刻；流体反应走方块邻居更新
        return false;
    }

    /**
     * 复制自 {@link LavaFluid#getExplosionResistance}
     */
    @Override
    protected float getExplosionResistance() {
        return 100.0F;
    }

    /**
     * 复制自 {@link LavaFluid#getPickupSound}
     */
    @Override
    public Optional<SoundEvent> getPickupSound() {
        return Optional.of(SoundEvents.BUCKET_FILL_LAVA);
    }

    /**
     * 复制自 {@link LavaFluid} 的同名内部类
     */
    public static class Source extends PassionateTwilightFluid {
        @Override
        public int getAmount(FluidState state) {
            return 8;
        }

        @Override
        public boolean isSource(FluidState state) {
            return true;
        }
    }

    public static class Flowing extends PassionateTwilightFluid {
        @Override
        protected void spread(Level level, BlockPos pos, FluidState state) {
            if (!WaterfallFluid.PASSIONATE_TWILIGHT.stopsDetachedFlow(level, pos, state)) {
                super.spread(level, pos, state);
            }
        }

        @Override
        protected void spreadTo(
                LevelAccessor level, BlockPos pos, BlockState replaced, Direction direction, FluidState fluid) {
            if (!WaterfallBlock.trySpread(level, pos, replaced, direction, WaterfallFluid.PASSIONATE_TWILIGHT)) {
                super.spreadTo(level, pos, replaced, direction, fluid);
            }
        }

        @Override
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }

        @Override
        public int getAmount(FluidState state) {
            return state.getValue(LEVEL);
        }

        @Override
        public boolean isSource(FluidState state) {
            return false;
        }
    }
}
