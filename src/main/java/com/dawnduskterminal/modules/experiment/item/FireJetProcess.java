package com.dawnduskterminal.modules.experiment.item;

import com.dawnduskterminal.modules.creature.ghast.GhastKin;
import com.dawnduskterminal.modules.equipment.item.EnchantableWeaponItem;
import com.dawnduskterminal.modules.experiment.particle.JetFlameParticleOptions;
import com.dawnduskterminal.modules.machine.block.CarminiteFireBlock;
import com.dawnduskterminal.modules.machine.content.CarminiteFire;
import com.dawnduskterminal.registry.DamageTypeRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 试验物品 043 与持封装射焰方块的恶果共用一次施放的预热与喷火流程。
 *
 * <p>服务端在每个游戏刻结束时推进流程。玩家只需触发一次，松开使用键或更换物品均不会中断流程。
 * 施放者死亡、被移除或离开起始世界时，流程提前结束。
 */
public final class FireJetProcess {
    // 预热与喷火时长均以游戏刻计。物品冷却以完整流程的总时长为基础，另加可由快速装填缩短的冷却时间。
    public static final int POP_TICKS = 80;
    public static final int FLAME_TICKS = 61;
    public static final int TOTAL_TICKS = 141;
    public static final int COOLDOWN_TICKS = 60;
    // 预热点火、喷火粒子、喷火音效与伤害判定的间隔均以游戏刻计，分别从所属阶段开始计时。
    public static final int POP_INTERVAL = 20;
    public static final int FLAME_PARTICLE_INTERVAL = 2;
    public static final int FLAME_SOUND_INTERVAL = 4;
    public static final int DAMAGE_INTERVAL = 5;
    // 每次喷火判定的基础伤害以生命值点数计，普通火焰的基础燃烧时长以游戏刻计。
    public static final float DAMAGE = 4.0F;
    public static final int FIRE_TICKS = 300;
    // 射程从喷口起算，正方形截面的半边长与瞄准时喷口相对眼睛的前移距离均与射程一样以格计。
    public static final double LENGTH = 14.0;
    public static final double RADIUS = 2.0;
    public static final double MUZZLE_OFFSET = 1.0;
    // 火焰粒子的轴向初速与外围四路粒子向轴线收拢的初速均以格每游戏刻计。
    private static final double FLAME_SPEED = 0.75;
    private static final double FLAME_INWARD = 0.05;
    /** 服务端统一推进此列表中的流程，并在每次推进后移除已结束的流程。测试可在列表外单独推进流程。 */
    private static final List<FireJetProcess> ACTIVE = new ArrayList<>();
    // 起始世界与施放者在整个流程中保持不变。施放者既是瞄准基准，也是伤害来源。
    private final ServerLevel level;
    private final LivingEntity owner;
    /** 仅物品触发时检查施放所用的手，另一只手的物品不影响瞄准。 */
    private final InteractionHand hand;
    /** 此标志在创建时记录是否由物品触发，不随持物变化。生物直接施放时始终沿视线喷射。 */
    private final boolean itemDriven;

    /** 喷口的世界坐标每刻更新，瞄准时位于眼前，否则位于脚下。 */
    private Vec3 muzzle;
    // 三个正交单位向量随喷口更新。喷射轴决定射程方向，截面的右轴和上轴用于粒子偏移与命中判定。
    private Vec3 direction;
    private Vec3 right;
    private Vec3 up;
    // 两项附魔加成仅在施放时读取，各自上限为 3，之后更换物品不会改变加成。
    /** 火矢与火焰附加的等级之和每级增加 1 点喷火伤害，并将普通火焰的燃烧时长下限提高 20 个游戏刻。 */
    private final int flameBonus;
    /** 每次预热点火时，反应附魔每级对附近符合条件的敌人造成 2 点伤害。 */
    private final int fireReact;
    /** 每刻重新判断是否沿视线喷射。原手不再持有 043 时，火焰从脚下向上喷射并可伤及自身；重新持有即可恢复瞄准。 */
    private boolean aimed;
    /** 总刻数包含预热与喷火，仅在施放者仍有效时递增。 */
    private int age;
    /** 预热点火次数只在第 20、40、60 刻递增，第 80 刻仅结束预热。 */
    private int pops;
    /** 喷火阶段已执行的游戏刻数包含最后一刻。 */
    private int flameTicks;
    // 以下统计仅涵盖喷火阶段，不计预热期间的附魔伤害。
    /** 每轮伤害判定计一次，即使没有目标也计入。 */
    private int damagePulses;
    /** 各轮通过筛选的目标数量逐轮累加，同一目标可重复计入。 */
    private int targetsHit;
    /** 仅当目标的受伤方法返回成功时才计一次。 */
    private int hurtLanded;
    /** 正常结束与提前中止均设置此标志，后续调用不再推进流程。 */
    private boolean done;

