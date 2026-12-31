package com.dawnduskterminal.modules.creature.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.ghast.content.Ghasbigail;
import com.dawnduskterminal.modules.creature.ghast.content.Ghaslime;
import com.dawnduskterminal.modules.creature.ghast.content.GhastElite;
import com.dawnduskterminal.modules.creature.ghast.content.GhastFruity;
import com.dawnduskterminal.modules.creature.ghast.content.Ghayelliupiter;
import com.dawnduskterminal.modules.creature.ghast.content.TestGhast592;
import com.dawnduskterminal.modules.creature.ghast.content.TowerGhast;
import com.dawnduskterminal.modules.creature.goblinknight.content.GoblinKnight;
import com.dawnduskterminal.modules.creature.livingarmor.content.LivingArmor;
import com.dawnduskterminal.modules.creature.mosquito.content.Mosquito;
import com.dawnduskterminal.modules.creature.ranger.content.ForestRanger;
import com.dawnduskterminal.modules.creature.surface.StringSpawnEggItem;
import com.dawnduskterminal.modules.creature.surface.content.AnomalySurface;
import com.dawnduskterminal.modules.creature.surface.content.Sandman;
import com.dawnduskterminal.modules.creature.surface.content.Strings;
import com.dawnduskterminal.modules.creature.surface.content.SurfaceAnomaly;
import com.dawnduskterminal.modules.creature.virtualimage.content.VirtualImage;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 生物模块的注册表：实体类型与刷怪蛋两张表
 *
 * <p>{@code DeferredRegister} 的条目在字段初始化时收集，所以每个内容类都必须被调用一次
 * {@code touch()} 才会注册。{@link #register(IEventBus)} 先逐个触达内容类，再逐张表注册
 *
 * <p>条目、属性与刷怪位置都写在各自的内容类里；这里只负责按固定顺序依次调用它们，
 * 因为属性和刷怪位置走的是事件而不是注册表
 */
public final class CreatureRegistry {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, DawnDuskTerminal.MOD_ID);

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DawnDuskTerminal.MOD_ID);

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, DawnDuskTerminal.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DawnDuskTerminal.MOD_ID);

    /** 刷怪蛋的注册名一律取「实体类型的 id 加该后缀」 */
    private static final String SPAWN_EGG_SUFFIX = "_spawn_egg";

    /**
     * 实体类型的登记入口。{@link EntityType.Builder#build(String)} 要的 id 与注册名是同一个，
     * 两者都由本方法的 {@code name} 传下去，调用点因此只写一次名字
     */
    public static <T extends Entity> DeferredHolder<EntityType<?>, EntityType<T>> entity(
            String name, EntityType.Builder<T> builder) {
        return ENTITIES.register(name, () -> builder.build(name));
    }

    /**
     * 一枚刷怪蛋：注册名由实体类型的 id 推出来，调用点因此只写一次名字
     *
     * <p>走 {@link DeferredSpawnEggItem}：原版 {@code SpawnEggItem} 的构造器要一个现成的
     * {@code EntityType}，而物品注册跑在实体类型之前；这个子类收的是 {@code Supplier}，
     * 第一次真正取值（放生、刷怪箱、创造栏取色）时注册表已经就绪，同时它自己把发射器行为与
     * 两层染色的注册也接上了，不用另写客户端代码
     */
    public static DeferredItem<DeferredSpawnEggItem> spawnEgg(
            DeferredHolder<EntityType<?>, ? extends EntityType<? extends Mob>> type, int background, int foreground) {
        return ITEMS.register(
                name(type), () -> new DeferredSpawnEggItem(type, background, foreground, new Item.Properties()));
    }

    /** 「弦」的刷怪蛋：多一条只能放在不稳定液体边上的限制，见 {@link StringSpawnEggItem} */
    public static DeferredItem<StringSpawnEggItem> stringSpawnEgg(
            DeferredHolder<EntityType<?>, ? extends EntityType<? extends Mob>> type, int background, int foreground) {
        return ITEMS.register(
                name(type), () -> new StringSpawnEggItem(type, background, foreground, new Item.Properties()));
    }

    private static String name(DeferredHolder<EntityType<?>, ? extends EntityType<? extends Mob>> type) {
        return type.getId().getPath() + SPAWN_EGG_SUFFIX;
    }

    public static void register(IEventBus bus) {
        ForestRanger.touch();
        TowerGhast.touch();
        TestGhast592.touch();
        Strings.touch();
        GhastFruity.touch();
        Ghaslime.touch();
        GhastElite.touch();
        Ghayelliupiter.touch();
        Ghasbigail.touch();
        LivingArmor.touch();
        GoblinKnight.touch();
        Sandman.touch();
        Mosquito.touch();
        VirtualImage.touch();
        SurfaceAnomaly.touch();
        AnomalySurface.touch();
        ENTITIES.register(bus);
        MENUS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        // 属性与刷怪位置也注册在 mod 总线上，但走的是专门的事件而不是注册表：
        // EntityAttributeCreationEvent 触发时 EntityType 已经挂好，正好是它们需要的时机
        bus.addListener(CreatureRegistry::onEntityAttributeCreation);
        bus.addListener(CreatureRegistry::onRegisterSpawnPlacements);
    }

    private static void onEntityAttributeCreation(EntityAttributeCreationEvent event) {
        ForestRanger.attributes(event);
        TowerGhast.attributes(event);
        TestGhast592.attributes(event);
        Strings.attributes(event);
        GhastFruity.attributes(event);
        Ghaslime.attributes(event);
        GhastElite.attributes(event);
        Ghayelliupiter.attributes(event);
        Ghasbigail.attributes(event);
        LivingArmor.attributes(event);
        GoblinKnight.attributes(event);
        Sandman.attributes(event);
        Mosquito.attributes(event);
        VirtualImage.attributes(event);
    }

    /** 只有参与自然生成的生物才登记位置与判定，船、飞轮这类没有属性也不参与刷怪的不会出现在这里 */
    private static void onRegisterSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        ForestRanger.spawnPlacements(event);
        GhastFruity.spawnPlacements(event);
        Ghaslime.spawnPlacements(event);
        GhastElite.spawnPlacements(event);
        Ghayelliupiter.spawnPlacements(event);
        LivingArmor.spawnPlacements(event);
        Sandman.spawnPlacements(event);
        Mosquito.spawnPlacements(event);
        VirtualImage.spawnPlacements(event);
    }

    private CreatureRegistry() {}
}
