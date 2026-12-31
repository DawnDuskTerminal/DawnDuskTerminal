package com.dawnduskterminal.modules.creature.ghast.client;

import com.dawnduskterminal.modules.creature.ghast.GhastEliteTear;
import com.dawnduskterminal.modules.creature.ghast.network.GhastEliteTearPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.BreakingItemParticle;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import twilightforest.client.particle.GhastTearParticle;
import twilightforest.init.TFSounds;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 近处与远处共用同一张 UUID 表，暮色森林粒子提供泪滴外观。 */
public final class GhastEliteTearParticles {
    private static final Map<UUID, Tear> TEARS = new HashMap<>();
    private static final int MAX_VISUALS = 8192;
    // 粒子归属于具体的客户端世界实例，即使重新进入同一维度也须清除旧实例的粒子。
    private static ClientLevel world;

    private GhastEliteTearParticles() {}

    public static void accept(GhastEliteTearPayload payload) {
        ClientLevel level = currentLevel();
        if (level == null || !payload.valid() || !level.dimension().equals(payload.dimension())) {
            return;
        }
        long elapsed = level.getGameTime() - payload.gameTime();
        if (elapsed < -20 || elapsed > GhastEliteTear.MAX_LIFETIME + 20L) {
            return;
        }
        Tear tear = TEARS.get(payload.id());
        // 同一游戏刻内可能先同步位置再通知破碎，因此只丢弃严格早于当前状态的消息。
        if (tear != null && payload.gameTime() < tear.stateTime) {
            return;
        }
        if (payload.kind() != GhastEliteTearPayload.STATE && payload.kind() != GhastEliteTearPayload.RAIN_STATE) {
            TEARS.remove(payload.id());
            if (tear != null) {
                tear.remove();
            }
            if (elapsed <= 20
                    && (payload.kind() == GhastEliteTearPayload.BREAK
                            || payload.kind() == GhastEliteTearPayload.RAIN_BREAK)) {
                Tear visual = tear == null ? new Tear(level, payload) : tear;
                visual.shatter(payload.position(), payload.kind() == GhastEliteTearPayload.BREAK);
            }
            if (elapsed <= 20 && payload.kind() == GhastEliteTearPayload.RAIN_BREAK) {
                Vec3 point = payload.position();
                var dust =
                        new BlockParticleOption(ParticleTypes.DUST_PILLAR, Blocks.FIRE_CORAL_BLOCK.defaultBlockState());
                for (int i = 0; i < 24; i++) {
                    level.addParticle(
                            dust,
                            true,
                            point.x,
                            point.y,
                            point.z,
                            level.random.nextGaussian() * 0.18,
                            level.random.nextDouble() * 0.4,
                            level.random.nextGaussian() * 0.18);
                }
            }
            return;
        }
        int delay = (int) Math.max(0L, elapsed);
        if (payload.age() + delay >= payload.lifetime()) {
            return;
        }
        if (tear == null || !tear.isAlive()) {
            if (TEARS.size() >= MAX_VISUALS) {
                return;
            }
            tear = new Tear(level, payload);
            TEARS.put(payload.id(), tear);
            Minecraft.getInstance().particleEngine.add(tear);
        }
        tear.update(payload, delay);
    }

    public static void onTick(ClientTickEvent.Post event) {
        ClientLevel level = currentLevel();
        if (level != null) {
            TEARS.values().removeIf(tear -> {
                if (!tear.isAlive() || level.getGameTime() > tear.expiresAt) {
                    tear.remove();
                    return true;
                }
                return false;
            });
        }
    }

    public static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() == world) {
            clear();
        }
    }

    public static void clear() {
        TEARS.values().forEach(Tear::remove);
        TEARS.clear();
        world = null;
    }

    private static ClientLevel currentLevel() {
        ClientLevel level = Minecraft.getInstance().level;
        if (world != level) {
            clear();
            world = level;
        }
        return level;
    }

    private static final class Tear extends GhastTearParticle {
        private final UUID id;
        private final int entityId;
        private final boolean linear;
        private Vec3 velocity = Vec3.ZERO;
        private long stateTime;
        private long expiresAt;

        private Tear(ClientLevel level, GhastEliteTearPayload payload) {
            super(level, payload.position().x, payload.position().y, payload.position().z, Items.GHAST_TEAR);
            this.linear = payload.kind() == GhastEliteTearPayload.RAIN_STATE;
            this.id = payload.id();
            this.entityId = payload.entityId();
            this.hasPhysics = false;
        }

        private void update(GhastEliteTearPayload payload, int delay) {
            this.stateTime = payload.gameTime();
            this.lifetime = payload.lifetime();
            this.age = payload.age();
            this.velocity = payload.velocity();
            this.setPos(payload.position().x, payload.position().y, payload.position().z);
            for (int tick = 0; tick < delay; tick++) {
                this.advance();
                ++this.age;
            }
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            this.expiresAt = this.level.getGameTime() + this.lifetime - this.age + 20L;
        }

        @Override
        public void tick() {
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            if (this.age++ >= this.lifetime) {
                this.remove();
                return;
            }
            Entity tracked = this.level.getEntity(this.entityId);
            if (!this.linear
                    && tracked instanceof GhastEliteTear
                    && tracked.getUUID().equals(this.id)
                    && !tracked.isRemoved()
                    && tracked.position().distanceToSqr(new Vec3(this.x, this.y, this.z)) > 4.0D) {
                this.setPos(tracked.getX(), tracked.getY(), tracked.getZ());
            }
            this.advance();
        }

        private void advance() {
            if (this.linear) {
                this.setPos(this.x + velocity.x, this.y + velocity.y, this.z + velocity.z);
                return;
            }
            Vec3 movement = GhastEliteTear.fallingVelocity(this.velocity);
            this.setPos(this.x + movement.x, this.y + movement.y, this.z + movement.z);
            this.velocity = GhastEliteTear.dampedVelocity(movement);
        }

        private void shatter(Vec3 position, boolean playSound) {
            if (playSound && this.random.nextBoolean()) {
                this.level.playLocalSound(
                        position.x,
                        position.y + 1,
                        position.z,
                        TFSounds.TEAR_BREAK.get(),
                        SoundSource.AMBIENT,
                        0.5F,
                        1.65F,
                        false);
            }
            // 普通物品模型的完整贴图宽一格，粒子的绘制尺寸表示半宽。
            float spriteScale = 2.0F * this.getQuadSize(0);
            var stack = new ItemStack(Items.GHAST_TEAR);
            for (int index = 0; index < 50; index++) {
                double velocityX = this.random.nextGaussian() * 0.1;
                double velocityY = this.random.nextGaussian() * 0.2;
                double velocityZ = this.random.nextGaussian() * 0.1;
                Minecraft.getInstance()
                        .particleEngine
                        .add(new TearFragment(
                                this.level,
                                position.x + this.random.nextFloat() - this.random.nextFloat(),
                                position.y + 0.5,
                                position.z + this.random.nextFloat() - this.random.nextFloat(),
                                velocityX,
                                velocityY,
                                velocityZ,
                                stack,
                                spriteScale));
            }
        }
    }

    private static final class TearFragment extends BreakingItemParticle {
        private TearFragment(
                ClientLevel level,
                double x,
                double y,
                double z,
                double vx,
                double vy,
                double vz,
                ItemStack stack,
                float spriteScale) {
            super(level, x, y, z, vx, vy, vz, stack);
            this.quadSize *= 0.5F * spriteScale;
        }
    }
}
