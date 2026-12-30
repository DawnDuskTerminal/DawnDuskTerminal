package com.dawnduskterminal.modules.equipment.client;

import com.dawnduskterminal.modules.equipment.network.WhiteLandHolySwordPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** 每把飞剑只在已经过的采样点留下物品碎屑，到达阻挡面时触发一次方块反馈。 */
final class WhiteLandHolySwordEffects {
    private static final int TRAIL_LIFETIME_TICKS = 4;
    private final ItemParticleOption trail;
    private final int samples;
    private int emitted;
    private boolean finished;

    WhiteLandHolySwordEffects(WhiteLandHolySwordPayload path, ItemStack sword) {
        trail = new ItemParticleOption(ParticleTypes.ITEM, sword);
        samples = Math.min(12, Mth.ceil(3 * path.start().distanceTo(path.end())));
    }

    void advance(ClientLevel level, WhiteLandHolySwordPayload path, double progress) {
        if (finished || progress < 0) return;
        int reached = Mth.floor(progress * samples + 0.5);
        while (emitted < reached) {
            Vec3 point = path.start().lerp(path.end(), (emitted + 0.5) / samples);
            emitTrail(level, point);
            emitted++;
        }
        if (progress >= 1) {
            finished = true;
            if (path.impact() != null) impact(level, path);
        }
    }

    private void emitTrail(ClientLevel level, Vec3 point) {
        var client = Minecraft.getInstance();
        var setting = client.options.particles().get();
        if (setting == ParticleStatus.MINIMAL
                || (setting == ParticleStatus.DECREASED && level.random.nextInt(3) == 0)
                || client.gameRenderer.getMainCamera().getPosition().distanceToSqr(point) > 32 * 32) return;
        var particle = client.particleEngine.createParticle(trail, point.x, point.y, point.z, 0, 0.01, 0);
        if (particle != null) {
            particle.scale(0.6F);
            particle.setLifetime(Math.min(particle.getLifetime(), TRAIL_LIFETIME_TICKS));
        }
    }

    private static void impact(ClientLevel level, WhiteLandHolySwordPayload path) {
        var hit = path.impact();
        var sound = hit.state().getSoundType(level, hit.pos(), level.getEntity(path.entityId()));
        var hitSound = sound.getHitSound();
        var fluid = hit.state().getFluidState();
        if (hitSound == SoundEvents.EMPTY
                && !fluid.isEmpty()
                && hit.state().is(fluid.createLegacyBlock().getBlock())) {
            if (fluid.is(FluidTags.WATER)) hitSound = SoundEvents.GENERIC_SPLASH;
            else if (fluid.is(FluidTags.LAVA)) hitSound = SoundEvents.LAVA_POP;
        }
        Vec3 end = path.end();
        level.playLocalSound(
                end.x, end.y, end.z, hitSound, SoundSource.BLOCKS, 0.65F * sound.getVolume(), sound.getPitch(), false);

        Vec3 normal = Vec3.atLowerCornerOf(hit.face().getNormal());
        Vec3 surface = end.add(normal.scale(0.035));
        var chips = new BlockParticleOption(ParticleTypes.BLOCK, hit.state()).setPos(hit.pos());
        var random = level.getRandom();
        for (int i = 0; i < 6; i++) {
            Vec3 spread = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
            Vec3 speed = spread.subtract(normal.scale(spread.dot(normal)))
                    .scale(0.065)
                    .add(normal.scale(0.07 + 0.06 * random.nextDouble()));
            level.addParticle(chips, surface.x, surface.y, surface.z, speed.x, speed.y, speed.z);
        }
    }
}
