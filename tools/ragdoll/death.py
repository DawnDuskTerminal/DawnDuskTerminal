"""仅在独立的受限副本中记录真实死亡、同步姿态、求解器和模型提交。"""
from hashlib import sha256
from math import isfinite
from pathlib import Path
import re
from uuid import UUID

from placement import SCENES, check_route, resolve_side


SERVER_SOLVERS = {
    'frostfleee': 'com.dawnduskterminal.modules.creature.entity.FrostfleeeSolver',
}
ZOMBIES = {'ZOMBIE', 'LOYAL_ZOMBIE'}


# 注册名、变体、外观编码、几何文件、客户端段数。虚像的缩放为 1.0f。
CASES = [
    ('forest_ranger', 'FOREST_RANGER', 0, 'forest_ranger', 10),
    ('forest_ranger', 'FOREST_RANGER', 1, 'ysm/forest_ranger/models/variant_2.json', 10),
    ('forest_ranger', 'FOREST_RANGER', 2, 'ysm/forest_ranger/models/variant_3.json', 10),
    ('living_armor', 'LIVING_ARMOR', 0, 'armor', 6),
    ('ghast_elite', 'GHAST_ELITE', 0, 'ghast_elite', 22),
    ('ghastfruity', 'GHAST_FRUITY', 0, 'ghastfruity', 19),
    ('ghastfruity', 'GHAST_FRUITY', 2, 'ysm/ghastfruity/models/held_block.json', 19),
    ('virtual_image', 'VIRTUAL_IMAGE', 1065353216, 'virtual_image', 6),
    ('tower_ghast', 'TOWER_GHAST', 0, 'ysm/tower_ghast/models/main.json', 10),
    ('ghayelliupiter', 'GHAYELLIUPITER', 0, 'ghayelliupiter', 35),
    ('ghasbigail', 'GHASBIGAIL', 0, 'ghasbigail', 19),
    ('ghaslime', 'GHASLIME', 2, 'textures/entity/ghaslime_medium.png', 1),
    ('ghaslime', 'GHASLIME', 4, 'textures/entity/ghaslime_large.png', 1),
    ('ghaslime_hatchling', 'GHASLIME_HATCHLING', 0, 'textures/entity/ghaslime_small.png', 1),
    ('minecraft:zombie', 'ZOMBIE', 1, 'textures/entity/zombie/zombie.png', 6),
    ('twilightforest:loyal_zombie', 'LOYAL_ZOMBIE', 3, 'textures/entity/zombie/zombie.png', 6),
    ('test_ghast_592', 'TEST_GHAST_592', 0, 'ysm/test_ghast_592/models/main.json', 10),
    *(('goblin_knight', 'GOBLIN_KNIGHT', i, 'ysm/goblin_knight/models/main.json', 10) for i in range(4)),
]
FLOATING = {'GHAST_ELITE', 'GHAST_FRUITY', 'TOWER_GHAST', 'TEST_GHAST_592', 'GHAYELLIUPITER', 'GHASBIGAIL', 'GHASLIME_HATCHLING'}


# 不以渲染器入口或姿态存在作为绘制证据。只在实际提交带纹理的四边形后记录新增遗体。
VERTICES = r'''
    public static com.mojang.blaze3d.vertex.VertexConsumer watch(
            com.mojang.blaze3d.vertex.VertexConsumer output, net.minecraft.world.entity.Entity entity, String file) {
        return new net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper(output) {
            private int vertices;
            private void submitted() {
                if (++vertices != 4) return;
                if (entity instanceof RagdollCorpseEntity corpse) Live.draw(corpse, file);
                else if (entity instanceof net.minecraft.world.entity.Mob mob)
                    Live.model(mob, com.dawnduskterminal.modules.creature.client.DeathRagdoll.active(mob), file);
            }
            @Override
            public com.mojang.blaze3d.vertex.VertexConsumer addVertex(float x, float y, float z) {
                parent.addVertex(x, y, z);
                submitted();
                return this;
            }
            @Override
            public void addVertex(float x, float y, float z, int color, float u, float v,
                    int overlay, int light, float nx, float ny, float nz) {
                parent.addVertex(x, y, z, color, u, v, overlay, light, nx, ny, nz);
                submitted();
            }
        };
    }'''


def observe_dust(run, replace):
    # 在隔离副本中把来源传入共用方法，按真正提交的粒子计数，而不是按调用次数计数。
    corpse = run / 'RagdollCorpseEntity.java'
    local = run / 'DeathRagdoll.java'

    def marker(path, pattern):
        match = re.search(pattern, path.read_text())
        if not match:
            raise ValueError(f'{path.name} 缺少粒子观测点：{pattern}')
        return match[0]

    replace(corpse,
            (marker(corpse, r'floatingParticles\(\s*Level level,'),
             'floatingParticles(java.util.UUID observedSource, Level level,'),
            (marker(corpse, r'floatingParticles\(\s*level\(\),'), 'floatingParticles(currentPose().source(), level(),'),
            (marker(corpse, r'level\.addParticle\(\s*DustParticleOptions\.REDSTONE,'),
             'Live.redstone(observedSource, level, DustParticleOptions.REDSTONE,'))
    replace(local, (marker(local, r'RagdollCorpseEntity\.floatingParticles\(\s*level,'),
                    'RagdollCorpseEntity.floatingParticles(mob.getUUID(), level,'))


