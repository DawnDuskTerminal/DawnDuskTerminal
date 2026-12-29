package com.dawnduskterminal.modules.trophy.entity;

import com.dawnduskterminal.modules.trophy.block.ArmorStatueBlock;
import com.dawnduskterminal.modules.trophy.block.entity.ArmorStatueBlockEntity;
import com.dawnduskterminal.modules.trophy.content.ArmorStatue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;

/** 下落期间装备和朝向固定，只在客户端开始跟踪时发送一次。 */
public final class FallingArmorStatueEntity extends Entity implements IEntityWithComplexSpawn {
    private BlockState state = Blocks.AIR.defaultBlockState();
    private final NonNullList<ItemStack> items = NonNullList.withSize(ArmorStatue.SLOTS.size(), ItemStack.EMPTY);
    private int age;
    private boolean returnedToBlock;

    public FallingArmorStatueEntity(EntityType<? extends FallingArmorStatueEntity> type, Level level) {
        super(type, level);
        blocksBuilding = true;
    }

    public static void fall(ServerLevel level, ArmorStatueBlockEntity statue) {
        BlockPos pos = statue.getBlockPos();
        FallingArmorStatueEntity falling = new FallingArmorStatueEntity(ArmorStatue.FALLING.get(), level);
        falling.moveTo(Vec3.atBottomCenterOf(pos));
        falling.state = statue.getBlockState();
        for (int i = 0; i < falling.items.size(); ++i) {
            falling.items.set(i, statue.getItem(ArmorStatue.SLOTS.get(i)));
        }
        if (level.addFreshEntity(falling) && !statue.removeForFall()) {
            // 方块未能移除时，装备仍归原方块持有。
            falling.returnedToBlock = true;
            falling.discard();
        }
    }

    public BlockState blockState() {
        return state;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().expandTowards(0, 1, 0).inflate(0.5, 0, 0.5);
    }

    public ItemStack getItem(EquipmentSlot slot) {
        return items.get(ArmorStatue.SLOTS.indexOf(slot));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    @Override
    public void tick() {
        super.tick();
        if (isRemoved() || !(state.getBlock() instanceof ArmorStatueBlock)) {
            discard();
            return;
        }
        applyGravity();
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(0.98));
        if (level() instanceof ServerLevel server && !isRemoved()) {
            if (onGround()) {
                land(server, blockPosition());
            } else if (++age > 600 || getY() < server.getMinBuildHeight()) {
                discard();
            }
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        int damage = RangerFigurineEntity.anvilDamage(distance);
        if (damage > 0 && level() instanceof ServerLevel server) {
            DamageSource impact = damageSources().anvil(this);
            for (Entity victim : server.getEntities(
                    this,
                    getBoundingBox(),
                    EntitySelector.NO_CREATIVE_OR_SPECTATOR.and(EntitySelector.LIVING_ENTITY_STILL_ALIVE))) {
                victim.hurt(impact, damage);
            }
        }
        return false;
    }

    private void land(ServerLevel level, BlockPos pos) {
        if (!FallingBlock.isFree(level.getBlockState(pos.below()))
                && level.getBlockState(pos).canBeReplaced()
                && level.setBlock(pos, state, Block.UPDATE_ALL)
                && level.getBlockEntity(pos) instanceof ArmorStatueBlockEntity statue) {
            statue.restoreEquipment(this::getItem);
            returnedToBlock = true;
            if (!isSilent()) {
                level.playSound(null, pos, state.getSoundType(level, pos, this).getPlaceSound(), SoundSource.BLOCKS);
            }
        } else {
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
        }
        discard();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (isRemoved()) {
            return;
        }
        super.remove(reason);
        // 区块卸载和跨维度转移均保留落体。破碎时使用实际高度，避免将活盔甲放入下半砖。
        if (!returnedToBlock
                && reason.shouldDestroy()
                && level() instanceof ServerLevel server
                && state.getBlock() instanceof ArmorStatueBlock) {
            ArmorStatueBlock.shatter(server, position(), state, this::getItem);
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("BlockState", NbtUtils.writeBlockState(state));
        tag.putInt("Time", age);
        ContainerHelper.saveAllItems(tag, items, registryAccess());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        BlockState loaded = NbtUtils.readBlockState(
                registryAccess().lookupOrThrow(Registries.BLOCK), tag.getCompound("BlockState"));
        state = loaded.getBlock() instanceof ArmorStatueBlock ? loaded : Blocks.AIR.defaultBlockState();
        age = tag.getInt("Time");
        items.clear();
        ContainerHelper.loadAllItems(tag, items, registryAccess());
    }

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(Block.getId(state));
        for (ItemStack stack : items) {
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, stack);
        }
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buffer) {
        state = Block.stateById(buffer.readVarInt());
        for (int i = 0; i < items.size(); ++i) {
            items.set(i, ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer));
        }
    }
}
