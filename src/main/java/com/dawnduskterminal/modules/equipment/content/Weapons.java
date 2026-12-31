package com.dawnduskterminal.modules.equipment.content;

import static com.dawnduskterminal.modules.equipment.registry.EquipmentRegistry.ITEMS;
import static com.dawnduskterminal.modules.equipment.registry.EquipmentRegistry.register;

import com.dawnduskterminal.modules.equipment.entity.FeatherFanProjectile;
import com.dawnduskterminal.modules.equipment.entity.FruitKind;
import com.dawnduskterminal.modules.equipment.entity.FruitProjectileEntity;
import com.dawnduskterminal.modules.equipment.entity.NightMothEntity;
import com.dawnduskterminal.modules.equipment.item.DeadMansFeatherFanItem;
import com.dawnduskterminal.modules.equipment.item.FireworkMachineBowItem;
import com.dawnduskterminal.modules.equipment.item.FruitGunItem;
import com.dawnduskterminal.modules.equipment.item.GreatHornItem;
import com.dawnduskterminal.modules.equipment.item.NightMothItem;
import com.dawnduskterminal.modules.equipment.item.PrismStaffItem;
import com.dawnduskterminal.modules.equipment.item.TearsOfBloodItem;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import twilightforest.dispenser.CrumbleDispenseBehavior;

/**
 * 本类注册装备模块的独立武器与手持物品。
 */
public final class Weapons {

    /**
     * 棱镜权杖：右键一条瞬时射线，打中之后再分叉，见 {@link PrismStaffItem}
     *
     * <p>没有近战属性：它的 8 点伤害是射线打的，不是挥出去的那一下
     */
    public static final DeferredItem<PrismStaffItem> PRISM_STAFF = ITEMS.register(
            "prism_staff", () -> new PrismStaffItem(new Item.Properties().durability(PrismStaffItem.DURABILITY)));

    /**
     * 火箭机弩：按住右键每 0.5 秒消耗一枚烟花火箭、打出一发随机烟花火箭，见 {@link FireworkMachineBowItem}
     *
     * <p>耐久 465，与原版弩相同；每发扣 3 点，也就是原版弩打烟花火箭的 {@code getDurabilityUse}。
     * 有耐久就同时满足原版 {@code Item#isEnchantable} 的两条（不可堆叠、带最大耐久），不用再另开判据
     */
    public static final DeferredItem<FireworkMachineBowItem> FIREWORK_MACHINEBOW = ITEMS.register(
            "firework_machinebow",
            () -> new FireworkMachineBowItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(FireworkMachineBowItem.DURABILITY)
                    .rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<TearsOfBloodItem> TEARS_OF_BLOOD =
            ITEMS.register("tears_of_blood", () -> new TearsOfBloodItem(new Item.Properties().durability(200)));

    public static final DeferredItem<NightMothItem> NIGHT_MOTH = ITEMS.register(
            "night_moth",
            () -> new NightMothItem(new Item.Properties().durability(256).rarity(Rarity.RARE)));

    public static final DeferredItem<DeadMansFeatherFanItem> DEAD_MANS_FEATHER_FAN = ITEMS.register(
            "dead_mans_feather_fan",
            () -> new DeadMansFeatherFanItem(
                    new Item.Properties().durability(1024).rarity(Rarity.RARE)));

    public static final DeferredItem<GreatHornItem> GREAT_HORN = ITEMS.register(
            "great_horn",
            () -> new GreatHornItem(new Item.Properties().durability(1024).rarity(Rarity.RARE)));

    public static final DeferredHolder<EntityType<?>, EntityType<NightMothEntity>> NIGHT_MOTH_ENTITY = register(
            "night_moth",
            EntityType.Builder.<NightMothEntity>of(NightMothEntity::new, MobCategory.MISC)
                    .sized(0.32F, 0.24F)
                    .clientTrackingRange(6)
                    .updateInterval(1)
                    .noSave());

    public static final DeferredHolder<EntityType<?>, EntityType<FeatherFanProjectile>> FEATHER_FAN_PROJECTILE =
            register(
                    "feather_fan_projectile",
                    EntityType.Builder.<FeatherFanProjectile>of(FeatherFanProjectile::new, MobCategory.MISC)
                            .sized(0.25F, 0.25F)
                            .clientTrackingRange(6)
                            .updateInterval(2));

    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(NIGHT_MOTH_ENTITY.get(), NightMothEntity.createAttributes().build());
    }

    public static void registerDispenserBehaviors() {
        DispenserBlock.registerBehavior(DEAD_MANS_FEATHER_FAN.get(), new DeadMansFeatherFanItem.DispenserBehavior());
        DispenserBlock.registerBehavior(GREAT_HORN.get(), new CrumbleDispenseBehavior());
    }

    /**
     * 西瓜炮：右键消耗一个西瓜，射出一格大的西瓜炮弹，见 {@link FruitGunItem}
     *
     * <p>耐久 256，每发扣 1 点；2 秒冷却由物品自己的 {@code use} 上。{@code durability} 同时把
     * 堆叠上限设成 1，所以不必再写 {@code stacksTo}
     */
    public static final DeferredItem<FruitGunItem> MELONGUN = ITEMS.register(
            "melongun",
            () -> new FruitGunItem(FruitKind.MELON, new Item.Properties().durability(FruitGunItem.DURABILITY)));

    /** 南瓜炮：与西瓜炮同一套发射逻辑，弹药换成南瓜，见 {@link FruitGunItem} */
    public static final DeferredItem<FruitGunItem> PUMPKINGUN = ITEMS.register(
            "pumpkingun",
            () -> new FruitGunItem(FruitKind.PUMPKIN, new Item.Properties().durability(FruitGunItem.DURABILITY)));

    /**
     * 西瓜炮的炮弹
     *
     * <p>碰撞箱 1.0 见方，与一格果实的外观一致；updateInterval 1 让快速平飞的炮弹不出现折线。
     * 种类由工厂带进构造，客户端渲染器据实体类型直接取方块，不必另同步一个字段
     */
    public static final DeferredHolder<EntityType<?>, EntityType<FruitProjectileEntity>> MELON_PROJECTILE =
            fruitProjectile(FruitKind.MELON);

    /** 南瓜炮的炮弹，尺寸与跟踪参数同 {@link #MELON_PROJECTILE} */
    public static final DeferredHolder<EntityType<?>, EntityType<FruitProjectileEntity>> PUMPKIN_PROJECTILE =
            fruitProjectile(FruitKind.PUMPKIN);

    /**
     * 一种果实炮弹一个实体类型：注册名取 {@code <果实>_projectile}，种类由工厂带进构造。
     * 这样实体与物品、渲染器三处都只认 {@link FruitKind}，不必各写一份字符串
     */
    private static DeferredHolder<EntityType<?>, EntityType<FruitProjectileEntity>> fruitProjectile(FruitKind kind) {
        String name = kind.id() + "_projectile";
        return register(
                name,
                EntityType.Builder.<FruitProjectileEntity>of(
                                (type, level) -> new FruitProjectileEntity(type, level, kind), MobCategory.MISC)
                        .sized(1.0F, 1.0F)
                        .clientTrackingRange(4)
                        .updateInterval(1));
    }
    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Weapons() {}
}
