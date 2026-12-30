package com.dawnduskterminal;

import com.dawnduskterminal.advancement.ChronoAdvancements;
import com.dawnduskterminal.advancement.ModCriteria;
import com.dawnduskterminal.client.DdtClient;
import com.dawnduskterminal.command.DdtCommands;
import com.dawnduskterminal.config.DdtConfig;
import com.dawnduskterminal.debug.ChunkLoadProgress;
import com.dawnduskterminal.modules.creature.entity.ForestRangerEntity;
import com.dawnduskterminal.modules.creature.entity.GhaslimeEntity;
import com.dawnduskterminal.modules.creature.entity.GhastDeflect;
import com.dawnduskterminal.modules.creature.entity.GhastKin;
import com.dawnduskterminal.modules.creature.entity.RangerFlightBreaker;
import com.dawnduskterminal.modules.creature.entity.SurfaceAnomalyEntity;
import com.dawnduskterminal.modules.creature.entity.VirtualImageRecording;
import com.dawnduskterminal.modules.creature.network.DeathMotionPayload;
import com.dawnduskterminal.modules.creature.registry.ModCreatures;
import com.dawnduskterminal.modules.equipment.content.PhantomShield;
import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.modules.equipment.registry.ModArmorMaterials;
import com.dawnduskterminal.modules.equipment.registry.ModEquipment;
import com.dawnduskterminal.modules.experiment.registry.ModDataComponents;
import com.dawnduskterminal.modules.experiment.registry.ModExperiments;
import com.dawnduskterminal.modules.experiment.world.Experiment010Cages;
import com.dawnduskterminal.modules.experiment.world.Experiment065Field;
import com.dawnduskterminal.modules.food.registry.ModSusCakes;
import com.dawnduskterminal.modules.machine.registry.ModMachines;
import com.dawnduskterminal.modules.material.registry.ModMaterials;
import com.dawnduskterminal.modules.portal.block.NetherGateBlock;
import com.dawnduskterminal.modules.portal.registry.ModPortal;
import com.dawnduskterminal.modules.terrain.ore.registry.ModChronoOres;
import com.dawnduskterminal.modules.terrain.registry.ModTerrain;
import com.dawnduskterminal.modules.trophy.registry.ModTrophies;
import com.dawnduskterminal.network.ModNetwork;
import com.dawnduskterminal.registry.ModAttachments;
import com.dawnduskterminal.registry.ModBiomeSources;
import com.dawnduskterminal.registry.ModBlockEntities;
import com.dawnduskterminal.registry.ModCreativeTabs;
import com.dawnduskterminal.registry.ModDensityFunctions;
import com.dawnduskterminal.registry.ModEffects;
import com.dawnduskterminal.registry.ModFeatures;
import com.dawnduskterminal.registry.ModIngredients;
import com.dawnduskterminal.registry.ModLootFunctions;
import com.dawnduskterminal.registry.ModParticles;
import com.dawnduskterminal.registry.ModPotions;
import com.dawnduskterminal.registry.ModProcessors;
import com.dawnduskterminal.registry.ModRecipeSerializers;
import com.dawnduskterminal.registry.ModScorchingTwilight;
import com.dawnduskterminal.registry.ModSounds;
import com.dawnduskterminal.registry.ModStructures;
import com.dawnduskterminal.registry.ModTrunkPlacers;
import com.dawnduskterminal.server.DdtServerEvents;
import com.dawnduskterminal.world.CarminiteBlast;
import com.dawnduskterminal.world.ChronoRainSpawns;
import com.dawnduskterminal.world.DarkForestSpawns;
import com.dawnduskterminal.world.FluidReactions;
import com.dawnduskterminal.world.HuiArmor;
import com.dawnduskterminal.world.LocalSpawnLimit;
import com.dawnduskterminal.world.MachinebowFireworks;
import com.dawnduskterminal.world.VirtualImageSpawns;
import com.dawnduskterminal.world.structure.TreehouseRangers;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(DawnDuskTerminal.MOD_ID)
public final class DawnDuskTerminal {
    public static final String MOD_ID = "dawnduskterminal";
    public static final Logger LOGGER = LoggerFactory.getLogger("DawnDuskTerminal");

