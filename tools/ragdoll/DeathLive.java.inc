package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.content.ForestRanger;
import com.dawnduskterminal.modules.creature.content.Ghasbigail;
import com.dawnduskterminal.modules.creature.content.GhasbigailCorpse;
import com.dawnduskterminal.modules.creature.content.Ghaslime;
import com.dawnduskterminal.modules.creature.content.GhaslimeCorpse;
import com.dawnduskterminal.modules.creature.content.GhaslimeHatchlingCorpse;
import com.dawnduskterminal.modules.creature.content.GhastElite;
import com.dawnduskterminal.modules.creature.content.GhastFruity;
import com.dawnduskterminal.modules.creature.content.Ghayelliupiter;
import com.dawnduskterminal.modules.creature.content.GhayelliupiterCorpse;
import com.dawnduskterminal.modules.creature.content.GoblinKnight;
import com.dawnduskterminal.modules.creature.content.LivingArmor;
import com.dawnduskterminal.modules.creature.content.TestGhast592;
import com.dawnduskterminal.modules.creature.content.TowerGhast;
import com.dawnduskterminal.modules.creature.content.VirtualImage;
import com.dawnduskterminal.modules.creature.network.RagdollClients;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobSplitEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@EventBusSubscriber(modid = "dawnduskterminal")
public class Live {
    static PrintWriter log(String file) {
        try {
            return new PrintWriter(Files.newBufferedWriter(Path.of(file)), true);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static final PrintWriter poses = log("poses.csv"), frames = log("frames.tsv"), trace = log("death.tsv");
    static final PrintWriter phases = log("phases.tsv");
    public static final PrintWriter bounds = log("bounds.tsv"), tickets = log("tickets.tsv");
    public static final Map<Integer, UUID> handshakes = new HashMap<>();
    static final Set<String> captured = new HashSet<>();
    static final String ENGINE = "ENGINE_ID";
    static final String SIDE = "SIDE_ID";
    static final boolean SERVER = SIDE.equals("server");
    static final PrintWriter solvers = log("solvers.tsv");
    static final int Y = 100, MOTHER = 9, HIGH = 21, COUNT = SERVER ? HIGH : HIGH + 1;
    public static final int SKY = 2048;
    public static final PrintWriter particles = log("particles.tsv"), splits = log("splits.tsv");
    static final Map<UUID, List<? extends Mob>> children = new HashMap<>();
    public static final int BARRIER_X = 6, BARRIER_Z = -10;
    static int frame, captureAt, drawnAt, warm, age, index, connection;
    static Mob source, blocked;
    static int blockedAt;
    static RagdollCorpseEntity body;
    static ServerPlayer first, second;
    static boolean resting, offline, joined, expired;
    static long born;

    static void phase(UUID id, String event, long time, Object detail) {
        phases.println(id + "\t" + event + "\t" + time + "\t" + detail);
    }

    public static void signal(String name, UUID id) {
        try {
            Files.createFile(Path.of(name + "-" + id));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void redstone(UUID id, net.minecraft.world.level.Level level,
            net.minecraft.core.particles.ParticleOptions dust, double x, double y, double z,
            double dx, double dy, double dz) {
        if (!level.isClientSide || id == null || !Double.isFinite(x + y + z))
            throw new IllegalStateException("红石粒子缺少客户端遗体或坐标无效。");
        level.addParticle(dust, x, y, z, dx, dy, dz);
        particles.println(id + "\t" + frame + "\t" + connection + "\t" + y);
    }

    static boolean both(String name) {
        String file = name + "-" + source.getUUID();
        return Files.exists(Path.of("../client1", file)) && Files.exists(Path.of("../client2", file));
    }

    public static void record(UUID id, String event, String detail) {
        trace.println(id + "\t" + event + "\t" + frame + "\t" + detail);
        if (event.equals("terrain")) captured.add(id + ":rejected");
        if ((event.equals("local") || event.equals("corpse") || event.equals("retained")
                        || event.equals("original") && captured.contains(id + ":rejected"))
                && captured.add(id + ":" + event)) captureAt = frame;
    }

    public static void model(Mob mob, boolean active, String file) {
        if (!mob.isDeadOrDying() && !mob.isRemoved()) return;
        var kind = RagdollBackend.Kind.of(mob);
        if (kind == null) return;
        String event = !active ? "original" : mob.isRemoved() ? "retained" : "local";
        record(mob.getUUID(), event, file + "\t" + kind + "\t" + kind.appearance(mob));
    }

    public static void draw(RagdollCorpseEntity corpse, String file) {
        var pose = corpse.currentPose();
        drawnAt = frame;
        record(pose.source(), "corpse", file + "\t" + pose.skeleton().id() + "\t" + pose.appearance()
                + "\t" + corpse.getUUID() + "\t" + corpse.tickCount + "\t" + connection + "\t" + pose.still());
    }

    private static void rejectVariants(ServerLevel level) {
        var baby = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        baby.setBaby(true);
        if (!baby.isBaby() || RagdollBackend.Kind.of(baby) != null || RagdollPhysicsWorld.supported(baby))
            throw new IllegalStateException("幼年僵尸未被拒绝。");
        for (Mob mob : List.<Mob>of(net.minecraft.world.entity.EntityType.ZOMBIE.create(level),
                twilightforest.init.TFEntities.LOYAL_ZOMBIE.get().create(level))) {
            mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE).setBaseValue(1.5);
            if (mob.getScale() == 1 || RagdollBackend.Kind.of(mob) != null || RagdollPhysicsWorld.supported(mob))
                throw new IllegalStateException("非标准缩放的僵尸未被拒绝。");
        }
    }

    private static Mob create(ServerLevel level) {
        return switch (index) {
            case 0, 1, 2 -> {
                var mob = ForestRanger.FOREST_RANGER.get().create(level);
                mob.setAppearance(ForestRangerEntity.Appearance.values()[index]);
                yield mob;
            }
            case 3 -> {
                var mob = LivingArmor.LIVING_ARMOR.get().create(level);
                mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                mob.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                mob.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
                yield mob;
            }
            case 4 -> GhastElite.GHAST_ELITE.get().create(level);
            case 5, 6 -> {
                var mob = GhastFruity.GHASTFRUITY.get().create(level);
                if (index == 6) mob.setHeldBlock(GhastFruityEntity.HeldBlock.ENCASED_FIRE_JET);
                yield mob;
            }
            case 7 -> {
                var mob = VirtualImage.VIRTUAL_IMAGE.get().create(level);
                mob.setSizeScale(1);
                yield mob;
            }
            case 8 -> TowerGhast.TOWER_GHAST.get().create(level);
            case 16 -> TestGhast592.ENTITY.get().create(level);
            case 17, 18, 19, 20 -> {
                var mob = GoblinKnight.ENTITY.get().create(level);
                var tag = new net.minecraft.nbt.CompoundTag();
                mob.addAdditionalSaveData(tag);
                tag.putByte("Appearance", (byte) (index - 17));
                mob.readAdditionalSaveData(tag);
                mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(twilightforest.init.TFItems.KNIGHTMETAL_SWORD.get()));
                mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(twilightforest.init.TFItems.KNIGHTMETAL_SHIELD.get()));
                yield mob;
            }
            case MOTHER -> Ghayelliupiter.MOTHER.get().create(level);
            case 10 -> Ghasbigail.DRONE.get().create(level);
            case 11, 12 -> {
                var slime = Ghaslime.ENTITY.get().create(level);
                slime.setSize(index == 11 ? 2 : 4, true);
                yield slime;
            }
            case 13, HIGH -> Ghaslime.HATCHLING.get().create(level);
            case 14, 15 -> {
                Mob mob = index == 14 ? net.minecraft.world.entity.EntityType.ZOMBIE.create(level)
                        : twilightforest.init.TFEntities.LOYAL_ZOMBIE.get().create(level);
                var kind = index == 14 ? RagdollBackend.Kind.ZOMBIE : RagdollBackend.Kind.LOYAL_ZOMBIE;
                if (RagdollBackend.Kind.of(mob) != kind) throw new IllegalStateException("僵尸不是标准成年变体。");
                mob.setLeftHanded(false);
                mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                yield mob;
            }
            default -> throw new IllegalStateException("未知测试场景：" + index);
        };
    }

    // 等待原版分裂及幼体替换完成，确认子代已经入世后再移除，避免触发第二次死亡或干扰求解。
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void split(MobSplitEvent event) {
        if (!(event.getParent() instanceof GhaslimeEntity parent) || parent.level().isClientSide) return;
        if ((parent != source && parent != blocked) || event.getChildren().size() < 2 || event.getChildren().size() > 4
                || children.put(parent.getUUID(), List.copyOf(event.getChildren())) != null)
            throw new IllegalStateException("史莱姆分裂来源或子代数量异常。");
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void removeChildren(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level != level.getServer().overworld()) return;
        children.forEach((parent, offspring) -> {
            for (Mob child : offspring) {
                boolean valid = index == 11 ? child instanceof GhaslimeHatchling
                        : child instanceof GhaslimeEntity slime && slime.getSize() == 2;
                if (!valid || !child.isAlive() || level.getEntity(child.getUUID()) != child)
                    throw new IllegalStateException("分裂子代类型、尺寸或入世状态错误。");
                child.discard();
                if (!child.isRemoved()) throw new IllegalStateException("分裂子代尚未移除。");
                splits.println(parent + "\t" + child.getUUID() + "\t" + BuiltInRegistries.ENTITY_TYPE.getKey(child.getType()));
            }
        });
        children.clear();
    }

    private static int height() {
        return switch (index) {
            case 4 -> 12;
            // 恶果的飘带须在第八刻缓降采样完成后才接触平台。
            case 5, 6 -> 3;
            case MOTHER -> 24;
            case 10 -> 4;
            case HIGH -> SKY - Y;
            default -> 2;
        };
    }

    private static void kill(ServerLevel level, Mob mob) {
        if (mob instanceof GhasbigailEntity drone && drone.getHeldBlock() != GhastFruityEntity.HeldBlock.NONE)
            throw new IllegalStateException("无人机意外持块。");
        if (!mob.hurt(level.damageSources().genericKill(), 10000) || !mob.isDeadOrDying())
            throw new IllegalStateException("未发生真实死亡：" + index);
    }

    private static void command(MinecraftServer server, String text, int expected) throws Exception {
        int actual = server.getCommands().getDispatcher().execute("ddt " + text, server.createCommandSourceStack());
        if (actual != expected) throw new IllegalStateException(text + ": " + actual);
    }

    private static void select(MinecraftServer server) throws Exception {
        var settings = RagdollSettings.get(server);
        command(server, "ragdoll mode off", 1);
        command(server, "ragdoll mode " + SIDE, 1);
        command(server, "ragdoll status", 1);
        if (SERVER) command(server, "ragdoll lifetime 14", 1);
        Files.writeString(Path.of("status.txt"), settings.status(server));
        var tag = settings.save(new net.minecraft.nbt.CompoundTag(), null);
        var saved = RagdollSettings.load(tag);
        if (!saved.mode().id().equals(SIDE)) throw new IllegalStateException("模式切换结果未保存。");
        Files.writeString(Path.of("switch.txt"), "mode:" + saved.mode().id() + ":" + ENGINE);
    }

    private static void reject(MinecraftServer server, String phase) throws Exception {
        command(server, "ragdoll mode " + (SERVER ? "client" : "server"), 0);
        var settings = RagdollSettings.get(server);
        var decision = settings.decide(server, RagdollBackend.Kind.of(source));
        if (!decision.backend().id().equals(ENGINE) || !decision.route().id().equals(SIDE))
            throw new IllegalStateException("被拒绝的切换改变了路由。");
        record(source.getUUID(), phase, decision.route().id() + "\t" + decision.backend().id());
    }

    private static void measure(UUID id, long tick, boolean sleeping) {
        var shapes = body.collisionShapes();
        var skeleton = body.currentPose().skeleton();
        if (shapes.size() != skeleton.size() || shapes.size() != body.currentPose().parts().size())
            throw new IllegalStateException("碰撞形状与同步段数不符。");
        var lows = new StringBuilder();
        double weighted = 0, mass = 0;
        for (int i = 0; i < shapes.size(); i++) {
            var box = shapes.get(i).bounds();
            double weight = skeleton.bone(i).shape().mass();
            weighted += box.getCenter().y * weight;
            mass += weight;
            lows.append("\t").append(box.minY);
        }
        bounds.println(id + "\t" + tick + "\t" + sleeping + "\t" + weighted / mass + lows);
    }

    private static void track(ServerLevel level, ServerPlayer observer) {
        UUID id = source.getUUID();
        long now = level.getGameTime();
        if (body == null) {
            var bodies = level.getEntitiesOfClass(RagdollCorpseEntity.class, AABB.ofSize(source.position(), 48, 48, 48));
            if (bodies.size() != 1) throw new IllegalStateException("未生成唯一的服务端遗体。");
            body = bodies.getFirst();
            born = now;
            var expected = switch (index) {
                case MOTHER -> GhayelliupiterCorpse.TYPE.get();
                case 10 -> GhasbigailCorpse.TYPE.get();
                case 11, 12 -> GhaslimeCorpse.TYPE.get();
                case 13 -> GhaslimeHatchlingCorpse.TYPE.get();
                default -> RagdollBackend.Kind.of(source).corpseType();
            };
            if (body.getType() != expected) throw new IllegalStateException("遗体注册类型错误。");
            if (source instanceof GoblinKnightEntity && (!body.mainHandItem().is(twilightforest.init.TFItems.KNIGHTMETAL_SWORD.get())
                    || !body.offhandItem().is(twilightforest.init.TFItems.KNIGHTMETAL_SHIELD.get())))
                throw new IllegalStateException("哥布林骑士遗体缺失死亡时的持物。");
            double bottom = RagdollPhysicsWorld.physicsBounds(body).minY;
            if (!body.currentPose().source().equals(id) || !RagdollPhysicsWorld.observedRig(body)
                    || RagdollPhysicsWorld.isSleeping(body) || body.currentPose().still() || !(bottom > Y))
                throw new IllegalStateException("服务端遗体首刻未在空中活动。");
            phase(id, "fall", now, bottom + "\t" + first.getId() + "\t" + second.getId());
        }
        if (body.isRemoved()) {
            if (!expired) {
                if (!joined || now - born != (index == MOTHER ? 600 : 280) || RagdollPhysicsWorld.observedRig(body)
                        || RagdollPhysicsWorld.hasWorld(level) || level.getEntity(body.getUUID()) != null
                        || !Files.exists(Path.of("../client2/late-" + id)))
                    throw new IllegalStateException("服务端遗体未按寿命释放或晚加入尚未完成。");
                RagdollClients.require(level.getServer(), RagdollBackend.FROSTFLEEE);
                phase(id, "expired", now, body.getUUID() + "\t" + handshakes.get(second.getId()));
                expired = true;
            }
            return;
        }
        if (!RagdollPhysicsWorld.observedRig(body) || RagdollPhysicsWorld.count(level) != 1
                || !body.currentPose().source().equals(id)) throw new IllegalStateException("同源遗体丢失。");
        boolean sleeping = RagdollPhysicsWorld.isSleeping(body);
        measure(id, now - born, sleeping);
        if (sleeping != body.currentPose().still() || resting && !sleeping)
            throw new IllegalStateException("服务端休眠状态与发布姿态不符或意外唤醒。");
        if (sleeping && !resting) {
            double bottom = RagdollPhysicsWorld.physicsBounds(body).minY;
            if (!(Math.abs(bottom - Y) < .02)) throw new IllegalStateException("休眠时未接地：" + bottom);
            phase(id, "rest", now, bottom);
            resting = true;
        }
        if (resting && !offline && !Files.exists(Path.of("leave-" + id)) && both("rest")) signal("leave", id);
        if (observer == null) {
            if (!Files.exists(Path.of("leave-" + id)) || joined) throw new IllegalStateException("观察者意外离线。");
            if (!offline && !second.connection.getConnection().isConnected()) {
                phase(id, "offline", now, second.getId() + "\t" + handshakes.get(second.getId()));
                offline = true;
                signal("offline", id);
            }
        } else if (observer != second) {
            if (!offline || joined || !observer.getUUID().equals(second.getUUID()) || observer.connection == second.connection
                    || observer.connection.getConnection() == second.connection.getConnection()
                    || !observer.connection.getConnection().isConnected() || !observer.isSpectator())
                throw new IllegalStateException("第二观察者未通过新连接返回。");
            second = observer;
            phase(id, "joined", now, first.getId() + "\t" + second.getId());
            joined = true;
        }
    }

    private static boolean local(ServerLevel level) {
        UUID id = source.getUUID();
        int bottom = Y + height() + 1;
        if (index != HIGH && blocked == null) {
            if (!both("landed")) return false;
            // 屏障位于平台远侧，覆盖首段，不接触原遗体。
            for (int y = bottom; y <= bottom + 6; y++)
                level.setBlockAndUpdate(new BlockPos(BARRIER_X, y, BARRIER_Z), Blocks.BARRIER.defaultBlockState());
            blocked = create(level);
            blocked.setNoAi(true);
            blocked.setNoGravity(true);
            blocked.setInvulnerable(true);
            blocked.moveTo(BARRIER_X + .5, bottom, BARRIER_Z + .5, 0, 0);
            if (!level.addFreshEntity(blocked)) throw new IllegalStateException("屏障内的对照生物未生成。");
            blockedAt = age;
        }
        if (blocked != null && age == blockedAt + 20) {
            blocked.setInvulnerable(false);
            var kind = RagdollBackend.Kind.of(blocked);
            kill(level, blocked);
            record(blocked.getUUID(), "closed", index + "\t" + BuiltInRegistries.ENTITY_TYPE.getKey(blocked.getType())
                    + "\t" + kind + "\t" + kind.appearance(blocked) + "\t" + id);
        }
        if ((blocked != null && !blocked.isRemoved()) || !both("released")) return false;
        try {
            RagdollClients.requireCompatible(level.getServer(), RagdollBackend.FROSTFLEEE, RagdollSettings.Mode.SERVER);
        } catch (IllegalStateException pending) {
            return false;
        }
        RagdollClients.require(level.getServer(), RagdollBackend.FROSTFLEEE);
        if (blocked != null) for (int y = bottom; y <= bottom + 6; y++)
            level.setBlockAndUpdate(new BlockPos(BARRIER_X, y, BARRIER_Z), Blocks.AIR.defaultBlockState());
        return true;
    }

    // 在生产求解和到期清理完成后观测，不依赖事件注册次序。
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(LevelTickEvent.Post event) throws Exception {
        if (!(event.getLevel() instanceof ServerLevel level) || level != level.getServer().overworld() || index >= COUNT) return;
        var players = level.players().stream().filter(p -> p.getScoreboardName().matches("RagdollTester[12]")).toList();
        if (age == 0 && players.size() != 2) return;
        var server = level.getServer();
        var one = server.getPlayerList().getPlayerByName("RagdollTester1");
        var two = server.getPlayerList().getPlayerByName("RagdollTester2");
        if (warm == 0) {
            first = one;
            second = two;
        }
        if (one != first || !one.connection.getConnection().isConnected() || ((!SERVER || age <= 20) && two != second))
            throw new IllegalStateException("观察者连接意外变化。");
        if (++warm == 1) {
            // 母体的中腿末端距头部近 26 格，平台须覆盖遗体倒下后的完整落点。
            for (int x = -32; x <= 32; x++) for (int z = -32; z <= 32; z++)
                level.setBlockAndUpdate(new BlockPos(x, Y - 1, z), Blocks.STONE.defaultBlockState());
            for (var player : players) {
                player.setGameMode(GameType.SPECTATOR);
                player.connection.teleport(.5, Y + 4, 7.5, 180, 22);
            }
        }
        if (warm < 80 || !Files.exists(Path.of("../client1/ready")) || !Files.exists(Path.of("../client2/ready"))) return;
        if (age == 0) {
            if (index == 0) {
                select(server);
                rejectVariants(level);
            }
            // 仅母体需要额外时间等待长触须落地、休眠及第二观察者重连。
            if (SERVER && index == MOTHER) command(server, "ragdoll lifetime 30", 1);
            if (SERVER && index == MOTHER + 1) command(server, "ragdoll lifetime 14", 1);
            if (SERVER && RagdollPhysicsWorld.lifetimeSeconds() != (index == MOTHER ? 30 : 14))
                throw new IllegalStateException("指令未设置预期遗体寿命。");
            for (var player : players) {
                if (index == MOTHER) player.connection.teleport(.5, Y + 17, 30.5, 180, 6);
                else if (index == 4) player.connection.teleport(.5, Y + 14, 20.5, 180, 14);
                else player.connection.teleport(.5, Y + height() + 2, 7.5, 180, 22);
            }
            source = create(level);
            source.setNoAi(true);
            source.setNoGravity(true);
            // 精英与母体的末段分别低于原点约 9 格与 22 格。
            source.moveTo(.5, Y + height(), .5, 0, 0);
            if (!level.addFreshEntity(source)) throw new IllegalStateException("无法生成测试生物。");
        }
        if (age == 20) {
            var kind = RagdollBackend.Kind.of(source);
            kill(level, source);
            record(source.getUUID(), "death", index + "\t" + BuiltInRegistries.ENTITY_TYPE.getKey(source.getType())
                    + "\t" + kind + "\t" + kind.appearance(source));
            reject(server, "pending");
        }
        if (SERVER && age > 20) track(level, two);
        if (!SERVER && RagdollPhysicsWorld.countAll() != 0) throw new IllegalStateException("本地模式出现服务端遗体。");
        if (age == 32) {
            var bodies = level.getEntitiesOfClass(RagdollCorpseEntity.class, AABB.ofSize(source.position(), 48, 48, 48));
            if (bodies.size() != (SERVER ? 1 : 0) || RagdollPhysicsWorld.count(level) != bodies.size())
                throw new IllegalStateException("服务端遗体数量错误：" + source.getType() + " / " + bodies.size());
            reject(server, "active");
            if (SERVER) {
                var body = bodies.getFirst();
                var pose = body.currentPose();
                if (!pose.source().equals(source.getUUID()) || !RagdollPhysicsWorld.observedRig(body))
                    throw new IllegalStateException("未接入同源服务端遗体。");
                record(source.getUUID(), "server", pose.skeleton().id() + "\t" + pose.appearance() + "\t" + body.getUUID());
            }
        }
        if (++age < 74) return;
        if (!source.isRemoved() || RagdollPhysicsWorld.savedCount(server) != 0)
            throw new IllegalStateException("测试生物尚未移除或存在已保存的遗体。");
        if (age > 960) throw new IllegalStateException("遗体观测超时：" + source.getUUID());
        if (SERVER ? !expired || !both("released") : !local(level)) return;
        if (RagdollPhysicsWorld.countAll() != 0 || RagdollPhysicsWorld.hasWorld(level)
                || !level.getEntitiesOfClass(RagdollCorpseEntity.class, AABB.ofSize(source.position(), 48, 48, 48)).isEmpty())
            throw new IllegalStateException("遗体或物理场景尚未释放。");
        phase(source.getUUID(), "released", level.getGameTime(), ENGINE);
        if (++index == COUNT) Files.writeString(Path.of("done"), "ok");
        else command(server, "ragdoll clear", 1);
        age = 0;
        blocked = null;
        body = null;
        resting = offline = joined = expired = false;
    }
}