# 只在第二个客户端关闭原连接；专服确认旧连接已断开后，才允许发起下一次登录。
TRACKING = '''
    static RagdollCorpseEntity tracked;
    static java.util.UUID late;
    static int delay = -1;

    private static boolean tracking(Minecraft mc) {
        if (delay >= 0) {
            if (mc.level != null || mc.getConnection() != null)
                throw new IllegalStateException("断线后客户端仍持有原世界或连接。");
            if (++delay < 5 || !Files.exists(Path.of("../server/offline-" + late))) return true;
            delay = -1;
            Live.phase(late, "connect", frame, ++Live.connection);
            String address = "127.0.0.1:25586";
            var data = new net.minecraft.client.multiplayer.ServerData("Ragdoll", address,
                    net.minecraft.client.multiplayer.ServerData.Type.OTHER);
            net.minecraft.client.gui.screens.ConnectScreen.startConnecting(
                    new net.minecraft.client.gui.screens.TitleScreen(), mc,
                    net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(address), data, false, null);
            return true;
        }
        if (tracked == null) return false;
        var id = tracked.currentPose().source();
        if (tracked.isRemoved()) {
            if (tracked.getRemovalReason() != net.minecraft.world.entity.Entity.RemovalReason.DISCARDED
                    || tracked.level() != mc.level || mc.level.getEntity(tracked.getId()) != null
                    || Integer.getInteger("tester") == 2 && !id.equals(late))
                throw new IllegalStateException("客户端未正常移除追踪中的遗体。");
            Live.phase(id, "released", frame, Live.connection);
            Live.signal("released", id);
            tracked = null;
            late = null;
        } else if (Integer.getInteger("tester") == 2 && late == null && Files.exists(Path.of("../server/leave-" + id))) {
            if (!mc.player.getScoreboardName().equals("RagdollTester2")) throw new IllegalStateException("观察者身份错误。");
            late = id;
            tracked = null;
            Live.phase(id, "disconnect", frame, Live.connection);
            mc.level.disconnect();
            mc.disconnect();
            delay = 0;
            return true;
        }
        return false;
    }'''


