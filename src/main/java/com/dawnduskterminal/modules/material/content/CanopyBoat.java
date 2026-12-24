package com.dawnduskterminal.modules.material.content;

import static com.dawnduskterminal.modules.material.registry.MaterialRegistry.ITEMS;
import static com.dawnduskterminal.modules.material.registry.MaterialRegistry.register;

import com.dawnduskterminal.modules.material.entity.CanopyBoatEntity;
import com.dawnduskterminal.modules.material.item.CanopyBoatItem;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 材料模块的苍穹船：物品形态与实体类型
 *
 * <p>船由五块苍穹锭合成，配方见 {@code data/dawnduskterminal/recipe/canopy_boat.json}
 */
public final class CanopyBoat {

    /** 船的注册名，物品与实体类型共用 */
    public static final String ID = "canopy_boat";

    /**
     * 苍穹船：放到水、岩浆或不稳定液体上就能划走的那条船，实体见 {@link CanopyBoatEntity}
     *
     * <p>物品本身只负责摆船（{@link CanopyBoatItem}），漂浮与划水的判定全在实体与
     * {@code mixin/CanopyBoatFluidMixin} 里。形状照原版船取 4 格宽 2 格高（1.375 x 0.5625），
     * 所以身上最多坐两个人
     */
    public static final DeferredItem<CanopyBoatItem> CANOPY_BOAT =
            ITEMS.register(ID, () -> new CanopyBoatItem(new Item.Properties()));

    /**
     * 「苍穹船」：原版 {@code Boat} 的子类，造型借竹筏那一套模型与贴图布局
     *
     * <p>尺寸照原版船取 1.375 x 0.5625，跟踪范围 10——船是给人坐的，远了就不用同步。
     * 它没有属性、也不参与自然生成，所以它既不注册属性，也不注册刷怪位置
     *
     * <p>能浮在什么上见 {@code world/BoatFloatingFluid}：水、岩浆与不稳定液体
     *
     * <p><b>{@code fireImmune()} 不能省</b>：岩浆里的非生物实体照样走 {@code Entity#lavaHurt}——
     * 点燃 15 秒再挨 4 点 {@code lava} 伤害，而船的耐久只有 40 点、每 tick 结算一次，十来个 tick
     * 就 {@code destroy()} 掉了。免火之后这一整条路都不再进来
     */
    public static final DeferredHolder<EntityType<?>, EntityType<CanopyBoatEntity>> CANOPY_BOAT_ENTITY = register(
            ID,
            EntityType.Builder.of(CanopyBoatEntity::new, MobCategory.MISC)
                    .fireImmune()
                    .sized(1.375F, 0.5625F)
                    .clientTrackingRange(10));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private CanopyBoat() {}
}