    private FireJetProcess(ServerLevel level, LivingEntity owner, InteractionHand hand, boolean itemDriven) {
        this.level = level;
        this.owner = owner;
        this.hand = hand;
        this.itemDriven = itemDriven;
        ItemStack weapon = itemDriven ? owner.getItemInHand(hand) : ItemStack.EMPTY;
        this.flameBonus = flameBonus(weapon);
        this.fireReact = Math.min(3, EnchantableWeaponItem.enchantmentLevel(weapon, EnchantableWeaponItem.FIRE_REACT));
        this.aimed = !itemDriven || this.holdsTheItem();
        this.updateAim();
    }

    /** 火矢与火焰附加的合计加成，每级 1 点，最高 3 点。 */
    public static int flameBonus(ItemStack weapon) {
        return Math.min(
                3,
                EnchantableWeaponItem.enchantmentLevel(weapon, Enchantments.FLAME)
                        + EnchantableWeaponItem.enchantmentLevel(weapon, Enchantments.FIRE_ASPECT));
    }

    public static void start(ServerLevel level, Player owner, InteractionHand hand) {
        FireJetProcess process = new FireJetProcess(level, owner, hand, true);
        ACTIVE.add(process);
        process.playStartSound();
    }

    /** 生物直接施放时，若已有尚未移除的流程，则不再启动新流程。 */
    public static void start(ServerLevel level, LivingEntity owner) {
        if (activeCount(owner) > 0) {
            return;
        }
        FireJetProcess process = new FireJetProcess(level, owner, InteractionHand.MAIN_HAND, false);
        ACTIVE.add(process);
        process.playStartSound();
    }

    /** 按施放者统计活动流程，避免并行测试中的其他施放者影响计数。 */
    public static int activeCount(LivingEntity owner) {
        int count = 0;
        for (FireJetProcess process : ACTIVE) {
            if (process.owner == owner) {
                count++;
            }
        }
        return count;
    }

    public static FireJetProcess detached(ServerLevel level, Player owner) {
        return detached(level, owner, InteractionHand.MAIN_HAND);
    }

    public static FireJetProcess detached(ServerLevel level, Player owner, InteractionHand hand) {
        return new FireJetProcess(level, owner, hand, true);
    }

    /** 创建由测试单独推进的生物喷火流程。 */
    public static FireJetProcess detached(ServerLevel level, LivingEntity owner) {
        return new FireJetProcess(level, owner, InteractionHand.MAIN_HAND, false);
    }

    public static void tickAll() {
        if (!ACTIVE.isEmpty()) {
            Iterator<FireJetProcess> iterator = ACTIVE.iterator();

            while (iterator.hasNext()) {
                FireJetProcess process = iterator.next();
                process.tick();
                if (process.done) {
                    iterator.remove();
                }
            }
        }
    }

    public static void clear() {
        ACTIVE.clear();
    }

    public void tick() {
        if (!this.done) {
            if (!this.refresh()) {
                this.done = true;
            } else {
                this.age++;
                if (this.age <= POP_TICKS) {
                    if (this.age < POP_TICKS && this.age % POP_INTERVAL == 0) {
                        this.pops++;
                        pop(this.level, this.muzzle);
                        this.reactDuringWarmup();
                    }
                } else {
                    int flame = this.age - POP_TICKS;
                    this.flameTicks++;
                    if (flame >= FLAME_TICKS) {
                        this.done = true;
                        return;
                    }

                    if (flame == 1) {
                        this.playFlameStartSound();
                    }

                    if (flame % 2 == 0) {
                        this.spawnFlameParticles();
                    }

                    if (flame % 4 == 0) {
                        this.playActiveSound();
                    }

                    if (flame % 5 == 0) {
                        this.damage();
                    }
                }
            }
        }
    }