def instrument(root, run, engine, side=None):
    mode = resolve_side(engine, side)
    live = Path(__file__).with_name('DeathLive.java.inc').read_text()
    (run / 'Live.java').write_text(live.replace('ENGINE_ID', engine).replace('SIDE_ID', mode))
    base = root / 'src/main/java/com/dawnduskterminal'
    sources = []

    def replace(name, *edits):
        path = base / name
        target = run / path.name
        text = path.read_text()
        for marker, extra in edits:
            if text.count(marker) != 1:
                raise ValueError(f'{name} 缺少唯一观测点：{marker}')
            text = text.replace(marker, extra.replace('Live.', 'com.dawnduskterminal.modules.creature.entity.Live.'))
        target.write_text(text)
        if path != target:
            sources.append(target)

    def probe(name, *edits):
        replace(name, *((marker, marker + '\n' + extra) for marker, extra in edits))

    # 只记录实际完成步进的服务端求解器，排除平台探测与空场景。
    probe('modules/creature/entity/RagdollPhysicsWorld.java',
          ('public final class RagdollPhysicsWorld {', '''
    static boolean observedRig(RagdollCorpseEntity entity) {
        Doll doll = ownedDoll(entity);
        return doll != null && doll.rig != null;
    }'''),
          ('            solver.step();', r'''
            if (i == 0) for (Doll doll : corpses) {
                if (doll.rig == null || !doll.sourceId.equals(doll.entity.currentPose().source()))
                    throw new IllegalStateException("步进时缺少同源刚体。");
                Live.solvers.println(doll.sourceId + "\t" + doll.entity.getUUID() + "\t" + level.getGameTime()
                        + "\t" + backend.id() + "\t" + solver.getClass().getName());
            }'''))
    driver = run / 'Driver.java'
    probe(driver, ('ready = true;', 'mc.options.hideGui = true;'),
          ('frame++;', 'Live.frame = frame + 1;'),
          ('static int logged;', VERTICES),
          ('static boolean ready;', '''
    @SubscribeEvent
    public static void nativeModel(net.neoforged.neoforge.client.event.RenderLivingEvent.Post<?, ?> event) {
        if (event.getEntity() instanceof LivingArmorEntity armor
                && RagdollBackend.Kind.of(armor) == RagdollBackend.Kind.LIVING_ARMOR && !armor.getItemBySlot(
                net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty()) {
            Live.model(armor, com.dawnduskterminal.modules.creature.client.DeathRagdoll.active(armor), "armor");
        } else if (event.getEntity() instanceof net.minecraft.world.entity.Mob mob) {
            var kind = RagdollBackend.Kind.of(mob);
            if (kind != null && kind.standardZombie())
                Live.model(mob, false, "textures/entity/zombie/zombie.png");
        }
    }'''))
    replace(driver, ('if (remaining > 0) {', 'if (Live.captureAt == frame) {'))
    if mode == 'server':
        # 保留 live.py 的原始数据与解码数据列，追加该次接收所在的真实连接及遗体标识。
        replace(run / 'RagdollCorpseEntity.java', ('+frame.encode());',
                r'+frame.encode()+"\t"+Live.connection+"\t"+getUUID());'))
        probe('modules/creature/network/RagdollClients.java', ('if (session != null) session.accept(report);', '''
            if (session != null && session.report == report)
                Live.handshakes.put(context.player().getId(), report.session());'''))
        probe(driver, ('static boolean ready;', TRACKING),
              ('var player = mc.player;', 'if (tracking(mc)) return;'),
              ('var pose = corpse.interpolatedPose(partial);', '''
            if (Live.drawnAt == frame && corpse.interpolatedPose(0).still() && corpse.tickCount >= 20
                    && mc.screen == null && mc.getOverlay() == null && tracked == null) {
                tracked = corpse;
                Live.captureAt = frame;
            }'''),
              ('image.writeToFile(Path.of("frame-" + frame + ".png"));', '''
                if (tracked != null && Live.drawnAt == frame) {
                    var id = tracked.currentPose().source();
                    String eventName = late == null ? "rest" : "late";
                    Live.phase(id, eventName, frame, Live.connection);
                    Live.signal(eventName, id);
                }'''))
    client = 'modules/creature/client/'
    probe(client + 'DeathRagdoll.java', ('bodies.put(mob, body);', '''
        Live.record(mob.getUUID(), "accepted", backend.id()+"\\t"+world.getClass().getName()+"\\t"+body.rig.parts.size());'''))
    probe('modules/creature/network/DeathMotionPayload.java', ('DeathRagdoll.start(mob, p);', '''
        Live.record(p.uuid(), "payload", p.mode().id()+"\\t"+p.backend().id());'''))
    observe_dust(run, replace)
    if mode == 'client':
        local_probes(run, probe, replace)
    watch = 'com.dawnduskterminal.modules.creature.entity.Driver.watch'
    probe(client + 'GhaslimeRenderer.java', ('public final class GhaslimeRenderer extends MobRenderer<Mob, GhaslimeRenderer.Head> {', f'''
    @Override
    public void render(Mob mob, float yaw, float partial, PoseStack stack,
            net.minecraft.client.renderer.MultiBufferSource buffers, int light) {{
        var file = getTextureLocation(mob).getPath();
        super.render(mob, yaw, partial, stack, type -> {watch}(buffers.getBuffer(type), mob, file), light);
    }}'''))
    probe('client/animation/YsmEntityRenderer.java', ('            NativeGeoMesh mesh = NativeMesh.isAvailable() ? this.ensureNativeMesh(model.geoModel()) : null;', f'''
            if (entity.isDeadOrDying() || entity.isRemoved()) {{
                var file = this.currentAnimatable.getModelLocation();
                if (YsmPacks.geometry(file) != model.geoModel()) throw new IllegalStateException("模型与几何缓存不符。");
                var raw = bufferSource;
                if (raw != null) bufferSource = layer -> layer == type
                        ? {watch}(raw.getBuffer(layer), entity, file.getPath()) : raw.getBuffer(layer);
                if (buffer != null) buffer = {watch}(buffer, entity, file.getPath());
            }}'''))
    probe(client + 'GhastFruityRenderer.java', ('            poseStack.popPose();', '''
        if (DeathRagdoll.active(entity)) Live.record(entity.getUUID(), "block", entity.getHeldBlock().name());'''))
    probe(client + 'RangerCorpseRenderer.java', ('                model.rightHand,\n                entity.mainHandItem(),\n                ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,\n                false,\n                stack,\n                buffers,\n                light);', '''
        if (pose.skeleton() == RagdollSkeleton.GOBLIN_KNIGHT) {
            var knight = GoblinKnightYsm.appearance(pose.appearance());
            if (!getTextureLocation(entity).equals(knight.texture()) || geometry != YsmPacks.geometry(knight.geometry()))
                throw new IllegalStateException("哥布林骑士遗体的外观与活体不符。");
            if (!model.pieces.isEmpty()) Live.draw(entity, knight.geometry().getPath());
        } else if (!model.pieces.isEmpty()) Live.draw(entity, pose.skeleton().floatingHumanoid()
                ? ghastPack(pose.skeleton()).model().getPath() : ForestRangerYsm.appearance(appearance).geometry().getPath());'''))
    probe(client + 'GhastEliteCorpseRenderer.java',
          ('VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(model.texture()));',
           'if (!model.texture().equals(DawnDuskTerminal.id("ysm/" + skeleton.id() + "/textures/main.png"))) throw new IllegalStateException("遗体纹理错误。");\n'
           f'        buffer = {watch}(buffer, entity, model.geometry().getPath());'))
    probe(client + 'GhaslimeCorpseRenderer.java',
          ('var buffer = buffers.getBuffer(head.renderType(getTextureLocation(entity)));',
           f'buffer = {watch}(buffer, entity, getTextureLocation(entity).getPath());'))
    probe(client + 'GhastFruityCorpseRenderer.java', ('renderHeldBlock(pose, stack, buffers, light);',
          'if (!pieces.isEmpty()) Live.draw(entity, geometryFor(pose.appearance()).getPath());'),
          ('.renderSingleBlock(state, stack, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);',
           'Live.record(pose.source(), "block", held.name());'))
    probe(client + 'FluidCorpseRenderer.java', ('            stack.popPose();\n        }\n        stack.popPose();', '''
        if (model.bones().containsKey(skeleton.bone(0).bone()))
            Live.draw(entity, VirtualImageYsm.MAIN.geometry().getPath());'''))
    humanoid = client + 'LivingArmorCorpseRenderer.java'
    replace(humanoid,
            ('var buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(ZOMBIE));', f'''
            if (!entity.armor(EquipmentSlot.HEAD).is(net.minecraft.world.item.Items.IRON_HELMET)
                    || !entity.mainHandItem().is(net.minecraft.world.item.Items.IRON_SWORD))
                throw new IllegalStateException("服务端僵尸遗体的装备不符。");
            var buffer = {watch}(buffers.getBuffer(RenderType.entityCutoutNoCull(ZOMBIE)), entity, ZOMBIE.getPath());'''),
            ('body.apply(model);', '''body.apply(model);
                if (model.young) throw new IllegalStateException("本地成年僵尸遗体的皮肤误用了幼体缩放。");
                if (!gear.slots().get(EquipmentSlot.HEAD).is(net.minecraft.world.item.Items.IRON_HELMET)
                        || !gear.slots().get(EquipmentSlot.MAINHAND).is(net.minecraft.world.item.Items.IRON_SWORD))
                    throw new IllegalStateException("本地僵尸遗体的装备不符。");'''),
            ('                        buffers.getBuffer(RenderType.entityCutoutNoCull(ZOMBIE)),',
             f'{watch}(buffers.getBuffer(RenderType.entityCutoutNoCull(ZOMBIE)), mob, ZOMBIE.getPath()),'))
    probe(run / 'LivingArmorCorpseRenderer.java', ('renderSlot(stack, buffers, light, pose, entity.armor(EquipmentSlot.CHEST), EquipmentSlot.CHEST);', '''
        if (entity.armor(EquipmentSlot.CHEST).getItem() instanceof ArmorItem chest
                && texture(chest, EquipmentSlot.CHEST) != null) Live.draw(entity, "armor");'''))
    return sources


