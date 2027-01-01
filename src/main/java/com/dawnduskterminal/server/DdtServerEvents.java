package com.dawnduskterminal.server;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.advancement.ChronoAdvancements;
import com.dawnduskterminal.advancement.ExplorationAdvancements;
import com.dawnduskterminal.config.DdtConfig;
import com.dawnduskterminal.modules.creature.ghast.DroneFields;
import com.dawnduskterminal.modules.creature.ghast.GhastEliteEntity;
import com.dawnduskterminal.modules.creature.surface.SurfaceAnomalySpawner;
import com.dawnduskterminal.modules.creature.virtualimage.VirtualImageRecording;
import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.modules.equipment.item.FruitGunItem;
import com.dawnduskterminal.modules.experiment.e055.BeetrootProcess;
import com.dawnduskterminal.modules.experiment.e065.Experiment065Field;
import com.dawnduskterminal.modules.experiment.e069.Experiment069Field;
import com.dawnduskterminal.modules.experiment.e076.Experiment076Reaction;
import com.dawnduskterminal.modules.experiment.e095.RequiemProcess;
import com.dawnduskterminal.modules.experiment.item.ExperimentRepair;
import com.dawnduskterminal.modules.experiment.item.FireJetProcess;
import com.dawnduskterminal.modules.experiment.item.GhastTrapProcess;
import com.dawnduskterminal.modules.fluid.content.PassionateTwilight;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import com.dawnduskterminal.modules.machine.world.AntibuilderType2Field;
import com.dawnduskterminal.modules.machine.world.CampCarminiteFireAura;
import com.dawnduskterminal.modules.portal.block.PortalBlock;
import com.dawnduskterminal.modules.portal.logic.PortalRoute;
import com.dawnduskterminal.modules.portal.logic.PortalTrigger;
import com.dawnduskterminal.network.FirstSunPayload;
import com.dawnduskterminal.progression.BossProgressTracker;
import com.dawnduskterminal.progression.BossRematch;
import com.dawnduskterminal.registry.AttachmentRegistry;
import com.dawnduskterminal.registry.DamageTypeRegistry;
import com.dawnduskterminal.world.ChronoCold;
import com.dawnduskterminal.world.ChronoConfigPayload;
import com.dawnduskterminal.world.ChronoLinePayload;
import com.dawnduskterminal.world.ChronoLineState;
import com.dawnduskterminal.world.ChronoMusicRegion;
import com.dawnduskterminal.world.ChronoRain;
import com.dawnduskterminal.world.HuiArmor;
import com.dawnduskterminal.world.LocalSpawnLimit;
import com.dawnduskterminal.world.StringSpawner;
import com.dawnduskterminal.world.structure.StructureExclusions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDrownEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import twilightforest.init.TFItems;
import twilightforest.init.TFMobEffects;

import java.util.List;

public final class DdtServerEvents {
    private static final double ITEM_SCAN_RADIUS = 12.0D;
    /** 燃料扫描间隔，10 tick 估算值 待测 */
    private static final int FUEL_SCAN_INTERVAL_TICKS = 10;
    // 异常停服后不得让旧工作线程读取下一会话的快照；此标记在当前进程内不再解除。
    private static volatile boolean restartRequired;

    private DdtServerEvents() {}

