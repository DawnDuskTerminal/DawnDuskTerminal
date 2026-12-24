package com.dawnduskterminal.modules.machine.content;

import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.BLOCKS;
import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.ITEMS;

import com.dawnduskterminal.modules.machine.block.ScorchingTwilightBlock;
import com.dawnduskterminal.modules.portal.item.CanocanBucketItem;
import com.dawnduskterminal.registry.ScorchingTwilightRegistry;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 机器模块的「热情的暮光」(enthu_fluid)：流体方块与罐装物品在这里注册。
 *
 * <p>流体类型与流体本身仍在 {@link ScorchingTwilightRegistry}，它们与方块处于三个注册表但共用一个 ID；
 * 本类只接管方块与桶，因此注册时必须排在 {@code ScorchingTwilightRegistry} 之后。
 */
public final class ScorchingTwilight {

    /** 与 {@link ScorchingTwilightRegistry#ID} 同一个字符串：流体类型、流体与方块共用一个 id */
    public static final String ID = ScorchingTwilightRegistry.ID;

    /**
     * 热情的暮光的流体方块，行为见 {@link ScorchingTwilightBlock}
     *
     * <p>原样复用 {@code minecraft:lava} 的方块属性（地图色火焰色、可替换、无碰撞、随机刻、强度 100、
     * 光照 15、推挤反应 DESTROY、无战利品表、液体、空桶音效）；
     * 岩浆式的行为（点燃生物、引燃方块、岩浆粒子）改在 {@code ScorchingTwilightFluid} 与
     * {@link ScorchingTwilightBlock} 里去掉了
     */
    public static final DeferredBlock<LiquidBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            props -> new ScorchingTwilightBlock(ScorchingTwilightRegistry.SOURCE.get(), props),
            BlockBehaviour.Properties.ofFullCopy(Blocks.LAVA));

    /** 罐装的热情暮光：同样舀自苍穹罐，剩余物也是苍穹罐，见 {@link CanocanBucketItem} */
    public static final DeferredItem<BucketItem> ITEM = ITEMS.register(
            ID + "_bucket",
            () -> new CanocanBucketItem(
                    ScorchingTwilightRegistry.SOURCE.get(),
                    new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private ScorchingTwilight() {}
}