def local_probes(run, probe, replace):
    # 用实际碰撞盒反查拒绝原因，不能将自相交、其他遗体或地面误判为屏障。
    replace('modules/creature/client/LocalPlacement.java',
            ('static final class Occupied extends RuntimeException {}', '''private AABB obstacle;
    static final class Occupied extends RuntimeException {
        final AABB block;
        Occupied(AABB block) { this.block = block; }
    }'''),
            ('throw new Occupied();', 'throw new Occupied(obstacle);'),
            ('test.setA(body);', 'test.setA(body); obstacle = null;'),
            ('test.setB(block.minX,', 'obstacle = block; test.setB(block.minX,'))
    probe(run / 'DeathRagdoll.java',
          ('private boolean receivedPoof;', r'''
    private static UUID expiredSource, activeSource;
    private boolean landed, high;

    private void measure(UUID id, int tick) {
        if (pose.failed()) throw new IllegalStateException("本地求解失败。");
        StringBuilder lows = new StringBuilder();
        double bottom = Double.POSITIVE_INFINITY, weighted = 0, mass = 0;
        for (var part : rig.parts) {
            var p = pose.position(part.index);
            var q = new Quaternionf(pose.rotation(part.index));
            if (!Double.isFinite(p.lengthSqr()) || !(Math.abs(q.lengthSquared() - 1) < 1e-5))
                throw new IllegalStateException("分段姿态无效。");
            var up = q.invert().transform(new Vector3f(0, 1, 0)).absolute();
            double low = p.y - up.x * part.half.x - up.y * part.half.y - up.z * part.half.z;
            lows.append("\t").append(low);
            bottom = Math.min(bottom, low);
            weighted += p.y * part.mass;
            mass += part.mass;
        }
        Live.bounds.println(id + "\t" + tick + "\t" + pose.sleeping() + "\t" + weighted / mass + lows);
        if (tick == 0) {
            if (activeSource != null) throw new IllegalStateException("本地遗体尚未释放。");
            activeSource = id;
            high = bottom > Live.SKY - 1;
            Live.record(id, "floating", Boolean.toString(rig.floating));
        }
        if (!landed && tick >= 80 && Math.abs(bottom - 100) < .02) {
            landed = true;
            Live.signal("landed", id);
        }
    }'''),
          ('bodies.put(mob, body);', 'body.measure(mob.getUUID(), 0);'),
          ('if (body.world != world) continue;\n            Mob mob = entry.getKey();',
           'body.measure(mob.getUUID(), body.age + 1);'),
          ('catch (LocalPlacement.Occupied rejected) {', r'''
                var block = rejected.block;
                if (block == null || !level.getBlockState(BlockPos.containing(block.getCenter()))
                        .is(net.minecraft.world.level.block.Blocks.BARRIER)
                        || block.minX != Live.BARRIER_X || block.minZ != Live.BARRIER_Z
                        || bodies.containsKey(mob) || bodies.size() != 1 || world.empty())
                    throw new IllegalStateException("拒绝原因不是屏障或原遗体丢失。");
                Live.record(mob.getUUID(), "terrain", backend.id()+"\t"+world.getClass().getName()
                        +"\t"+block.minX+"\t"+block.minY+"\t"+block.minZ);'''))
    replace(run / 'DeathRagdoll.java',
            ('            body.release(false);\n        }\n    }', '''            body.release(false);
            if (!world.empty() || !bodies.isEmpty() || !mob.isRemoved() || !mob.getUUID().equals(activeSource)
                    || !body.high && !body.landed)
                throw new IllegalStateException("本地遗体未落地或场景未清空。");
            expiredSource = activeSource;
            activeSource = null;
            Live.record(expiredSource, "released", Integer.toString(body.age));
        }
    }'''),
            ('        releaseEmpty(level);\n    }\n\n    private static void tickScene', '''        releaseEmpty(level);
        if (expiredSource != null) {
            if (!worlds.isEmpty()) throw new IllegalStateException("本地场景尚未关闭。");
            Live.signal("released", expiredSource);
            expiredSource = null;
        }
    }

    private static void tickScene'''))
    marker = '    @Inject(method = "makePoofParticles",'
    replace('mixin/RagdollPoofMixin.java', (marker, '''    @Inject(method = "makePoofParticles", at = @At("TAIL"))
    private void ddt$observeVanillaPoof(CallbackInfo ci) {
        if ((Object) this instanceof Mob mob && mob.level().isClientSide)
            Live.record(mob.getUUID(), "poof", Integer.toString(mob.deathTime));
    }

''' + marker))
    probe('modules/creature/network/RagdollClients.java',
          ('PacketDistributor.sendToPlayer(player, DeathMotionPayload.from(source, decision, session.id, ticket));', r'''
            Live.tickets.println(source.getUUID()+"\t"+player.getScoreboardName()+"\t"+session.id+"\t"+ticket);'''),
          ('Ticket ticket = tickets.remove(reply.ticket);', r'''
            if (ticket != null) Live.tickets.println("finished\t"+reply.failed+"\t"+id+"\t"+reply.ticket);'''))
    probe(run / 'DeathMotionPayload.java', ('DeathRagdoll.start(mob, p);', r'''
            Live.tickets.println(p.uuid()+"\t"+p.session()+"\t"+p.ticket());'''))