    private boolean refresh() {
        if (!this.owner.isRemoved() && this.owner.isAlive() && this.owner.level() == this.level) {
            this.aimed = !this.itemDriven || this.holdsTheItem();
            this.updateAim();
            return true;
        } else {
            return false;
        }
    }

    private boolean holdsTheItem() {
        return this.itemDriven
                && this.owner instanceof Player player
                && player.getItemInHand(this.hand).getItem() instanceof Experiment043Item;
    }

    private void updateAim() {
        if (this.aimed) {
            this.aimAtLook();
        } else {
            this.aimFromFeet();
        }
    }

    private void aimAtLook() {
        Vec3 look = this.owner.getViewVector(1.0F);
        if (look.lengthSqr() < 1.0E-6) {
            look = new Vec3(0.0, 0.0, 1.0);
        }

        this.setAxes(look.normalize());
        this.muzzle = this.owner.getEyePosition().add(this.direction.scale(1.0));
    }

    private void aimFromFeet() {
        this.setAxes(new Vec3(0.0, 1.0, 0.0));
        this.muzzle = this.owner.position();
    }

    private void setAxes(Vec3 direction) {
        this.direction = direction;
        Vec3 side = direction.cross(new Vec3(0.0, 1.0, 0.0));
        if (side.lengthSqr() < 1.0E-6) {
            side = direction.cross(new Vec3(1.0, 0.0, 0.0));
        }

        this.right = side.normalize();
        this.up = this.right.cross(direction).normalize();
    }

    private static void pop(ServerLevel level, Vec3 muzzle) {
        level.sendParticles(ParticleTypes.LAVA, muzzle.x, muzzle.y, muzzle.z, 8, 0.0, 0.0, 0.0, 0.0);
        level.playSound(
                null,
                muzzle.x,
                muzzle.y,
                muzzle.z,
                SoundEvents.LAVA_POP,
                SoundSource.BLOCKS,
                0.2F + level.getRandom().nextFloat() * 0.2F,
                0.9F + level.getRandom().nextFloat() * 0.15F);
    }

    private void spawnFlameParticles() {
        this.level.sendParticles(
                ParticleTypes.LARGE_SMOKE, this.muzzle.x, this.muzzle.y, this.muzzle.z, 1, 0.0, 0.0, 0.0, 0.0);
        Vec3 forward = this.direction.scale(0.75);
        this.spawnFlame(0.0, 0.0, forward);
        this.spawnFlame(-1.0, 0.0, this.right.scale(0.05).add(forward));
        this.spawnFlame(0.0, -1.0, this.up.scale(0.05).add(forward));
        this.spawnFlame(1.0, 0.0, this.right.scale(-0.05).add(forward));
        this.spawnFlame(0.0, 1.0, this.up.scale(-0.05).add(forward));
    }

    private void spawnFlame(double lateral, double vertical, Vec3 velocity) {
        Vec3 point = this.muzzle.add(this.right.scale(lateral)).add(this.up.scale(vertical));
        this.level.sendParticles(
                new JetFlameParticleOptions(velocity), point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0.0);
    }

    /** 043 的炽焰反制仅对敌怪造成附魔等级决定的火焰伤害。 */
    private void reactDuringWarmup() {
        if (this.fireReact == 0 || !(this.owner instanceof Player player)) return;
        spawnFireReactRing(level, player);
        double reach = player.entityInteractionRange();
        DamageSource source = level.damageSources().source(DamageTypeRegistry.FIRE_REACT, player);
        for (LivingEntity target : level.getEntitiesOfClass(
                LivingEntity.class,
                player.getBoundingBox().inflate(reach),
                candidate -> candidate instanceof Enemy
                        && candidate.isAlive()
                        && !GhastKin.isKin(player, candidate)
                        && !player.isAlliedTo(candidate)
                        && player.canInteractWithEntity(candidate, 0.0D))) {
            target.hurt(source, 2.0F * this.fireReact);
        }
    }

    /** 射焰符文在预热的熔岩声上叠加一次 043 的喷射声，以免短促的气泡声被近战音效掩盖。 */
    public static void playRuneRing(ServerLevel level, Player player) {
        Vec3 muzzle = player.getEyePosition().add(player.getLookAngle().scale(MUZZLE_OFFSET));
        pop(level, muzzle);
        level.playSound(
                null,
                muzzle.x,
                muzzle.y,
                muzzle.z,
                SoundEvents.GHAST_SHOOT,
                SoundSource.PLAYERS,
                0.55F,
                0.9F + level.getRandom().nextFloat() * 0.1F);
        spawnFireReactRing(level, player);
    }