    /** 铁砧：高塔工具、护甲与 046 的分级维修，以及死人羽扇用尸化精华直接补满。 */
    public static void onAnvilUpdate(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();
        if (!left.isDamageableItem() || !left.isDamaged() || right.isEmpty()) {
            return;
        }
        int restore;
        if (ExperimentRepair.isTarget(left)) {
            restore = ExperimentRepair.restoreAmount(left.getMaxDamage(), right);
        } else if (left.is(Weapons.DEAD_MANS_FEATHER_FAN.get()) && right.is(TFItems.EXANIMATE_ESSENCE.get())) {
            restore = left.getMaxDamage();
        } else {
            return;
        }
        if (restore <= 0) {
            return;
        }
        ItemStack output = left.copyWithCount(1);
        output.setDamageValue(Math.max(0, left.getDamageValue() - restore));
        String name = event.getName();
        if (name != null && !name.isBlank()) {
            if (!name.equals(left.getHoverName().getString())) {
                output.set(DataComponents.CUSTOM_NAME, Component.literal(name));
            }
        } else if (left.has(DataComponents.CUSTOM_NAME)) {
            output.remove(DataComponents.CUSTOM_NAME);
        }
        event.setOutput(output);
        event.setCost(left.getOrDefault(DataComponents.REPAIR_COST, 0)
                + right.getOrDefault(DataComponents.REPAIR_COST, 0)
                + 1);
        event.setMaterialCost(1);
    }

    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        if (restartRequired) {
            throw new IllegalStateException(
                    "DawnDuskTerminal could not confirm that the previous server's chunk tasks stopped. "
                            + "Restart the game or server process before opening another world.");
        }
    }

    public static void onServerStarted(ServerStartedEvent event) {
        ServerLevel overworld = event.getServer().overworld();
        if (overworld == null) {
            DawnDuskTerminal.LOGGER.warn(
                    "DawnDuskTerminal overworld is not available, the chrono line stays at its fallback value");
            return;
        }
        ChronoLineState state = ChronoLineState.get(overworld);
        ChronoLineState.setServerLine(state.line());
        DawnDuskTerminal.LOGGER.info(
                "DawnDuskTerminal chrono line origin=({}, {}) normal=({}, {})",
                state.line().originX(),
                state.line().originZ(),
                state.line().normalX(),
                state.line().normalZ());
        if (net.neoforged.fml.ModList.get().isLoaded("c2me")) {
            DawnDuskTerminal.LOGGER.info(
                    "DawnDuskTerminal c2me is active (bundled; external copies are deduplicated by JarJar)");
        }

        Registry<Structure> structures = event.getServer().registryAccess().registryOrThrow(Registries.STRUCTURE);
        StructureExclusions.validate(structures);

        com.dawnduskterminal.debug.ChronoParityProbe.runIfRequested(event.getServer());
        com.dawnduskterminal.debug.ThreadWatchdog.start(event.getServer());
    }

    /**
     * 服务端每 tick 推进一次试验物品 043 的喷火过程、试验物品 066 的恶魂陷阱场、试验物品 076 被挖掉之后的那场反应、
     * 试验物品 095 的镇魂曲与试验物品 055 那个外泄的场
     *
     * <p>这几个过程都挂在 {@code ServerTickEvent.Post} 上而不是玩家或方块实体身上：松手、换物品、死亡、
     * 方块被挖掉都不打断，只有服务器停下才整批清掉，见 {@link #onServerStopped}
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        VirtualImageRecording.finishDeaths();
        com.dawnduskterminal.debug.ThreadWatchdog.heartbeat();
        FireJetProcess.tickAll();
        FruitGunItem.tickPendingShots();
        GhastTrapProcess.tickAll();
        RequiemProcess.tickAll();
        BeetrootProcess.tickAll();
        Experiment076Reaction.tickAll();
        StringSpawner.tick(event.getServer());
        ChronoRain.tickPlayerTears(event.getServer());
        SurfaceAnomalySpawner.tick(event.getServer());
        BossProgressTracker.finishDeaths();
        BossRematch.tick(event.getServer());
    }

    /**
     * 雨天淋在露天的地面生物身上那一点伤害
     *
     * <p>每只生物自己错开相位：{@code tickCount} 与实体 id 一起取模，全服的伤害结算不会挤在同一 tick。
     * 判定本身在 {@link ChronoRain} 里，这里只负责「谁在什么节拍上挨这一下」
     *
     * <p>挂 {@code EntityTickEvent.Post}（它只在活物的 {@code tick()} 末尾发）而不是遍历全维度实体：
     * 晴天第一句就出去了，雨天才往下走
     */
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity living)) {
            return;
        }
        if (living.level().isClientSide()) {
            return;
        }
        if (living instanceof twilightforest.entity.monster.CarminiteGhastling minion) {
            GhastEliteEntity.restoreMinion(minion);
        }
        if (!ChronoRain.isRainy(living.level())) {
            return;
        }
        if ((living.tickCount + living.getId()) % ChronoRain.DAMAGE_INTERVAL_TICKS != 0) {
            return;
        }
        if (ChronoRain.shouldHurt(living)) {
            ChronoRain.hurtInRain(living);
        }
    }

    /**
     * 极寒缺氧：呼吸判定改成「不换气」，氧气条按水下同一节拍消耗
     *
     * <p>对象与门槛全在 {@link ChronoCold#freezes(LivingEntity)}：维度、天气、地表、群系温度与资格。
     * 水下呼吸、潮涌能量与本来就能水下呼吸的生物在那里就排除了。
     */
    public static void onLivingBreathe(LivingBreatheEvent event) {
        LivingEntity entity = event.getEntity();
        if (!ChronoCold.freezes(entity)) {
            return;
        }
        event.setCanBreathe(false);
        event.setConsumeAirAmount(ChronoCold.AIR_CONSUME);
        event.setRefillAirAmount(0);
    }

    /**
     * 氧气条耗尽：原版溺水伤害置零，改由本模组的冰冻伤害每秒 2 点结算，并持续施加霜冻
     *
     * <p>事件每 tick 都会来（NeoForge 把空气压在 0），所以续期没有时长；伤害按
     * {@link ChronoCold#DAMAGE_INTERVAL_TICKS} 排节拍。气泡与气泡音沿用原版那一段。
     */
    public static void onLivingDrown(LivingDrownEvent event) {
        LivingEntity entity = event.getEntity();
        if (!ChronoCold.freezes(entity)) {
            return;
        }
        event.setDamageAmount(0.0F);
        entity.addEffect(new MobEffectInstance(TFMobEffects.FROSTY, ChronoCold.FROST_DURATION_TICKS, 0));
        if (entity.tickCount % ChronoCold.DAMAGE_INTERVAL_TICKS != 0) {
            return;
        }
        entity.hurt(
                entity.damageSources().source(DamageTypeRegistry.randomFreeze(entity.getRandom())), ChronoCold.DAMAGE);
    }

    /**
     * 霜冻效果带来的原版 {@code minecraft:freeze} 伤害压掉
     *
     * <p>参与结算的只有上面那每秒 2 点；霜冻只负责结霜表现与移速惩罚。
     */
    public static void onLivingDamage(LivingDamageEvent.Pre event) {
        if (!event.getSource().is(DamageTypes.FREEZE)) {
            return;
        }
        if (ChronoCold.freezes(event.getEntity())) {
            event.setNewDamage(0.0F);
        }
    }

    /** 最后一刻结束后仍可能发生首领死亡事件，须在保存玩家数据前完成结算。 */
    public static void onServerStopping(ServerStoppingEvent event) {
        BossProgressTracker.finishDeaths();
    }

    /** 清理服务器会话；晨昏线与实体容量快照仅在区块任务全部结束后释放。 */
    public static void onServerStopped(ServerStoppedEvent event) {
        VirtualImageRecording.clear();
        BossProgressTracker.clear();
        com.dawnduskterminal.debug.ThreadWatchdog.stop();
        finishServerSession(event.getServer());
        FireJetProcess.clear();
        FruitGunItem.clearPendingShots();
        GhastTrapProcess.clear();
        RequiemProcess.clear();
        BeetrootProcess.clear();
        Experiment076Reaction.clear();
        DroneFields.clear();
        Experiment065Field.clear();
        Experiment069Field.clear();
        AntibuilderType2Field.clear();
        CampCarminiteFireAura.clear();
    }

    static void finishServerSession(MinecraftServer server) {
        try {
            boolean hasWork = false;
            for (ServerLevel level : server.getAllLevels()) {
                // c2me 亦通过此方法将尚未释放的生成任务纳入原版停服等待条件。
                hasWork |= level.getChunkSource().chunkMap.hasWork();
            }
            finishServerSession(hasWork);
        } catch (RuntimeException error) {
            restartRequired = true;
            DawnDuskTerminal.LOGGER.error(
                    "Cannot inspect stopped server's chunk tasks; retaining session snapshots. Restart required.",
                    error);
        }
    }

    static void finishServerSession(boolean hasWork) {
        if (hasWork || restartRequired) {
            restartRequired = true;
            DawnDuskTerminal.LOGGER.error(
                    "Stopped server may still have chunk tasks; retaining session snapshots. Restart required.");
            return;
        }
        LocalSpawnLimit.clear();
        ChronoLineState.resetServerLine();
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ChronoAdvancements.restoreProgress(player);
            ensureLine(player.server);
            PacketDistributor.sendToPlayer(player, new ChronoLinePayload(ChronoLineState.serverLine()));
            sendChronoConfig(player, new ChronoConfigPayload(DdtConfig.chronoConfig()));
        }
    }

    public static void syncChronoConfig() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            if (server != ServerLifecycleHooks.getCurrentServer() || !server.isRunning()) {
                return;
            }
            ChronoConfigPayload payload = new ChronoConfigPayload(DdtConfig.chronoConfig());
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                sendChronoConfig(player, payload);
            }
        });
    }

    private static void sendChronoConfig(ServerPlayer player, ChronoConfigPayload payload) {
        if (player.connection.hasChannel(ChronoConfigPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    private static void ensureLine(MinecraftServer server) {
        if (ChronoLineState.hasServerLine()) {
            return;
        }
        ServerLevel overworld = server.overworld();
        if (overworld == null) {
            return;
        }
        ChronoLineState.setServerLine(ChronoLineState.get(overworld).line());
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        VirtualImageRecording.sample(player);
        // 红篝火 16 格内的消耗度：小增量取反由 CampCarminiteFireExhaustionMixin 当场做掉，
        // 这里补「走过来的时候消耗度本来就是 0」那一种，见 CampCarminiteFireAura
        CampCarminiteFireAura.tick(player);
        HuiArmor.tick(player);
        // 所有玩家的 tickCount 同相位，直接取模会让全服在同一刻一起扫 12 格
        // 用实体 id 错开相位，平均开销不变，但不再形成每 10 tick 一次的尖峰
        if ((player.tickCount + player.getId()) % FUEL_SCAN_INTERVAL_TICKS == 0) {
            scanFuelItems(player);
        }
        if (PortalTrigger.isChrono(player)) {
            ExplorationAdvancements.tick(player);
            // 首次到访音乐与玩家的进度授予分别记录。
            if (!Boolean.TRUE.equals(player.getExistingDataOrNull(AttachmentRegistry.VISITED_POLAR_DAWN))
                    && ChronoMusicRegion.biomeAt(player.level(), player.blockPosition())
                            == ChronoMusicRegion.POLAR_DAWN) {
                player.setData(AttachmentRegistry.VISITED_POLAR_DAWN, true);
                PacketDistributor.sendToPlayer(player, FirstSunPayload.INSTANCE);
            }
            if (ChronoLineState.hasServerLine() && player.tickCount % 20 == 0) {
                double param = ChronoLineState.serverLine().param(player.getX(), player.getZ());
                com.dawnduskterminal.advancement.ModCriteria.lineParam().trigger(player, param);
            }
        }
    }

    private static void scanFuelItems(ServerPlayer player) {
        List<ItemEntity> items = player.level()
                .getEntitiesOfClass(
                        ItemEntity.class,
                        player.getBoundingBox().inflate(ITEM_SCAN_RADIUS),
                        item -> PortalRoute.poolRoute(player.level().dimension(), item.getItem()) != null);
        for (ItemEntity item : items) {
            BlockPos pos = item.blockPosition();
            if (item.level().getBlockState(pos).is(Blocks.WATER)) {
                PortalBlock.tryIgnite(item.level(), pos, item);
            }
        }
    }

    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        // 死亡事件两端都会发，附件只能由服务端写
        if (dead.level().isClientSide) {
            return;
        }
        if (dead.level() instanceof ServerLevel serverLevel) {
            BossRematch.onBossKilled(serverLevel, dead);
        }
        if (!(dead.getKillCredit() instanceof Player killer)) {
            return;
        }
        BossProgressTracker.onBossKilled(event, killer);
    }

    /**
     * 原版 {@code minecraft:bucket} 不能舀 unstable_liquid 与 passionate_twilight
     *
     * 尝试去舀不会拾起流体：交互被取消，播工具损坏音效，销毁一个桶。这两种流体交给苍穹罐处理
     * （见 {@link com.dawnduskterminal.modules.fluid.item.CanocanItem}）
     */
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(Items.BUCKET)) {
            return;
        }
        Level level = event.getLevel();
        BlockHitResult hit = Item.getPlayerPOVHitResult(level, event.getEntity(), ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        FluidState fluidState = level.getFluidState(pos);
        if (!fluidState.isSource()
                || (fluidState.getType() != UnstableLiquid.SOURCE.get()
                        && fluidState.getType() != PassionateTwilight.SOURCE.get())) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
        if (!level.isClientSide()) {
            level.playSound(null, pos, SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 1.0F, 1.0F);
            stack.shrink(1);
        }
    }
}