def check_bounds(samples, detail, engine, parts, floating, last, rest=None, high=False):
    """核对每一刻的实际碰撞形状、质心与休眠状态，不以模型包围盒代替分段。"""
    def require(ok, message):
        if not ok:
            raise ValueError((detail, message))

    require([int(r[1]) for r in samples] == list(range(last + 1)), '分段记录不连续。')
    require(all(len(r) == parts + 4 and r[2] in ('true', 'false')
                and all(isfinite(float(v)) for v in r[3:]) for r in samples), '分段数量或数值错误。')
    sleeping = [r[2] == 'true' for r in samples]
    lows = [min(map(float, r[4:])) for r in samples]
    require(not sleeping[0] and lows[0] > 100 and lows[0] > lows[-1], (lows[0], lows[-1]))
    gravity = ''
    if floating:
        # 三端均逐游戏刻采集实际碰撞体，不使用每两刻才同步一次的姿态帧。
        # 用触地前的质心下行加速度及速度还原重力，消除每秒 0.9 的线性阻尼。
        require(min(lows[:9]) > 100.02 and not any(sleeping[:9]), '缓降测速期间过早触地或休眠。')
        a, b, c = (float(samples[t][3]) for t in (2, 5, 8))
        dt = 3 / 20
        acceleration = (2 * b - a - c) / dt ** 2
        velocity = (a - c) / (2 * dt)
        scale = (acceleration + .9 * velocity) / 32
        require(abs(scale - .5) < .01, f'缓降重力比例错误：{scale}，质心高度：{a}, {b}, {c}')
        gravity = f' gravity={scale:.5f} comY[2,5,8]={a},{b},{c}'

    def grounded(low):
        return 99.98 < low < 100.02

    if rest is not None:
        require(sleeping == [t >= rest for t in range(last + 1)] and grounded(lows[rest]), (rest, lows[rest]))
    else:
        expected = next((t for t in range(200, last + 1) if not floating or sleeping[t] or t == 600), None)
        require(expected == last, f'应在 {expected} 刻释放，实际为 {last} 刻。')
        if high:
            require(floating and last == 600 and not any(sleeping) and lows[0] > 2047 and min(lows) > 100.02
                    and lows[200] > lows[-1], (lows[0], lows[200], lows[-1]))
        else:
            require(any(map(grounded, lows[80:180])) and grounded(lows[200]) and grounded(lows[-1]),
                    (lows[200], lows[-1]))
    return (f'parts={parts} minY={lows[0]}->{lows[200]}->{lows[-1]} peakDepth={max(0, 100 - min(lows))}'
            f' sleepAtRelease={sleeping[-1]}{gravity}')