    private static void spawnFireReactRing(ServerLevel level, Player player) {
        int particleCount = 24;
        double radius = 0.75D;
        double height = player.getY(0.5D);
        for (int index = 0; index < particleCount; index++) {
            double angle = 2.0D * Math.PI * index / particleCount;
            double x = Math.cos(angle);
            double z = Math.sin(angle);
            // 定向粒子在数量为 0 时按给定速度发射一颗。
            level.sendParticles(
                    ParticleTypes.FLAME,
                    player.getX() + radius * x,
                    height,
                    player.getZ() + radius * z,
                    0,
                    0.16D * x,
                    0.04D,
                    0.16D * z,
                    1.0D);
        }
    }

    private void damage() {
        this.damagePulses++;
        DamageSource source = this.level.damageSources().source(DamageTypeRegistry.EXPERIMENT_043, this.owner);
        boolean burnOwner = !this.aimed;
        AABB broad = new AABB(this.muzzle, this.muzzle.add(this.direction.scale(14.0))).inflate(6.0);
        List<LivingEntity> targets = this.level.getEntitiesOfClass(
                LivingEntity.class,
                broad,
                other -> (burnOwner || !GhastKin.isKin(this.owner, other))
                        && !other.fireImmune()
                        && this.insideJet(other));
        this.targetsHit = this.targetsHit + targets.size();

        for (LivingEntity target : targets) {
            if (target.hurt(source, 4.0F + this.flameBonus)) {
                this.hurtLanded++;
            }

            if (GhastKin.usesCarminiteFire(this.owner)) {
                var at = target.blockPosition();
                if (EventHooks.canEntityGrief(level, this.owner) && CarminiteFireBlock.canSurviveAt(level, at))
                    level.setBlockAndUpdate(at, CarminiteFire.BLOCK.get().defaultBlockState());
            } else {
                target.setRemainingFireTicks(
                        Math.max(target.getRemainingFireTicks(), FIRE_TICKS + 20 * this.flameBonus));
            }
        }
    }

    private boolean insideJet(LivingEntity target) {
        AABB box = target.getBoundingBox();
        Vec3 center = box.getCenter();
        Vec3 relative = center.subtract(this.muzzle);
        // 以碰撞箱最长边的一半放宽三个局部轴上的判定范围，近似计入中心在射流外的目标。
        double extent = Math.max(box.getXsize(), Math.max(box.getYsize(), box.getZsize())) * 0.5;
        double along = relative.dot(this.direction);
        return !(along < -extent) && !(along > 14.0 + extent)
                ? Math.abs(relative.dot(this.right)) <= 2.0 + extent && Math.abs(relative.dot(this.up)) <= 2.0 + extent
                : false;
    }

    private void playStartSound() {
        this.level.playSound(
                null,
                this.muzzle.x,
                this.muzzle.y,
                this.muzzle.z,
                SoundEvents.COMPARATOR_CLICK,
                SoundSource.BLOCKS,
                0.3F,
                0.6F);
    }

    private void playFlameStartSound() {
        this.level.playSound(
                null,
                this.muzzle.x,
                this.muzzle.y,
                this.muzzle.z,
                SoundEvents.COMPARATOR_CLICK,
                SoundSource.BLOCKS,
                1.0F,
                this.pitch());
    }

    private void playActiveSound() {
        this.level.playSound(
                null,
                this.muzzle.x,
                this.muzzle.y,
                this.muzzle.z,
                SoundEvents.GHAST_SHOOT,
                SoundSource.BLOCKS,
                1.0F,
                this.pitch());
    }

    private float pitch() {
        return this.level.getRandom().nextFloat() * 0.7F + 0.3F;
    }

    public int age() {
        return this.age;
    }

    public int pops() {
        return this.pops;
    }

    public int flameTicks() {
        return this.flameTicks;
    }

    public int damagePulses() {
        return this.damagePulses;
    }

    public boolean aimed() {
        return this.aimed;
    }

    public int targetsHit() {
        return this.targetsHit;
    }

    public int hurtLanded() {
        return this.hurtLanded;
    }

    public boolean finished() {
        return this.done;
    }
}
