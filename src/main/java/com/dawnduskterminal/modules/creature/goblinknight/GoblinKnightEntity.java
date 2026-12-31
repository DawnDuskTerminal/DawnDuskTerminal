package com.dawnduskterminal.modules.creature.goblinknight;

import com.dawnduskterminal.modules.creature.livingarmor.LivingArmorEntity;
import com.dawnduskterminal.modules.creature.livingarmor.LivingArmorLoadout;
import com.dawnduskterminal.modules.equipment.content.PhantomShield;
import com.dawnduskterminal.modules.ysm.GoblinKnightYsm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import com.dawnduskterminal.modules.ysm.YsmPackUser;
import com.dawnduskterminal.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import twilightforest.init.TFItems;

public final class GoblinKnightEntity extends LivingArmorEntity implements YsmPackUser {
    private static final EntityDataAccessor<Byte> APPEARANCE =
            SynchedEntityData.defineId(GoblinKnightEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<CompoundTag> YSM =
            SynchedEntityData.defineId(GoblinKnightEntity.class, EntityDataSerializers.COMPOUND_TAG);

    /** 外观与护甲分支一并选定。更换或损坏装备不改变已经保存的外观。 */
    public enum Appearance {
        SILVER(false),
        SILVER_WOODSTOCK(false),
        PHANTOM(true),
        OLIVE_THISTLE(true);

        private static final Appearance[] ALL = values();
        private final boolean phantom;

        Appearance(boolean phantom) {
            this.phantom = phantom;
        }

        static Appearance fromId(int id) {
            return id >= 0 && id < ALL.length ? ALL[id] : SILVER;
        }
    }

    public GoblinKnightEntity(EntityType<? extends GoblinKnightEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return LivingArmorEntity.createAttributes()
                .add(Attributes.MAX_HEALTH, 60.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.75D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(APPEARANCE, (byte) 0);
        builder.define(YSM, new CompoundTag());
    }

    public Appearance getAppearance() {
        return Appearance.fromId(entityData.get(APPEARANCE));
    }

    @Override
    public EntityDataAccessor<CompoundTag> ysmData() {
        return YSM;
    }

    @Override
    public YsmModel defaultYsmModel() {
        return GoblinKnightYsm.appearance(getAppearance().ordinal());
    }

    @Override
    protected void equipOnSpawn() {
        Appearance appearance = Appearance.ALL[random.nextInt(Appearance.ALL.length)];
        entityData.set(APPEARANCE, (byte) appearance.ordinal());
        boolean phantom = appearance.phantom;
        equip(EquipmentSlot.HEAD, phantom ? TFItems.PHANTOM_HELMET.get() : TFItems.KNIGHTMETAL_HELMET.get());
        equip(EquipmentSlot.CHEST, phantom ? TFItems.PHANTOM_CHESTPLATE.get() : TFItems.KNIGHTMETAL_CHESTPLATE.get());
        equip(EquipmentSlot.LEGS, TFItems.KNIGHTMETAL_LEGGINGS.get());
        equip(EquipmentSlot.FEET, TFItems.KNIGHTMETAL_BOOTS.get());
        equip(EquipmentSlot.MAINHAND, LivingArmorLoadout.Kit.KNIGHT.weapon(random));
        if (random.nextBoolean()) {
            equip(EquipmentSlot.OFFHAND, phantom ? PhantomShield.ITEM.get() : TFItems.KNIGHTMETAL_SHIELD.get());
        } else {
            setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
    }

    private void equip(EquipmentSlot slot, Item item) {
        setItemSlot(slot, LivingArmorLoadout.enchanted(level(), random, item));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Appearance", entityData.get(APPEARANCE));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(
                APPEARANCE, (byte) Appearance.fromId(tag.getByte("Appearance")).ordinal());
    }

    // 各条语音已分别调音，播放时保留录音的音高与时长。
    @Override
    public float getVoicePitch() {
        return 1.0F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundRegistry.GOBLIN_KNIGHT_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundRegistry.GOBLIN_KNIGHT_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundRegistry.GOBLIN_KNIGHT_DEATH.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        var sound = state.getSoundType(level(), pos, this);
        playSound(sound.getStepSound(), sound.getVolume() * 0.15F, sound.getPitch());
    }
}
