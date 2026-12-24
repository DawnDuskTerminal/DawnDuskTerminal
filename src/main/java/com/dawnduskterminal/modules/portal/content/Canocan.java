package com.dawnduskterminal.modules.portal.content;

import static com.dawnduskterminal.modules.portal.registry.PortalRegistry.ITEMS;

import com.dawnduskterminal.modules.portal.item.CanocanBucketItem;
import com.dawnduskterminal.modules.portal.item.CanocanItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 传送门模块的两个容器物品：苍穹罐与罐装的不稳定液体
 */
public final class Canocan {

    public static final DeferredItem<CanocanItem> ITEM =
            ITEMS.register("canocan", () -> new CanocanItem(new Item.Properties()));

    /**
     * 罐装的不稳定液体：苍穹罐舀起 {@code portal_fluid} 得到的这一罐
     *
     * <p>容器是苍穹罐而不是铁桶：{@link CanocanBucketItem} 覆写了物品栈敏感的剩余物钩子，
     * 酿完、合完退回来的是 {@code canocan}
     */
    public static final DeferredItem<BucketItem> BUCKET = ITEMS.register(
            "portal_bucket", () -> new CanocanBucketItem(PortalFluid.FLUID.get(), new Item.Properties().stacksTo(1)));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Canocan() {}
}
