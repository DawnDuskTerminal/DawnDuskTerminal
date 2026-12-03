package com.dawnduskterminal.gametest;

import com.dawnduskterminal.block.entity.PottedFlowerBlockEntity;
import com.dawnduskterminal.registry.ModBlockEntities;
import com.dawnduskterminal.registry.ModTerrainBlocks;
import com.dawnduskterminal.world.SunflowerPlant;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 花盆里的向日葵与月葵
 *
 * <p>原版花盆只认 {@link FlowerPotBlock} 构造时登记进那张私有静态表的内容，
 * 所以「能不能种进去」的判据是：一个 {@code potted_<花>} 方块存在，而且它栽的正是那朵花。
 * 它没有物品形态，取回只能敲掉，因此掉落必须是「空花盆 + 那朵花」两件
 *
 * <p>外观那一半不读文件就看不出来：方块模型只画花盆本身，盆里那株由
 * {@code client/PottedFlowerRenderer} 按一格高的植株现算。模型必须继承
 * {@code minecraft:block/flower_pot}（否则花盆本体不会画），并把两张图集贴图列进
 * {@code textures}（否则渲染器取到的 sprite 是一张紫黑格子）
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class PottedFlowerTests {
    @GameTest(template = "ddt_empty")
    public static void pottedVariantsHoldTheirFlowers(GameTestHelper helper) {
        assertPotted(helper, "sunflower", ModTerrainBlocks.POTTED_SUNFLOWER.get(), ModTerrainBlocks.SUNFLOWER.get());
        assertPotted(helper, "moonflower", ModTerrainBlocks.POTTED_MOONFLOWER.get(), ModTerrainBlocks.MOONFLOWER.get());
        helper.succeed();
    }

    /**
     * 敲掉花盆掉两件：空花盆与那朵花
     *
     * <p>与 {@code potted_experiment_019} 同一条路：内容由战利品表结算，不走方块代码。
     * 少一件就等于这株花只能种一次
     */
    @GameTest(template = "ddt_empty")
    public static void pottedVariantsDropThePotAndThePlant(GameTestHelper helper) {
        assertDrops(helper, "sunflower", ModTerrainBlocks.POTTED_SUNFLOWER.get(), ModTerrainBlocks.SUNFLOWER.get());
        assertDrops(helper, "moonflower", ModTerrainBlocks.POTTED_MOONFLOWER.get(), ModTerrainBlocks.MOONFLOWER.get());
        helper.succeed();
    }

    /**
     * 每个花盆一个方块实体，模型只画花盆
     *
     * <p>没有方块实体，{@code PottedFlowerRenderer} 一次都不会被调用，盆里就什么都不长；
     * 没有 {@code flower_pot} 那个父模型，盆里那株会飘在空中
     */
    @GameTest(template = "ddt_empty")
    public static void pottedVariantsCarryTheirOwnModelAndBlockEntity(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (String name : new String[] {"sunflower", "moonflower"}) {
            Block potted = name.equals("sunflower")
                    ? ModTerrainBlocks.POTTED_SUNFLOWER.get()
                    : ModTerrainBlocks.POTTED_MOONFLOWER.get();
            BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
            level.setBlockAndUpdate(pos, potted.defaultBlockState());
            BlockEntity blockEntity = level.getBlockEntity(pos);
            helper.assertTrue(
                    blockEntity instanceof PottedFlowerBlockEntity,
                    name + " must carry a PottedFlowerBlockEntity for the renderer, got " + blockEntity);
            helper.assertTrue(
                    ModBlockEntities.POTTED_FLOWER.get().isValid(potted.defaultBlockState()),
                    name + " must be listed in the potted_flower block entity type");
            level.removeBlock(pos, false);

            JsonObject state = readJson(helper, "/assets/dawnduskterminal/blockstates/potted_" + name + ".json");
            helper.assertTrue(state != null, "blockstates/potted_" + name + ".json is missing");
            JsonObject variant = state.getAsJsonObject("variants").getAsJsonObject("");
            helper.assertTrue(
                    variant != null,
                    "blockstates/potted_" + name + ".json must declare its only state under the empty key");
            helper.assertTrue(
                    variant.get("model").getAsString().equals("dawnduskterminal:block/potted_" + name),
                    "potted_" + name + " must point at its own block model, got " + variant);

            JsonObject model = readJson(helper, "/assets/dawnduskterminal/models/block/potted_" + name + ".json");
            helper.assertTrue(model != null, "models/block/potted_" + name + ".json is missing");
            helper.assertTrue(
                    model.get("parent").getAsString().equals("minecraft:block/flower_pot"),
                    "potted_" + name + " must parent minecraft:block/flower_pot, got " + model.get("parent"));
            JsonObject textures = model.getAsJsonObject("textures");
            for (String key : new String[] {"day", "night", "particle"}) {
                helper.assertTrue(
                        textures.has(key),
                        "potted_" + name + " must list the " + key + " texture so it gets stitched into the atlas");
            }
        }
        helper.succeed();
    }

    /**
     * 栽进花盆时定下花盘朝向：面朝放置者，仰角跟着放置者的视线走
     *
     * <p>走的是原版花盆真正的入口 {@code BlockState#useItemOn}：手上拿着向日葵点空花盆。
     * 朝向只能从玩家身上取，而原版那条路不给 {@code setPlacedBy}，
     * 因此由 {@code mixin/FlowerPotPlacementMixin} 在方法末尾补一手
     *
     * <p>取的是放置者视线方向的反向。玩家朝西（yaw 90）并低头 40 度（pitch 40），
     * 花盘就应朝东并抬起 40 度，即 {@code (cos 40°, sin 40°, 0)}。
     * 这里同时钉住方块实体里的向量与写进 NBT 的三个分量
     */
    @GameTest(template = "ddt_empty")
    public static void plantingRemembersThePlacerFacing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(7, 2, 7));
        level.setBlockAndUpdate(pos, Blocks.FLOWER_POT.defaultBlockState());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setYRot(90.0F);
        // 视角取的是头部的偏航角（LivingEntity#getViewYRot 读 yHeadRot），假玩家不跑头部转向，得手动设
        player.setYHeadRot(90.0F);
        player.setXRot(40.0F);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0.0D, 0.5D, 0.0D), Direction.UP, pos, false);

        ItemStack stack = new ItemStack(ModTerrainBlocks.SUNFLOWER_ITEM.get());
        level.getBlockState(pos).useItemOn(stack, level, player, InteractionHand.MAIN_HAND, hit);

        helper.assertTrue(
                level.getBlockState(pos).getBlock() == ModTerrainBlocks.POTTED_SUNFLOWER.get(),
                "planting a sunflower into a flower pot must place potted_sunflower, got " + level.getBlockState(pos));
        BlockEntity blockEntity = level.getBlockEntity(pos);
        helper.assertTrue(
                blockEntity instanceof PottedFlowerBlockEntity,
                "the potted flower must carry a PottedFlowerBlockEntity, got " + blockEntity);
        PottedFlowerBlockEntity potted = (PottedFlowerBlockEntity) blockEntity;
        helper.assertTrue(
                potted.hasPlacementFacing(),
                "planting must remember the placer facing, otherwise the head falls back to the sun");

        double cos = Math.cos(Math.toRadians(40.0D));
        double sin = Math.sin(Math.toRadians(40.0D));
        Vec3 facing = potted.placementFacing();
        helper.assertTrue(
                Math.abs(facing.x - cos) < 1.0E-4D
                        && Math.abs(facing.y - sin) < 1.0E-4D
                        && Math.abs(facing.z) < 1.0E-4D,
                "the head must face the placer and keep the placer's elevation, expected (" + cos + ", " + sin
                        + ", 0), got " + facing);

        CompoundTag tag = potted.saveWithoutMetadata(level.registryAccess());
        helper.assertTrue(
                tag.getBoolean("placement")
                        && Math.abs(tag.getFloat("face_x") - cos) < 1.0E-4F
                        && Math.abs(tag.getFloat("face_y") - sin) < 1.0E-4F
                        && Math.abs(tag.getFloat("face_z")) < 1.0E-4F,
                "the head facing must be saved, got " + tag);
        level.removeBlock(pos, false);
        helper.succeed();
    }

    /**
     * 盆里那一株必然是四片叶
     *
     * <p>模板表里 1~4 片都有，花盆那一株固定取片数最多的那一档，见 {@link SunflowerPlant#fullestTemplate}。
     * 这里从资源里读模板表本身，逐个数个株底坐标验一遍：资源包把四片那一组删掉时也会在这里红
     */
    @GameTest(template = "ddt_empty")
    public static void pottedPlantsAlwaysDrawFourLeaves(GameTestHelper helper) {
        List<SunflowerPlant.Template> templates = readTemplates(helper);
        helper.assertTrue(
                templates.stream().anyMatch(template -> template.leaves().size() == 4),
                "leaves.json must carry a four-leaf template, otherwise the potted variant cannot draw four leaves");
        for (int index = 0; index < 32; index++) {
            BlockPos pos = new BlockPos(index * 7, 64, index * 13);
            int leaves = SunflowerPlant.fullestTemplate(SunflowerPlant.seed(pos), templates)
                    .leaves()
                    .size();
            helper.assertTrue(leaves == 4, "every potted plant must draw four leaves, got " + leaves + " at " + pos);
        }
        helper.succeed();
    }

    /** 从资源里把叶片模板表读成 {@link SunflowerPlant.Template}，字段与 {@code leaves.json} 一一对应 */
    private static List<SunflowerPlant.Template> readTemplates(GameTestHelper helper) {
        JsonObject data = readJson(helper, "/assets/dawnduskterminal/sunflower/leaves.json");
        helper.assertTrue(data != null && data.has("templates"), "leaves.json must carry a templates array");
        List<SunflowerPlant.Template> templates = new ArrayList<>();
        for (JsonElement element : data.getAsJsonArray("templates")) {
            List<SunflowerPlant.Leaf> leaves = new ArrayList<>();
            for (JsonElement leaf : element.getAsJsonObject().getAsJsonArray("leaves")) {
                JsonObject value = leaf.getAsJsonObject();
                leaves.add(new SunflowerPlant.Leaf(
                        value.get("yaw").getAsFloat(),
                        value.get("pitch").getAsFloat(),
                        value.get("scale").getAsFloat(),
                        value.get("y").getAsFloat()));
            }
            templates.add(new SunflowerPlant.Template(List.copyOf(leaves)));
        }
        return List.copyOf(templates);
    }

    private static void assertPotted(GameTestHelper helper, String name, Block potted, Block flower) {
        helper.assertTrue(
                potted instanceof FlowerPotBlock,
                name + " must be a FlowerPotBlock, otherwise the flower pot cannot plant it, got "
                        + potted.getClass().getSimpleName());
        helper.assertTrue(
                ((FlowerPotBlock) potted).getPotted() == flower,
                "potted_" + name + " must hold " + flower + ", it holds " + ((FlowerPotBlock) potted).getPotted());
        helper.assertTrue(
                potted.asItem() == Items.AIR,
                "a potted variant must not have an item form, vanilla has none either, got " + potted.asItem());
    }

    private static void assertDrops(GameTestHelper helper, String name, Block potted, Block flower) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(5, 2, 5));
        level.setBlockAndUpdate(pos, potted.defaultBlockState());
        List<ItemStack> drops = Block.getDrops(level.getBlockState(pos), level, pos, null);
        level.removeBlock(pos, false);
        helper.assertTrue(drops.size() == 2, "potted_" + name + " must drop the pot and the flower, got " + drops);
        boolean pot = false;
        boolean plant = false;
        Item flowerItem = flower.asItem();
        for (ItemStack drop : drops) {
            pot |= drop.is(Items.FLOWER_POT);
            plant |= drop.is(flowerItem);
        }
        helper.assertTrue(pot, "potted_" + name + " must give the empty flower pot back, got " + drops);
        helper.assertTrue(plant, "potted_" + name + " must give " + flowerItem + " back, got " + drops);
    }

    /** 从 mod 资源里读一个 json，路径从资源根写起 */
    private static JsonObject readJson(GameTestHelper helper, String path) {
        try (InputStream stream = PottedFlowerTests.class.getResourceAsStream(path)) {
            helper.assertTrue(stream != null, path + " must ship inside the mod resources");
            return JsonParser.parseString(new String(stream.readAllBytes(), StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (Exception error) {
            helper.assertTrue(false, "failed to read " + path + ": " + error);
            return null;
        }
    }

    private PottedFlowerTests() {}
}
