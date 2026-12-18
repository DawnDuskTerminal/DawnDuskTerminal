package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.content.ForestRanger;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** 本探针只在隔离的专服副本中运行。 */
@EventBusSubscriber(modid = "dawnduskterminal")
public class ServerLoad {
    static final String[] scenes = {"warm8", "empty0", "still8", "active8", "dense8", "still4", "active4", "dense4", "still1", "active1", "dense1"};
    static final RagdollBackend requested = RagdollBackend.valueOf("JOLT");
    static final RagdollSettings.Mode side = RagdollSettings.Mode.SERVER;
    static final int SETTLE = 80, WINDOW = 80, RECOVERY = 60;
    static int scene, age = -SETTLE - 60, count;
    static String name;
    static final List<UUID> sources = new ArrayList<>();
    static final List<Cow> cows = new ArrayList<>();
    static final Map<RagdollSolver.Rig,Integer> slots = new IdentityHashMap<>();
    static final Vec3[] roots = new Vec3[8];
    static final Set<Long> pushes = new TreeSet<>(), loads = new TreeSet<>(), replies = new TreeSet<>();
    static final Map<Integer,Integer> strongest = new HashMap<>();
    static int actor, target, moves, candidates, steps, collisions, frames, awake, seen, terrainHits, selfHits, otherHits;
    static long pairs, start, solverNs;
    static int solverSteps;
    static final long[] ns = new long[7];
    static int kind;
    static PrintWriter ticks, bodies;

