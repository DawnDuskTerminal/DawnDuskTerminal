package com.dawnduskterminal.modules.creature.livingarmor;

import com.dawnduskterminal.modules.creature.entity.FriendlyFaction;
import com.dawnduskterminal.modules.creature.entity.SeekRainShelterGoal;
import com.dawnduskterminal.modules.creature.livingarmor.content.LivingArmor;
import com.dawnduskterminal.modules.experiment.upgrade.SilenceEffect;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;
import twilightforest.entity.projectile.ChainBlock;
import twilightforest.init.TFEntities;
import twilightforest.init.TFItems;
import twilightforest.init.TFSounds;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

/**
 * 「活盔甲」：一具会走路的空盔甲
 *
 * <h2>本体不显示</h2>
 * 这只生物自己没有外观，看得见的只有它身上那套护甲与手上那件武器 —— 渲染侧的做法见
 * {@code client/LivingArmorRenderer}：人形骨架照常算姿势，但一个像素都不画，护甲层与手持层照常往上贴。
 * 于是它变成一副自己会动的盔甲，而不是一个穿盔甲的人
 *
 * <h2>数值：与玩家同档</h2>
 * 生命 30，移动速度与攻击距离照玩家取：
 *
 * <ul>
 *   <li>移动：属性 0.3。玩家行走是 4.317 格每秒，寻路生物的水平速度约等于「属性² × 44」格每秒
 *       （僵尸 0.23 折合 2.3，玩家自己要跑到 4.3 得给到 0.31），0.3 与之相差不到一成。没有直接写 0.1
 *       —— 那是玩家的属性值，但玩家的移动是直接输入，生物的寻路速度按平方折算，同一个数字在两边不等价
 *   <li>攻击：底数 1.0（玩家的基础攻击力），具体伤害全部来自主手那件武器的属性修饰符，
 *       所以抽到骑士剑就是骑士剑的伤害，抽到铁木锄就只有锄的伤害 —— 与原版玩家手持同一件物品时一致
 *   <li>攻击距离：3 格，即玩家的实体交互距离（{@code Player#entityInteractionRange}）
 *   <li>攻击间隔：{@code 20 / 攻击速度}，也就是玩家那把武器挥满一次的时间（骑士剑 1.6 攻速 → 13 tick）
 * </ul>
 *
 * <h2>链锤与盾牌</h2>
 * 主手持有链锤（{@code twilightforest:block_and_chain}）时优先投掷暮色森林的 {@link ChainBlock}。
 * 仅在受阻无法拉开距离或会合途中遇敌时使用普通近战。
 * 副手持盾时，仅在正面敌人挥击或受到来自正面的攻击时短暂举盾（{@link #updateShield}），
 * 挡不挡得住交给原版 {@code isDamageSourceBlocked}；磨损与斧头破盾照 {@code Player} 那两条写，
 * 见 {@link #hurtCurrentlyUsedShield} 与 {@link #blockUsingShield}
 */
public class LivingArmorEntity extends Monster {
    /**
     * 近战够得着的距离，玩家的实体交互距离是 3 格
     *
     * <p>比原版近战生物宽（僵尸约 2.5）：这条生物的攻击方式本来就该按玩家算
     */
    private static final double MELEE_REACH = 3.0D;

    /**
     * 链锤的投掷距离上限
     *
     * <p>取 16 是因为 {@code ChainBlock} 自己就在离主人 16 格时强制回手（{@code MAX_CHAIN}）：
     * 超过这个距离扔出去，锤子飞到一半就会往回走，够不到人
     */
    private static final double FLAIL_RANGE = 16.0D;

    /** 拿链锤时要保持的最小距离：贴脸扔锤子看不出「甩」这个动作，先退开再扔 */
    private static final double FLAIL_MIN_RANGE = 4.0D;

    /** 链锤初速（格 / tick），与玩家扔出去时同一个 1.5 一档略高一点，补偿生物没有玩家的抬枪补偿 */
    private static final float FLAIL_VELOCITY = 2.0F;

    /** 链锤的重力（格 / tick²），与 {@code ChainBlock#getDefaultGravity} 同值，瞄准时用来抬高落点 */
    private static final double FLAIL_GRAVITY = 0.05D;

    /** 两次投掷之间歇多久 */
    private static final int FLAIL_COOLDOWN = 30;

    /**
     * 出手之后盾收起来多少 tick
     *
     * <p>出手的那一下不能同时举着盾，这里让它在挥击前后 {@value #SHIELD_SWING_LOWER_TICKS} tick 里
     * 既不挡、也不摆举盾姿势
     */
    public static final int SHIELD_SWING_LOWER_TICKS = 8;

    /** 斧头破盾之后封多久，与原版 {@code Player#disableShield} 的 100 tick 同一个值（5 秒） */
    public static final int SHIELD_DISABLED_TICKS = 100;

    /** 单次举盾的持续时间上限。连续受击不延长本次防御。 */
    public static final int SHIELD_HOLD_TICKS = 12;

    /** 收盾后至少间隔此游戏刻数，方可再次举盾。 */
    public static final int SHIELD_COOLDOWN_TICKS = 24;

    /**
     * 举盾时把移动输入缩到这个比例
     *
     * <p>玩家那一侧是 {@code input * 0.2F}（{@code LocalPlayer} 695–699），但生物的「输入 → 位移」
     * 不是线性的：实测输入缩到 0.2 只剩 0.118 的位移比，反解出要取 0.3 才落在玩家举盾那两成上
     * （见 {@code LivingArmorTests#guardSpeedIsTwentyPercentOfWalk}）
     */
    public static final float GUARD_SPEED_FACTOR = 0.3F;

    /** 斧头破盾剩下的 tick；{@code 0} 表示盾牌还能用。只在服务端有意义 */
    private int shieldDisabledTicks;

    /** 当前举盾动作的剩余游戏刻数。 */
    private int shieldHoldTicks;

