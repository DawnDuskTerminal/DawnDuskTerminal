package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.content.ForestRanger;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 仅由 live.py 在隔离目录中编译。四轮分别观察单人、双人、反向碰撞及原版小麦引诱。 */
@EventBusSubscriber(modid = "dawnduskterminal")
public class Live {
    static PrintWriter log(String path) {
        try { return new PrintWriter(new FileOutputStream(path, true), true); }
        catch (IOException e) { throw new UncheckedIOException(e); }
    }
    static final PrintWriter poses = log("poses.csv"), frames = log("frames.tsv"), out = log("contact.tsv");
    static int wave, age = -60;
    static final int[] lanes = {-9,-3,2,7};
    static List<ServerPlayer> players = List.of();
    static Map<Cow,Integer> cows = new LinkedHashMap<>();
    static boolean built;
    static final AABB area = new AABB(-20,93,-15,20,115,15);
    static String vec(Vec3 v) { return v.x+","+v.y+","+v.z; }
    static void print(String name, Object... fields) {
        var s = new StringBuilder(wave+"\t"+age+"\t"+name);
        for (Object field:fields) s.append('\t').append(field instanceof Vec3 v ? vec(v) : field);
        out.println(s);
    }
    static int actor, sub;
    public static void applied(int part, Vec3 p, Vec3 impulse, Vec3 measured) {
        print("impulse",actor,sub,part,p,impulse,measured);
    }
    static void build(ServerLevel l) throws Exception {
        var server=l.getServer();
        if(server.getCommands().getDispatcher().execute("ddt ragdoll mode server",server.createCommandSourceStack())!=1)
            throw new IllegalStateException("无法选择服务端模式。");
        for(int x=-15;x<=15;x++) for(int z=-13;z<=12;z++) {
            l.setBlockAndUpdate(new BlockPos(x,99,z),Blocks.STONE.defaultBlockState());
            if(z>=-4 && z<=-2 && x>=0) l.setBlockAndUpdate(new BlockPos(x,100,z),Blocks.STONE_SLAB.defaultBlockState());
            if(z==2 || z==3) continue;
            if(z==1 || z==4 || z==6 || z==9 || (z>=7 && z<=8 && Math.abs(x)==12))
                for(int y=100;y<103;y++) l.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.STONE.defaultBlockState());
        }
        for(int x=-11;x<=11;x++) for(int z=7;z<=8;z++) l.setBlockAndUpdate(new BlockPos(x,100,z),Blocks.WATER.defaultBlockState());
    }
    static double z(int lane) {return lanes[lane]+(lane>=2 ? 1 : .5);}
    static void spawn(ServerLevel l, int lane) {
        var r = ForestRanger.FOREST_RANGER.get().create(l);
        r.moveTo(wave==2 ? -1.5 : .5,100.05+(lane==1 && wave!=2?.5:0),z(lane),180,0);
        r.setYBodyRot(180);
        r.setAppearance(ForestRangerEntity.Appearance.FOREST_RANGER);
        l.addFreshEntity(r);
        r.hurt(l.damageSources().genericKill(),1000);
        r.setDeltaMovement(Vec3.ZERO);
        if(wave==2) r.knockback(.28,-1,0);
        print("spawn",lane,r.getUUID(),r.getDeltaMovement());
    }
    static void herd(ServerLevel l,int lane) {
        for(int i=0;i<3;i++) {
            Cow c=EntityType.COW.create(l);
            double x=wave==2 ? .45+i*1.1:-2.1-i*1.1;
            c.moveTo(x,100.01+(lane==1 && wave==2?.5:0),z(lane)+(i%2==0?-.18:.18),-90,0);
            l.addFreshEntity(c); cows.put(c,lane);
            print("cow",lane,c.getId(),c.isNoAi());
        }
    }
    static void park(ServerPlayer p,int i) {
        p.setGameMode(GameType.SPECTATOR);
        p.connection.teleport(-4,105,-6+i, -90,30);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void strike(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l) || l!=l.getServer().overworld() || wave!=2 || age!=106) return;
        LivingEntity a=players.getFirst();
        a.knockback(.16,0,-1); a.hurtMarked=true;
        print("knock",a.getId(),a.getDeltaMovement());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void tick(LevelTickEvent.Post e) throws Exception {
        if (!(e.getLevel() instanceof ServerLevel l) || l!=l.getServer().overworld() || wave>=4) return;
        if(!built) {build(l); built=true;}
        players=l.players().stream().filter(p->p.getScoreboardName().matches("RagdollTester[12]"))
            .sorted(Comparator.comparing(ServerPlayer::getScoreboardName)).toList();
        if(players.size()!=2 || !Files.exists(Path.of("../client1/ready")) || !Files.exists(Path.of("../client2/ready")))return;
        if(age==-60)for(int i=0;i<2;i++) park(players.get(i),i);
        if(age==0 && wave!=2)for(int i=0;i<4;i++)spawn(l,i);
        if(age==80){
            for(int i=0;i<(wave==0?1:2);i++) {
                var p=players.get(i);
                p.setGameMode(GameType.SURVIVAL);
                if(wave==3) {
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT));
                    p.connection.teleport(4.5,100,i==0?-.5:8,90,10);
                } else {
                    p.connection.teleport(wave==2?.45:-1.9,100,z(0)+(i==0?-.31:.31),-90,10);
                }
                print("player",i,p.getId());
            }
        }
        if(age==100){
            if(wave<2) Files.writeString(Path.of("go"),"forward");
            if(wave==2) for(int i=0;i<4;i++) spawn(l,i);
            for(int i=1;i<4;i++)herd(l,i);
        }
        if(age==165) {
            Files.deleteIfExists(Path.of("go"));
            for(int i=0;i<2;i++)park(players.get(i),i);
            for(Cow cow:cows.keySet()) cow.discard();
            cows.clear();
        }
        for(var c:cows.keySet()){
            if(wave!=3 && age%5==0)c.getNavigation().moveTo(wave==2?-5:5,100,z(cows.get(c)),1.2);
            print("ai",c.getId(),c.position(),c.getDeltaMovement(),c.isInWater(),c.getNavigation().isDone(),c.getSpeed());
        }
        for(var p:players)if(!p.isSpectator())print("pos",p.getId(),p.position(),p.getDeltaMovement(),l.getGameTime());
        for(var c:l.getEntitiesOfClass(RagdollCorpseEntity.class,area)){
            var f=c.currentPose();
            print("pose",f.source(),RagdollPhysicsWorld.real(c),RagdollPhysicsWorld.isSleeping(c),RagdollPhysicsWorld.maxOverlap(c,false),f.root(),f.still(),l.getGameTime());
            if(age==370)c.discard();
        }
        if(++age>370){
            age=0;
            if(++wave==4)Files.writeString(Path.of("done"),"done");
        }
    }
}
