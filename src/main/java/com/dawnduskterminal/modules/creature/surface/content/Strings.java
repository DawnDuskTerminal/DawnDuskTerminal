package com.dawnduskterminal.modules.creature.surface.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;
import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.stringSpawnEgg;

import com.dawnduskterminal.common.ModColors;
import com.dawnduskterminal.modules.creature.surface.StringEntity;
import com.dawnduskterminal.modules.creature.surface.StringSpawnEggItem;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** 生物模块的「弦」 */
public final class Strings {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "string";

    /**
     * 「弦」。碰撞箱的基准值是小型，真正的尺寸由 {@code StringEntity#getDefaultDimensions} 按变种
     * 与随机体型偏移算；这里只要给一个能通过构造期校验的占位值。
     *
     * <p>updateInterval 2：它水平移动很快，位置包慢一点就会看到明显的折线
     */
    public static final DeferredHolder<EntityType<?>, EntityType<StringEntity>> STRING = entity(
            ID,
            EntityType.Builder.of(StringEntity::new, MobCategory.CREATURE)
                    .sized(1.8F, 1.8F)
                    .eyeHeight(0.9F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .updateInterval(2));

    /** 弦的刷怪蛋：只肯放在不稳定液体边上，见 {@link StringSpawnEggItem} */
    public static final DeferredItem<StringSpawnEggItem> SPAWN_EGG =
            stringSpawnEgg(STRING, ModColors.PORTAL_PURPLE, 0xE6D5F5);

    /** 属性表：位置由 {@link com.dawnduskterminal.modules.creature.registry.CreatureRegistry} 按固定顺序调度 */
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(STRING.get(), StringEntity.createAttributes().build());
    }

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Strings() {}
}