    public DawnDuskTerminal(IEventBus modBus, ModContainer container) {
        ModPortal.register(modBus);
        ModScorchingTwilight.register(modBus);
        ModMachines.register(modBus);
        ModSusCakes.register(modBus);
        ModBlockEntities.register(modBus);
        ModTerrain.register(modBus);
        ModChronoOres.register(modBus);
        ModMaterials.register(modBus);
        ModTrophies.register(modBus);
        ModArmorMaterials.register(modBus);
        ModEquipment.register(modBus);
        ModExperiments.register(modBus);
        ModParticles.register(modBus);
        ModIngredients.register(modBus);
        ModEffects.register(modBus);
        ModPotions.register(modBus);
        ModCreatures.register(modBus);
        ModAttachments.register(modBus);
        ModSounds.register(modBus);
        ModCriteria.register(modBus);
        ModBiomeSources.register(modBus);
        ModStructures.register(modBus);
        ModProcessors.register(modBus);
        ModLootFunctions.register(modBus);
        ModDensityFunctions.register(modBus);
        ModFeatures.register(modBus);
        ModTrunkPlacers.register(modBus);
        ModRecipeSerializers.register(modBus);
        ModCreativeTabs.register(modBus);
        ModDataComponents.register(modBus);

        modBus.addListener(ModNetwork::registerPayloads);
        // 药水物品的默认药水内容只能等药水注册完再写，见 ModPotions#modifyDefaultComponents
        modBus.addListener(ModPotions::modifyDefaultComponents);
        // 两件都要挂：Loading 是启动时配置刚生效那一刻，Reloading 是玩家改完配置重载
        modBus.addListener((ModConfigEvent.Loading event) -> DdtConfig.refreshCache());
        modBus.addListener((ModConfigEvent.Reloading event) -> DdtConfig.refreshCache());
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            FluidReactions.register();
            ModPotions.registerDispenserBehaviors();
            Weapons.registerDispenserBehaviors();
        }));

        NeoForge.EVENT_BUS.addListener(DeathMotionPayload::beforeTick);
        NeoForge.EVENT_BUS.addListener(DdtServerEvents::onAnvilUpdate);
        // 区块加载进度：测试服务器的区块等待用这个计数区分「还在生成」与「卡死了」，见 ChunkLoadProgress
        NeoForge.EVENT_BUS.addListener(ChunkLoadProgress::onChunkLoad);
        // 稳定药水的炼药配方：药水配方没有数据包形式，只能在事件里补，见 ModPotions#registerBrewingRecipes
        NeoForge.EVENT_BUS.addListener(ModPotions::registerBrewingRecipes);
        NeoForge.EVENT_BUS.addListener(DdtServerEvents::onServerAboutToStart);
        NeoForge.EVENT_BUS.addListener(DdtServerEvents::onServerStarted);
        NeoForge.EVENT_BUS.addListener(DdtServerEvents::onServerStopped);
        NeoForge.EVENT_BUS.addListener(DdtServerEvents::onServerTick);
        NeoForge.EVENT_BUS.addListener(DdtServerEvents::onEntityTick);
        NeoForge.EVENT_BUS.addListener(SurfaceAnomalyEntity::onProjectileTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, SurfaceAnomalyEntity::onProjectileImpact);
        NeoForge.EVENT_BUS.addListener(DdtServerEvents::onLivingBreathe);
        NeoForge.EVENT_BUS.addListener(DdtServerEvents::onLivingDrown);
        NeoForge.EVENT_BUS.addListener(DdtServerEvents::onLivingDamage);
        NeoForge.EVENT_BUS.addListener(DdtServerEvents::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(ChronoAdvancements::onEffectAdded);
        NeoForge.EVENT_BUS.addListener(ChronoAdvancements::onDrinkFinished);
        NeoForge.EVENT_BUS.addListener(DdtServerEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(DdtServerEvents::onPlayerLogout);
        NeoForge.EVENT_BUS.addListener(DdtServerEvents::onPlayerChangedDimension);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, DdtServerEvents::recordPlayerAttack);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, DdtServerEvents::recordPlayerBlockInteraction);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, DdtServerEvents::recordPlayerEntityInteraction);
        NeoForge.EVENT_BUS.addListener(HuiArmor::onLogout);
        NeoForge.EVENT_BUS.addListener(PhantomShield::onDamage);
        NeoForge.EVENT_BUS.addListener(HuiArmor::onDamage);
        NeoForge.EVENT_BUS.addListener(DdtServerEvents::onLivingDeath);
        // 森林游侠的箭命中飞行中的玩家：伤害落地后打断一次飞行，见 RangerFlightBreaker
        NeoForge.EVENT_BUS.addListener(RangerFlightBreaker::onLivingDamage);
        NeoForge.EVENT_BUS.addListener(ForestRangerEntity::onCompanionTarget);
        NeoForge.EVENT_BUS.addListener(TreehouseRangers::onPotentialSpawns);
        NeoForge.EVENT_BUS.addListener(TreehouseRangers::onPositionCheck);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, TreehouseRangers::onChestInteraction);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, VirtualImageRecording::onDeath);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SurfaceAnomalyEntity::suppressExperience);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SurfaceAnomalyEntity::suppressDrops);
        NeoForge.EVENT_BUS.addListener(DdtServerEvents::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(NetherGateBlock::ignite);
        // 试验物品 065 的场：范围里打出的伤害一律无效，判定与场心登记都在 Experiment065Field
        NeoForge.EVENT_BUS.addListener(Experiment065Field::onLivingIncomingDamage);
        // 火箭机弩的火箭：星数、力量、火矢、无敌帧在伤害落地前补，冲击削的那一次击退在落地后削
        NeoForge.EVENT_BUS.addListener(MachinebowFireworks::onLivingIncomingDamage);
        NeoForge.EVENT_BUS.addListener(MachinebowFireworks::onLivingKnockBack);
        // 试验物品 052 的连锁：主爆炸进行中把范围内的同类方块从破坏名单里摘出来、排到下一 tick 引爆
        NeoForge.EVENT_BUS.addListener(CarminiteBlast::protectArmedBlocks);
        NeoForge.EVENT_BUS.addListener(DdtCommands::register);
        NeoForge.EVENT_BUS.addListener(Experiment010Cages::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(Experiment010Cages::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(Experiment010Cages::onLevelTick);
        NeoForge.EVENT_BUS.addListener(Experiment010Cages::onDespawn);
        NeoForge.EVENT_BUS.addListener(GhastKin::onJoin);
        NeoForge.EVENT_BUS.addListener(GhastKin::onInvulnerability);
        NeoForge.EVENT_BUS.addListener(GhastDeflect::onProjectileImpact);
        NeoForge.EVENT_BUS.addListener(GhaslimeEntity::onSplit);
        // 黑森林腹地的生成落点与恶魂名额由 DarkForestSpawns 判定。
        NeoForge.EVENT_BUS.addListener(DarkForestSpawns::onPositionCheck);
        // 雨天压制露天生长的生物：露天判定与淋雨伤害共用 ChronoRain 那一套，见 ChronoRainSpawns
        NeoForge.EVENT_BUS.addListener(ChronoRainSpawns::onPositionCheck);
        // 虚像只在河海类群系里刷：落点群系的怪物表里没写它就否决，见 VirtualImageSpawns
        NeoForge.EVENT_BUS.addListener(VirtualImageSpawns::onPositionCheck);
        NeoForge.EVENT_BUS.addListener(LocalSpawnLimit::onEntityJoin);

        if (FMLEnvironment.dist == Dist.CLIENT) {
            DdtClient.init(modBus);
        }

        container.registerConfig(ModConfig.Type.COMMON, DdtConfig.SPEC);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
