package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.geckolib3.core.molang.context.IContext;
import com.dawnduskterminal.molang.runtime.ExecutionContext;
import com.dawnduskterminal.molang.runtime.Function.ArgumentCollection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** 一次时间轴粒子请求。模型脚本已将偏移量换算为方块，无须再应用模型比例。 */
record YsmParticles(
        ResourceLocation id,
        @Nullable DustParticleOptions dust,
        Vec3 center,
        Vec3 delta,
        float rotation,
        double speed,
        int count,
        int lifetime) {
    private static final Budget BUDGET = new Budget();
    private static final int RANGE = 32;
    private static final Pattern NAME = Pattern.compile("(?:minecraft:)?[a-z0-9_]+");
    private static final Pattern DECIMAL = Pattern.compile("(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?");

    static Object emit(ExecutionContext<?> ctx, ArgumentCollection args, boolean absolute) {
        if (args.size() != 10 || !(ctx.entity() instanceof IContext<?> context)) return null;
        var frame = context.animationControllerContext();
        if (frame == null || frame.timelineController() == null) return null;
        Object name = args.getValue(ctx, 0);
        double[] values = new double[9];
        boolean valid = true;
        // 后续参数可能包含变量赋值。即使本次请求无效，也须按原顺序求值。
        for (int i = 0; i < values.length; i++) {
            Object value = args.getValue(ctx, i + 1);
            values[i] = value instanceof Number n ? n.doubleValue() : Double.NaN;
            if (!Double.isFinite(values[i]) || (i < 6 && Math.abs(values[i]) > RANGE)) valid = false;
        }
        if (!valid
                || !frame.canDeliverEffect(true)
                || !(context.geoInstance() instanceof YsmAnimatable<?> animation)
                || !(name instanceof String spec)
                || spec.length() > 128) return null;
        double speed = values[6], count = values[7], lifetime = values[8];
        if (speed < 0 || speed > 4 || count < 0 || count > 60) return null;
        if (lifetime < 1 || lifetime > 200 || lifetime != Math.floor(lifetime)) return null;
        String[] parts = spec.split(" +", -1);
        if (!NAME.matcher(parts[0]).matches()) return null;
        ResourceLocation id = ResourceLocation.parse(parts[0]);
        DustParticleOptions dust = null;
        if (id.getPath().equals("dust")) {
            if (parts.length != 5) return null;
            float[] color = new float[4];
            for (int i = 0; i < color.length; i++) {
                if (!DECIMAL.matcher(parts[i + 1]).matches()) return null;
                double component = Double.parseDouble(parts[i + 1]);
                if (i == 3 ? component < 0.01 || component > 4 : component > 1) return null;
                color[i] = (float) component;
            }
            dust = new DustParticleOptions(new Vector3f(color[0], color[1], color[2]), color[3]);
        } else if (parts.length != 1) return null;
        FrameMotion motion = animation.frameMotion();
        float yaw = motion.bodyYaw();
        Entity entity = animation.getEntity();
        if (!absolute && entity != null && !(entity instanceof LivingEntity)) {
            yaw = entity.getViewYRot(context.animationEvent().getPartialTick());
        }
        if (motion.position() == null || !Float.isFinite(yaw)) return null;
        float rotation = absolute ? 0 : -yaw * Mth.DEG_TO_RAD;
        Vec3 center = motion.position().add(new Vec3(values[0], values[1], values[2]).yRot(rotation));
        Vec3 delta = new Vec3(values[3], values[4], values[5]);
        animation.emitParticles(
                new YsmParticles(id, dust, center, delta, rotation, speed, (int) count, (int) lifetime));
        return null;
    }

    void spawn(Entity entity) {
        Minecraft client = Minecraft.getInstance();
        if (client == null
                || client.level == null
                || client.isPaused()
                || entity == null
                || entity.isRemoved()
                || entity.level() != client.level
                || client.level.getEntity(entity.getId()) != entity) return;
        var camera = client.gameRenderer.getMainCamera();
        ParticleStatus status = client.options.particles().get();
        if (status == ParticleStatus.MINIMAL || !camera.isInitialized() || !inRange(camera.getPosition(), center))
            return;
        ParticleOptions options = dust;
        if (options == null) {
            if (!(BuiltInRegistries.PARTICLE_TYPE.get(id) instanceof SimpleParticleType simple)
                    || simple.getOverrideLimiter()) return;
            options = simple;
        }
        int amount = Math.max(1, count);
        if (!BUDGET.reserve(client.level.getGameTime(), entity.getId(), amount)) return;
        RandomSource random = client.level.random;
        for (int i = 0; i < amount; i++) {
            if (status == ParticleStatus.DECREASED && random.nextInt(3) == 0) continue;
            Vec3 point = position(random);
            if (!inRange(camera.getPosition(), point)) continue;
            Vec3 velocity = velocity(random);
            var particle = client.particleEngine.createParticle(
                    options, point.x, point.y, point.z, velocity.x, velocity.y, velocity.z);
            if (particle != null) particle.setLifetime(lifetime);
        }
    }

    static boolean inRange(Vec3 camera, Vec3 point) {
        return camera.distanceToSqr(point) <= RANGE * RANGE;
    }

    // 原版数量为零时只生成一个定向粒子；正数时位置与速度分别按高斯分布采样。
    Vec3 position(RandomSource random) {
        return count == 0 ? center : center.add(gaussian(random).multiply(delta).yRot(rotation));
    }

    Vec3 velocity(RandomSource random) {
        return (count == 0 ? delta.yRot(rotation) : gaussian(random)).scale(speed);
    }

    private static Vec3 gaussian(RandomSource random) {
        return new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
    }

    static final class Budget {
        private final Map<Integer, Integer> perEntity = new HashMap<>();
        private long tick;
        private int total;

        boolean reserve(long now, int entity, int amount) {
            if (tick != now) {
                tick = now;
                total = 0;
                perEntity.clear();
            }
            int used = perEntity.getOrDefault(entity, 0);
            if (used + amount > 64 || total + amount > 256) return false;
            perEntity.put(entity, used + amount);
            total += amount;
            return true;
        }
    }
}
