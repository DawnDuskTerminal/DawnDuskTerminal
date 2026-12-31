package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.ghast.DroneFields;
import com.dawnduskterminal.modules.creature.ghast.GhastEliteTear;
import com.dawnduskterminal.modules.creature.ghast.GhastFruityEntity;
import com.dawnduskterminal.modules.creature.ghast.GhastFruityEntity.HeldBlock;
import com.dawnduskterminal.modules.creature.ghast.GhayelliupiterEntity;
import com.dawnduskterminal.modules.creature.ghast.content.Ghasbigail;
import com.dawnduskterminal.modules.creature.ghast.content.GhastFruity;
import com.dawnduskterminal.modules.creature.ghast.content.Ghayelliupiter;
import com.dawnduskterminal.modules.machine.content.DroneBuilt;
import com.dawnduskterminal.modules.machine.world.AntibuilderType2Field;
import com.dawnduskterminal.world.LocalSpawnLimit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class GhayelliupiterTests {
    private GhayelliupiterTests() {}

    @GameTest(template = "ddt_large", batch = "white_weather")
    public static void whiteWeatherAndFire(GameTestHelper h) {
        var level = h.getLevel();
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        var pos = h.absolutePos(new BlockPos(16, 8, 16));
        var shooter = h.spawnWithNoFreeWill(GhastFruity.GHASTFRUITY.get(), 16, 8, 16);
        for (String name : List.of("white_land", "polar_dawn_far_dry_high_ridge")) {
            var biome = biomes.getHolderOrThrow(
                    net.minecraft.resources.ResourceKey.create(Registries.BIOME, DawnDuskTerminal.id(name)));
            net.minecraft.server.commands.FillBiomeCommand.fill(
                    level, pos.offset(-8, -8, -8), pos.offset(8, 12, 8), biome);
            h.assertTrue(
                    com.dawnduskterminal.world.ChronoRain.weatherAt(level, pos)
                            == com.dawnduskterminal.world.ChronoRain.Weather.TEARS,
                    "两种白地均应启用独立的泪雨。");
            h.assertFalse(com.dawnduskterminal.world.ChronoRain.rainsAt(level, pos), "白地泪雨不得触发普通雨天判定。");
            h.assertTrue(
                    com.dawnduskterminal.modules.creature.ghast.GhastKin.usesCarminiteFire(shooter),
                    "进入白地的恶果应当使用砷铅铁火焰。");
        }
        var shot = new LargeFireball(level, shooter, new Vec3(1, 0, 0), 1);
        shot.setPos(pos.getCenter());
        var positions = new java.util.ArrayList<BlockPos>();
        for (int x = -4; x <= 4; x++)
            for (int z = -4; z <= 4; z++) {
                var at = pos.offset(x, 0, z);
                level.setBlockAndUpdate(at.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                positions.add(at);
            }
        var blast = new net.minecraft.world.level.Explosion(
                level,
                shot,
                pos.getX(),
                pos.getY(),
                pos.getZ(),
                1,
                true,
                net.minecraft.world.level.Explosion.BlockInteraction.KEEP);
        blast.getToBlow().addAll(positions);
        blast.finalizeExplosion(false);
        int count = 0;
        for (var at : positions) {
            var state = level.getBlockState(at);
            if (state.is(com.dawnduskterminal.modules.machine.content.CarminiteFire.BLOCK.get())) count++;
            else h.assertTrue(state.isAir(), "恶魂爆炸不得在白地留下原版火焰。");
        }
        h.assertTrue(count > 0, "白地爆炸应当实际点燃砷铅铁火焰。");
        h.succeed();
    }

    @GameTest(template = "ddt_large", batch = "carrier_population")
    public static void separateSpawnAreas(GameTestHelper h) {
        var level = h.getLevel();
        var at = h.absolutePos(new BlockPos(16, 12, 16));
        var nearby = h.makeMockPlayer(GameType.SURVIVAL);
        nearby.setPos(at.getCenter());
        var distant = h.makeMockPlayer(GameType.SURVIVAL);
        distant.setPos(at.getCenter().add(4096, 0, 0));
        int limit = GhayelliupiterEntity.NATURAL_CAP;
        h.assertTrue(
                limit == 1
                        && LocalSpawnLimit.hasRoom(
                                level, List.of(nearby), at, GhayelliupiterEntity.class, limit, m -> true),
                "空刷怪区应当有一个母机名额。");
        var mother = h.spawnWithNoFreeWill(Ghayelliupiter.MOTHER.get(), 16, 12, 16);
        h.assertFalse(
                LocalSpawnLimit.hasRoom(level, List.of(nearby), at, GhayelliupiterEntity.class, limit, m -> true),
                "已有母机应当占用当前刷怪区的名额。");
        h.assertTrue(
                LocalSpawnLimit.hasRoom(
                        level, List.of(distant), distant.blockPosition(), GhayelliupiterEntity.class, limit, m -> true),
                "同维度远处玩家的母机名额应当独立。");
        mother.discard();
        h.succeed();
    }

    @GameTest(template = "ddt_large", batch = "ghay_return")
    public static void idleFruityReturns(GameTestHelper h) {
        var level = h.getLevel();
        var mother = h.spawnWithNoFreeWill(Ghayelliupiter.MOTHER.get(), 2, 13, 16);
        var drone = GhastFruity.GHASTFRUITY.get().create(level);
        drone.setHeldBlock(HeldBlock.BUILDER);
        drone.setPos(mother.position().add(27, 0, 0));
        var carrier = new CompoundTag();
        mother.addAdditionalSaveData(carrier);
        carrier.putUUID("Drone0", drone.getUUID());
        carrier.putInt("Reserves", 5);
        mother.readAdditionalSaveData(carrier);
        var saved = new CompoundTag();
        drone.addAdditionalSaveData(saved);
        saved.putUUID("Carrier", mother.getUUID());
        drone.readAdditionalSaveData(saved);
        level.addFreshEntity(drone);
        h.runAfterDelay(16, () -> {
            h.assertTrue(drone.isAlive() && drone.distanceTo(mother) <= 24, "未索敌的持块子机应当返回母机附近。");
            drone.discard();
            mother.discard();
            h.succeed();
        });
    }

    @GameTest(template = "ddt_large", batch = "ghay_blast")
    public static void limitsBlockDamage(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(16, 12, 16));
        var shot = Ghayelliupiter.FIREBALL.get().create(level);
        shot.setPos(pos.getCenter());
        var stone = pos.east(2);
        level.setBlockAndUpdate(stone, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos.below(), net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState());
        var pig = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.PIG, 16, 12, 22);
        pig.setPos(pos.getCenter().add(0, 0, 6));
        pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
                .setBaseValue(100);
        pig.setHealth(100);
        com.dawnduskterminal.world.CarminiteBlast.fireball(level, shot, shot.getX(), shot.getY(), shot.getZ());
        h.assertTrue(
                level.getBlockState(stone).is(net.minecraft.world.level.block.Blocks.STONE), "威力 2 的方块射线不应击碎两格外的石头。");
        h.assertFalse(
                level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.GLASS), "近处玻璃应当承受原版方块爆炸。");
        h.assertTrue(Math.abs(pig.getHealth() - 67.5F) < .01, "距爆心六格的无遮挡目标应受到一次威力 6 的爆炸伤害，剩余生命值为 " + pig.getHealth());
        h.succeed();
    }

    @GameTest(template = "ddt_large", batch = "carrier_idle")
    public static void idleDoesNotLaunch(GameTestHelper h) {
        var mother = Ghayelliupiter.MOTHER.get().create(h.getLevel());
        mother.setPos(h.absolutePos(new BlockPos(16, 14, 16)).getCenter());
        var data = new CompoundTag();
        mother.addAdditionalSaveData(data);
        data.putInt("LaunchDelay", 1);
        mother.readAdditionalSaveData(data);
        h.getLevel().addFreshEntity(mother);
        h.runAfterDelay(6, () -> {
            h.assertTrue(
                    mother.getTarget() == null
                            && java.util.stream.IntStream.range(0, 4).noneMatch(mother::animating),
                    "母机在没有目标时不得开始召唤。");
            mother.discard();
            h.succeed();
        });
    }

    @GameTest(template = "ddt_large", batch = "drone_shot")
    public static void droneFires(GameTestHelper h) {
        var level = h.getLevel();
        var drone = Ghasbigail.DRONE.get().create(level);
        drone.setPos(h.absolutePos(new BlockPos(16, 10, 5)).getCenter());
        var target = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.PIG, 16, 10, 27);
        drone.setTarget(target);
        level.addFreshEntity(drone);
        h.runAfterDelay(24, () -> {
            var shots = level.getEntitiesOfClass(
                    LargeFireball.class, drone.getBoundingBox().inflate(15), s -> s.getOwner() == drone);
            h.assertTrue(shots.size() == 1, "Ghasbigail 应当在蓄力后发射一枚火球。");
            shots.getFirst().discard();
            drone.discard();
            h.succeed();
        });
    }

    @GameTest(template = "ddt_large", batch = "white_land_tears")
    public static void rainHitsFirstSurface(GameTestHelper h) {
        var level = h.getLevel();
        var pig = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.PIG, 12, 4, 12);
        GhastEliteTear.spawnWeather(level, pig.position().add(0, 12, 0));
        h.runAfterDelay(10, () -> {
            h.assertTrue(pig.getHealth() < pig.getMaxHealth(), "自然泪雨应当能够命中露天生物。");
            h.succeed();
        });
    }

    @GameTest(template = "ddt_large", batch = "white_land_tear_kin")
    public static void rainTearPassesThroughKin(GameTestHelper h) {
        var level = h.getLevel();
        var pig = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.PIG, 12, 4, 12);
        var drone = h.spawnWithNoFreeWill(Ghasbigail.DRONE.get(), 12, 7, 12);
        float before = drone.getHealth();
        GhastEliteTear.spawnWeather(level, pig.position().add(0, 14, 0));
        h.runAfterDelay(12, () -> {
            h.assertTrue(drone.isAlive() && drone.getHealth() == before, "白地泪滴应当穿过恶魂同族并不造成伤害。");
            h.assertTrue(pig.getHealth() < pig.getMaxHealth(), "穿过同族后的白地泪滴仍应命中下方非同类生物。");
            h.succeed();
        });
    }

    // 泪滴出生点距目标的水平距离可达约 18.2 格。复用 64 格空模板，确保整条轨迹均在执行实体刻的区块内。
    @GameTest(template = "ddt_treehouse_test", batch = "player_tear_kin")
    public static void playerWeaponTearDamagesKin(GameTestHelper h) {
        var level = h.getLevel();
        var drone = h.spawnWithNoFreeWill(Ghasbigail.DRONE.get(), 24, 8, 24);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(drone.position());
        float before = drone.getHealth();
        GhastEliteTear.spawnRain(level, player, drone.position(), true);
        h.runAfterDelay(30, () -> {
            h.assertTrue(drone.getHealth() < before, "玩家武器射出的泪滴不属于恶魂同族，应当能够伤害同族生物。");
            player.discard();
            h.succeed();
        });
    }

    @GameTest(template = "ddt_large", batch = "ghay_deflect")
    public static void reflectsSiblingFireballs(GameTestHelper h) {
        var level = h.getLevel();
        var mother = h.spawnWithNoFreeWill(Ghayelliupiter.MOTHER.get(), 16, 12, 16);
        var other = h.spawnWithNoFreeWill(Ghayelliupiter.MOTHER.get(), 4, 12, 16);
        var shot = Ghayelliupiter.FIREBALL.get().create(level);
        shot.setOwner(other);
        shot.setDeltaMovement(1, 0, 0);
        var hit = new ProjectileImpactEvent(shot, new EntityHitResult(mother));
        NeoForge.EVENT_BUS.post(hit);
        h.assertTrue(
                hit.isCanceled()
                        && shot.getOwner() == mother
                        && shot.getDeltaMovement().x < 0
                        && !shot.getBoundingBox().intersects(mother.getBoundingBox()),
                "母机必须取消同类火球的撞击，并将其反射至碰撞箱之外。");
        var target = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.PIG, 16, 12, 28);
        mother.setTarget(target);
        var vanilla = new LargeFireball(level, other, new Vec3(1, 0, 0), 1);
        var second = new ProjectileImpactEvent(vanilla, new EntityHitResult(mother));
        NeoForge.EVENT_BUS.post(second);
        h.assertTrue(
                second.isCanceled() && vanilla.getOwner() == mother && vanilla.getDeltaMovement().z > 0,
                "存在目标时应当将普通恶魂火球反射至目标。");
        h.succeed();
    }

    @GameTest(template = "ddt_large", batch = "ghay_tear")
    public static void allGhastsIgnoreTearAndSplash(GameTestHelper h) {
        var level = h.getLevel();
        var mother = h.spawnWithNoFreeWill(Ghayelliupiter.MOTHER.get(), 16, 16, 16);
        var child = h.spawnWithNoFreeWill(Ghasbigail.DRONE.get(), 16, 6, 16);
        var fruity = h.spawnWithNoFreeWill(GhastFruity.GHASTFRUITY.get(), 17, 5, 16);
        fruity.setHeldBlock(HeldBlock.BUILDER);
        var data = new CompoundTag();
        mother.addAdditionalSaveData(data);
        data.putUUID("Drone0", child.getUUID());
        data.putUUID("Drone1", fruity.getUUID());
        data.putInt("Reserves", 4);
        mother.readAdditionalSaveData(data);
        var unrelated = h.spawnWithNoFreeWill(Ghasbigail.DRONE.get(), 16, 3, 16);
        var pig = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.PIG, 16, 2, 16);
        GhastEliteTear.spawn(level, mother, child.position().add(0, 4, 0));
        var tear = level.getEntitiesOfClass(
                        GhastEliteTear.class, child.getBoundingBox().inflate(6), t -> t.getOwner() == mother)
                .getFirst();
        for (int i = 0; i < 8 && !tear.isRemoved(); i++) tear.tick();
        h.assertTrue(
                unrelated.getHealth() == unrelated.getMaxHealth() && pig.getHealth() < pig.getMaxHealth(),
                "泪滴应当穿过非所属子机并命中下方的猪。");
        h.assertTrue(
                child.getHealth() == child.getMaxHealth() && fruity.getHealth() == fruity.getMaxHealth(),
                "所属两类子机均应免受泪滴直接伤害与范围伤害。");
        h.succeed();
    }

    @GameTest(template = "ddt_large", batch = "ghay_carrier")
    public static void launchAndReplace(GameTestHelper h) {
        var level = h.getLevel();
        var mother = Ghayelliupiter.MOTHER.get().create(level);
        mother.setPos(h.absolutePos(new BlockPos(16, 14, 16)).getCenter());
        h.assertTrue(
                mother.getMaxHealth() == 300 && mother.getArmorValue() == 10 && !mother.requiresCustomPersistence(),
                "母机属性应当符合设定，未交战时遵循原版距离消失规则。");
        for (String id : List.of("white_land", "polar_dawn_far_dry_high_ridge")) {
            var biome = level.registryAccess().registryOrThrow(Registries.BIOME).get(DawnDuskTerminal.id(id));
            h.assertFalse(biome.hasPrecipitation(), id + " 不应启用原版普通降雨。");
            h.assertTrue(
                    biome.getMobSettings().getMobs(MobCategory.MONSTER).unwrap().stream()
                            .anyMatch(s -> s.type == mother.getType() && s.minCount == 1 && s.maxCount == 1),
                    id + " 应当允许单只母机生成。");
        }
        var data = new CompoundTag();
        mother.addAdditionalSaveData(data);
        data.putInt("Reserves", 5);
        data.putInt("LaunchDelay", 1);
        data.putIntArray("Arms", new int[] {45, 0, 0, 0});
        mother.readAdditionalSaveData(data);
        var enemy = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.PIG, 16, 14, 29);
        mother.setTarget(enemy);
        h.assertTrue(mother.requiresCustomPersistence(), "交战中的母机不得自然消失。");
        level.addFreshEntity(mother);
        h.runAfterDelay(5, () -> {
            var drones = level.getEntitiesOfClass(
                    GhastFruityEntity.class, mother.getBoundingBox().inflate(15), d -> mother.owns(d.getUUID()));
            h.assertTrue(drones.size() == 1, "触须应当释放一架子机。");
            int active = 0;
            for (int arm = 1; arm < 4; arm++) {
                if (mother.animating(arm)) active++;
            }
            h.assertTrue(mother.animating(0) && active == 1, "第一条触须仍在运动时，母机应当仅启动一条空闲触须。");
            h.assertTrue(drones.getFirst().isNoAi() && drones.getFirst().distanceTo(mother) < 7, "子机应先随触须从近处向外运动。");
        });
        h.runAfterDelay(18, () -> {
            var drone = level.getEntitiesOfClass(
                            GhastFruityEntity.class, mother.getBoundingBox().inflate(20), d -> mother.owns(d.getUUID()))
                    .getFirst();
            h.assertTrue(!drone.isNoAi() && drone.distanceTo(mother) > 8, "子机应在触须外摆完成后脱离并启用自主飞行。");
            drone.discard();
        });
        h.runAfterDelay(25, () -> {
            var saved = new CompoundTag();
            mother.addAdditionalSaveData(saved);
            h.assertTrue(
                    !saved.hasUUID("Drone0") && saved.getInt("Production") >= 390 && saved.getInt("Production") <= 600,
                    "损失子机后应当逐架补员。");
            mother.discard();
            h.succeed();
        });
    }

    @GameTest(template = "ddt_large", batch = "ghay_carrier_chunks")
    public static void carrierRecordsDrawingDroneChunkImmediately(GameTestHelper h) {
        var level = h.getLevel();
        var mother = Ghayelliupiter.MOTHER.get().create(level);
        var drone = GhastFruity.GHASTFRUITY.get().create(level);
        BlockPos center = h.absolutePos(new BlockPos(16, 14, 16));
        int boundaryX = Math.floorDiv(center.getX() + 8, 16) * 16;
        // 第四条触须从第 2 刻到第 3 刻的横向偏移由 0.98 格增至 1.03 格。
        mother.setPos(boundaryX - 1, center.getY(), center.getZ());
        mother.yBodyRot = 0;
        drone.setPos(mother.position().add(.98, -3.10 - drone.getBbHeight() / 2, .98));
        long before = ChunkPos.asLong(drone.blockPosition());
        CompoundTag data = new CompoundTag();
        mother.addAdditionalSaveData(data);
        data.putUUID("Drone0", drone.getUUID());
        data.putLongArray("DroneChunks", new long[] {before});
        mother.readAdditionalSaveData(data);
        CompoundTag droneData = drone.saveWithoutId(new CompoundTag());
        droneData.putUUID("Carrier", mother.getUUID());
        droneData.putInt("DrawArm", 3);
        droneData.putInt("DrawTime", 2);
        drone.load(droneData);
        drone.setNoAi(true);
        level.addFreshEntity(mother);
        level.addFreshEntity(drone);

        drone.tick();
        long after = ChunkPos.asLong(drone.blockPosition());
        h.assertTrue(before != after && drone.isNoAi(), "子机应在触须抽出期间跨越区块边界。");
        CompoundTag saved = new CompoundTag();
        mother.addAdditionalSaveData(saved);
        long[] chunks = saved.getLongArray("DroneChunks");
        h.assertTrue(chunks.length == 1 && chunks[0] == after, "母机应在子机跨越区块边界的当刻记录新区块。");
        var restored = Ghayelliupiter.MOTHER.get().create(level);
        restored.readAdditionalSaveData(saved);
        h.assertTrue(restored.owns(drone.getUUID()), "恢复存档后，母机应保留子机的归属关系。");
        drone.discard();
        mother.discard();
        h.succeed();
    }

    @GameTest(template = "ddt_large", batch = "ghay_carrier_chunks")
    public static void carrierKeepsDronesInUnloadedChunks(GameTestHelper h) {
        var level = h.getLevel();
        var mother = Ghayelliupiter.MOTHER.get().create(level);
        mother.setPos(h.absolutePos(new BlockPos(16, 14, 16)).getCenter());
        long loadedChunk = ChunkPos.asLong(mother.blockPosition());
        h.assertTrue(level.areEntitiesLoaded(loadedChunk), "test chunk entities must be loaded");
        UUID far = UUID.randomUUID();
        UUID gone = UUID.randomUUID();
        CompoundTag data = new CompoundTag();
        mother.addAdditionalSaveData(data);
        data.putUUID("Drone0", far);
        data.putUUID("Drone1", gone);
        data.putLongArray("DroneChunks", new long[] {ChunkPos.asLong(9999, 9999), loadedChunk});
        data.putInt("Reserves", 0);
        data.putInt("Production", 999999);
        data.putInt("LaunchDelay", 999);
        data.putInt("FireDelay", 999);
        data.putIntArray("Arms", new int[4]);
        mother.readAdditionalSaveData(data);
        level.addFreshEntity(mother);
        h.runAfterDelay(25, () -> {
            h.assertTrue(mother.owns(far), "unloaded drone chunk must keep ownership");
            h.assertTrue(!mother.owns(gone), "loaded chunk with missing drone must drop ownership");
            mother.discard();
            h.succeed();
        });
    }

    @GameTest(template = "ddt_large", batch = "drone_carrier_chunks", timeoutTicks = 140)
    public static void droneWaitsForUnloadedCarrierChunk(GameTestHelper h) {
        var level = h.getLevel();
        var waiting = GhastFruity.GHASTFRUITY.get().create(level);
        waiting.setPos(h.absolutePos(new BlockPos(8, 16, 8)).getCenter());
        CompoundTag waitingData = waiting.saveWithoutId(new CompoundTag());
        waitingData.putUUID("Carrier", UUID.randomUUID());
        waitingData.putLong("CarrierChunk", ChunkPos.asLong(9999, 9999));
        waiting.load(waitingData);
        waiting.setNoAi(true);
        level.addFreshEntity(waiting);
        var orphan = GhastFruity.GHASTFRUITY.get().create(level);
        orphan.setPos(h.absolutePos(new BlockPos(24, 16, 24)).getCenter());
        CompoundTag orphanData = orphan.saveWithoutId(new CompoundTag());
        orphanData.putUUID("Carrier", UUID.randomUUID());
        orphanData.putLong("CarrierChunk", ChunkPos.asLong(orphan.blockPosition()));
        orphan.load(orphanData);
        orphan.setNoAi(true);
        level.addFreshEntity(orphan);
        h.runAfterDelay(115, () -> {
            h.assertTrue(!waiting.isRemoved(), "drone must wait while its carrier chunk is unloaded");
            h.assertTrue(orphan.isRemoved(), "drone must discard once a loaded carrier chunk lacks the carrier");
            waiting.discard();
            h.succeed();
        });
    }

    @GameTest(template = "ddt_large", batch = "ghay_fire")
    public static void muzzleAndAim(GameTestHelper h) {
        var level = h.getLevel();
        var mother = Ghayelliupiter.MOTHER.get().create(level);
        mother.setPos(h.absolutePos(new BlockPos(16, 14, 10)).getCenter());
        var target = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(level);
        target.setPos(mother.position().add(0, 0, 15));
        target.setNoAi(true);
        level.addFreshEntity(target);
        var data = new CompoundTag();
        mother.addAdditionalSaveData(data);
        data.putInt("FireDelay", 1);
        mother.readAdditionalSaveData(data);
        mother.setTarget(target);
        level.addFreshEntity(mother);
        h.runAfterDelay(2, () -> {
            var shots = level.getEntitiesOfClass(
                    com.dawnduskterminal.modules.creature.ghast.CarminiteFireball.class,
                    mother.getBoundingBox().inflate(5),
                    s -> s.getOwner() == mother);
            h.assertTrue(shots.size() == 1 && mother.isCharging(), "一次射击只能发出一枚火球，并且必须显示射击层。");
            var shot = shots.getFirst();
            h.assertTrue(
                    shot.getItem().is(com.dawnduskterminal.modules.material.content.Materials.CARMINITE_BALL.get()),
                    "母机火球应当使用砷铅铁球的贴图。");
            var muzzle = mother.position().add(1.75, 1.5, 4);
            var aim = target.getBoundingBox().getCenter().subtract(muzzle).normalize();
            h.assertTrue(
                    shot.position().subtract(muzzle).cross(aim).length() < .2
                            && shot.getDeltaMovement().normalize().dot(aim) > .999,
                    "火球的轨迹应当经过开火枢轴与目标中心。");
            shot.discard();
            target.discard();
            mother.discard();
            h.succeed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "ghay_fields")
    public static void fieldsAndPassage(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(5, 5, 5));
        var drone = GhastFruity.GHASTFRUITY.get().create(level);
        drone.setHeldBlock(HeldBlock.ANTI_BUILDER);
        drone.setPos(pos.getCenter());
        level.addFreshEntity(drone);
        h.assertTrue(
                AntibuilderType2Field.covers(level, pos.east(8)) && !AntibuilderType2Field.covers(level, pos.east(9)),
                "移动反建器应当使用八格半径。");
        var corner = pos.offset(8, 8, 8);
        h.assertTrue(AntibuilderType2Field.covers(level, corner), "移动反建器应当覆盖立方体的角点。");
        var victim = net.minecraft.world.entity.EntityType.PIG.create(level);
        victim.setPos(pos.west(3).getCenter());
        h.assertFalse(DroneFields.blocksAttack(level, pos, 0, victim), "移动反建器不应阻止攻击。");
        var moved = pos.offset(16, 0, -16);
        drone.setPos(moved.getCenter());
        h.assertTrue(DroneFields.coversAntiBuilder(level, moved, 0), "跨区块定位后，反建器场应当立即生效。");
        h.assertFalse(DroneFields.coversAntiBuilder(level, pos, 0), "原位置不应再受反建器场影响。");
        drone.setHeldBlock(HeldBlock.FIELD_065);
        h.assertFalse(DroneFields.active(level), "切换持块后，原区块与当前区块均不应残留反建器场。");
        h.assertTrue(DroneFields.blocksAttack(level, moved, 0, victim), "切换持块后，065 应当立即生效。");
        drone.setPos(pos.getCenter());
        h.assertTrue(DroneFields.blocksAttack(level, pos, 0, victim), "返回原区块后，065 应当立即生效。");
        drone.setHeldBlock(HeldBlock.NONE);
        h.assertFalse(DroneFields.blocksAttack(level, pos, 0, victim), "放下方块后，065 应当立即失效。");
        drone.setHeldBlock(HeldBlock.ANTI_BUILDER);
        h.assertTrue(DroneFields.active(level), "重新持有反建器后，反建器场应当恢复。");
        drone.discard();
        h.assertFalse(DroneFields.active(level), "移除最后一架持有反建器的子机后，反建器场应当关闭。");
        h.assertFalse(AntibuilderType2Field.covers(level, pos.east(8)), "子机移除后场应当消失。");
        var shield = GhastFruity.GHASTFRUITY.get().create(level);
        shield.setHeldBlock(HeldBlock.FIELD_065);
        shield.setPos(pos.getCenter());
        level.addFreshEntity(shield);
        var attacker = net.minecraft.world.entity.EntityType.PIG.create(level);
        attacker.setPos(pos.east(4).getCenter());
        h.assertFalse(DroneFields.coversAntiBuilder(level, pos, 0), "移动的 065 不应产生反建器场。");
        h.assertTrue(DroneFields.blocksAttack(level, corner, 8, victim), "移动的 065 应当阻止从角点发出的攻击。");
        h.assertFalse(DroneFields.blocksAttack(level, pos, 0, shield), "移动的 065 不应保护自身。");
        var source = level.damageSources().mobAttack(attacker);
        h.assertFalse(victim.hurt(source, 2), "移动的 065 应当阻止范围内发出的攻击。");
        h.assertTrue(shield.hurt(source, 2), "持有 065 的子机必须可以受到攻击。");
        shield.discard();
        var built = DroneBuilt.BLOCK.get().defaultBlockState();
        var child = Ghasbigail.DRONE.get().create(level);
        var shot = new LargeFireball(level, child, new net.minecraft.world.phys.Vec3(1, 0, 0), 1);
        h.assertTrue(
                built.getCollisionShape(level, pos, CollisionContext.of(child)).isEmpty()
                        && built.getCollisionShape(level, pos, CollisionContext.of(shot))
                                .isEmpty()
                        && !built.getCollisionShape(level, pos).isEmpty(),
                "临时构建方块应当允许敌怪及其射弹通过。");
        level.setBlockAndUpdate(pos, built);
        h.runAfterDelay(75, () -> {
            h.assertTrue(level.isEmptyBlock(pos), "临时构建方块应当自行消失。");
            h.succeed();
        });
    }
}
