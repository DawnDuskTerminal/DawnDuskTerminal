package com.dawnduskterminal.modules.food.content;

import static com.dawnduskterminal.modules.food.registry.SusCakeRegistry.BLOCKS;
import static com.dawnduskterminal.modules.food.registry.SusCakeRegistry.ITEMS;

import com.dawnduskterminal.modules.food.block.SusCakeBlock;
import com.dawnduskterminal.modules.food.item.SusCakeItem;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 食品模块的七种可疑蛋糕（{@code sus_<口味>_cake}）：暮色森林试验物品 115 的衍生物，能吃能摆
 *
 * <p>一块蛋糕是 8 片，物品就是一片。摆下来是只剩 1 片的那块（{@code omnomnom=7}），
 * 一个物品就是一片，吃到满的一块要 8 个物品；方块本身的行为见 {@link SusCakeBlock}，
 * 物品的行为见 {@link SusCakeItem}。
 */
public final class SusCakes {
    /** 两种非默认饥饿值的口味：下面两张表都要用到，所以各写一份名字 */
    private static final String BLOODORANGE = "bloodorange";

    private static final String REDVELVET = "redvelvet";

    /**
     * 口味表就是注册 ID 中间那一段，方块与物品两边都照它生成
     *
     * <p>方块属性照搬 115（{@code noLootTable}、{@code pushReaction(DESTROY)}、{@code strength(0.5)}、
     * {@code WOOL}），外加 {@code randomTicks()}：这一版不需要先撒红石粉，吃到一半靠随机刻自己补片。
     */
    private static final List<String> FLAVORS =
            List.of(BLOODORANGE, "cheese", "cherrycheese", "lamington", "pavlova", "pineapple", REDVELVET);

    /**
     * 各口味一片的数值，没列出的走 {@link SusCakeBlock#DEFAULT_SERVING}
     *
     * <p>七种里血橙与红丝绒是 8 点饥饿、8 点饱和度（系数 0.5），其余五种是一片 6 点饥饿、4 点饱和度（系数 1/3）；
     * 血橙那条数值是配方指定的，红丝绒是单独给定的（暂无配方）。必须写在 {@link #CAKES} 前面：
     * 那张表在静态初始化里就要读这份数值。
     */
    private static final Map<String, SusCakeBlock.Serving> SERVINGS =
            Map.of(BLOODORANGE, SusCakeBlock.EIGHT_SERVING, REDVELVET, SusCakeBlock.EIGHT_SERVING);

    /** 七种可疑蛋糕的方块，键是完整注册 ID（{@code sus_<口味>_cake}），顺序同 {@link #FLAVORS} */
    public static final Map<String, DeferredBlock<SusCakeBlock>> CAKES = registerBlocks();

    /** 七种可疑蛋糕的物品，键与 {@link #CAKES} 一一对应 */
    public static final Map<String, DeferredItem<SusCakeItem>> SLICES = registerItems();

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private static Map<String, DeferredBlock<SusCakeBlock>> registerBlocks() {
        Map<String, DeferredBlock<SusCakeBlock>> map = new LinkedHashMap<>();
        for (String flavor : FLAVORS) {
            String id = "sus_" + flavor + "_cake";
            SusCakeBlock.Serving serving = SERVINGS.getOrDefault(flavor, SusCakeBlock.DEFAULT_SERVING);
            map.put(
                    id,
                    BLOCKS.registerBlock(
                            id,
                            properties -> new SusCakeBlock(properties, serving),
                            BlockBehaviour.Properties.of()
                                    .noLootTable()
                                    .pushReaction(PushReaction.DESTROY)
                                    .randomTicks()
                                    .sound(SoundType.WOOL)
                                    .strength(0.5F)));
        }
        return Collections.unmodifiableMap(map);
    }

    /**
     * 一个物品就是一片，一片的食物数值由方块那边的 {@link SusCakeBlock#serving()} 给：
     * 默认 6 点饥饿、4 点饱和度，血橙与红丝绒是 8 点饥饿、8 点饱和度；
     * 115 是一片 4 与 0.3（2.4 点）
     */
    private static Map<String, DeferredItem<SusCakeItem>> registerItems() {
        Map<String, DeferredItem<SusCakeItem>> map = new LinkedHashMap<>();
        CAKES.forEach((id, block) -> map.put(id, ITEMS.register(id, () -> {
            SusCakeBlock cake = block.get();
            SusCakeBlock.Serving serving = cake.serving();
            return new SusCakeItem(
                    cake,
                    new Item.Properties()
                            .food(new FoodProperties.Builder()
                                    .nutrition(serving.nutrition())
                                    .saturationModifier(serving.saturationModifier())
                                    .build()));
        })));
        return Collections.unmodifiableMap(map);
    }

    private SusCakes() {}
}
