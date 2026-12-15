package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.content.ForestRanger;
import com.dawnduskterminal.modules.creature.entity.ForestRangerEntity;
import com.dawnduskterminal.modules.creature.entity.ForestRangerEntity.Appearance;
import com.dawnduskterminal.modules.portal.block.PortalWaterfallBlock;
import com.dawnduskterminal.modules.portal.content.PortalWaterfall;
import com.dawnduskterminal.modules.portal.content.WaterfallFluid;
import com.dawnduskterminal.world.LocalSpawnLimit;
import com.dawnduskterminal.world.structure.HollowTreeShaftPiece;
import com.dawnduskterminal.world.structure.HollowTreeShafts;
import com.dawnduskterminal.world.structure.TreehouseRangers;
import com.dawnduskterminal.world.structure.TwilightOakTreehousePiece;
import com.dawnduskterminal.world.structure.TwilightOakTreehouseProcessor;
import com.dawnduskterminal.world.structure.TwilightOakTreehouses;
import com.dawnduskterminal.world.structure.TwilightOakTreehouses.Part;
import com.mojang.authlib.GameProfile;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFDataComponents;
import twilightforest.init.TFItems;
import twilightforest.init.TFStructures;
import twilightforest.init.custom.TravellersModifiersManager;
import twilightforest.item.travellers_gear.modifiers.TravellersModifiable;
import twilightforest.world.components.structures.hollowtree.HollowTreePiece;
import twilightforest.world.components.structures.hollowtree.HollowTreeRoot;
import twilightforest.world.components.structures.hollowtree.HollowTreeTrunk;
import twilightforest.world.components.structures.type.HollowTreeStructure;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 树屋的资源、条件接管、接口、序列化与分区块放置检查。 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class TwilightOakTreehouseTests {
    private static final ResourceKey<LootTable> CROWN_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, DawnDuskTerminal.id("chests/twilight_oak_treehouse"));

    private TwilightOakTreehouseTests() {}

    @GameTest(template = "ddt_empty")
    public static void templatesKeepTheirTrunkInterfaces(GameTestHelper helper) {
        Map<BlockPos, BlockState> reference = states(Part.TRUNK);
        long logs = reference.values().stream()
                .filter(state -> state.is(HollowTreePiece.DEFAULT_LOG
                        .getState(RandomSource.create(0), BlockPos.ZERO)
                        .getBlock()))
                .count();
        helper.assertTrue(logs == 28, "树干截面必须保留二十八格原木");
        helper.assertTrue(
                reference.values().stream()
                                .filter(state -> state.is(Blocks.VINE))
                                .count()
                        == 3,
                "树干截面必须保留三格藤蔓");
        for (Part part : Part.values()) {
            Map<BlockPos, BlockState> actual = states(part);
            helper.assertTrue(
                    helper.getLevel()
                            .getStructureManager()
                            .getOrCreate(part.id())
                            .getSize()
                            .equals(part.size()),
                    "模板尺寸不符：" + part);
            for (var entry : reference.entrySet()) {
                if (entry.getValue().is(Blocks.STRUCTURE_VOID)) {
                    continue;
                }
                BlockPos at = entry.getKey().subtract(Part.TRUNK.anchor()).offset(part.anchor());
                helper.assertTrue(entry.getValue().equals(actual.get(at)), "接口原木、空腔或藤蔓错位：" + part + " " + at);
            }
            CompoundTag root = raw(part);
            ListTag entities = root.getList("entities", Tag.TAG_COMPOUND);
            int expected = switch (part) {
                case CROWN -> 15;
                case TRUNK -> 0;
                case BALCONY_01, BALCONY_02 -> 1;
            };
            helper.assertTrue(entities.size() == expected, "模板实体数量改变：" + part);
            for (int i = 0; i < entities.size(); i++) {
                CompoundTag nbt = entities.getCompound(i).getCompound("nbt");
                for (String key : List.of("UUID", "neoforge:attachments", "Pos", "TileX", "TileY", "TileZ")) {
                    helper.assertFalse(nbt.contains(key), "模板保留了存档专属字段：" + key);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void selectionIsHalfAndIndependentOfShafts(GameTestHelper helper) {
        BoundingBox trunk = new BoundingBox(-4, 80, -4, 4, 160, 4);
        int selected = 0;
        int[] combinations = new int[4];
        for (long seed = 0; seed < 1024; seed++) {
            boolean house = TwilightOakTreehouses.isSelected(trunk, seed);
            boolean shaft = HollowTreeShafts.maybeBuild(trunk, seed) != null;
            selected += house ? 1 : 0;
            combinations[(house ? 2 : 0) + (shaft ? 1 : 0)]++;
            helper.assertTrue(house == TwilightOakTreehouses.isSelected(trunk, seed), "同一棵树的替换结果改变");
            helper.assertFalse(
                    TwilightOakTreehouses.isSelected(new BoundingBox(0, 80, 0, 6, 160, 6), seed), "七格包围盒不是七格粗树干");
            helper.assertFalse(
                    TwilightOakTreehouses.isSelected(new BoundingBox(0, 80, 0, 10, 160, 10), seed), "其他粗细的树不得接管");
        }
        helper.assertTrue(selected > 420 && selected < 604, "树屋替换比例明显偏离二分之一：" + selected);
        for (int count : combinations) {
            helper.assertTrue(count > 150, "树屋与竖井的抽签不应绑定：" + count);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void planningPreservesRootsAndReloadsAllChoices(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BoundingBox box = new BoundingBox(-4, 80, -4, 4, 160, 4);
        Set<Rotation> seen = new HashSet<>();
        for (long seed = 0; seed < 256 && seen.size() < 4; seed++) {
            if (!TwilightOakTreehouses.isSelected(box, seed)) {
                continue;
            }
            Direction vine = HollowTreeShafts.vineDirection(box, seed);
            Rotation rotation = java.util.Arrays.stream(Rotation.values())
                    .filter(value -> value.rotate(Direction.WEST) == vine)
                    .findFirst()
                    .orElseThrow();
            if (!seen.add(rotation)) {
                continue;
            }
            HollowTreeTrunk trunk = trunk(box);
            StructurePiecesBuilder builder = new StructurePiecesBuilder();
            builder.addPiece(trunk);
            trunk.addChildren(trunk, builder, RandomSource.create(123));
            List<StructurePiece> original = builder.build().pieces();
            List<StructurePiece> result =
                    TwilightOakTreehouses.extend(original, level.getStructureManager(), seed, level);
            helper.assertFalse(result.stream().anyMatch(piece -> piece instanceof HollowTreeTrunk), "原生树干不得重复摆放");
            for (StructurePiece piece : original) {
                if (piece instanceof HollowTreeRoot) {
                    helper.assertTrue(result.contains(piece), "原树根不得丢失");
                }
            }
            helper.assertTrue(
                    result.stream()
                            .allMatch(piece -> piece instanceof HollowTreeRoot
                                    || piece instanceof HollowTreeShaftPiece
                                    || piece instanceof TwilightOakTreehousePiece),
                    "接管后不应残留原生树冠或枝条");
            List<TwilightOakTreehousePiece> parts = result.stream()
                    .filter(piece -> piece instanceof TwilightOakTreehousePiece)
                    .map(piece -> (TwilightOakTreehousePiece) piece)
                    .toList();
            helper.assertTrue(
                    parts.stream().filter(piece -> piece.part() == Part.CROWN).count() == 1, "每棵树只能有一个树冠主体");
            helper.assertTrue(parts.size() >= 3 && parts.size() <= 5, "高树应能放入一至三个阳台");
            StructurePieceSerializationContext context = StructurePieceSerializationContext.fromLevel(level);
            for (TwilightOakTreehousePiece piece : parts) {
                helper.assertTrue(piece.rotation() == rotation, "全部接口应对齐原树的藤蔓面");
                CompoundTag saved = piece.createTag(context);
                TwilightOakTreehousePiece loaded = new TwilightOakTreehousePiece(context, saved);
                helper.assertTrue(saved.equals(loaded.createTag(context)), "读档后模板、朝向、高度与随机种子改变");
                if (piece.part() != Part.TRUNK) {
                    for (TwilightOakTreehousePiece other : parts) {
                        if (piece != other && other.part() != Part.TRUNK) {
                            helper.assertFalse(piece.getBoundingBox().intersects(other.getBoundingBox()), "阳台与主体发生重叠");
                        }
                    }
                }
            }
            helper.assertTrue(
                    TwilightOakTreehouses.plan(
                                    new BoundingBox(-4, 270, -4, 4, 310, 4), level.getStructureManager(), seed, level)
                            .isEmpty(),
                    "树冠越过世界上界时应保留原树");
        }
        helper.assertTrue(seen.size() == 4, "规划测试必须覆盖四个朝向");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void potsVaryAndKeepTheirSeedAfterReload(GameTestHelper helper) {
        var processor = new TwilightOakTreehouseProcessor(314159L);
        Tag encoded = StructureProcessorType.SINGLE_CODEC
                .encodeStart(NbtOps.INSTANCE, processor)
                .getOrThrow();
        StructureProcessor loaded = StructureProcessorType.SINGLE_CODEC
                .parse(NbtOps.INSTANCE, encoded)
                .getOrThrow();
        int absent = 0;
        Set<BlockState> plants = new HashSet<>();
        for (int i = 0; i < 1024; i++) {
            BlockPos pos = new BlockPos(i * 17, 90, i * 31);
            var info = new StructureTemplate.StructureBlockInfo(pos, Blocks.FLOWER_POT.defaultBlockState(), null);
            var selected = processor.process(
                    helper.getLevel(), pos, BlockPos.ZERO, info, info, new StructurePlaceSettings(), null);
            var again = loaded.process(
                    helper.getLevel(), pos, BlockPos.ZERO, info, info, new StructurePlaceSettings(), null);
            helper.assertTrue(
                    selected != null && again != null && selected.state().equals(again.state()), "花盆有无与植物类型必须在读档后保持一致");
            if (selected.state().isAir()) {
                absent++;
            } else {
                helper.assertTrue(
                        selected.state().getBlock() instanceof FlowerPotBlock pot && pot.getPotted() != Blocks.AIR,
                        "保留的花盆必须具有已注册的植物");
                plants.add(selected.state());
            }
        }
        helper.assertTrue(absent > 420 && absent < 604, "花盆缺失比例应约为二分之一：" + absent);
        helper.assertTrue(plants.size() > 10, "盆栽候选不应被限制为少量植物");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void bothRealEntrypointsRespectDimensionAndSpecies(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var access = level.registryAccess();
        var settings = access.registryOrThrow(Registries.NOISE_SETTINGS)
                .getHolderOrThrow(ResourceKey.create(Registries.NOISE_SETTINGS, DawnDuskTerminal.id("chrono")));
        var forest = access.registryOrThrow(Registries.BIOME)
                .getHolderOrThrow(ResourceKey.create(Registries.BIOME, DawnDuskTerminal.id("forest")));
        var biomes = new FixedBiomeSource(forest);
        // 固定干燥地表，隔离原结构的水面筛选；生成入口、维度与树种判断仍使用真实实现。
        var generator = new NoiseBasedChunkGenerator(biomes, settings) {
            @Override
            public int getBaseHeight(
                    int x, int z, Heightmap.Types type, LevelHeightAccessor height, RandomState state) {
                return 97;
            }
        };
        var randomState = RandomState.create(settings.value(), access.lookupOrThrow(Registries.NOISE), 12345L);
        var registry = access.registryOrThrow(Registries.STRUCTURE);
        HollowTreeStructure oak = (HollowTreeStructure) registry.get(TFStructures.HOLLOW_TREE.location());
        HollowTreeStructure swamp = (HollowTreeStructure) registry.get(TFStructures.SWAMP_HOLLOW_TREE.location());
        LevelHeightAccessor heights = LevelHeightAccessor.create(0, 512);
        boolean natural = false;
        boolean sapling = false;
        for (long seed = 0; seed < 128 && (!natural || !sapling); seed++) {
            if (!natural) {
                StructureStart start = oak.generate(
                        access,
                        generator,
                        biomes,
                        randomState,
                        level.getStructureManager(),
                        seed,
                        new ChunkPos(5, 6),
                        0,
                        heights,
                        biome -> true);
                natural = start.isValid()
                        && start.getPieces().stream().anyMatch(piece -> piece instanceof TwilightOakTreehousePiece);
            }
            if (!sapling) {
                StructureStart start = oak.generateFromSapling(
                        access,
                        generator,
                        biomes,
                        randomState,
                        level.getStructureManager(),
                        seed,
                        new BlockPos(88, 96, 104),
                        heights);
                sapling = start.isValid()
                        && start.getPieces().stream().anyMatch(piece -> piece instanceof TwilightOakTreehousePiece);
            }
        }
        helper.assertTrue(natural, "自然生成的真实入口没有接管七格树干");
        helper.assertTrue(sapling, "树苗生成的真实入口没有接管七格树干");
        for (long seed = 0; seed < 16; seed++) {
            StructureStart otherDimension = oak.generateFromSapling(
                    access,
                    level.getChunkSource().getGenerator(),
                    biomes,
                    level.getChunkSource().randomState(),
                    level.getStructureManager(),
                    seed,
                    new BlockPos(88, 96, 104),
                    heights);
            helper.assertTrue(otherDimension.isValid(), "其他维度的原生树仍应正常规划");
            helper.assertFalse(
                    otherDimension.getPieces().stream()
                            .anyMatch(piece -> piece instanceof TwilightOakTreehousePiece
                                    || piece instanceof HollowTreeShaftPiece),
                    "其他维度不得出现树屋或竖井");
            StructureStart otherSpecies = swamp.generateFromSapling(
                    access,
                    generator,
                    biomes,
                    randomState,
                    level.getStructureManager(),
                    seed,
                    new BlockPos(88, 96, 104),
                    heights);
            helper.assertTrue(otherSpecies.isValid(), "沼泽变体仍应正常规划");
            helper.assertFalse(
                    otherSpecies.getPieces().stream()
                            .anyMatch(piece -> piece instanceof TwilightOakTreehousePiece
                                    || piece instanceof HollowTreeShaftPiece),
                    "沼泽变体不得出现树屋或竖井");
        }
        helper.succeed();
    }

    private static HollowTreeTrunk trunk(BoundingBox box) {
        return new HollowTreeTrunk(
                box.getYSpan() - 1,
                3,
                box,
                HollowTreePiece.DEFAULT_LOG,
                HollowTreePiece.DEFAULT_WOOD,
                HollowTreePiece.DEFAULT_ROOT,
                HollowTreePiece.DEFAULT_LEAVES,
                HollowTreePiece.DEFAULT_VINE,
                HollowTreePiece.DEFAULT_BUG,
                HollowTreePiece.DEFAULT_WOOD,
                HollowTreePiece.DEFAULT_DUNGEON_AIR,
                HollowTreePiece.DEFAULT_DUNGEON_LOOT_BLOCK,
                HollowTreePiece.DEFAULT_DUNGEON_LOOT_TABLE,
                HollowTreePiece.DEFAULT_DUNGEON_MONSTER);
    }

    private static CompoundTag raw(Part part) {
        String resource = "/data/dawnduskterminal/structure/" + part.id().getPath() + ".nbt";
        try (InputStream input = TwilightOakTreehouseTests.class.getResourceAsStream(resource)) {
            if (input == null) {
                throw new AssertionError("缺少模板资源：" + resource);
            }
            return NbtIo.readCompressed(input, NbtAccounter.unlimitedHeap());
        } catch (IOException error) {
            throw new AssertionError("无法读取模板：" + resource, error);
        }
    }

    private static Map<BlockPos, BlockState> states(Part part) {
        CompoundTag root = raw(part);
        ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
        List<BlockState> decoded = new ArrayList<>();
        for (int i = 0; i < palette.size(); i++) {
            decoded.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), palette.getCompound(i)));
        }
        ListTag blocks = root.getList("blocks", Tag.TAG_COMPOUND);
        Map<BlockPos, BlockState> result = new HashMap<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompound(i);
            ListTag pos = block.getList("pos", Tag.TAG_INT);
            result.put(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)), decoded.get(block.getInt("state")));
        }
        return result;
    }

    @GameTest(template = "ddt_treehouse_test", batch = "treehouse_rangers", timeoutTicks = 240)
    public static void treehousePlacesTwelveResidentsAndAlertsItsGuards(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos home = helper.absolutePos(new BlockPos(32, 24, 32));
        Rotation rotation = Rotation.COUNTERCLOCKWISE_90;
        var crown =
                new TwilightOakTreehousePiece(level.getStructureManager(), Part.CROWN, home, rotation, 1, 19L, home);
        var guardedBalcony = new TwilightOakTreehousePiece(
                level.getStructureManager(), Part.BALCONY_01, home.below(19), rotation, 1, 19L, home);
        var otherBalcony = new TwilightOakTreehousePiece(
                level.getStructureManager(), Part.BALCONY_02, home.offset(15, -8, 0), rotation, 1, 19L);
        place(helper, crown, true);
        place(helper, guardedBalcony, false);
        place(helper, otherBalcony, false);
        var residents = level.getEntitiesOfClass(
                ForestRangerEntity.class,
                new AABB(home).inflate(30, 35, 30),
                ranger -> home.equals(ranger.getTreehouse()));
        try {
            helper.assertTrue(residents.size() == 12, "树屋应生成十二名游侠");
            var nearby = helper.makeMockPlayer(GameType.SURVIVAL);
            nearby.setPos(Vec3.atBottomCenterOf(home));
            helper.assertFalse(
                    LocalSpawnLimit.hasRoom(
                            level,
                            List.of(nearby),
                            home,
                            ForestRangerEntity.class,
                            ForestRangerEntity.NATURAL_CAP,
                            ranger -> true),
                    "附近十二名游侠应占满该玩家刷怪区的名额");
            var distant = helper.makeMockPlayer(GameType.SURVIVAL);
            distant.setPos(nearby.position().add(512, 0, 0));
            helper.assertTrue(
                    LocalSpawnLimit.hasRoom(
                            level,
                            List.of(distant),
                            home,
                            ForestRangerEntity.class,
                            ForestRangerEntity.NATURAL_CAP,
                            ranger -> true),
                    "树屋的游侠不应占用远处玩家刷怪区的名额");
            for (var piece : List.of(crown, guardedBalcony)) {
                for (Tag tag : raw(piece.part()).getList("entities", Tag.TAG_COMPOUND)) {
                    var slot = (CompoundTag) tag;
                    var nbt = slot.getCompound("nbt");
                    if (!nbt.getString("id")
                            .equals(DawnDuskTerminal.id(ForestRanger.ID).toString())) {
                        continue;
                    }
                    var position = slot.getList("blockPos", Tag.TAG_INT);
                    BlockPos local = new BlockPos(position.getInt(0), position.getInt(1), position.getInt(2));
                    BlockPos feet = transformed(piece, local);
                    var ranger = residents.stream()
                            .filter(entity -> entity.blockPosition().equals(feet))
                            .findFirst();
                    helper.assertTrue(ranger.isPresent(), "指定出生点缺少游侠：" + feet);
                    boolean guard = ranger.orElseThrow().getAppearance() == Appearance.FOREST_RANGER_3;
                    helper.assertTrue(guard == (nbt.getByte("Appearance") == 2), "出生点的游侠变体错误：" + feet);
                    helper.assertTrue(ranger.orElseThrow().getMainHandItem().isEnchanted(), "结构游侠应装备附魔追踪弓");
                    helper.assertTrue(ranger.orElseThrow().isPersistenceRequired(), "固定出生的游侠应保留到玩家到访");
                    if (guard) {
                        helper.assertTrue(
                                ranger.orElseThrow().getRestrictCenter().equals(feet), "守卫应以出生点为巡逻中心");
                    }
                }
            }
            var bystander = helper.makeMockPlayer(GameType.SURVIVAL);
            var guards = residents.stream()
                    .filter(ranger -> ranger.getAppearance() == Appearance.FOREST_RANGER_3)
                    .toList();
            helper.assertTrue(guards.size() == 4, "树屋应有四名第三变体守卫");
            helper.assertTrue(guards.stream().noneMatch(ranger -> ranger.canAttack(bystander)), "守卫应对未惊动树屋的玩家保持中立");
            BlockPos chest = transformed(crown, new BlockPos(27, 6, 33));
            GameProfile profile = new GameProfile(UUID.randomUUID(), "treehouse-opener");
            CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
            ServerPlayer opener = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
            new ServerGamePacketListenerImpl(
                    level.getServer(), new Connection(PacketFlow.SERVERBOUND), opener, cookie) {
                @Override
                public void send(Packet<?> packet) {}
            };
            opener.setPos(Vec3.atBottomCenterOf(chest.above()));
            opener.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(TFItems.STEELEAF_AXE.get()));
            level.addNewPlayer(opener);
            try {
                var hit = new BlockHitResult(Vec3.atCenterOf(chest), Direction.UP, chest, false);
                TreehouseRangers.onChestInteraction(
                        new PlayerInteractEvent.RightClickBlock(opener, InteractionHand.MAIN_HAND, chest, hit));
                for (var guard : guards) {
                    guard.targetSelector.tick();
                    helper.assertTrue(
                            guard.getTarget() == opener && guard.canAttack(opener) && !guard.canAttack(bystander),
                            "箱子警报应使同一树屋的守卫敌对，且只锁定交互者");
                }
                opener.setPos(opener.position().add(150, 0, 0));
                for (var guard : guards) {
                    guard.targetSelector.tick();
                    helper.assertTrue(guard.getTarget() == null && !guard.canAttack(opener), "交互者离开索敌范围后应脱战");
                }
            } finally {
                level.removePlayerImmediately(opener, Entity.RemovalReason.DISCARDED);
            }

            residents.getFirst().remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            bystander.setPos(Vec3.atBottomCenterOf(home));
            helper.assertTrue(
                    LocalSpawnLimit.hasRoom(
                            level,
                            List.of(bystander),
                            home,
                            ForestRangerEntity.class,
                            ForestRangerEntity.NATURAL_CAP,
                            ranger -> true),
                    "刷怪区名额只统计已加载的游侠");
        } finally {
            residents.forEach(Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "treehouse_rangers")
    public static void treehouseNaturalSpawnEntrySurvivesVanillaRecheck(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos fixture = helper.absolutePos(new BlockPos(4, 4, 4));
        var chunk = level.getChunkAt(fixture);
        var chunkPos = chunk.getPos();
        BlockPos anchor = new BlockPos(chunkPos.getMiddleBlockX(), fixture.getY(), chunkPos.getMiddleBlockZ());
        BlockPos feet = anchor.above(6);
        var structure =
                level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(TFStructures.HOLLOW_TREE);
        var crown =
                new TwilightOakTreehousePiece(level.getStructureManager(), Part.CROWN, anchor, Rotation.NONE, 1, 37L);
        var start = new StructureStart(structure, chunk.getPos(), 0, new PiecesContainer(List.of(crown)));
        var oldStarts = new HashMap<>(chunk.getAllStarts());
        var oldReferences = new HashMap<>(chunk.getAllReferences());
        var testReferences = new HashMap<>(oldReferences);
        testReferences.put(
                structure, new LongOpenHashSet(new long[] {chunk.getPos().toLong()}));
        chunk.setStartForStructure(structure, start);
        chunk.setAllReferences(testReferences);
        try {
            var candidate = TreehouseRangers.spawnEntryAt(level, feet);
            helper.assertTrue(
                    candidate != null && candidate.type == ForestRanger.FOREST_RANGER.get(), "树屋应将森林游侠加入刷怪候选");
            helper.assertTrue(TreehouseRangers.spawnEntryAt(level, feet.east()) == candidate, "原版复核相邻落点时必须找到先前抽中的刷怪条目");
            helper.assertTrue(TreehouseRangers.spawnEntryAt(level, anchor.below(10)) == null, "同一区块中的树屋外部不得刷出森林游侠");
        } finally {
            chunk.setAllStarts(oldStarts);
            chunk.setAllReferences(oldReferences);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_treehouse_test", timeoutTicks = 240)
    public static void balconiesKeepClimbingVinesAcrossFourRotations(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int i = 0; i < 4; i++) {
            Rotation rotation = Rotation.values()[i];
            BlockPos center = helper.absolutePos(new BlockPos(16 + (i % 2) * 32, 4, 16 + (i / 2) * 32));
            TwilightOakTreehousePiece stem =
                    new TwilightOakTreehousePiece(level.getStructureManager(), Part.TRUNK, center, rotation, 50, 1234L);
            TwilightOakTreehousePiece first = new TwilightOakTreehousePiece(
                    level.getStructureManager(), Part.BALCONY_01, center.above(26), rotation, 1, 1234L);
            TwilightOakTreehousePiece second = new TwilightOakTreehousePiece(
                    level.getStructureManager(), Part.BALCONY_02, center.above(15), rotation, 1, 1234L);
            place(helper, stem, i % 2 == 0);
            place(helper, first, i % 2 == 0);
            place(helper, second, i % 2 == 0);
            Direction wall = rotation.rotate(Direction.WEST);
            for (int y = 0; y < 50; y++) {
                for (int across = -1; across <= 1; across++) {
                    BlockPos local = new BlockPos(-1, y, across);
                    BlockPos at = StructureTemplate.transform(local, Mirror.NONE, rotation, BlockPos.ZERO)
                            .offset(center);
                    BlockState state = level.getBlockState(at);
                    helper.assertTrue(
                            state.is(Blocks.VINE) && state.getValue(VineBlock.getPropertyForFace(wall)),
                            "树干与阳台的攀爬藤蔓断开：" + rotation + " " + at);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_treehouse_test", timeoutTicks = 240)
    public static void crownClearsInsideAndKeepsItsPaintingsAfterReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Rotation rotation = Rotation.CLOCKWISE_180;
        BlockPos center = helper.absolutePos(new BlockPos(32, 24, 32));
        long seed = 271828L;
        TwilightOakTreehousePiece piece =
                new TwilightOakTreehousePiece(level.getStructureManager(), Part.CROWN, center, rotation, 1, seed);
        Map<BlockPos, BlockState> source = states(Part.CROWN);
        BlockPos outside = source.entrySet().stream()
                .filter(entry -> entry.getValue().is(Blocks.STRUCTURE_VOID))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseThrow();
        BlockPos inside = source.entrySet().stream()
                .filter(entry -> entry.getValue().isAir())
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseThrow();
        BlockPos exteriorMarker = transformed(piece, outside);
        BlockPos interiorMarker = transformed(piece, inside);
        level.setBlock(exteriorMarker, Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(interiorMarker, Blocks.STONE.defaultBlockState(), 2);
        place(helper, piece, true);
        helper.assertTrue(level.getBlockState(exteriorMarker).is(Blocks.STONE), "外围空位不得覆盖原环境");
        helper.assertTrue(level.getBlockState(interiorMarker).isAir(), "轮廓内空气必须清空原环境");
        verifyCrownChests(helper, piece, source);
        TwilightOakTreehouseProcessor processor = new TwilightOakTreehouseProcessor(seed);
        int absentPots = 0;
        int plantedPots = 0;
        for (var entry : source.entrySet()) {
            BlockState raw = entry.getValue();
            if (raw.is(Blocks.STRUCTURE_VOID)) {
                continue;
            }
            BlockPos pos = transformed(piece, entry.getKey());
            var info = new StructureTemplate.StructureBlockInfo(pos, raw, null);
            var settings = new StructurePlaceSettings().setRotation(rotation);
            var expected = processor.process(level, pos, BlockPos.ZERO, info, info, settings, null);
            // 巨型睡莲由处理器自己旋转（方块未重写 rotate），其余方块仍由模板旋转
            BlockState finalState = expected == null
                    ? null
                    : expected.state().is(twilightforest.init.TFBlocks.HUGE_LILY_PAD.get())
                            ? expected.state()
                            : expected.state().rotate(rotation);
            helper.assertTrue(
                    finalState != null && level.getBlockState(pos).equals(finalState),
                    "跨区块读档放置结果不符：" + pos + "，预期 " + expected + "，实际 " + level.getBlockState(pos));
            if (raw.is(Blocks.FLOWER_POT)) {
                if (level.getBlockState(pos).isAir()) {
                    absentPots++;
                } else {
                    plantedPots++;
                    helper.assertTrue(level.getBlockState(pos).canSurvive(level, pos), "随机盆栽缺少支撑：" + pos);
                }
            }
        }
        helper.assertTrue(absentPots > 10 && plantedPots > 10, "真实模板必须同时具有缺失与保留的花盆");
        int extraVines = 0;
        BoundingBox bounds = piece.getBoundingBox();
        for (BlockPos pos : BlockPos.betweenClosed(
                bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ())) {
            if (!level.getBlockState(pos).is(Blocks.VINE)) {
                continue;
            }
            boolean original = source.entrySet().stream()
                    .anyMatch(entry -> entry.getValue().is(Blocks.VINE)
                            && transformed(piece, entry.getKey()).equals(pos));
            if (!original) {
                extraVines++;
                helper.assertTrue(level.getBlockState(pos).canSurvive(level, pos), "新增藤蔓缺少叶子或上方藤蔓支撑：" + pos);
            }
        }
        helper.assertTrue(extraVines > 0, "树冠应当产生额外挂藤");
        AABB reach = AABB.of(bounds);
        helper.startSequence()
                .thenWaitUntil(() -> assertPaintings(helper, reach))
                .thenIdle(110)
                .thenExecute(() -> assertPaintings(helper, reach))
                .thenSucceed();
    }

    private static void verifyCrownChests(
            GameTestHelper helper, TwilightOakTreehousePiece piece, Map<BlockPos, BlockState> source) {
        int count = 0;
        Set<Long> seeds = new HashSet<>();
        for (var entry : source.entrySet()) {
            if (!entry.getValue().is(TFBlocks.TWILIGHT_OAK_CHEST.get())) {
                continue;
            }
            count++;
            BlockPos pos = transformed(piece, entry.getKey());
            helper.assertTrue(
                    helper.getLevel().getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest
                            && CROWN_LOOT.equals(chest.getLootTable()),
                    "树冠箱未绑定战利品表：" + pos);
            var chest = (RandomizableContainerBlockEntity) helper.getLevel().getBlockEntity(pos);
            helper.assertTrue(
                    chest.getLootTableSeed() != 0 && seeds.add(chest.getLootTableSeed()), "树冠箱的战利品种子重复或缺失：" + pos);
            chest.getItem(0);
            helper.assertFalse(chest.isEmpty(), "树冠箱首次开启后应有战利品：" + pos);
            helper.assertTrue(chest.getLootTable() == null, "开箱后应消耗战利品表：" + pos);
        }
        helper.assertTrue(count == 10, "树冠应有十个普通暮色橡木箱：" + count);
        helper.assertFalse(
                source.values().stream().anyMatch(state -> state.is(TFBlocks.TWILIGHT_OAK_TRAPPED_CHEST.get())),
                "树冠不得包含陷阱箱");
    }

    @GameTest(template = "ddt_treehouse_test", timeoutTicks = 240)
    public static void crownPlacesTheCompleteWaterFlowInFourRotations(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(32, 24, 32));
        Map<BlockPos, Integer> flow = Map.of(
                new BlockPos(25, 27, 25), 0,
                new BlockPos(26, 27, 25), 1,
                new BlockPos(27, 27, 25), 2,
                new BlockPos(27, 26, 25), 8,
                new BlockPos(27, 25, 25), 8,
                new BlockPos(27, 24, 25), 8,
                new BlockPos(27, 23, 25), 8);
        for (Rotation rotation : Rotation.values()) {
            var piece =
                    new TwilightOakTreehousePiece(level.getStructureManager(), Part.CROWN, center, rotation, 1, 19L);
            place(helper, piece, true);
            for (var entry : flow.entrySet()) {
                BlockPos pos = transformed(piece, entry.getKey());
                BlockState state = level.getBlockState(pos);
                helper.assertTrue(
                        state.is(Blocks.WATER)
                                && state.getValue(LiquidBlock.LEVEL).equals(entry.getValue()),
                        "树冠水流在旋转后缺失或液位错误：" + rotation + " " + pos);
            }
            BlockPos outlet = transformed(piece, new BlockPos(27, 22, 25));
            BlockState waterfall = level.getBlockState(outlet);
            helper.assertTrue(
                    waterfall.is(PortalWaterfall.BLOCK.get())
                            && waterfall.getValue(PortalWaterfallBlock.FLUID) == WaterfallFluid.WATER
                            && waterfall.getValue(PortalWaterfallBlock.LENGTH) == 16,
                    "树冠水流末端的瀑布方块缺失或状态错误：" + rotation + " " + outlet);
            helper.assertTrue(
                    level.getBlockEntity(outlet, PortalWaterfall.BLOCK_ENTITY.get())
                            .isPresent(),
                    "瀑布缺少渲染所需的方块实体：" + rotation + " " + outlet);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void crownLootRollsMultipleTravellersGearAndVariants(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LootTable table = level.getServer().reloadableRegistries().getLootTable(CROWN_LOOT);
        var params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                .create(LootContextParamSets.CHEST);
        Set<Item> expected = Set.of(
                TFItems.TRAVELLERS_GOGGLES.get(),
                TFItems.TRAVELLERS_VEST.get(),
                TFItems.TRAVELLERS_BELT.get(),
                TFItems.TRAVELLERS_BOOTS.get(),
                TFItems.TRAVELLERS_GLOVES.get(),
                TFItems.TRAVELLERS_WINGS.get());
        Set<Item> found = new HashSet<>();
        Set<Item> modified = new HashSet<>();
        Set<Integer> damageValues = new HashSet<>();
        boolean multiple = false;
        boolean sewnVest = false;
        for (long seed = 1; seed <= 384; seed++) {
            List<ItemStack> items = table.getRandomItems(params, seed);
            helper.assertFalse(items.isEmpty(), "地表战利品为空：" + seed);
            int gearCount = 0;
            for (ItemStack stack : items) {
                if (!expected.contains(stack.getItem())) {
                    continue;
                }
                gearCount++;
                found.add(stack.getItem());
                helper.assertTrue(stack.isEnchanted(), "旅行者装备缺少附魔：" + stack);
                ItemStack loaded = ItemStack.parse(level.registryAccess(), stack.save(level.registryAccess()))
                        .orElseThrow();
                helper.assertTrue(ItemStack.matches(stack, loaded), "旅行者装备存档重载后组件改变：" + stack);
                var gear = (TravellersModifiable) stack.getItem();
                long modifiers = TravellersModifiersManager.countInsertableModifiers(level.registryAccess(), stack);
                helper.assertTrue(modifiers <= gear.getModifierSlots(), "旅行者装备超出修饰符上限：" + stack);
                if (modifiers > 0) {
                    modified.add(stack.getItem());
                }
                if (stack.isDamageableItem()) {
                    helper.assertTrue(stack.getDamageValue() < stack.getMaxDamage(), "战利品装备已损坏：" + stack);
                    damageValues.add(stack.getDamageValue());
                }
                sewnVest |=
                        stack.is(TFItems.TRAVELLERS_VEST.get()) && stack.has(TFDataComponents.TRAVELLERS_HAS_GLOVES);
            }
            multiple |= gearCount > 1;
        }
        helper.assertTrue(found.equals(expected) && multiple, "箱子应能抽到全部六类装备，且单箱可抽到多件");
        helper.assertTrue(
                modified.equals(Set.of(
                        TFItems.TRAVELLERS_GOGGLES.get(), TFItems.TRAVELLERS_VEST.get(),
                        TFItems.TRAVELLERS_BOOTS.get(), TFItems.TRAVELLERS_WINGS.get())),
                "可修饰装备缺少变体");
        helper.assertTrue(sewnVest && damageValues.size() > 2, "战利品缺少缝有手套的马甲或随机耐久");
        helper.succeed();
    }

    /** 巨型睡莲由四片拼成，旋转后每片必须仍落在自己在旋转后网格里的那一角。 */
    @GameTest(template = "ddt_empty")
    public static void giantLilyPadPiecesStayInTheirQuadrantsUnderRotation(GameTestHelper helper) {
        Map<BlockPos, BlockState> source = new HashMap<>();
        for (var entry : states(Part.CROWN).entrySet()) {
            if (entry.getValue().is(twilightforest.init.TFBlocks.HUGE_LILY_PAD.get())) {
                source.put(entry.getKey(), entry.getValue());
            }
        }
        helper.assertTrue(source.size() == 4, "树冠模板应保存一整块巨型睡莲的四片，实际 " + source.size());
        Map<twilightforest.enums.HugeLilypadPiece, Vec3i> corners = Map.of(
                twilightforest.enums.HugeLilypadPiece.NW, new Vec3i(0, 0, 0),
                twilightforest.enums.HugeLilypadPiece.NE, new Vec3i(1, 0, 0),
                twilightforest.enums.HugeLilypadPiece.SE, new Vec3i(1, 0, 1),
                twilightforest.enums.HugeLilypadPiece.SW, new Vec3i(0, 0, 1));
        TwilightOakTreehouseProcessor processor = new TwilightOakTreehouseProcessor(7L);
        for (Rotation rotation : Rotation.values()) {
            StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation);
            Map<BlockPos, BlockState> placed = new HashMap<>();
            for (var entry : source.entrySet()) {
                var info = new StructureTemplate.StructureBlockInfo(entry.getKey(), entry.getValue(), null);
                var processed =
                        processor.process(helper.getLevel(), entry.getKey(), BlockPos.ZERO, info, info, settings, null);
                helper.assertTrue(processed != null, "巨型睡莲不得被处理器丢弃");
                BlockPos at = StructureTemplate.transform(entry.getKey(), Mirror.NONE, rotation, BlockPos.ZERO);
                helper.assertTrue(placed.put(at, processed.state()) == null, "四片旋转后不得重叠");
            }
            helper.assertTrue(placed.size() == 4, "旋转后应当仍有四片");
            int minX = placed.keySet().stream().mapToInt(BlockPos::getX).min().orElseThrow();
            int minZ = placed.keySet().stream().mapToInt(BlockPos::getZ).min().orElseThrow();
            for (var entry : placed.entrySet()) {
                BlockState state = entry.getValue();
                helper.assertTrue(state.is(twilightforest.init.TFBlocks.HUGE_LILY_PAD.get()), "旋转不得改变方块类型");
                helper.assertTrue(
                        state.getValue(twilightforest.block.HugeLilyPadBlock.FACING)
                                == rotation.rotate(Direction.SOUTH),
                        "巨型睡莲朝向应随模板旋转：" + rotation + "，实为 "
                                + state.getValue(twilightforest.block.HugeLilyPadBlock.FACING));
                Vec3i offset = new Vec3i(
                        entry.getKey().getX() - minX, 0, entry.getKey().getZ() - minZ);
                var expected = corners.entrySet().stream()
                        .filter(corner -> corner.getValue().equals(offset))
                        .map(Map.Entry::getKey)
                        .findFirst()
                        .orElseThrow();
                helper.assertTrue(
                        state.getValue(twilightforest.block.HugeLilyPadBlock.PIECE) == expected,
                        "巨型睡莲某片落在错误象限：" + rotation + " " + offset + "，预期 " + expected + "，实为 "
                                + state.getValue(twilightforest.block.HugeLilyPadBlock.PIECE));
            }
        }
        helper.succeed();
    }

    private static void assertPaintings(GameTestHelper helper, AABB reach) {
        List<Painting> paintings = helper.getLevel().getEntitiesOfClass(Painting.class, reach);
        helper.assertTrue(paintings.size() == 4, "树冠应保留四幅画且不得跨区块重复生成：" + paintings.size());
        for (Painting painting : paintings) {
            helper.assertTrue(painting.survives(), "画作缺少支撑或发生重叠：" + painting.blockPosition());
            var id = painting.getVariant().unwrapKey().orElseThrow().location();
            helper.assertTrue(
                    id.getNamespace().equals("minecraft") || id.getNamespace().equals("twilightforest"),
                    "树屋画作只能来自原版与暮色森林");
        }
    }

    private static BlockPos transformed(TwilightOakTreehousePiece piece, BlockPos local) {
        BlockPos origin = piece.anchor()
                .subtract(StructureTemplate.transform(
                        piece.part().anchor(), Mirror.NONE, piece.rotation(), BlockPos.ZERO));
        return StructureTemplate.transform(local, Mirror.NONE, piece.rotation(), BlockPos.ZERO)
                .offset(origin);
    }

    private static void place(GameTestHelper helper, TwilightOakTreehousePiece piece, boolean reverse) {
        ServerLevel level = helper.getLevel();
        BoundingBox fixture = BoundingBox.fromCorners(
                helper.absolutePos(BlockPos.ZERO), helper.absolutePos(new BlockPos(63, 63, 63)));
        BoundingBox box = piece.getBoundingBox();
        helper.assertTrue(
                fixture.isInside(box.minX(), box.minY(), box.minZ())
                        && fixture.isInside(box.maxX(), box.maxY(), box.maxZ()),
                "完整结构件必须落在测试场地内");
        List<ChunkPos> chunks = new ArrayList<>(ChunkPos.rangeClosed(
                        new ChunkPos(new BlockPos(box.minX(), 0, box.minZ())),
                        new ChunkPos(new BlockPos(box.maxX(), 0, box.maxZ())))
                .toList());
        if (reverse) {
            Collections.reverse(chunks);
        }
        StructurePieceSerializationContext context = StructurePieceSerializationContext.fromLevel(level);
        CompoundTag saved = piece.createTag(context);
        for (ChunkPos chunk : chunks) {
            BoundingBox area = new BoundingBox(
                    Math.max(fixture.minX(), chunk.getMinBlockX()),
                    fixture.minY(),
                    Math.max(fixture.minZ(), chunk.getMinBlockZ()),
                    Math.min(fixture.maxX(), chunk.getMaxBlockX()),
                    fixture.maxY(),
                    Math.min(fixture.maxZ(), chunk.getMaxBlockZ()));
            TwilightOakTreehousePiece loaded = new TwilightOakTreehousePiece(context, saved);
            loaded.postProcess(
                    guarded(level, area),
                    level.structureManager(),
                    level.getChunkSource().getGenerator(),
                    RandomSource.create(999),
                    area,
                    chunk,
                    piece.anchor());
        }
    }

    private static WorldGenLevel guarded(WorldGenLevel level, BoundingBox area) {
        return (WorldGenLevel) Proxy.newProxyInstance(
                WorldGenLevel.class.getClassLoader(), new Class<?>[] {WorldGenLevel.class}, (proxy, method, args) -> {
                    if (args != null
                            && args.length > 0
                            && args[0] instanceof BlockPos pos
                            && Set.of("getBlockState", "getFluidState", "getBlockEntity", "setBlock")
                                    .contains(method.getName())
                            && !area.isInside(pos)) {
                        throw new IllegalStateException("树屋越界访问：" + method.getName() + " " + pos + " " + area);
                    }
                    try {
                        return method.invoke(level, args);
                    } catch (InvocationTargetException error) {
                        throw error.getCause();
                    }
                });
    }
}