def check_solver(steps, uid, corpse, engine, fall, rest):
    solver = SERVER_SOLVERS.get(engine)
    if solver is None:
        raise ValueError(f'尚未核实服务端求解器：{engine}')
    active = [row for row in steps if row[0] == uid]
    if (not active or any(row[1] != corpse or row[3:] != [engine, solver] for row in active)
            or [int(row[2]) for row in active] != list(range(fall, rest + 1))):
        raise ValueError(f'{uid} 未由 {solver} 连续求解至休眠。')
    return solver


def check(run, engine, side=None):
    def require(ok, message):
        if not ok:
            raise ValueError(message)

    def rows(side, name='death'):
        return [line.split('\t') for line in (side / (name + '.tsv')).read_text().splitlines()]

    def shot(side, number):
        path = side / f'frame-{int(number)}.png'
        data = path.read_bytes()
        require(data.startswith(b'\x89PNG\r\n\x1a\n') and data.endswith(b'IEND\xaeB`\x82'), path)
        return f'{path.name}:{sha256(data).hexdigest()}'

    server = run / 'server'
    mode = resolve_side(engine, side)
    check_route(run, engine, mode)
    remote = mode == 'server'
    # 本地后端另测高空幼体，验证运动中达到 600 刻上限，不占用地面用例。
    cases = CASES if remote else CASES + [CASES[13]]
    require((server / 'switch.txt').read_text() == f'mode:{mode}:{engine}', server)
    trace = rows(server)
    ids = [str(UUID(r[0])) for r in trace if r[1] == 'death']
    require(len(ids) == len(set(ids)) == len(cases), trace)
    closed = [str(UUID(r[0])) for r in trace if r[1] == 'closed']
    require(len(closed) == (0 if remote else len(CASES)), trace)
    all_ids = set(ids + closed)
    require(len(all_ids) == len(ids) + len(closed) and {r[0] for r in trace} == all_ids, trace)
    splits = rows(server, 'splits')
    parents = {group[n]: child for group in (ids, closed) if group
               for n, child in ((11, 'ghaslime_hatchling'), (12, 'ghaslime'))}
    require({r[0] for r in splits} == set(parents) and len({str(UUID(r[1])) for r in splits}) == len(splits)
            and all(2 <= sum(r[0] == parent for r in splits) <= 4 for parent in parents)
            and all(r[2:] == ['dawnduskterminal:' + parents[r[0]]] and r[1] not in all_ids for r in splits), splits)
    sent = rows(server, 'frames')
    steps = rows(server, 'solvers')
    require({r[0] for r in steps} == (set(ids) if remote else set()), server)
    require({r[0] for r in sent} == (set(ids) if remote else set()), server)
    stages = rows(server, 'phases')
    require([r[:2] for r in stages] == [[uid, phase] for uid in ids for phase in (
        ['fall', 'rest', 'offline', 'joined', 'expired', 'released'] if remote else ['released'])], stages)
    require(all(r[3:] == [engine] for r in stages if r[1] == 'released'), stages)
    if remote:
        log = (server / 'console.log').read_text()
        logins = [re.findall(rf'RagdollTester{n}\[/127\.0\.0\.1:\d+\] logged in with entity id (\d+)', log)
                  for n in (1, 2)]
        require(len(logins[0]) == 1 and len(logins[1]) == len(set(logins[1])) == len(ids) + 1, logins)
    else:
        tickets = rows(server, 'tickets')
        issued = [r for r in tickets if r[0] != 'finished']
        finished = [r for r in tickets if r[0] == 'finished']
        require(len(issued) == len({str(UUID(r[3])) for r in issued}) == 2 * len(all_ids), tickets)
        require(sorted(finished) == sorted(['finished', 'false', str(UUID(r[2])), r[3]] for r in issued), tickets)
    for i in (1, 2):
        side = run / f'client{i}'
        events = rows(side)
        frames = rows(side, 'frames')
        require({r[0] for r in frames} == (set(ids) if remote else set()), side)
        require({r[0] for r in events} == all_ids, side)
        particles = rows(side, 'particles')
        require({r[0] for r in particles} == {uid for uid, case in zip(ids, cases) if case[1] in FLOATING}
                and all(isfinite(float(r[3])) for r in particles), (side, '红石粒子来源或位置错误。'))
        samples = rows(server if remote else side, 'bounds')
        require({r[0] for r in samples} == set(ids), side)
        if remote:
            phases = rows(side, 'phases')
            expected = ['rest', 'released'] if i == 1 else ['rest', 'disconnect', 'connect', 'late', 'released']
            require([r[:2] for r in phases] == [[uid, phase] for uid in ids for phase in expected], phases)
            renders = {(r[4], r[0]): r[5] for r in rows(side, 'draws')}
        else:
            receipts = [[r[0], *r[2:]] for r in issued if r[1] == f'RagdollTester{i}']
            require([r[0] for r in receipts] == [u for pair in zip(ids, closed) for u in pair] + [ids[-1]]
                    and rows(side, 'tickets') == receipts, (side, receipts))
        for index, (uid, (mob, kind, appearance, geo, parts)) in enumerate(zip(ids, cases)):
            detail = f'{engine} {mode} {side.name} {index} {uid}'
            skeleton = kind.lower()
            if kind in ZOMBIES:
                skeleton = 'living_armor'
            file = geo if geo == 'armor' or geo.endswith(('.json', '.png')) else f'ysm/{geo}/models/main.json'
            high = index == len(CASES)
            floating = kind in FLOATING
            measured = [r for r in samples if r[0] == uid]
            dust = [r for r in particles if r[0] == uid]
            detail += f' redstone={len(dust)}'
            source = [r for r in trace if r[0] == uid]
            require([r[1] for r in source] == ['death', 'pending', 'active'] + (['server'] if remote else []), source)
            entity = mob if ':' in mob else f'dawnduskterminal:{mob}'
            require(source[0][3:] == [str(index), entity, kind, str(appearance)], source)
            require(all(r[3:] == [mode, engine] for r in source[1:3]), source)
            observed = [r for r in events if r[0] == uid]

            def select(event):
                return [r for r in observed if r[1] == event]

            wanted = {'payload', 'corpse'} if remote else {'payload', 'accepted', 'floating', 'local', 'retained', 'released'}
            if index == 6:
                wanted.add('block')
                require(all(r[3:] == ['ENCASED_FIRE_JET'] for r in select('block')), detail)
            require({r[1] for r in observed} - {'original'} == wanted, (detail, {r[1] for r in observed}))
            require([r[3:] for r in select('payload')] == [[mode, engine]], detail)
            if remote:
                require(source[-1][3:5] == [skeleton, str(appearance)], source)
                corpse = str(UUID(source[-1][5]))
                # 解码会归一化四元数，分别对照两端原始数据和解码结果。
                poses = {(r[4], r[5]) for r in sent if r[0] == uid and r[3] == skeleton}
                received = [r for r in frames if r[0] == uid]
                require(len({r[4] for r in received}) >= 2 and all(
                    r[3] == skeleton and (r[4], r[5]) in poses for r in received), detail)
                drawn = select('corpse')
                require(all(r[3:7] == [file, skeleton, str(appearance), corpse] for r in drawn), drawn[:2])
                require(max(int(r[7]) for r in drawn) >= 20, detail)
                first = int(drawn[0][2])
                images = [shot(side, first)]
                fall, rest, offline, joined, expired, released = [r for r in stages if r[0] == uid]
                require(fall[4:] == [logins[0][0], logins[1][index]] and offline[3] == fall[5]
                        and joined[3:] == [logins[0][0], logins[1][index + 1]]
                        and UUID(offline[4]) != UUID(expired[4]), detail)
                lifetime = 600 if kind == 'GHAYELLIUPITER' else 280
                require(int(fall[2]) < int(rest[2]) < int(offline[2]) < int(joined[2]) < int(expired[2])
                        <= int(released[2]) and int(expired[2]) - int(fall[2]) == lifetime and expired[3] == corpse, detail)
                detail += ' solver=' + check_solver(steps, uid, corpse, engine, int(fall[2]), int(rest[2]))
                detail += ' ' + check_bounds(measured, detail, engine, 10 if skeleton == 'living_armor' else parts,
                                             floating, lifetime - 1, rest=int(rest[2]) - int(fall[2]))
                require(isfinite(float(fall[3])) and float(fall[3]) > 100 and abs(float(rest[3]) - 100) < .02, detail)
                published = [r for r in sent if r[0] == uid]
                require(published[0][1:3] == [fall[2], '0'] and published[-1][1] == rest[2]
                        and all(r[3] == skeleton and r[6:] == ['0', corpse] for r in published), detail)
                require(all('still:0b' in tag for r in published[:-1] for tag in r[4:6])
                        and all('still:1b' in tag for tag in published[-1][4:6]), detail)
                before = str(0 if i == 1 else index)
                after = str(int(before) + 1)
                current = [r for r in received if r[6] == before]
                require(len(current) >= 3 and current[0][4:6] == published[0][4:6]
                        and current[-1][4:6] == published[-1][4:6]
                        and all('still:0b' in r[4] for r in current[:-1]), detail)
                require(received == current + ([] if i == 1 else [received[-1]])
                        and all(r[7:] == [corpse] for r in received), detail)
                checkpoints = [r for r in phases if r[0] == uid]
                require([r[3] for r in checkpoints] == ([before] * 2 if i == 1 else [before] * 2 + [after] * 3), detail)
                require(drawn[0][8:] == [before, 'false'] and first < int(checkpoints[0][2]), detail)
                require(all(r[2] == before and int(r[1]) <= int(checkpoints[0][2]) for r in dust), detail)
                if i == 2:
                    late = received[-1]
                    require(late[2] == '0' and late[3:] == [*published[-1][3:6], after, corpse], detail)
                    times = [int(r[2]) for r in checkpoints]
                    require(times[0] <= times[1] <= times[2] < times[3] < times[4], detail)
                    require(all((r[8] == before and int(r[2]) <= times[1]) or
                                (r[8:] == [after, 'true'] and int(r[2]) > times[2]) for r in drawn), detail)
                else:
                    require(all(r[8] == before for r in drawn)
                            and int(drawn[-1][7]) > int(joined[2]) - int(fall[2]), detail)
                for _, stage, number, connection in checkpoints:
                    if stage in ('rest', 'late'):
                        require(any(r[2] == number and r[8:] == [connection, 'true'] for r in drawn)
                                and renders.get((uid, number)) == published[-1][5], (detail, stage, number))
                        if index == 6:
                            require(any(r[2] == number for r in select('block')), detail)
                        images.append(shot(side, number))
                detail += f' {corpse} restY={rest[3]} joined={joined[2]} lifetime={lifetime} expired={expired[2]}'
            else:
                scene = SCENES[engine]
                detail += ' solver=' + scene
                require([r[3:] for r in select('accepted')] == [[engine, scene, str(parts)]], detail)
                first = int(select('accepted')[0][2])
                require(all(r[3:] == [file, kind, str(appearance)]
                            for r in select('local') + select('retained')), detail)
                local, retained = int(select('local')[0][2]), int(select('retained')[0][2])
                require(first <= local < retained, detail)
                images = [shot(side, local), shot(side, retained)]
                require([r[3:] for r in select('floating')] == [[str(floating).lower()]], detail)
                release, = select('released')
                lifetime = int(release[3])
                require(200 <= lifetime <= 600 and retained <= int(release[2])
                        and all(first <= int(r[1]) <= int(release[2]) and r[2] == '0' for r in dust), detail)
                detail += ' ' + check_bounds(measured, detail, engine, parts, floating, lifetime, high=high)
                detail += f' expired={lifetime}'
            if not remote and not high:
                denied = closed[index]
                require([r[1:] for r in trace if r[0] == denied] == [['closed', '0', *source[0][3:], uid]], detail)
                rejection = [r for r in events if r[0] == denied]
                require([r[1] for r in rejection if r[1] != 'original'] == ['terrain', 'payload', 'poof'], rejection)
                terrain, payload, poof = [r for r in rejection if r[1] != 'original']
                floor = {4: 113, 5: 104, 6: 104, 9: 125, 10: 105}.get(index, 103)
                require(terrain[3:5] == [engine, scene] and float(terrain[5]) == 6 and float(terrain[7]) == -10
                        and floor <= float(terrain[6]) <= floor + 6 and payload[3:] == [mode, engine], rejection)
                original = [r for r in rejection if r[1] == 'original']
                require(all(r[3:] == [file, kind, str(appearance)] for r in original), rejection)
                visible = [int(r[2]) for r in original if int(terrain[2]) <= int(r[2]) < int(poof[2])]
                kept = [int(r[2]) for r in select('retained')]
                require(visible and retained < int(terrain[2]) and any(f in kept for f in visible)
                        and int(poof[2]) < kept[-1] <= int(select('released')[0][2]), (detail, rejection))
                images.append(shot(side, visible[0]))
                detail += f' rejected={denied} poof={poof[2]}'
            require(not any(int(r[2]) > first for r in select('original')), detail)
            print(detail, file, *images)
