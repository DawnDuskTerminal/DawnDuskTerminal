package com.dawnduskterminal.modules.creature.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;
import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.spawnEgg;

import com.dawnduskterminal.modules.creature.entity.LivingArmorEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** 生物模块的「活盔甲」 */
public final class LivingArmor {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "living_armor";

    /**
     * 「活盔甲」。碰撞箱照玩家取 0.6 x 1.8、眼高 1.62：它走起来就是一具玩家尺寸的空盔甲，
     * 本体不显示外观（见 {@code LivingArmorRenderer}），撞得到、打得着靠的都是这个箱子
     *
     * <p>不注册自然生成：作者暂时不做自然生成，现在只有刷怪蛋与 {@code /summon} 两条路能放出来，
     * 所以 {@code CreatureRegistry#onRegisterSpawnPlacements} 里也没有它
     */
    public static final DeferredHolder<EntityType<?>, EntityType<LivingArmorEntity>> LIVING_ARMOR = entity(
            ID,
            EntityType.Builder.of(LivingArmorEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.8F)
                    .eyeHeight(1.62F)
                    .clientTrackingRange(10));

    /** 活盔甲的刷怪蛋：甲片灰（{@code 0x6E7377}）与月光白（{@code 0xE8E4D8}） */
    public static final DeferredItem<DeferredSpawnEggItem> SPAWN_EGG = spawnEgg(LIVING_ARMOR, 0x6E7377, 0xE8E4D8);

    /** 属性表：位置由 {@link com.dawnduskterminal.modules.creature.registry.CreatureRegistry} 按固定顺序调度 */
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(LIVING_ARMOR.get(), LivingArmorEntity.createAttributes().build());
    }

    /**
     * 自然生成的位置与判定
     *
     * <p>活盔甲出现在暗森林群系的 {@code spawners} 里，而 NeoForge 启动时会检查
     * 「刷怪表里有、{@code SpawnPlacements} 里没有」的实体并<b>报 ERROR</b>（不注册就等于放行一切位置），
     * 所以这里给它原版敌对生物那一套（非和平、够暗、脚下方块合法、两格空）；
     * 「只站霞草 / 霞土」那一条另在 {@code DarkForestSpawns} 里按群系否决
     */
    public static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(
                LIVING_ARMOR.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private LivingArmor() {}
}
