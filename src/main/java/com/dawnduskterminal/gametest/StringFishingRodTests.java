package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.content.StringFishingRod;
import com.dawnduskterminal.modules.equipment.entity.StringFishingHook;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import com.dawnduskterminal.modules.material.content.Materials;
import com.dawnduskterminal.registry.ParticleRegistry;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StringFishingRodTests {
    private static final BlockPos SURFACE = new BlockPos(8, 3, 8);

    private StringFishingRodTests() {}

    @GameTest(template = "ddt_empty")
    public static void upgradePreservesRodComponents(GameTestHelper helper) {
        var level = helper.getLevel();
        var registry = level.registryAccess();
        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        rod.setDamageValue(21);
        rod.set(DataComponents.CUSTOM_NAME, Component.literal("晨昏"));
        rod.enchant(registry.holderOrThrow(Enchantments.LURE), 2);
        rod.enchant(registry.holderOrThrow(Enchantments.LUCK_OF_THE_SEA), 3);
        rod.enchant(registry.holderOrThrow(Enchantments.VANISHING_CURSE), 1);
        ItemStack before = rod.copy();
        var enchantments = before.get(DataComponents.ENCHANTMENTS);
        ItemStack first = Materials.STRING.toStack();
        ItemStack second = Materials.STRING.toStack();
        var square = CraftingInput.of(2, 2, List.of(first, rod, ItemStack.EMPTY, second));
        var row = CraftingInput.of(3, 1, List.of(second, first, rod));
        for (var input : List.of(square, row)) {
            var recipes = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
            helper.assertTrue(recipes.size() == 1, "两份弦与一根钓鱼竿应当无序匹配唯一的配方。");
            ItemStack result = recipes.getFirst().value().assemble(input, registry);
            helper.assertTrue(result.is(StringFishingRod.ITEM) && result.getCount() == 1, "应当合成一根弦制钓鱼竿。");
            helper.assertTrue(
                    enchantments != null && enchantments.equals(result.get(DataComponents.ENCHANTMENTS)),
                    "应当保留全部附魔及诅咒。");
            helper.assertTrue(
                    result.getDamageValue() == 21 && result.getHoverName().equals(before.getHoverName()),
                    "应当保留原竿的损耗与名称。");
            helper.assertTrue(ItemStack.matches(rod, before), "合成预览不得修改原竿。");
            for (var key : List.of(Enchantments.LURE, Enchantments.LUCK_OF_THE_SEA, Enchantments.MENDING)) {
                helper.assertTrue(result.supportsEnchantment(registry.holderOrThrow(key)), "成品应当兼容附魔 " + key);
            }
        }
        var recipe = level.getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, square, level)
                .orElseThrow()
                .value();
        for (var input : List.of(
                CraftingInput.of(2, 1, List.of(rod, Materials.STRING.toStack(2))),
                CraftingInput.of(3, 1, List.of(rod, first, new ItemStack(Items.STRING))),
                CraftingInput.of(3, 1, List.of(StringFishingRod.ITEM.toStack(), first, second)),
                CraftingInput.of(2, 2, List.of(rod, first, second, new ItemStack(Items.STICK))))) {
            helper.assertFalse(recipe.matches(input, level), "配方只接受原版钓鱼竿与分占两格的弦。");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void portalLootContainsOnlyTheApprovedCatches(GameTestHelper helper) {
        var level = helper.getLevel();
        var key = ResourceKey.create(Registries.LOOT_TABLE, DawnDuskTerminal.id("gameplay/fishing/portal"));
        var table = level.getServer().reloadableRegistries().getLootTable(key);
        var params = new LootParams.Builder(level)
                .withParameter(
                        LootContextParams.ORIGIN, helper.absolutePos(SURFACE).getCenter())
                .withParameter(LootContextParams.TOOL, StringFishingRod.ITEM.toStack())
                .create(LootContextParamSets.FISHING);
        var random = RandomSource.create(7159L);
        Set<Item> found = new HashSet<>();
        for (int i = 0; i < 512; i++) {
            var drops = table.getRandomItems(params, random);
            helper.assertTrue(drops.size() == 1 && drops.getFirst().getCount() == 1, "每次应当只钓起一个物品。");
            found.add(drops.getFirst().getItem());
        }
        for (var item : found) {
            if (item != Items.ENDER_PEARL) helper.assertTrue(new ItemStack(item).has(DataComponents.FOOD), "渔获应当可以食用。");
        }
        helper.assertTrue(found.equals(portalCatches()), "不稳定液体的渔获种类有误，实际为 " + found);
        helper.succeed();
    }

    private static Set<Item> portalCatches() {
        return Set.of(
                Materials.CHEELA.get(),
                Materials.OUROBOROS_WORM.get(),
                Materials.PURPLE_FISH.get(),
                Materials.RAINBOW_FISH.get(),
                Materials.SPOTTED_JELLYFISH.get(),
                Items.CHORUS_FRUIT,
                Items.ENDER_PEARL);
    }

    @GameTest(template = "ddt_empty", skyAccess = true, timeoutTicks = 120)
    public static void offhandStringRodCatchesPortalLoot(GameTestHelper helper) {
        checkCatch(helper, UnstableLiquid.BLOCK.get(), InteractionHand.OFF_HAND);
    }

    @GameTest(template = "ddt_empty", skyAccess = true, timeoutTicks = 120)
    public static void stringRodKeepsWaterLoot(GameTestHelper helper) {
        checkCatch(helper, Blocks.WATER, InteractionHand.MAIN_HAND);
    }

    @GameTest(template = "ddt_empty", skyAccess = true)
    public static void fishingParticlesFollowTheFluid(GameTestHelper helper) {
        checkFeedback(
                helper,
                UnstableLiquid.BLOCK.get(),
                SoundEvents.ENDERMAN_TELEPORT,
                Set.of(
                        ParticleRegistry.PORTAL_RAIN.get(),
                        ParticleRegistry.PORTAL_FISHING.get(),
                        ParticleRegistry.PORTAL_BUBBLE.get()));
        checkFeedback(
                helper,
                Blocks.WATER,
                SoundEvents.FISHING_BOBBER_SPLASH,
                Set.of(ParticleTypes.SPLASH, ParticleTypes.FISHING, ParticleTypes.BUBBLE));
        helper.succeed();
    }

    private static void checkFeedback(
            GameTestHelper helper, Block fluid, SoundEvent biteSound, Set<ParticleOptions> expected) {
        // 等待期间的水花最远出现在距浮漂六格处。
        var player = preparePool(helper, fluid, 7);
        FishingHook hook = cast(helper, player, StringFishingRod.ITEM.get(), InteractionHand.MAIN_HAND);
        List<SoundEvent> sounds = new ArrayList<>();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getLevel() != hook.level() || !event.getPosition().equals(hook.position())) return;
            if (event.getSound() == null) return;
            var sound = event.getSound().value();
            if (sound == SoundEvents.ENDERMAN_TELEPORT || sound == SoundEvents.FISHING_BOBBER_SPLASH) sounds.add(sound);
        };
        List<Packet<?>> packets;
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listener);
        try {
            packets = UpgradePacketProbe.capture(player, () -> {
                for (int i = 0; i < 120 && hook.getDeltaMovement().y >= -0.2; i++) {
                    hook.tick();
                }
            });
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
            hook.discard();
        }
        helper.assertTrue(sounds.equals(List.of(biteSound)), "咬钩时应当只播放一次对应液体的音效，实际为 " + sounds);
        Set<ParticleOptions> actual = new HashSet<>();
        boolean trail = false;
        boolean bite = false;
        for (var packet : packets) {
            if (!(packet instanceof ClientboundLevelParticlesPacket particle)) continue;
            actual.add(particle.getParticle());
            if (particle.getCount() == 0 && particle.getMaxSpeed() == 1.0F) trail = true;
            if (particle.getCount() > 0 && particle.getMaxSpeed() == 0.2F) bite = true;
        }
        helper.assertTrue(trail && bite, "应当收到定向尾流及咬钩时的粒子包。");
        helper.assertTrue(actual.equals(expected), "垂钓粒子应当与鱼钩所在的液体一致，实际为 " + actual);
    }

    @GameTest(template = "ddt_empty")
    public static void vanillaCastIgnoresStringRodInOtherHand(GameTestHelper helper) {
        var player = preparePool(helper, UnstableLiquid.BLOCK.get());
        player.setItemInHand(InteractionHand.OFF_HAND, StringFishingRod.ITEM.toStack());
        FishingHook hook = cast(helper, player, Items.FISHING_ROD, InteractionHand.MAIN_HAND);
        helper.assertFalse(StringFishingHook.isCast(player, player.getOffhandItem()), "副手的弦制钓鱼竿应当保持收竿状态。");
        helper.runAfterDelay(18, () -> {
            helper.assertTrue(hook.isAlive() && hook.onGround(), "原版钓鱼竿的鱼钩应当沉至不稳定液体的池底。");
            hook.discard();
            helper.succeed();
        });
    }

    private static void checkCatch(GameTestHelper helper, Block fluid, InteractionHand hand) {
        var player = preparePool(helper, fluid);
        if (hand == InteractionHand.OFF_HAND) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FISHING_ROD));
        }
        FishingHook hook = cast(helper, player, StringFishingRod.ITEM.get(), hand);
        helper.assertTrue(StringFishingHook.isCast(player, player.getItemInHand(hand)), "应当标记实际抛竿的手。");
        double base = helper.absolutePos(SURFACE).getY();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(hook.getY() > base + 0.82, "鱼钩应当浮至液面。"))
                .thenWaitUntil(() -> helper.assertTrue(hook.getDeltaMovement().y < -0.2, "咬钩时浮漂应当迅速下沉。"))
                .thenExecute(() -> {
                    helper.assertTrue(hook.isOpenWaterFishing(), "完整的双层液池应当满足开阔水域条件。");
                    var rod = player.getItemInHand(hand);
                    rod.use(helper.getLevel(), player, hand);
                    helper.assertTrue(player.fishing == null && rod.getDamageValue() == 1, "收竿应当撤回鱼钩并消耗一点耐久度。");
                    var drops = helper.getEntities(EntityType.ITEM, SURFACE, 1);
                    helper.assertTrue(drops.size() == 1, "咬钩后收竿应当产生一份渔获。");
                    var catchItem = drops.getFirst().getItem();
                    helper.assertTrue(
                            portalCatches().contains(catchItem.getItem()) == (fluid != Blocks.WATER),
                            "鱼钩所在液体与渔获表不符，实际钓得 " + catchItem);
                })
                .thenSucceed();
    }

    private static FakePlayer preparePool(GameTestHelper helper, Block fluid) {
        return preparePool(helper, fluid, 3);
    }

    private static FakePlayer preparePool(GameTestHelper helper, Block fluid, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                BlockPos pos = SURFACE.offset(dx, 0, dz);
                Block fill = Math.abs(dx) == radius || Math.abs(dz) == radius ? Blocks.STONE : fluid;
                helper.setBlock(pos.below(2), Blocks.STONE);
                helper.setBlock(pos.below(), fill);
                helper.setBlock(pos, fill);
            }
        }
        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "ddt_angler"));
        player.setPos(helper.absolutePos(SURFACE.north(radius).above()).getBottomCenter());
        return player;
    }

    private static FishingHook cast(GameTestHelper helper, FakePlayer player, Item item, InteractionHand hand) {
        var level = helper.getLevel();
        var rod = new ItemStack(item);
        rod.enchant(level.registryAccess().holderOrThrow(Enchantments.LURE), 1);
        player.setItemInHand(hand, rod);
        rod.use(level, player, hand);
        var hook = player.fishing;
        helper.assertTrue(hook != null && hook.isAddedToLevel(), "抛竿应当生成鱼钩。");
        // 固定落点及鱼钩自身的随机序列。饵钓 I 将本轮等待缩短至一刻，浮力和咬钩仍由实际实体刻推进。
        hook.setPos(helper.absolutePos(SURFACE).getBottomCenter().add(0, 0.8, 0));
        hook.setDeltaMovement(Vec3.ZERO);
        hook.getRandom().setSeed(150L);
        return hook;
    }
}