    /** 收盾或攻击后的剩余冷却时间。 */
    private int shieldDownTicks;

    /** 当前这一下会不会被盾挡掉：只在 {@link #hurt} 调用 {@code super.hurt} 的那一小段里为真 */
    private boolean blockedThisHit;

    /**
     * 疾跑：目标拉开的距离超过这个数就开始跑
     *
     * <p>8 格是作者给的值；与近战距离 3 之间留出这段，就是「跑过去」与「贴脸」的分界
     */
    private static final double SPRINT_DISTANCE = 8.0D;

    /** 暴击倍率：与原版 {@code Player#attack} 的 1.5 一致 */
    private static final float CRIT_MULTIPLIER = 1.5F;

    /** 生命低于最大值的这个比例就算「半血以下」，行为整体换档 */
    private static final float WOUNDED_HEALTH_RATIO = 0.5F;

    /** 找靠山与找玩家的搜索半径 */
    private static final double ALLY_SEARCH_RADIUS = 16.0D;

    /** 支援时的活动半径。超过此距离后优先与同伴会合。 */
    private static final double ALLY_KEEP_DISTANCE = 6.0D;

    /** 找靠山隔多久扫一次场：每 tick 扫一遍 16 格内的生物太贵 */
    private static final int ALLY_RESCAN_TICKS = 20;

    /** 撤退时搜索附近玩家与友善阵营生物的半径。 */
    private static final double FLEE_SEARCH_RADIUS = 16.0D;

    /** 逃跑时一次跑到离当前位置多远的地方 */
    private static final double FLEE_DISTANCE = 12.0D;

    /** 行动速度：正常追击 1.0，逃跑与追靠山快一档 */
    private static final double CHASE_SPEED = 1.0D;

    private static final double RALLY_SPEED = 1.2D;

    /** 疾跑修饰符是否挂在身上 */
    private boolean sprintCharging;

    /** 半血以下跟随的靠山；{@code null} 表示正在逃 */
    @Nullable
    private Mob ally;

    /** 距离下一次扫场还剩多少 tick */
    private int allyRescanTicks;

    public LivingArmorEntity(EntityType<? extends LivingArmorEntity> type, Level level) {
        super(type, level);
        // 30 点生命配 10 点经验，与恶果「30 点生命 15 点经验」同一比例
        this.xpReward = 10;
    }

