package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.creature.ghast.GhastEliteEntity;
import com.dawnduskterminal.modules.creature.ghast.TowerGhastEntity;
import com.dawnduskterminal.modules.creature.ghast.content.Ghasbigail;
import com.dawnduskterminal.modules.creature.ghast.content.GhastElite;
import com.dawnduskterminal.modules.creature.ghast.content.GhastFruity;
import com.dawnduskterminal.modules.creature.ghast.content.Ghayelliupiter;
import com.dawnduskterminal.modules.creature.ghast.content.TestGhast592;
import com.dawnduskterminal.modules.creature.ghast.content.TowerGhast;
import com.dawnduskterminal.modules.creature.goblinknight.content.GoblinKnight;
import com.dawnduskterminal.modules.creature.ranger.content.ForestRanger;
import com.dawnduskterminal.modules.creature.surface.content.Strings;
import com.dawnduskterminal.modules.creature.virtualimage.content.VirtualImage;
import com.dawnduskterminal.modules.experiment.content.ExpowheelFleshbook;
import com.dawnduskterminal.modules.experiment.e057.content.Experiment057;
import com.dawnduskterminal.modules.ysm.YsmModel;
import com.dawnduskterminal.modules.ysm.YsmPackUser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * 主动画的选择顺序
 *
 * <p>死亡要压过受击，受击要压过移动。这套模型包自带 {@code attacked} 与 {@code death} 两个片段，
 * 而 YSM 的宿主状态机也是这么分的优先级；顺序写错的话受击时会继续播 idle，死亡时会用 GeckoLib 那套
 * 通用倒地
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class TowerGhastAnimationTests {
    @GameTest(template = "ddt_empty")
    public static void deathBeatsHurtBeatsMoving(GameTestHelper helper) {
        Level level = helper.getLevel();
        TowerGhastEntity ghast = new TowerGhastEntity(TowerGhast.TOWER_GHAST.get(), level);

        helper.assertTrue(
                clipOf(ghast, true).equals("walk") || clipOf(ghast, true).equals("run"),
                "a healthy moving ghast must use walk or run");
        helper.assertTrue(clipOf(ghast, false).equals("idle"), "a healthy still ghast must idle");

        ghast.hurtTime = 5;
        helper.assertTrue(clipOf(ghast, true).equals("attacked"), "a hurt ghast must use attacked even while moving");

        ghast.setHealth(0.0F);
        helper.assertTrue(clipOf(ghast, true).equals("death"), "a dying ghast must use death even while hurt");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void testGhast592KeepsFloatingClips(GameTestHelper helper) {
        var ghast = TestGhast592.ENTITY.get().create(helper.getLevel());
        ghast.setDeltaMovement(.2, 0, 0);
        ghast.hurtTime = 5;
        helper.assertTrue(clipOf(ghast, true).equals("walk"), "测试恶魂592在快速移动或受击时应保持漂浮移动。");
        ghast.setHealth(0);
        helper.assertTrue(clipOf(ghast, false).equals("idle"), "测试恶魂592不得调用高塔恶魂的死亡动画。");
        helper.succeed();
    }

    /**
     * 外观开关的同步格式：{@code hat=1.0;cloth=2.0}，同名键覆盖、每次修改递增序号
     *
     * <p>格式一旦变了客户端就解析不出来（表现为「命令没反应」），所以在这里钉住。
     */
    @GameTest(template = "ddt_empty")
    public static void roamingBlobRoundTrips(GameTestHelper helper) {
        TowerGhastEntity ghast = new TowerGhastEntity(TowerGhast.TOWER_GHAST.get(), helper.getLevel());
        checkRoaming(helper, ghast);
        // 同一套同步通道被所有模型包实体共用，大恶魂也要能走通
        checkRoaming(helper, new GhastEliteEntity(GhastElite.GHAST_ELITE.get(), helper.getLevel()));
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void ysmCommandsSynchronizeAllHosts(GameTestHelper helper) throws CommandSyntaxException {
        List<Entity> hosts = List.of(
                helper.spawn(TowerGhast.TOWER_GHAST.get(), 3, 3, 3),
                helper.spawn(TestGhast592.ENTITY.get(), 3, 3, 6),
                helper.spawn(GhastElite.GHAST_ELITE.get(), 10, 3, 10),
                helper.spawn(GhastFruity.GHASTFRUITY.get(), 5, 3, 5),
                helper.spawn(Ghasbigail.DRONE.get(), 6, 3, 6),
                helper.spawn(Ghayelliupiter.MOTHER.get(), 8, 3, 8),
                helper.spawn(ForestRanger.FOREST_RANGER.get(), 4, 3, 4),
                helper.spawn(GoblinKnight.ENTITY.get(), 11, 3, 4),
                helper.spawn(Strings.STRING.get(), 7, 3, 7),
                helper.spawn(VirtualImage.VIRTUAL_IMAGE.get(), 2, 3, 2),
                helper.spawn(Experiment057.BLADE.get(), 3, 5, 3),
                helper.spawn(ExpowheelFleshbook.EXPOWHEEL.get(), 4, 5, 4));
        var other = helper.spawn(EntityType.ARMOR_STAND, 5, 3, 3);
        String tag = "ysm_" + other.getId();
        other.addTag(tag);
        hosts.forEach(entity -> entity.addTag(tag));
        var source = other.createCommandSourceStack().withPermission(2).withSuppressedOutput();
        var dispatcher = helper.getLevel().getServer().getCommands().getDispatcher();
        var root = dispatcher.getRoot().getChild("ddt");
        helper.assertTrue(!root.canUse(source.withPermission(1)), "根命令必须保留权限限制。");
        for (String old : List.of("pack", "action", "roaming")) {
            helper.assertTrue(root.getChild(old) == null, "不应保留旧的顶级命令：" + old);
        }
        String targets = " @e[tag=" + tag + "]";
        String pack = "ddt ysm pack" + targets + " ";
        String action = "ddt ysm action" + targets + " ";
        String roaming = "ddt ysm roaming" + targets + " ";
        helper.assertTrue(dispatcher.execute("ddt ysm stop " + other.getUUID(), source) == 0, "普通实体不得接受请求。");
        helper.assertTrue(
                dispatcher.execute(pack + "\"client:alternate/model\"", source) == hosts.size(), "应接受外部包名并跳过普通实体。");
        helper.assertTrue(dispatcher.execute(roaming + "hat 1", source) == hosts.size(), "所有宿主均应接受外观请求。");
        for (int i = 1; i <= 2; i++) {
            helper.assertTrue(dispatcher.execute(action + "\"swing:sword\"", source) == hosts.size(), "应支持带冒号的动作和重播。");
            for (Entity host : hosts) {
                var user = (YsmPackUser) host;
                helper.assertTrue(user.actionSeq() == 1 + i && user.actionKey().equals("swing:sword"), "动作序号不符。");
            }
        }
        for (String invalid : List.of("\"invalid id\"", "a:../b", "a:", ":test", "a:a//b", "x".repeat(257))) {
            helper.assertTrue(dispatcher.execute(pack + invalid, source) == 0, "无效的包名不得计为成功：" + invalid);
        }
        helper.assertTrue(
                dispatcher.execute(action + "\"\"", source) == 0
                        && dispatcher.execute(roaming + "hat " + "9".repeat(50), source) == 0,
                "无效的动作和超出范围的数值不得计为成功。");
        for (Entity host : hosts) {
            var user = (YsmPackUser) host;
            var id = BuiltInRegistries.ENTITY_TYPE.getKey(host.getType());
            helper.assertTrue(user.defaultYsmModel().id().equals(id) && YsmModel.builtIn(id) != null, "默认绑定不符：" + id);
            helper.assertTrue(!user.setRoaming("hat", Double.NaN) && !user.setRoaming("a;b", 2), "非法外观值不得写入。");
            var late = (YsmPackUser) host.getType().create(helper.getLevel());
            late.getEntityData().assignValues(host.getEntityData().getNonDefaultValues());
            helper.assertTrue(
                    late.ysmPackSeq() == 1
                            && late.ysmPackId().equals("client:alternate/model")
                            && late.actionSeq() == 3
                            && late.actionKey().equals("swing:sword")
                            && late.roamingSeq() == 2
                            && late.roamingBlob().equals("hat=1.0"),
                    "晚加入追踪的数据不完整：" + id);
        }
        helper.assertTrue(dispatcher.execute("ddt ysm stop" + targets, source) == hosts.size(), "应停止所有手动层。");
        for (Entity host : hosts) {
            var user = (YsmPackUser) host;
            helper.assertTrue(
                    user.actionKey().isEmpty()
                            && user.actionSeq() == 4
                            && user.roamingBlob().equals("hat=1.0")
                            && user.ysmPackId().equals("client:alternate/model"),
                    "停止不应改变外观和模型。");
        }
        helper.assertTrue(
                dispatcher.execute(action + "idle", source) == hosts.size()
                        && dispatcher.execute(pack + "client:alternate/model", source) == hosts.size(),
                "重复选择同一包也必须更新状态。");
        for (Entity host : hosts) {
            var user = (YsmPackUser) host;
            helper.assertTrue(
                    user.ysmPackSeq() == 2
                            && user.roamingBlob().isEmpty()
                            && user.actionKey().isEmpty(),
                    "旧动作或外观残留。");
        }
        helper.assertTrue(
                dispatcher.execute(pack + "forest_ranger", source) == hosts.size()
                        && dispatcher.execute(pack + "\"\"", source) == hosts.size(),
                "应接受省略命名空间的包名并允许空串还原。");
        for (Entity host : hosts)
            helper.assertTrue(((YsmPackUser) host).ysmPackId().isEmpty(), "空串应恢复默认包。");
        helper.assertTrue(
                dispatcher.execute(pack + "dawnduskterminal:tower_ghast", source) == hosts.size()
                        && dispatcher.execute(action + "statue", source) == hosts.size()
                        && dispatcher.execute(roaming + "hat 1", source) == hosts.size()
                        && dispatcher.execute("ddt ysm reset" + targets, source) == hosts.size(),
                "应接受换包后的动作、外观和还原请求。");
        for (Entity host : hosts) {
            var user = (YsmPackUser) host;
            helper.assertTrue(
                    user.ysmPackId().isEmpty()
                            && user.resolvedPack().equals(user.defaultYsmModel().id())
                            && user.roamingBlob().isEmpty()
                            && user.actionKey().isEmpty(),
                    "还原后不应保留覆盖状态。");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void muteOnlySuppressesAmbientVoice(GameTestHelper helper) {
        class Probe extends TowerGhastEntity {
            Probe() {
                super(TowerGhast.TOWER_GHAST.get(), helper.getLevel());
            }

            void verify() {
                var ambient = getAmbientSound();
                var hurt = getHurtSound(damageSources().generic());
                var death = getDeathSound();
                helper.assertTrue(ambient != null && hurt != null && death != null, "默认状态应启用全部声音。");
                setRoaming("mute", 1);
                playAction("id4");
                helper.assertTrue(getAmbientSound() == null, "静音开关应禁止随机待机语音。");
                helper.assertTrue(
                        getHurtSound(damageSources().generic()) == hurt && getDeathSound() == death,
                        "静音开关不得改变受击与死亡声音。");
                helper.assertTrue(actionSeq() == 1 && actionKey().equals("id4"), "静音开关不得阻止手动语音。");
                setRoaming("mute", 0);
                helper.assertTrue(getAmbientSound() == ambient, "关闭静音后应恢复随机待机语音。");
            }
        }
        new Probe().verify();
        helper.succeed();
    }

    private static void checkRoaming(GameTestHelper helper, YsmPackUser ghast) {
        ghast.setRoaming("hat", 1);
        ghast.setRoaming("cloth", 2);
        helper.assertTrue("hat=1.0;cloth=2.0".equals(ghast.roamingBlob()), "开关应累积：" + ghast.roamingBlob());
        helper.assertTrue(ghast.roamingSeq() == 2, "每次修改都要递增序号");
        ghast.setRoaming("hat", 0);
        helper.assertTrue("hat=0.0;cloth=2.0".equals(ghast.roamingBlob()), "同名键应覆盖：" + ghast.roamingBlob());
        for (int i = 2; i < 64; i++) helper.assertTrue(ghast.setRoaming("k" + i, i), "上限以内应允许新增外观项。");
        int seq = ghast.roamingSeq();
        String blob = ghast.roamingBlob();
        helper.assertTrue(
                !ghast.setRoaming("extra", 1)
                        && !ghast.setRoaming("x".repeat(65), 1)
                        && !ghast.setRoaming("hat", Double.POSITIVE_INFINITY)
                        && ghast.roamingSeq() == seq
                        && ghast.roamingBlob().equals(blob),
                "无效请求不得破坏已有外观。");
        helper.assertTrue(
                ghast.setRoaming("roaming.hat", 1) && ghast.roamingBlob().startsWith("hat=1.0;"),
                "即使外观项已达上限，也应允许按完整变量名覆盖原值。");
    }

    private static String clipOf(TowerGhastEntity ghast, boolean moving) {
        return ghast.mainAnimation(moving);
    }
}
