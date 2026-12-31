package com.dawnduskterminal.modules.creature.ranger;

import com.dawnduskterminal.advancement.ChronoAdvancements;
import com.dawnduskterminal.modules.creature.entity.CylinderTargetGoal;
import com.dawnduskterminal.modules.creature.entity.FriendlyFaction;
import com.dawnduskterminal.modules.ysm.ForestRangerYsm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import com.dawnduskterminal.modules.ysm.YsmPackUser;
import com.dawnduskterminal.world.LocalSpawnLimit;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import org.jetbrains.annotations.Nullable;
import twilightforest.init.TFArmorMaterials;
import twilightforest.init.TFItems;
import twilightforest.item.SeekerBowItem;
import twilightforest.util.TFToolMaterials;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class ForestRangerEntity extends Monster implements Merchant, OwnableEntity, YsmPackUser {
    private static final EntityDataAccessor<CompoundTag> DATA_YSM =
            SynchedEntityData.defineId(ForestRangerEntity.class, EntityDataSerializers.COMPOUND_TAG);
    final SimpleContainer backpack = new SimpleContainer(35);
    private boolean inCombat;
    final RangerContract contract = new RangerContract();

    @Nullable
    // 在更换顾客或刷新报价前复用同一组交易实例，以便成交时按实例识别雇用服务与原交易。
    private MerchantOffers quote;

    private static final long RESTOCK_INTERVAL = 12000L;

    @Nullable
    private Player customer;

    @Nullable
    private MerchantOffers offers;

    // 补货基准只按完整周期推进，实体重新加载时不足一个周期的余量仍计入下次补货。
    private long lastRestock;
    public static final int ATTACK_RANGE = 100;
    private static final int HIRED_ENEMY_RANGE = 16;
    public static final int NATURAL_CAP = 12;
    private static final int HOME_RADIUS = 12;
    public static final String TREEHOUSE_TAG = "DdtTreehouse";
    private static final double MIN_AIM_DOT = Math.cos(Math.toRadians(10.0));
    /** 沿攀爬方块上行时每刻的抬升速度，与原版贴梯子时的抬升一致 */
    private static final double CLIMB_UP_SPEED = 0.2D;

    /**
     * 外观：几何、贴图与动画各成一套
     *
     * <p>外观只在出生时随机定格一次，序号写进同步数据与存档，只在末尾追加。
     * 变体的动画文件只覆盖各自修改的片段，其余片段沿用基础外观的动画。
     */
    public enum Appearance {
        FOREST_RANGER,
        FOREST_RANGER_2,
        FOREST_RANGER_3;

        /** {@link #values()} 的缓存，避免每次读取外观时复制一次数组 */
        private static final Appearance[] VALUES = values();

        /** 由同步数据或存档中的数值取得外观，越界时按基础外观处理 */
        public static Appearance of(int ordinal) {
            return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : FOREST_RANGER;
        }

        /** 出生时随机挑一个外观 */
        public static Appearance random(RandomSource random) {
            return VALUES[random.nextInt(VALUES.length)];
        }
    }

    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(ForestRangerEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Byte> DATA_APPEARANCE =
            SynchedEntityData.defineId(ForestRangerEntity.class, EntityDataSerializers.BYTE);

    @Nullable
    private BlockPos treehouse;

    @Nullable
    private UUID chestIntruder;

    public ForestRangerEntity(EntityType<? extends ForestRangerEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_YSM, new CompoundTag());
        builder.define(DATA_OWNER, Optional.empty());
        builder.define(DATA_APPEARANCE, (byte) Appearance.FOREST_RANGER.ordinal());
    }

    @Override
    public EntityDataAccessor<CompoundTag> ysmData() {
        return DATA_YSM;
    }

    @Override
    public YsmModel defaultYsmModel() {
        return ForestRangerYsm.appearance(getAppearance().ordinal());
    }

    /** 当前外观；客户端读到的是服务端同步下来的值 */
    public Appearance getAppearance() {
        return Appearance.of(this.entityData.get(DATA_APPEARANCE));
    }

    public void setAppearance(Appearance appearance) {
        this.entityData.set(DATA_APPEARANCE, (byte) appearance.ordinal());
        if (!this.level().isClientSide()) {
            if (appearance != Appearance.FOREST_RANGER_3) {
                this.clearRestriction();
            } else if (!this.hasRestriction()) {
                this.restrictTo(this.blockPosition(), HOME_RADIUS);
            }
        }
    }

    @Nullable
    public BlockPos getTreehouse() {
        return this.treehouse;
    }

    public void assignTreehouse(BlockPos anchor, Appearance appearance) {
        this.treehouse = anchor.immutable();
        this.setAppearance(appearance);
    }

    public void alertToChestIntruder(Player player) {
        if (this.treehouse != null && this.getAppearance() == Appearance.FOREST_RANGER_3) {
            this.chestIntruder = player.getUUID();
        }
    }

    private boolean isChestIntruder(LivingEntity target) {
        return this.getAppearance() == Appearance.FOREST_RANGER_3
                && target.getUUID().equals(this.chestIntruder);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new ClimbNavigation(this, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.FOLLOW_RANGE, ATTACK_RANGE)
                .add(Attributes.MOVEMENT_SPEED, 0.25);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new TradingGoal());
        this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MoveTowardsRestrictionGoal(this, 1.0));
        this.goalSelector.addGoal(3, new BowAttackGoal());
        this.goalSelector.addGoal(4, new RangerFollowGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                return ForestRangerEntity.this.isWithinRestriction() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return ForestRangerEntity.this.isWithinRestriction() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(0, new ChestIntruderGoal());
        this.targetSelector.addGoal(0, new RangerDefenseGoal(this));
        this.targetSelector.addGoal(
                2,
                new CylinderTargetGoal<>(
                        this,
                        LivingEntity.class,
                        10,
                        true,
                        candidate -> hired()
                                && candidate instanceof Enemy
                                && distanceToSqr(candidate) <= HIRED_ENEMY_RANGE * HIRED_ENEMY_RANGE,
                        HIRED_ENEMY_RANGE));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // 100 格索敌不限定高度差：按圆柱判定，见 CylinderTargetGoal
        this.targetSelector.addGoal(2, new CylinderTargetGoal<>(this, Player.class, true, null));
        // 铁傀儡一类的友善阵营原本可以单方面开打，这里补上还手的另一半，见 FriendlyFaction
        FriendlyFaction.addCylinderTargetGoal(this, 3);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (!super.canAttack(target)) {
            return false;
        }
        if (hired()) {
            if (target instanceof ForestRangerEntity || FriendlyFaction.isMember(target)) return false;
            if (target instanceof Player player) {
                return !contract.owns(player) && (target == getLastHurtByMob() || defendsOwner(target));
            }
            if (sharesOwner(target)
                    || target instanceof OwnableEntity pet
                            && pet.getOwner() instanceof Player owner
                            && contract.owns(owner)) return false;
            return !hasSteeleafEquipment(target) || target == getLastHurtByMob() || defendsOwner(target);
        }
        if (target == this.getLastHurtByMob() || this.isChestIntruder(target)) {
            return true;
        }
        return !(this.treehouse != null
                        && this.getAppearance() == Appearance.FOREST_RANGER_3
                        && target instanceof Player)
                && !hasSteeleafEquipment(target);
    }

    private boolean defendsOwner(LivingEntity target) {
        if (target.level() != level()) return false;
        Player owner = contract.employer(this);
        return owner != null && (target == owner.getLastHurtByMob() || target == owner.getLastHurtMob());
    }

    private static boolean hasSteeleafEquipment(LivingEntity target) {
        for (ItemStack stack : target.getArmorSlots()) {
            if (stack.getItem() instanceof ArmorItem armor
                    && armor.getMaterial().is(TFArmorMaterials.STEELEAF.getKey())) {
                return true;
            }
        }
        return isSteeleafTool(target.getMainHandItem()) || isSteeleafTool(target.getOffhandItem());
    }

    private static boolean isSteeleafTool(ItemStack stack) {
        return stack.getItem() instanceof TieredItem tool && tool.getTier() == TFToolMaterials.STEELEAF;
    }

    boolean canTradeWith(Player player) {
        return getOwnerUUID() == null
                && this.getAppearance() != Appearance.FOREST_RANGER_3
                && this.isAlive()
                && player.isAlive()
                && !player.isSpectator()
                && this.level() == player.level()
                && this.distanceToSqr(player) <= 16
                && this.getTarget() == null
                && this.hurtTime == 0
                && player != this.getLastHurtByMob()
                && (player.isCreative() || contract.owns(player) || hasSteeleafEquipment(player));
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (canOpenPack(player)) {
            if (!isClientSide()) {
                player.openMenu(new SimpleMenuProvider(
                        (id, inventory, owner) -> new RangerInventoryMenu(id, inventory, this), getDisplayName()));
            }
            return InteractionResult.sidedSuccess(isClientSide());
        }
        if (this.customer != null || !this.canTradeWith(player)) {
            return super.mobInteract(player, hand);
        }
        if (!this.isClientSide()) {
            this.setTradingPlayer(player);
            var opened = player.openMenu(new SimpleMenuProvider(
                    (id, inventory, trader) -> new RangerMenu(id, inventory, this), getDisplayName()));
            if (opened.isPresent()) {
                refreshQuote();
            } else {
                this.setTradingPlayer(null);
            }
        }
        return InteractionResult.sidedSuccess(this.isClientSide());
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        this.customer = player;
        this.quote = null;
    }

    @Override
    @Nullable
    public Player getTradingPlayer() {
        return this.customer;
    }

    @Override
    public MerchantOffers getOffers() {
        if (contract.permanent()) return new MerchantOffers();
        if (this.offers == null) {
            this.offers = ForestRangerTrades.create(this);
            RangerContract.sort(this.offers);
            this.lastRestock = this.level().getGameTime();
        }
        if (customer == null) return offers;
        if (quote == null) quote = contract.quote(customer, offers);
        return quote;
    }

    private void restock() {
        long elapsed = this.level().getGameTime() - this.lastRestock;
        if (this.offers == null || elapsed < RESTOCK_INTERVAL) {
            return;
        }
        this.lastRestock += elapsed / RESTOCK_INTERVAL * RESTOCK_INTERVAL;
        this.offers.forEach(MerchantOffer::resetUses);
        refreshQuote();
    }

    void refreshQuote() {
        this.quote = null;
        if (this.customer instanceof ServerPlayer player && player.containerMenu instanceof MerchantMenu menu) {
            player.sendMerchantOffers(menu.containerId, getOffers(), 0, 0, false, true);
            menu.slotsChanged(player.getInventory());
        }
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        this.offers = offers;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        contract.recordSale(offer);
        if (customer instanceof ServerPlayer player) {
            ChronoAdvancements.award(player, "trade");
        }
        // 浆果拼盘不能堆叠，结果槽交付一份，其他三份逐件交付。
        if (customer != null && offer.getResult().is(TFItems.BERRY_MEDLEY.get())) {
            for (int i = 1; i < 4; i++) {
                customer.getInventory().placeItemBackInInventory(new ItemStack(TFItems.BERRY_MEDLEY.get()));
            }
        }
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {}

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {}

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public boolean canRestock() {
        return true;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.VILLAGER_YES;
    }

    @Override
    public boolean isClientSide() {
        return this.level().isClientSide();
    }

    private final class TradingGoal extends Goal {
        private TradingGoal() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return customer != null;
        }

        @Override
        public void start() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            if (customer != null) {
                getLookControl().setLookAt(customer, 30, 30);
            }
        }
    }

    private void closeTrade() {
        if (this.customer != null && this.customer.containerMenu instanceof MerchantMenu) {
            this.customer.closeContainer();
        }
        this.customer = null;
    }

    @Override
    public void die(DamageSource source) {
        this.closeTrade();
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason) {
        this.closeTrade();
        super.remove(reason);
    }

    public static boolean checkForestRangerSpawnRules(
            EntityType<ForestRangerEntity> type,
            ServerLevelAccessor level,
            MobSpawnType reason,
            BlockPos pos,
            RandomSource random) {
        return checkMobSpawnRules(type, level, reason, pos, random)
                && (reason != MobSpawnType.NATURAL
                        || LocalSpawnLimit.hasRoom(
                                level.getLevel(), pos, ForestRangerEntity.class, NATURAL_CAP, ranger -> true));
    }

    @Override
    public SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level,
            DifficultyInstance difficulty,
            MobSpawnType reason,
            @Nullable SpawnGroupData groupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
        this.getAttribute(Attributes.FOLLOW_RANGE).removeModifier(RANDOM_SPAWN_BONUS_ID);
        this.setLeftHanded(false);
        Appearance appearance = this.treehouse == null ? Appearance.random(this.random) : this.getAppearance();
        this.setAppearance(appearance);
        if (this.getMainHandItem().isEmpty()) {
            ItemStack bow =
                    this.enchantSpawnEquipment(level, new ItemStack(TFItems.SEEKER_BOW.get()), Enchantments.POWER);
            this.setItemSlot(EquipmentSlot.MAINHAND, bow);
        }
        int armorCount = switch (appearance) {
            case FOREST_RANGER -> 0;
            case FOREST_RANGER_2 -> this.random.nextInt(5);
            case FOREST_RANGER_3 -> 4;
        };
        if (armorCount > 0) {
            List<ArmorItem> armor = new ArrayList<>(List.of(
                    TFItems.STEELEAF_HELMET.get(),
                    TFItems.STEELEAF_CHESTPLATE.get(),
                    TFItems.STEELEAF_LEGGINGS.get(),
                    TFItems.STEELEAF_BOOTS.get()));
            Util.shuffle(armor, this.random);
            for (ArmorItem piece : armor.subList(0, armorCount)) {
                ItemStack stack = this.enchantSpawnEquipment(level, new ItemStack(piece), Enchantments.PROTECTION);
                this.setItemSlot(piece.getEquipmentSlot(), stack);
            }
        }
        return data;
    }

    private ItemStack enchantSpawnEquipment(
            ServerLevelAccessor level, ItemStack stack, ResourceKey<Enchantment> fallback) {
        var enchantments = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        ItemStack enchanted = EnchantmentHelper.enchantItem(
                this.random,
                stack,
                5 + this.random.nextInt(21),
                level.registryAccess(),
                enchantments.getTag(EnchantmentTags.IN_ENCHANTING_TABLE));
        if (!enchanted.isEnchanted()) {
            enchanted.enchant(enchantments.getHolderOrThrow(fallback), 1);
        }
        return enchanted;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        contract.save(tag);
        if (contract.permanent()) {
            tag.put(
                    "RangerPack",
                    ContainerHelper.saveAllItems(new CompoundTag(), backpack.getItems(), registryAccess()));
        }
        if (this.offers != null) {
            var ops = this.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            tag.put("Offers", MerchantOffers.CODEC.encodeStart(ops, this.offers).getOrThrow());
            tag.putLong("LastRestock", this.lastRestock);
        }
        tag.putByte("Appearance", (byte) this.getAppearance().ordinal());
        if (this.getAppearance() == Appearance.FOREST_RANGER_3 && this.hasRestriction()) {
            tag.putLong("HomePos", this.getRestrictCenter().asLong());
        }
        if (this.treehouse != null) {
            tag.putLong(TREEHOUSE_TAG, this.treehouse.asLong());
        }
        if (this.chestIntruder != null) {
            tag.putUUID("ChestIntruder", this.chestIntruder);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        contract.load(tag);
        contract.expire(level().getGameTime());
        applyContract();
        backpack.clearContent();
        if (contract.permanent())
            ContainerHelper.loadAllItems(tag.getCompound("RangerPack"), backpack.getItems(), registryAccess());
        quote = null;
        var ops = this.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        this.offers = tag.contains("Offers")
                ? MerchantOffers.CODEC.parse(ops, tag.get("Offers")).getOrThrow()
                : null;
        if (offers != null) {
            for (var offer : offers) {
                if (offer.getResult().is(TFItems.BERRY_MEDLEY.get())) {
                    offer.getResult().setCount(1);
                }
            }
            RangerContract.sort(offers);
        }
        this.lastRestock = tag.getLong("LastRestock");
        this.restock();
        this.treehouse = tag.contains(TREEHOUSE_TAG, Tag.TAG_LONG) ? BlockPos.of(tag.getLong(TREEHOUSE_TAG)) : null;
        this.chestIntruder = tag.hasUUID("ChestIntruder") ? tag.getUUID("ChestIntruder") : null;
        // 存档里没有这一项的是加入外观之前刷出来的实体，按基础外观处理
        this.setAppearance(Appearance.of(tag.getByte("Appearance")));
        if (this.getAppearance() == Appearance.FOREST_RANGER_3) {
            BlockPos home =
                    tag.contains("HomePos", Tag.TAG_LONG) ? BlockPos.of(tag.getLong("HomePos")) : this.blockPosition();
            this.restrictTo(home, HOME_RADIUS);
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    /**
     * 攀爬：沿寻路向上时给竖直速度
     *
     * <p>原版只在实体按着方向键、跳跃或贴着攀爬方块侧面的墙时才给抬升，怪物没有这些都靠不住的输入；
     * 这里按寻路意图接管：路径的下一格在上方就按原版的抬升速度上爬 0.2 格每刻，
     * 往下与横向交给原版，下滑速度由它夹在 0.15 格每刻。
     *
     * <p>动画由 {@code ForestRangerRenderer} 按位移方向选 {@code ladder_up}、{@code ladder_down}
     * 与 {@code ladder_stillness}：上爬时 dy 为正，下滑时 dy 为负，站住不动时 dy 为零。
     */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount % 20 == 0
                && hired()
                && !inCombat
                && getTarget() == null
                && hurtTime == 0
                && getHealth() < getMaxHealth()) {
            heal(1);
        }
        if (this.customer != null && !this.canTradeWith(this.customer)) {
            this.closeTrade();
        }
        this.restock();
        if (this.tickCount % 200 == 0 && contract.mischievous() && customer == null && getTarget() == null) {
            tryPrank();
        }
        if (!this.onClimbable() || !this.climbsUpwards()) {
            return;
        }
        Vec3 motion = this.getDeltaMovement();
        this.setDeltaMovement(motion.x, CLIMB_UP_SPEED, motion.z);
    }

    /** 寻路的下一格是否在上方 */
    private boolean climbsUpwards() {
        Path path = this.getNavigation().getPath();
        return path != null && !path.isDone() && path.getNextNodePos().getY() > this.getBlockY();
    }

    boolean canOpenPack(Player player) {
        return player.getUUID().equals(getOwnerUUID())
                && isAlive()
                && player.isAlive()
                && !player.isSpectator()
                && player.level() == level()
                && distanceToSqr(player) <= 16;
    }

    @Override
    @Nullable
    public UUID getOwnerUUID() {
        return entityData.get(DATA_OWNER).orElse(null);
    }

    public boolean sharesOwner(@Nullable Entity other) {
        UUID owner = getOwnerUUID();
        return owner != null && other instanceof OwnableEntity pet && owner.equals(pet.getOwnerUUID());
    }

    public static void onCompanionTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof ForestRangerEntity ranger
                && ranger.sharesOwner(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @Override
    public void tick() {
        if (!level().isClientSide() && contract.expire(level().getGameTime())) applyContract();
        super.tick();
    }

    void applyContract() {
        entityData.set(DATA_OWNER, Optional.ofNullable(contract.permanentOwner()));
        if (hired() || contract.hasHireHistory()) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(contract.maxHealth());
            setHealth(Math.min(getHealth(), getMaxHealth()));
        }
        setCanPickUpLoot(contract.permanent());
        if (contract.permanent()) {
            for (var slot : EquipmentSlot.values()) {
                if (slot != EquipmentSlot.BODY) setGuaranteedDrop(slot);
            }
        }
    }

    @Override
    public boolean wantsToPickUp(ItemStack stack) {
        return contract.permanent()
                && (backpack.canAddItem(stack) || getMainHandItem().isEmpty());
    }

    @Override
    protected void pickUpItem(ItemEntity item) {
        if (!contract.permanent()) return;
        var stack = item.getItem();
        var rest = backpack.addItem(stack.copy());
        if (!rest.isEmpty() && getMainHandItem().isEmpty()) {
            setItemSlot(EquipmentSlot.MAINHAND, rest);
            rest = ItemStack.EMPTY;
        }
        int taken = stack.getCount() - rest.getCount();
        if (taken <= 0) return;
        onItemPickup(item);
        take(item, taken);
        if (rest.isEmpty()) item.discard();
        else item.setItem(rest);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        for (var stack : backpack.removeAllItems()) spawnAtLocation(stack);
    }

    @Override
    public void onEnterCombat() {
        super.onEnterCombat();
        inCombat = true;
    }

    @Override
    public void onLeaveCombat() {
        super.onLeaveCombat();
        inCombat = false;
    }

    boolean hired() {
        return contract.active(level().getGameTime());
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return !contract.permanent() && super.shouldDespawnInPeaceful();
    }

    @Override
    public boolean requiresCustomPersistence() {
        return hired() || super.requiresCustomPersistence();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // 结盟前已经发射的箭和绕过标准索敌流程的仆从也不能伤害同主游侠。
        if (sharesOwner(source.getEntity())) return false;
        float before = getHealth();
        boolean damaged = super.hurt(source, amount);
        if (damaged && !level().isClientSide() && before > getHealth()) {
            closeTrade();
            if (source.getEntity() instanceof Player player && contract.owns(player)) {
                if (contract.breaksOnHit(player, before - getHealth())) {
                    applyContract();
                    setTarget(player);
                } else if (getLastHurtByMob() == player) {
                    setLastHurtByMob(null);
                }
            }
        }
        return damaged;
    }

    private void tryPrank() {
        Player owner = contract.employer(this);
        if (owner == null
                || !owner.isAlive()
                || owner.isCreative()
                || owner.isSpectator()
                || !isWithinMeleeAttackRange(owner)
                || !hasLineOfSight(owner)
                || owner.getLookAngle().dot(getBoundingBox().getCenter().subtract(owner.getEyePosition())) >= 0
                || random.nextInt(100) != 0) return;
        swing(InteractionHand.OFF_HAND);
        owner.hurt(damageSources().mobAttack(this), 2.0F);
    }

    @Override
    @Nullable
    protected SoundEvent getDeathSound() {
        return null;
    }

    private boolean canShoot(LivingEntity target) {
        return target.isAlive()
                && this.distanceToSqr(target) <= ATTACK_RANGE * ATTACK_RANGE
                && this.getSensing().hasLineOfSight(target);
    }

    @Override
    protected float tickHeadTurn(float bodyYaw, float movement) {
        if (this.level().isClientSide
                && this.isAggressive()
                && this.getUseItem().getItem() instanceof SeekerBowItem) {
            // 拉弓横移时，模型沿用服务端同步的射击朝向。
            this.setYBodyRot(this.getYRot());
            return movement;
        }
        return super.tickHeadTurn(bodyYaw, movement);
    }

    private void shoot(LivingEntity target) {
        ItemStack bow = this.getMainHandItem();
        if (!(this.level() instanceof ServerLevel level)
                || !(bow.getItem() instanceof SeekerBowItem seeker)
                || !this.canShoot(target)) {
            return;
        }
        ItemStack ammunition = PotionContents.createItemStack(Items.TIPPED_ARROW, Potions.POISON);
        AbstractArrow arrow = seeker.customArrow(new Arrow(level, this, ammunition, bow), ammunition, bow);
        ((SeekerArrowAccess) arrow).ddt$setRangerTarget(target);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        Vec3 direction = target.getBoundingBox().getCenter().subtract(arrow.position());
        arrow.shoot(direction.x, direction.y, direction.z, 3.0F, 0.0F);
        if (level.addFreshEntity(arrow)) {
            this.playSound(SoundEvents.ARROW_SHOOT, 1.0F, 1.0F / (this.random.nextFloat() * 0.4F + 0.8F));
        }
    }

    private final class ChestIntruderGoal extends Goal {
        @Nullable
        private Player intruder;

        private ChestIntruderGoal() {
            this.setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            ForestRangerEntity ranger = ForestRangerEntity.this;
            if (ranger.chestIntruder == null) {
                return false;
            }
            this.intruder = ranger.level().getPlayerByUUID(ranger.chestIntruder);
            return this.canContinueToUse();
        }

        @Override
        public boolean canContinueToUse() {
            ForestRangerEntity ranger = ForestRangerEntity.this;
            double range = ranger.getAttributeValue(Attributes.FOLLOW_RANGE);
            return this.intruder != null
                    && this.intruder.isAlive()
                    && !this.intruder.isCreative()
                    && !this.intruder.isSpectator()
                    && ranger.isChestIntruder(this.intruder)
                    && ranger.distanceToSqr(this.intruder) <= range * range;
        }

        @Override
        public void start() {
            ForestRangerEntity.this.setTarget(this.intruder);
        }

        @Override
        public void stop() {
            ForestRangerEntity ranger = ForestRangerEntity.this;
            if (ranger.getTarget() == this.intruder) {
                ranger.setTarget(null);
            }
            // 追击期间可能已有其他玩家开启箱子，结束旧目标时不得清除新的入侵记录。
            if (this.intruder != null && this.intruder.getUUID().equals(ranger.chestIntruder)) {
                ranger.chestIntruder = null;
            }
            this.intruder = null;
        }
    }

    private final class BowAttackGoal extends Goal {
        private int cooldown;
        private float strafeDirection = 0.5F;
        private int strafeTicks;

        private BowAttackGoal() {
            this.setFlags(EnumSet.of(Flag.LOOK, Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            ForestRangerEntity ranger = ForestRangerEntity.this;
            LivingEntity target = ranger.getTarget();
            return target != null
                    && target.isAlive()
                    && ranger.canAttack(target)
                    && ranger.isWithinRestriction()
                    && ranger.getMainHandItem().getItem() instanceof SeekerBowItem;
        }

        @Override
        public void start() {
            ForestRangerEntity.this.setAggressive(true);
        }

        @Override
        public void stop() {
            ForestRangerEntity.this.setAggressive(false);
            ForestRangerEntity.this.stopUsingItem();
            ForestRangerEntity.this.getNavigation().stop();
            this.cooldown = 0;
            this.strafeTicks = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            ForestRangerEntity ranger = ForestRangerEntity.this;
            LivingEntity target = ranger.getTarget();
            if (target == null || !ranger.canAttack(target) || !ranger.isWithinRestriction()) {
                ranger.stopUsingItem();
                ranger.getNavigation().stop();
                return;
            }
            ranger.getLookControl().setLookAt(target, 30.0F, 30.0F);
            this.cooldown = Math.max(0, this.cooldown - 1);
            if (!ranger.canShoot(target)) {
                ranger.stopUsingItem();
                if (ranger.tickCount % 10 == 0 && ranger.isWithinRestriction(target.blockPosition())) {
                    ranger.getNavigation().moveTo(target, 1.2);
                }
                return;
            }

            ranger.getNavigation().stop();
            ranger.lookAt(target, 30.0F, 30.0F);
            ranger.setYBodyRot(ranger.getYRot());
            double distance = ranger.distanceToSqr(target);
            if (distance < 16.0 * 16.0
                    && (!ranger.hasRestriction()
                            || ranger.getRestrictCenter().closerToCenterThan(ranger.position(), HOME_RADIUS - 2.0))) {
                if (++this.strafeTicks >= 20) {
                    this.strafeDirection = ranger.random.nextBoolean() ? 0.5F : -0.5F;
                    this.strafeTicks = 0;
                }
                ranger.getMoveControl().strafe(distance < 8.0 * 8.0 ? -0.5F : 0.0F, this.strafeDirection);
            }
            Vec3 aim = target.position().subtract(ranger.position());
            if (Vec3.directionFromRotation(0, ranger.getYRot()).dot(aim) < aim.horizontalDistance() * MIN_AIM_DOT) {
                return;
            }
            if (ranger.isUsingItem()) {
                if (ranger.getTicksUsingItem() >= BowItem.MAX_DRAW_DURATION) {
                    ranger.stopUsingItem();
                    ranger.shoot(target);
                    this.cooldown = ranger.level().getDifficulty() == Difficulty.HARD ? 20 : 40;
                }
            } else if (this.cooldown == 0) {
                ranger.startUsingItem(InteractionHand.MAIN_HAND);
            }
        }
    }
}