    /**
     * 破盾的倒计时与疾跑的状态在这里走
     *
     * <p>破盾倒计时与原版玩家的物品冷却一样不持久化，读档后重新可用；疾跑在「没有目标又没受伤」时收掉，
     * 免得目标丢了之后还挂着 1.3 倍速度乱走
     */
    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide()) {
            if (this.shieldDisabledTicks > 0) {
                this.shieldDisabledTicks--;
            }
            if (this.shieldDownTicks > 0) {
                this.shieldDownTicks--;
            }
            this.updateShield();
            if (this.getTarget() == null && !this.isWounded()) {
                this.setSprintCharging(false);
            }
        }
    }

    /**
     * 属性表
     *
     * <p><b>{@code ATTACK_SPEED} 必须显式加一条</b>：它不在 {@code LivingEntity.createLivingAttributes} 里
     * （原版生物打人不需要冷却，所以生物的基础表里根本没这个属性），而主手武器的攻速修饰符要靠它才生效。
     * 漏了它的症状是 {@code getAttributeValue(ATTACK_SPEED)} 直接抛
     * {@code Can't find attribute minecraft:generic.attack_speed} —— 第一次挥击就把存档崩掉，而不是数值不对
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0D)
                .add(Attributes.FOLLOW_RANGE, 35.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.ATTACK_DAMAGE, 1.0D)
                .add(Attributes.ATTACK_SPEED, 4.0D);
    }

    /** 雕像破碎后在原位转化。附近的玩家、生物和流体均不应阻止转化。 */
    public static void awakenFromStatue(
            ServerLevel level, Vec3 position, Direction facing, Function<EquipmentSlot, ItemStack> equipment) {
        if (!hasFullArmor(equipment)) {
            return;
        }
        LivingArmorEntity armor = LivingArmor.LIVING_ARMOR.get().create(level);
        if (armor == null) {
            return;
        }
        float yaw = facing.toYRot();
        armor.moveTo(position, yaw, 0.0F);
        armor.setYHeadRot(yaw);
        armor.setYBodyRot(yaw);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot != EquipmentSlot.BODY) {
                armor.setItemSlot(slot, equipment.apply(slot).copy());
            }
        }
        EventHooks.finalizeMobSpawn(
                armor, level, level.getCurrentDifficultyAt(armor.blockPosition()), MobSpawnType.TRIGGERED, null);
        // 原版生成流程会随机指定惯用手。雕像唤醒后仍须以右手持主手物品。
        armor.setLeftHanded(false);
        level.addFreshEntity(armor);
    }

    /** 南瓜、鞘翅等物品可以陈列在雕像上，但不能代替盔甲。 */
    private static boolean hasFullArmor(Function<EquipmentSlot, ItemStack> equipment) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) {
                continue;
            }
            if (!(equipment.apply(slot).getItem() instanceof ArmorItem piece) || piece.getEquipmentSlot() != slot) {
                return false;
            }
        }
        return true;
    }

    /** 保留雕像提供的全套装备，其余生成途径按原有规则选取装备。 */
    @SuppressWarnings("deprecation")
    @Override
    public SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level,
            DifficultyInstance difficulty,
            MobSpawnType spawnType,
            @Nullable SpawnGroupData spawnGroupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
        if (spawnType != MobSpawnType.TRIGGERED || !hasFullArmor(this::getItemBySlot)) {
            this.equipOnSpawn();
        }
        return data;
    }

    /** 在完成原版生成流程后装备当前实体对应的武器和护甲。 */
    protected void equipOnSpawn() {
        LivingArmorLoadout.equip(this);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // 下雨时先躲进有顶的地方：露天的地面生物每 2 秒挨一点雨滴伤害，见 SeekRainShelterGoal。
        // 它排在受伤与攻击之前：淋着雨还要打，等于站在原地掉血
        this.goalSelector.addGoal(1, new SeekRainShelterGoal(this));
        // 追击、协同作战与撤退共用寻路和武器冷却，避免跟随目标独占移动控制权。
        this.goalSelector.addGoal(2, new ArmorAttackGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, CHASE_SPEED));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // 低于半血后仅在同伴附近或会合途中搜索敌人，避免远距离追击。
        this.targetSelector.addGoal(
                2, new NearestAttackableTargetGoal<>(this, Player.class, true, candidate -> !this.isWounded()));
        FriendlyFaction.addTargetGoal(this, 3, candidate -> !this.isWounded());
    }

    /** 主手是不是链锤 */
    public boolean hasFlail() {
        return this.getMainHandItem().is(TFItems.BLOCK_AND_CHAIN.get());
    }

    /** 原版盾牌、骑士盾牌与幻影盾均通过格挡能力识别。 */
    public boolean hasShield() {
        return this.getOffhandItem().canPerformAction(ItemAbilities.SHIELD_BLOCK);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return target != this
                && !(target instanceof Player player && player.isCreative())
                && !this.isAlliedTo(target)
                && super.canAttack(target);
    }

    /**
     * 正面攻击可以触发即时举盾。无攻击者、不可攻击的来源及穿盾伤害均不触发此动作。
     * 原版负责判定方向、穿透箭与实际格挡。受伤或格挡后，健康状态下立即锁定攻击者。
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        // 虫咬等不引发仇恨的伤害仍保留伤害归属，不据此举盾或锁定发射者。
        LivingEntity attacker = !source.is(DamageTypeTags.NO_ANGER)
                        && source.getEntity() instanceof LivingEntity living
                        && this.canAttack(living)
                ? living
                : null;
        if (amount > 0.0F
                && attacker != null
                && !this.level().isClientSide()
                && !source.is(DamageTypeTags.BYPASSES_SHIELD)
                && source.getSourcePosition() != null) {
            this.tryRaiseShield(attacker);
        }
        boolean blocked = amount > 0.0F && this.isDamageSourceBlocked(source);
        this.blockedThisHit = blocked;
        boolean hurt;
        try {
            hurt = super.hurt(source, amount);
        } finally {
            this.blockedThisHit = false;
        }
        if ((hurt || blocked) && !this.level().isClientSide() && !this.isWounded() && attacker != null) {
            this.setTarget(attacker);
        }
        return hurt;
    }

    /**
     * 挡住的那一下：只有盾牌声，没有受伤音，也不吃击退
     *
     * <ol>
     *   <li>判据是 {@link #blockedThisHit}，不是 {@link #isBlocking}：前者是「这一下真的被盾挡下了」，
     *       后者只表示正在举盾（{@code hurt} 之前置好、每次结算后即清空，
     *       见 {@link #hurt}）。背后打中、破盾那一下、斧头破盾之后都是「有盾但没挡住」，
     *       拿 {@code isBlocking} 当判据会让普通受伤音永远不播</li>
     *   <li>原版 {@code LivingEntity#hurt} 里那句 {@code playHurtSound} 是无条件的
     *       （{@code hurt} 的 1240 行，整下挡掉也照播），所以照抄过来挡住时照样「嗷」一声</li>
     *   <li>盾牌声在这里<b>由服务端播</b>（发成 {@code ClientboundSoundPacket}，声音与字幕都出来）。
     *       原版那条是广播 entity event 29 交给客户端，在这只生物上实测没有声音，见 {@link #handleEntityEvent}</li>
     * </ol>
     */
    @Override
    protected void playHurtSound(DamageSource source) {
        if (this.blockedThisHit) {
            this.playSound(
                    SoundEvents.SHIELD_BLOCK, 1.0F, 0.8F + this.level().random.nextFloat() * 0.4F);
            return;
        }
        super.playHurtSound(source);
    }

    /**
     * 接管 entity event 29：盾牌声已经由 {@link #playHurtSound} 在服务端播了，
     * 这里把原版那条客户端播放掐掉，免得同一下出两声
     */
    @Override
    public void handleEntityEvent(byte id) {
        if (id == 29) {
            return;
        }
        super.handleEntityEvent(id);
    }

    /**
     * 挡住的那一下不吃击退
     *
     * <p>原版 {@code LivingEntity#hurt} 的击退段（1213~1228 行）不看「有没有被盾挡住」，
     * 被挡下的那一下照样走到 {@code knockback}。这里把「刚被盾挡下的那一下」吞掉：
     * {@link #blockedThisHit} 在 {@link #hurt} 调用 {@code super.hurt} 之前置好，出来即清空
     */
    @Override
    public void knockback(double strength, double x, double z) {
        if (this.blockedThisHit) {
            return;
        }
        super.knockback(strength, x, z);
    }

    /** 近身对手挥击时可提前格挡。仅持有目标不会触发举盾，也不会延长已有动作。 */
    private void updateShield() {
        LivingEntity target = this.getTarget();
        if (this.shieldHoldTicks > 0) {
            if (--this.shieldHoldTicks == 0
                    || !this.isBlocking()
                    || target == null
                    || !this.canAttack(target)
                    || !this.isInFront(target)
                    || !this.getSensing().hasLineOfSight(target)) {
                this.lowerShield();
            } else {
                this.faceThreat(target);
            }
        } else if (target != null
                && target.swinging
                && this.distanceToSqr(target) <= MELEE_REACH * MELEE_REACH
                && this.canAttack(target)) {
            this.tryRaiseShield(target);
        }
    }

    private void tryRaiseShield(LivingEntity threat) {
        if (this.shieldHoldTicks > 0
                || this.shieldDownTicks > 0
                || this.isShieldDisabled()
                || this.isUsingItem()
                || !this.hasShield()
                || !this.isAlive()
                || (this.isWounded() && this.followedAlly() == null)
                || !this.isInFront(threat)
                || !this.getSensing().hasLineOfSight(threat)) {
            return;
        }
        this.startUsingItem(InteractionHand.OFF_HAND);
        if (this.isBlocking()) {
            this.shieldHoldTicks = SHIELD_HOLD_TICKS;
            this.setSprintCharging(false);
        }
    }

    private void lowerShield() {
        this.shieldHoldTicks = 0;
        this.shieldDownTicks = SHIELD_COOLDOWN_TICKS;
        if (this.isUsingItem() && this.getUsedItemHand() == InteractionHand.OFF_HAND) {
            this.stopUsingItem();
        }
    }

    /** {@code other} 是不是在这只生物头朝向的正前方（水平面上点积 &gt; 0） */
    private boolean isInFront(LivingEntity other) {
        Vec3 toOther = new Vec3(other.getX() - this.getX(), 0.0D, other.getZ() - this.getZ());
        if (toOther.lengthSqr() < 1.0E-4D) {
            return true;
        }
        Vec3 look = this.calculateViewVector(0.0F, this.getYHeadRot());
        return look.dot(toOther.normalize()) > 0.0D;
    }

    /**
     * 把头转向当前目标
     *
     * <p>原版判「正面」用的是头的朝向（{@code calculateViewVector(0, getYHeadRot())} 与来向的点积）。
     * 生物的 {@code LookControl} 是渐变的，还会被别的目标、闲逛拽走，头没转过来的那几 tick 里
     * 正面的攻击也会被当成侧面。举盾时直接把头定在对手身上
     */
    private void faceThreat(LivingEntity threat) {
        double dx = threat.getX() - this.getX();
        double dz = threat.getZ() - this.getZ();
        if (dx * dx + dz * dz < 1.0E-4D) {
            return;
        }
        this.setYHeadRot((float) (Math.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F);
    }

    /** 格挡从实际举盾的第一刻生效。未举盾时不提供被动格挡。 */
    @Override
    public boolean isBlocking() {
        return this.isUsingItem()
                && this.getUsedItemHand() == InteractionHand.OFF_HAND
                && this.hasShield()
                && !this.isShieldDisabled();
    }

    /** 仅在实际举盾时降低移动输入，保留原有速度属性。 */
    @Override
    public float getSpeed() {
        float base = super.getSpeed();
        return this.isBlocking() ? base * GUARD_SPEED_FACTOR : base;
    }

    /**
     * 挡下时磨盾牌，照原版 {@code Player#hurtCurrentlyUsedShield}
     *
     * <p>{@code LivingEntity} 里这个方法是空的（普通生物本来不会举盾），所以磨损自己接：
     * 挡下的伤害不低于 {@code ShieldItem.MINIMUM_DURABILITY_DAMAGE}（3）时扣 {@code 1 + 伤害取整}，
     * 盾牌被打碎就把副手清空、收盾，再补一声 {@code SHIELD_BREAK}
     */
    @Override
    protected void hurtCurrentlyUsedShield(float amount) {
        if (this.level().isClientSide()) {
            return;
        }
        ItemStack shield = this.getOffhandItem();
        if (!this.hasShield() || amount < ShieldItem.MINIMUM_DURABILITY_DAMAGE) {
            return;
        }
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        shield.hurtAndBreak(1 + Mth.floor(amount), serverLevel, this, broken -> {
            this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            this.stopUsingItem();
            this.playSound(
                    SoundEvents.SHIELD_BREAK, 0.8F, 0.8F + this.getRandom().nextFloat() * 0.4F);
        });
    }

    /** 挡下之后：先照原版把来犯者推开，再看对面那一手能不能破盾（{@code Player#blockUsingShield}） */
    @Override
    protected void blockUsingShield(LivingEntity attacker) {
        super.blockUsingShield(attacker);
        if (attacker.canDisableShield()) {
            this.disableShield();
        }
    }

    /** 盾牌被斧头破掉之后的 100 tick 里不举盾 */
    public boolean isShieldDisabled() {
        return this.shieldDisabledTicks > 0;
    }

    /** 斧头破盾：封 {@value #SHIELD_DISABLED_TICKS} tick、收盾，并播一声盾牌碎裂 */
    public void disableShield() {
        if (this.level().isClientSide()) {
            return;
        }
        this.shieldDisabledTicks = SHIELD_DISABLED_TICKS;
        this.lowerShield();
        this.playSound(SoundEvents.SHIELD_BREAK, 0.8F, 0.8F + this.getRandom().nextFloat() * 0.4F);
    }

    /**
     * 出手：把盾收起来 {@value #SHIELD_SWING_LOWER_TICKS} tick
     *
     * <p>挥击的那一下不能同时举着盾。收的既是判定（{@link #isBlocking}），也是姿势
     */
    private void lowerShieldForAttack() {
        if (!this.hasShield()) {
            return;
        }
        if (this.shieldHoldTicks > 0) {
            this.lowerShield();
        }
        this.shieldDownTicks = Math.max(this.shieldDownTicks, SHIELD_SWING_LOWER_TICKS);
    }

    /**
     * 把链锤甩向目标
     *
     * <p>锤子本体是暮色森林的 {@link ChainBlock}：给它主人（也就是这只生物）与主手那一栈物品，
     * 飞行、命中伤害、撞方块回弹、到手回手、每次命中磨一点耐久，全都是它自己那一份，这里只做两件事 ——
     * 把方向定准、补一声投掷音
     *
     * <p>瞄准要比直线多抬一点：链锤有自己的重力，飞 12 格掉将近 1 格，照眼睛连线扔会打在目标脚边
     */
    public void throwFlail(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        ItemStack flail = this.getMainHandItem();
        ChainBlock block = new ChainBlock(TFEntities.CHAIN_BLOCK.get(), level, this, InteractionHand.MAIN_HAND, flail);
        double distance = Math.sqrt(this.distanceToSqr(target));
        double drop = 0.5D * FLAIL_GRAVITY * Mth.square(distance / FLAIL_VELOCITY);
        Vec3 aim = target.getEyePosition().add(0.0D, drop, 0.0D).subtract(block.position());
        if (aim.lengthSqr() < 1.0E-4D) {
            return;
        }
        Vec3 direction = aim.normalize();
        block.shoot(direction.x, direction.y, direction.z, FLAIL_VELOCITY, 0.5F);
        if (!level.addFreshEntity(block)) return;
        level.playSound(
                null,
                this.getX(),
                this.getY(),
                this.getZ(),
                TFSounds.BLOCK_AND_CHAIN_FIRED.get(),
                SoundSource.HOSTILE,
                0.5F,
                1.0F / (this.getRandom().nextFloat() * 0.4F + 1.2F));
        this.swing(InteractionHand.MAIN_HAND);
    }

    /**
     * 主手那把武器挥满一次要多少 tick，与玩家的攻击冷却同一个算法（20 / 攻击速度）
     *
     * <p>属性取不到时按徒手的 4.0 算，不抛异常：这条一旦抛，崩的是整个服务端刻
     */
    public int attackInterval() {
        AttributeInstance attackSpeed = this.getAttribute(Attributes.ATTACK_SPEED);
        double attacksPerSecond = attackSpeed == null ? 4.0D : attackSpeed.getValue();
        return Math.max(4, Mth.ceil(20.0D / Math.max(attacksPerSecond, 0.5D)));
    }

    /** 主手是不是斧类：{@code AxeItem} 兜底，这样没挂进 {@code #minecraft:axes} 的模组斧也算 */
    public boolean isHoldingAxe() {
        ItemStack stack = this.getMainHandItem();
        return stack.getItem() instanceof AxeItem || stack.is(ItemTags.AXES);
    }

    /** 这个距离够不够得着：链锤看投掷距离，其余看近战距离 */
    public boolean canAttackFrom(double distance) {
        return distance <= (this.hasFlail() ? FLAIL_RANGE : MELEE_REACH);
    }

    /**
     * 链锤只在投掷距离内发射。无法拉开距离时，沿用普通近战的距离和伤害。
     *
     * @return 本次攻击的冷却时间。未进入攻击范围时返回零。
     */
    public int attackTarget(LivingEntity target) {
        double distance = this.distanceTo(target);
        if (this.hasFlail() && distance >= FLAIL_MIN_RANGE && distance <= FLAIL_RANGE) {
            if (SilenceEffect.blocksLaunch(this)) return 0;
            this.lowerShieldForAttack();
            this.throwFlail(target);
            return FLAIL_COOLDOWN;
        }
        if (distance > MELEE_REACH) {
            return 0;
        }
        this.lowerShieldForAttack();
        this.swing(InteractionHand.MAIN_HAND);
        this.meleeAttack(target);
        return this.attackInterval();
    }

    /**
     * 近战结算，顺序照原版 {@code Player#attack}：附魔加成 → 暴击 ×1.5 → hurt → 击退 → 附魔后效
     *
     * <p>没有直接用 {@code Mob#doHurtTarget}：那个方法把伤害在内部算死了，塞不进暴击倍率。
     * 这里把它的每一步照抄一遍（附魔 {@code modifyDamage}、击退、{@code doPostAttackEffects}、
     * {@code setLastHurtMob}），只在中间多一条暴击；疾跑攻击额外 +1 击退与那一声
     * {@code PLAYER_ATTACK_KNOCKBACK} 也是原版 {@code Player#attack} 里的
     */
    private void meleeAttack(LivingEntity target) {
        DamageSource source = this.damageSources().mobAttack(this);
        float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
        if (this.level() instanceof ServerLevel level) {
            damage = EnchantmentHelper.modifyDamage(level, this.getMainHandItem(), target, source, damage);
        }
        boolean crit = this.isCritAttack();
        if (crit) {
            damage *= CRIT_MULTIPLIER;
        }
        if (!target.hurt(source, damage)) {
            return;
        }
        float knockback = this.getKnockback(target, source);
        if (this.isSprinting()) {
            knockback += 1.0F;
            this.level()
                    .playSound(
                            null,
                            this.getX(),
                            this.getY(),
                            this.getZ(),
                            SoundEvents.PLAYER_ATTACK_KNOCKBACK,
                            SoundSource.NEUTRAL,
                            1.0F,
                            1.0F);
        }
        if (knockback > 0.0F) {
            float yaw = this.getYRot() * ((float) Math.PI / 180.0F);
            target.knockback(knockback * 0.5F, Mth.sin(yaw), -Mth.cos(yaw));
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.6D, 1.0D, 0.6D));
        }
        if (this.level() instanceof ServerLevel level) {
            EnchantmentHelper.doPostAttackEffects(level, target, source);
        }
        this.setLastHurtMob(target);
        if (crit) {
            this.playCritFeedback(target);
        }
    }

    /**
     * 现在这一下能不能打出暴击，七条判据照原版 {@code Player#attack} 一条不少：
     * 正在下落、脚不在地上、不在梯子上、不在水里、没失明、不是乘客、并且<b>不在疾跑</b>
     *
     * <p>最后那条容易被漏掉：疾跑攻击在 1.21 里算的是击退（额外 +1 击退），不算暴击。
     * 所以「起跳劈」之前必须先把疾跑停掉，否则跳得再准也只是个击退攻击
     */
    public boolean isCritAttack() {
        return this.fallDistance > 0.0F
                && !this.onGround()
                && !this.onClimbable()
                && !this.isInWater()
                && !this.hasEffect(MobEffects.BLINDNESS)
                && !this.isPassenger()
                && !this.isSprinting();
    }

    /** 暴击的反馈：攻击者身上一声 {@code entity.player.attack.crit}，靶子周围一圈 CRIT 粒子 */
    private void playCritFeedback(LivingEntity target) {
        this.level()
                .playSound(
                        null,
                        this.getX(),
                        this.getY(),
                        this.getZ(),
                        SoundEvents.PLAYER_ATTACK_CRIT,
                        SoundSource.NEUTRAL,
                        1.0F,
                        1.0F);
        if (this.level() instanceof ServerLevel level) {
            // 原版玩家的暴击粒子是 ClientboundAnimatePacket 的第 4 号动作，客户端围着靶子撒一串 CRIT；
            // 生物没有玩家那套动画包，这里用同样贴图的粒子在服务端补上
            level.sendParticles(
                    ParticleTypes.CRIT, target.getX(), target.getY(0.5D), target.getZ(), 16, 0.3D, 0.3D, 0.3D, 0.1D);
        }
    }

    /** 疾跑修饰符是否挂着 */
    public boolean isSprintCharging() {
        return this.sprintCharging;
    }

    /**
     * 开 / 关疾跑
     *
     * <p>玩家的疾跑是 {@code Player#setSprinting} 给移动速度挂一条 +30% 的瞬时修饰符；生物身上没有那一套，
     * 所以这里自己挂同一条，并把 {@code sprinting} 标志一起打开（姿势看这个标志）。
     * 只在状态真的变了时才动属性表：每 tick 摘挂修饰符会让属性脏标记一直亮着
     */
    public void setSprintCharging(boolean sprinting) {
        // 举着盾不给疾跑：原版玩家开始疾跑的条件里有 !isUsingItem()（LocalPlayer 730 行）
        boolean effective = sprinting && !this.isBlocking();
        if (this.sprintCharging == effective) {
            return;
        }
        this.sprintCharging = effective;
        // 只调原版：它挂的就是 minecraft:sprinting（+30%），自己再挂一条会乘成 +69%
        this.setSprinting(effective);
    }

    /** 生命值低于一半时改为协同作战或撤退。 */
    public boolean isWounded() {
        return this.getHealth() < this.getMaxHealth() * WOUNDED_HEALTH_RATIO;
    }

    /**
     * 附近够格当靠山的敌怪，没有就 {@code null}
     *
     * <p>「半血以上的地面类型敌怪」写成这样：是敌怪（{@code Enemy}）、会自己寻路（{@code PathfinderMob}）、
     * 不是飞行生物、不在水里、也不属于 {@code #minecraft:aquatic} —— 也就是说走地上、会自己追人打的那一类。
     * 血要严格多过一半，掉到一半以下的不算
     */
    @Nullable
    public Mob scanForAlly() {
        AABB box = this.getBoundingBox().inflate(ALLY_SEARCH_RADIUS);
        Mob best = null;
        double bestDistance = ALLY_SEARCH_RADIUS * ALLY_SEARCH_RADIUS;
        for (Mob candidate : this.level().getEntitiesOfClass(Mob.class, box, this::isUsableAlly)) {
            double distance = this.distanceToSqr(candidate);
            if (distance <= bestDistance && this.canReachAlly(candidate)) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    /** 地面导航在腾空时无法建立路径，此时仅考虑可见的同伴，落地后再复查可达性。 */
    private boolean canReachAlly(Mob candidate) {
        if (!this.onGround()) {
            return this.hasLineOfSight(candidate);
        }
        if (this.distanceToSqr(candidate) <= ALLY_KEEP_DISTANCE * ALLY_KEEP_DISTANCE
                && this.hasLineOfSight(candidate)) {
            return true;
        }
        Path path = this.getNavigation().createPath(candidate, 1);
        return path != null && path.canReach();
    }

    /** 这一只够不够格当靠山。{@link #followedAlly} 每 tick 都用它复查，所以靠山掉血会立刻被丢掉 */
    public boolean isUsableAlly(LivingEntity candidate) {
        return candidate != this
                && candidate.isAlive()
                && candidate instanceof Enemy
                && candidate instanceof PathfinderMob mob
                && mob != this.getTarget()
                && mob != this.getLastHurtByMob()
                && mob.getTarget() != this
                && !(candidate instanceof FlyingMob)
                && !candidate.isInWater()
                && !candidate.getType().is(EntityTypeTags.AQUATIC)
                && candidate.getHealth() > candidate.getMaxHealth() * WOUNDED_HEALTH_RATIO;
    }

    /** 当前跟着的靠山；它一旦掉到半血以下或死掉，这里立刻返回 {@code null} */
    @Nullable
    public Mob followedAlly() {
        if (this.ally != null && !this.isUsableAlly(this.ally)) {
            this.ally = null;
        }
        return this.ally;
    }

    /** 撤退途中持续搜索健康同伴，已有同伴不可达时重新选择。 */
    public void rescanAlly() {
        if (this.allyRescanTicks > 0 && --this.allyRescanTicks > 0) {
            return;
        }
        this.allyRescanTicks = ALLY_RESCAN_TICKS;
        Mob current = this.followedAlly();
        if (current == null || !this.canReachAlly(current)) {
            this.ally = this.scanForAlly();
        }
    }

    /**
     * 一声环境音都没有
     *
     * <p>空盔甲不该像生物那样呼吸与低吼；走动、受击与倒下用原版铁傀儡那几件金属声，
     * 那是唯一一套现成的、不需要另外录制的金属碰撞音
     */
    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.IRON_GOLEM_STEP, 0.15F, 1.0F);
    }

    /** 追击和支援共用同一套攻击距离、寻路、武器动作和冷却。 */
    private static final class ArmorAttackGoal extends Goal {
        /** 重算一次寻路的间隔：原版 {@code MeleeAttackGoal} 也是隔几 tick 才重算，每 tick 一条新路径太贵 */
        private static final int PATH_RECALC = 10;

        /** 正常跳跃在此期间内进入下落阶段。若无法暴击，改为普通攻击。 */
        private static final int AXE_JUMP_TICKS = 14;

        /** 持链锤者尝试后退的时间上限。 */
        private static final int FLAIL_RETREAT_TICKS = 24;

        /** 同伴未指定可立即攻击的目标时，检查周围的玩家和友善阵营生物。 */
        private static final TargetingConditions SUPPORT_TARGETS = TargetingConditions.forCombat()
                .range(ALLY_KEEP_DISTANCE)
                .selector(candidate -> candidate instanceof Player || FriendlyFaction.isMember(candidate));

        private static final TargetingConditions NEARBY_THREATS =
                SUPPORT_TARGETS.copy().range(FLEE_SEARCH_RADIUS);

        private final LivingArmorEntity armor;

        /** 撤退时单独保留威胁，避免攻击目标被清空后失去逃跑方向。 */
        @Nullable
        private LivingEntity fleeFrom;

        private boolean fleeing;

        /** 还剩多少 tick 才能再打一下 */
        private int cooldown;

        /** 还剩多少 tick 才重算一次寻路 */
        private int pathCooldown;

        private int supportScanCooldown;

        /** 本次跳劈或后退已经等待的游戏刻数。 */
        private int preparationTicks;

        private ArmorAttackGoal(LivingArmorEntity armor) {
            this.armor = armor;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.armor.getTarget();
            return this.armor.isWounded() || (target != null && this.armor.canAttack(target));
        }

        @Override
        public boolean canContinueToUse() {
            return this.canUse();
        }

        @Override
        public void start() {
            this.cooldown = 0;
            this.pathCooldown = 0;
            this.supportScanCooldown = 0;
            this.preparationTicks = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            this.armor.getNavigation().stop();
            this.armor.setSprintCharging(false);
            this.endRetreat();
        }

        @Override
        public void tick() {
            if (this.cooldown > 0) {
                this.cooldown--;
            }
            if (this.pathCooldown > 0) {
                this.pathCooldown--;
            }
            if (this.supportScanCooldown > 0) {
                this.supportScanCooldown--;
            }
            if (this.armor.isWounded()) {
                this.armor.rescanAlly();
                Mob ally = this.armor.followedAlly();
                if (ally == null) {
                    this.flee();
                } else {
                    this.endRetreat();
                    this.support(ally);
                }
                return;
            }
            this.endRetreat();
            LivingEntity target = this.armor.getTarget();
            if (target != null && this.armor.canAttack(target)) {
                this.fight(target);
            }
        }

        private void fight(LivingEntity target) {
            double distance = this.armor.distanceTo(target);
            // 拉开 8 格以上就疾跑；跑起来撞到东西就跳一下。近了自然停下（疾跑会挡掉暴击，见 isCritAttack）
            this.armor.setSprintCharging(distance > SPRINT_DISTANCE);
            if (this.armor.isSprintCharging() && this.armor.onGround() && this.armor.horizontalCollision) {
                this.armor.getJumpControl().jump();
            }
            this.armor.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (!this.armor.canAttackFrom(distance) || !this.armor.hasLineOfSight(target)) {
                this.preparationTicks = 0;
                this.moveToward(target);
                return;
            }
            if (this.armor.hasFlail() && distance < FLAIL_MIN_RANGE) {
                if (++this.preparationTicks <= FLAIL_RETREAT_TICKS) {
                    this.retreat(target, FLAIL_MIN_RANGE + 2.0D);
                    return;
                }
                if (distance > MELEE_REACH) {
                    this.moveToward(target);
                    return;
                }
            }
            this.armor.getNavigation().stop();
            if (this.cooldown > 0) {
                return;
            }
            if (this.armor.isHoldingAxe() && !this.armor.isCritAttack() && ++this.preparationTicks <= AXE_JUMP_TICKS) {
                if (this.armor.onGround()) {
                    this.armor.getJumpControl().jump();
                }
                return;
            }
            this.cooldown = this.armor.attackTarget(target);
            this.preparationTicks = 0;
        }

        /** 朝着目标重算一条路径，隔 {@value #PATH_RECALC} tick 一次 */
        private void moveToward(LivingEntity target) {
            if (this.pathCooldown > 0) {
                return;
            }
            this.pathCooldown = PATH_RECALC;
            this.armor.getNavigation().moveTo(target, CHASE_SPEED);
        }

        /** 沿着「目标 → 自己」的方向退到离目标 {@code distance} 格的位置 */
        private void retreat(LivingEntity target, double distance) {
            Vec3 offset = this.armor.position().subtract(target.position());
            double length = offset.length();
            if (length < 1.0E-4D) {
                return;
            }
            Vec3 point = target.position().add(offset.scale(distance / length));
            this.armor.getNavigation().moveTo(point.x, point.y, point.z, CHASE_SPEED);
        }

        /**
         * 靠近同伴后仍需向敌人寻路，直至进入实际攻击距离。
         * 与同伴相距较远时优先会合，同时攻击沿途已进入射程的敌人。
         */
        private void support(Mob ally) {
            LivingEntity target = this.supportTarget(ally);
            if (target != this.armor.getTarget()) {
                this.armor.setTarget(target);
                this.pathCooldown = 0;
                this.preparationTicks = 0;
            }
            boolean rally = this.armor.distanceTo(ally) > ALLY_KEEP_DISTANCE
                    || (target == null && !this.armor.hasLineOfSight(ally));
            if (target != null && !rally) {
                this.fight(target);
                return;
            }
            this.preparationTicks = 0;
            this.armor.setSprintCharging(rally);
            if (rally) {
                this.armor.getNavigation().moveTo(ally, RALLY_SPEED);
            } else {
                this.armor.getNavigation().stop();
            }
            if (target != null) {
                this.armor.getLookControl().setLookAt(target, 30.0F, 30.0F);
                if (this.cooldown == 0 && this.inReach(target)) {
                    this.cooldown = this.armor.attackTarget(target);
                }
            }
        }

        @Nullable
        private LivingEntity supportTarget(Mob ally) {
            LivingEntity shared = ally.getTarget();
            LivingEntity current = this.armor.getTarget();
            if (!this.canSupportAgainst(ally, shared)) {
                shared = null;
            }
            if (!this.canSupportAgainst(ally, current)) {
                current = null;
            }
            if (shared != null && this.inReach(shared)) {
                return shared;
            }
            if (current != null && this.inReach(current)) {
                return current;
            }
            if (this.supportScanCooldown == 0) {
                this.supportScanCooldown = 5;
                LivingEntity nearby = this.armor
                        .level()
                        .getNearestEntity(
                                LivingEntity.class,
                                SUPPORT_TARGETS,
                                this.armor,
                                this.armor.getX(),
                                this.armor.getY(),
                                this.armor.getZ(),
                                this.armor.getBoundingBox().inflate(ALLY_KEEP_DISTANCE));
                if (nearby != null && this.inReach(nearby)) {
                    return nearby;
                }
                if (current == null && this.canSupportAgainst(ally, nearby)) {
                    current = nearby;
                }
            }
            return shared != null ? shared : current;
        }

        private boolean canSupportAgainst(Mob ally, @Nullable LivingEntity target) {
            return target != null
                    && target != ally
                    && this.armor.canAttack(target)
                    && (ally.distanceTo(target) <= ALLY_KEEP_DISTANCE + MELEE_REACH || this.inReach(target));
        }

        private boolean inReach(LivingEntity target) {
            return this.armor.canAttackFrom(this.armor.distanceTo(target)) && this.armor.hasLineOfSight(target);
        }

        private void endRetreat() {
            if (this.fleeing) {
                this.fleeing = false;
                this.fleeFrom = null;
                this.pathCooldown = 0;
                this.armor.getNavigation().stop();
                this.armor.setSprintCharging(false);
            }
        }

        /** 保留交战对象和最近的攻击者。失去威胁后继续移动，沿途搜索同伴。 */
        private void flee() {
            this.preparationTicks = 0;
            LivingEntity target = this.armor.getTarget();
            if (target != null) {
                this.armor.setTarget(null);
            }
            LivingEntity attacker = this.armor.getLastHurtByMob();
            LivingEntity threat = this.isThreat(attacker) ? attacker : target;
            if (!this.isThreat(threat)) {
                threat = this.isThreat(this.fleeFrom) ? this.fleeFrom : null;
            }
            if (threat == null && (!this.fleeing || this.pathCooldown == 0)) {
                threat = this.armor
                        .level()
                        .getNearestEntity(
                                LivingEntity.class,
                                NEARBY_THREATS,
                                this.armor,
                                this.armor.getX(),
                                this.armor.getY(),
                                this.armor.getZ(),
                                this.armor.getBoundingBox().inflate(FLEE_SEARCH_RADIUS));
            }
            if (!this.fleeing || (threat != null && threat != this.fleeFrom)) {
                this.fleeing = true;
                this.armor.getNavigation().stop();
                this.pathCooldown = 0;
            }
            this.fleeFrom = threat;
            if (this.pathCooldown == 0 && (this.armor.onGround() || this.armor.isInLiquid())) {
                this.pathCooldown = PATH_RECALC;
                if (this.armor.getNavigation().isDone()
                        || !this.leadsAway(this.armor.getNavigation().getPath())) {
                    this.planRetreat();
                }
            }
            this.armor.setSprintCharging(!this.armor.getNavigation().isDone());
        }

        private boolean isThreat(@Nullable LivingEntity entity) {
            return entity != null
                    && entity.level() == this.armor.level()
                    && this.armor.canAttack(entity)
                    && this.armor.distanceToSqr(entity)
                            <= Mth.square(this.armor.getAttributeValue(Attributes.FOLLOW_RANGE));
        }

        /** 先尝试直线远离威胁，再将其余方向交给一次多终点寻路。 */
        private void planRetreat() {
            Vec3 origin = this.armor.position();
            Vec3 away = this.fleeFrom == null ? Vec3.ZERO : origin.subtract(this.fleeFrom.position());
            double heading = away.horizontalDistanceSqr() < 1.0E-4D
                    ? this.armor.getRandom().nextDouble() * Math.PI * 2.0D
                    : Math.atan2(away.z, away.x);
            Set<BlockPos> destinations = new HashSet<>();
            for (int i = 0; i < 8; i++) {
                double angle = heading + i * Math.PI / 4.0D;
                Vec3 point = origin.add(Math.cos(angle) * FLEE_DISTANCE, 0.0D, Math.sin(angle) * FLEE_DISTANCE);
                if (this.fleeFrom != null
                        && this.fleeFrom.distanceToSqr(point) <= this.fleeFrom.distanceToSqr(origin)) {
                    continue;
                }
                BlockPos destination = BlockPos.containing(point);
                if (i == 0) {
                    Path direct = this.armor.getNavigation().createPath(destination, 1);
                    if (direct != null
                            && direct.canReach()
                            && this.leadsAway(direct)
                            && this.armor.getNavigation().moveTo(direct, RALLY_SPEED)) {
                        return;
                    }
                }
                destinations.add(destination);
            }
            Path path = this.armor.getNavigation().createPath(destinations, 1);
            if (this.leadsAway(path)) {
                this.armor.getNavigation().moveTo(path, RALLY_SPEED);
            } else {
                this.armor.getNavigation().stop();
            }
        }

        /** 局部路径也可以使用，但必须产生位移并增大与威胁的距离。 */
        private boolean leadsAway(@Nullable Path path) {
            if (path == null || path.isDone() || path.getNodeCount() < 2) {
                return false;
            }
            Vec3 end = path.getEntityPosAtNode(this.armor, path.getNodeCount() - 1);
            return this.armor.distanceToSqr(end) > 1.0D
                    && (this.fleeFrom == null
                            || this.fleeFrom.distanceToSqr(end) > this.armor.distanceToSqr(this.fleeFrom));
        }
    }
}