    // 进入子区间时暂停父区间，使同一纳秒只归属一项。
    static int enter(int next) {
        long now = System.nanoTime();
        int old = kind;
        ns[old] += now - start;
        kind = next;
        start = now;
        return old;
    }
    static void register(UUID id, RagdollSolver.Rig rig, RagdollSolver solver, RagdollBackend backend) {
        String impl = switch (requested) {
            case JOLT -> "jolt.isolated.JoltWorld";
            case RAPIER -> "entity.RapierSolver";
            case FROSTFLEEE -> "entity.FrostfleeeSolver";
        };
        if (backend != requested || rig == null || solver == null || !solver.getClass().getName().equals(
                "com.dawnduskterminal.modules.creature."+impl)) throw new IllegalStateException("实际求解器与指定后端不符。");
        slots.put(rig, sources.indexOf(id));
        try {
            Files.writeString(Path.of("backend.txt"),name+" "+id+" "+solver.getClass()+" "+rig.getClass()+" "+solver.getClass().getClassLoader()+"\n",StandardOpenOption.APPEND);
        } catch (IOException ex) { throw new UncheckedIOException(ex); }
    }
    static void hit(RagdollSolver.Rig a, RagdollSolver.Rig b) {
        if (a == null && b == null) throw new IllegalStateException("接触双方均无动态刚体。");
        if (a == null || b == null) terrainHits++;
        else if (a == b) selfHits++;
        else {
            otherHits++;
            int i = slots.get(a), j = slots.get(b);
            pairs |= 1L << (8 * Math.min(i,j) + Math.max(i,j));
        }
    }
    static void applied(RagdollSolver.Rig rig) { pushes.add(((long) actor << 3) | slots.get(rig)); }
    static void load(RagdollSolver.Rig rig) { loads.add(((long) actor << 3) | slots.get(rig)); }
    static void sample(UUID id, RagdollSolver.Rig rig, Vec3 p, boolean sleep) {
        int i = sources.indexOf(id);
        if (i < 0 || slots.get(rig) != i || !Double.isFinite(p.lengthSqr())) throw new IllegalStateException("遗体索引或坐标无效。");
        roots[i] = p;
        seen++;
        if (!sleep) awake++;
        bodies.println(name+","+age+","+i+","+id+","+p.x+","+p.y+","+p.z+","+sleep);
    }
    static void setup(ServerLevel l) throws Exception {
        var s = l.getServer();
        if (l.getSeed()!=471203) throw new IllegalStateException("种子不符。");
        var settings = RagdollSettings.get(s);
        settings.switchTo(s, requested, side);
        l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);
        for(int x=-1;x<=0;x++) for(int z=-1;z<=0;z++) l.setChunkForced(x,z,true);
        for(int x=-14;x<=11;x++) for(int z=-13;z<=13;z++) {
            l.setBlockAndUpdate(new BlockPos(x,99,z),Blocks.STONE.defaultBlockState());
            boolean wall = x<=0 ? x%6==0 || z%6==0 : x>=3 && x<=8 && z>=-4 && z<=3 && (x==3 || x==8 || z==-4 || z==3);
            if (wall) for(int y=100;y<103;y++) l.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.STONE.defaultBlockState());
        }
        ticks = new PrintWriter(Files.newBufferedWriter(Path.of("ticks.csv")));
        bodies = new PrintWriter(Files.newBufferedWriter(Path.of("roots.csv")));
        ticks.println("scene,age,tick,gameTime,tickNs,terrainNs,contactNs,updateNs,publishNs,listenerNs,driveNs,seen,awake,steps,collisionSteps,frames,candidates,pushPairs,loadPairs,actorPairs,corpsePairs,corpseMask,terrainHits,selfHits,otherHits,actors,pushKeys,loadKeys,replyKeys,replyPairs,moves,players,engine,side,solverSteps,solverNs");
        Files.writeString(Path.of("cows.csv"),"scene,slot,entityId,uuid\n");
        bodies.println("scene,age,slot,source,x,y,z,sleep");
        Files.writeString(Path.of("backend.txt"),"seed="+l.getSeed()+" requested="+requested.id()
                +" engine="+settings.selected().id()+" side="+settings.mode().id()+"\n");
    }
    static boolean dense() { return count>1 && (name.startsWith("dense") || name.startsWith("warm")); }
    static Vec3 place(int i) {
        return dense() ? new Vec3(5.5+i%2,100.05,i/2-count/4+.5) : new Vec3(-8.5+i%2*6,100.05,-8.5+i/2*6);
    }
    static void spawn(ServerLevel l) {
        for (int i=0;i<count;i++) {
            var r = ForestRanger.FOREST_RANGER.get().create(l);
            var p = place(i);
            r.moveTo(p.x,p.y,p.z,180,0);
            r.setYBodyRot(180);
            r.setAppearance(ForestRangerEntity.Appearance.FOREST_RANGER);
            sources.add(r.getUUID());
            if (!l.addFreshEntity(r) || !r.hurt(l.damageSources().genericKill(),1000)) throw new IllegalStateException("投放失败。");
            r.setDeltaMovement(Vec3.ZERO);
        }
    }
    static void herd(ServerLevel l) throws IOException {
        for (int i=0;i<count;i++) {
            Cow cow = EntityType.COW.create(l);
            cow.setNoAi(true);
            var p = place(i);
            cow.moveTo(p.x+(i%2==0?-1:1)*(dense()?.95:1.4),100.01,p.z,0,0);
            if (!l.addFreshEntity(cow)) throw new IllegalStateException("驱动实体未生成。");
            cows.add(cow);
            Files.writeString(Path.of("cows.csv"),name+","+i+","+cow.getId()+","+cow.getUUID()+"\n",StandardOpenOption.APPEND);
        }
    }
    static void drive() {
        enter(6);
        for (int i=0;i<cows.size();i++) {
            var cow = cows.get(i);
            if (!cow.isAlive()) throw new IllegalStateException("驱动实体已死亡。");
            Vec3 delta = roots[i].subtract(cow.position()).multiply(1,0,1);
            cow.move(MoverType.SELF,delta.normalize().scale(.18));
        }
        enter(0);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void before(ServerTickEvent.Pre e) throws Exception {
        var l = e.getServer().overworld();
        if (age == -SETTLE-60) setup(l);
        if (age < -SETTLE) return;
        if (age == -SETTLE) {
            name = scenes[scene];
            count = Character.digit(name.charAt(name.length()-1),10);
            spawn(l);
        }
        if (age == -4 && !name.startsWith("still")) herd(l);
        if (age == WINDOW) {
            for (var c : cows) c.discard();
            cows.clear();
        }
        if (age >= 0 && age < WINDOW && !cows.isEmpty()) drive();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void after(ServerTickEvent.Post e) throws Exception {
        var s = e.getServer();
        if (age < -SETTLE) { age++; return; }
        var settings = RagdollSettings.get(s);
        if (settings.selected()!=requested || settings.mode()!=side) throw new IllegalStateException("后端或计算端不符。");
        RagdollPhysicsWorld.snapshot(s.overworld());
        var actors = new HashSet<>(pushes);
        actors.addAll(loads);
        actors.addAll(replies);
        for (long key : actors) if (cows.stream().noneMatch(c -> c.getId()==(key>>3)))
            throw new IllegalStateException("检测到非驱动实体的推压或响应。");
        int tick = s.getTickCount();
        long elapsed = s.getTickTimesNanos()[tick%100];
        ticks.println(name+","+age+","+tick+","+s.overworld().getGameTime()+","+elapsed+","+ns[1]+","+ns[2]+","+ns[3]+","+ns[4]+","+ns[5]+","+ns[6]+","+seen+","+awake+","+steps+","+collisions+","+frames+","+candidates+","+pushes.size()+","+loads.size()+","+actors.size()+","+Long.bitCount(pairs)+","+pairs+","+terrainHits+","+selfHits+","+otherHits+","+cows.size()+",\""+pushes+"\",\""+loads+"\",\""+replies+"\","+replies.size()+","+moves+","+s.getPlayerCount()+","+settings.selected().id()+","+settings.mode().id()+","+solverSteps+","+solverNs);
        if (age%20==0 && (ticks.checkError() || bodies.checkError())) throw new IOException("写入失败。");
        if (count!=seen || elapsed<=0 || kind!=0) throw new IllegalStateException("观测不完整："+name+" "+age+" "+seen);
        if (++age == WINDOW+RECOVERY) {
            RagdollPhysicsWorld.clearAll(s);
            slots.clear(); sources.clear();
            if (++scene == scenes.length) {
                if (ticks.checkError() || bodies.checkError()) throw new IOException("写入失败。");
                ticks.close(); bodies.close();
                Files.writeString(Path.of("done"),"ok\n");
                s.halt(false);
            }
            age = -SETTLE;
        }
        solverSteps = 0; solverNs = 0;
        Arrays.fill(ns,0);
        pushes.clear(); loads.clear(); replies.clear(); strongest.clear(); pairs = 0;
        moves = candidates = steps = collisions = frames = awake = seen = terrainHits = selfHits = otherHits = 0;
    }
}
