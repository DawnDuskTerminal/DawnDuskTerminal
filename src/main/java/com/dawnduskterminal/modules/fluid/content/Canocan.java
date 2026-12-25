package com.dawnduskterminal.modules.fluid.content;

import static com.dawnduskterminal.modules.fluid.registry.FluidRegistry.ITEMS;

import com.dawnduskterminal.modules.fluid.item.CanocanBucketItem;
import com.dawnduskterminal.modules.fluid.item.CanocanItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 传送门模块的容器物品：苍穹罐与两种液体的罐装形式
 */
public final class Canocan {

    public static final String ID = "canocan";

    public static final DeferredItem<CanocanItem> ITEM =
            ITEMS.register(ID, () -> new CanocanItem(new Item.Properties()));

    /**
     * 罐装的不稳定液体
     */
    public static final DeferredItem<BucketItem> PORTAL_BUCKET = ITEMS.register(
            bucketId(UnstableLiquid.ID),
            () -> new CanocanBucketItem(UnstableLiquid.SOURCE.get(), new Item.Properties().stacksTo(1)));

    /**
     * 罐装的热情暮光
     */
    public static final DeferredItem<BucketItem> SCORCHING_BUCKET = ITEMS.register(
            bucketId(PassionateTwilight.ID),
            () -> new CanocanBucketItem(
                    PassionateTwilight.SOURCE.get(),
                    new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    /**
     * 罐装物品的注册名：流体 id 加 {@code _bucket} 后缀
     */
    private static String bucketId(String fluidId) {
        return fluidId + "_bucket";
    }

    /**
     * 触发本类静态初始化：注册字段只有在这一刻才会进入注册表
     */
    public static void touch() {}

    private Canocan() {}
}
