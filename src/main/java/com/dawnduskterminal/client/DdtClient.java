package com.dawnduskterminal.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.ContinuousYaw;
import com.dawnduskterminal.client.animation.YsmEntityReload;
import com.dawnduskterminal.client.model.HueBandModel;
import com.dawnduskterminal.client.model.LoopTileModel;
import com.dawnduskterminal.client.model.VerticalConnectedModel;
import com.dawnduskterminal.modules.creature.client.DeathRagdoll;
import com.dawnduskterminal.modules.creature.client.ForestRangerRenderer;
import com.dawnduskterminal.modules.creature.client.GhaslimeRenderer;
import com.dawnduskterminal.modules.creature.client.GhastEliteRenderer;
import com.dawnduskterminal.modules.creature.client.GhastEliteTearParticles;
import com.dawnduskterminal.modules.creature.client.GhastFruityRenderer;
import com.dawnduskterminal.modules.creature.client.GhayelliupiterRenderer;
import com.dawnduskterminal.modules.creature.client.GhayelliupiterSound;
import com.dawnduskterminal.modules.creature.client.GoblinKnightRenderer;
import com.dawnduskterminal.modules.creature.client.LivingArmorRenderer;
import com.dawnduskterminal.modules.creature.client.MosquitoRenderer;
import com.dawnduskterminal.modules.creature.client.RagdollDragClient;
import com.dawnduskterminal.modules.creature.client.RangerInventoryScreen;
import com.dawnduskterminal.modules.creature.client.SandmanRenderer;
import com.dawnduskterminal.modules.creature.client.StringRenderer;
import com.dawnduskterminal.modules.creature.client.TowerGhastRenderer;
import com.dawnduskterminal.modules.creature.client.VirtualImageRenderer;
import com.dawnduskterminal.modules.creature.content.ForestRanger;
import com.dawnduskterminal.modules.creature.content.Ghaslime;
import com.dawnduskterminal.modules.creature.content.GhastElite;
import com.dawnduskterminal.modules.creature.content.Mosquito;
import com.dawnduskterminal.modules.creature.content.SurfaceAnomaly;
import com.dawnduskterminal.modules.equipment.client.DiracArmorTexture;
import com.dawnduskterminal.modules.equipment.client.FacetedArmorModel;
import com.dawnduskterminal.modules.equipment.client.FruitProjectileRenderer;
import com.dawnduskterminal.modules.equipment.client.GhastSpyglassScope;
import com.dawnduskterminal.modules.equipment.client.GreatHornSound;
import com.dawnduskterminal.modules.equipment.client.NightMothRenderer;
import com.dawnduskterminal.modules.equipment.client.PhantomShieldRenderer;
import com.dawnduskterminal.modules.equipment.client.PrismTraceParticle;
import com.dawnduskterminal.modules.equipment.client.ScarletMolybdenumArmorModel;
import com.dawnduskterminal.modules.equipment.client.TearsOfBloodPose;
import com.dawnduskterminal.modules.equipment.client.WhiteLandHolySwordPose;
import com.dawnduskterminal.modules.equipment.content.GhastSpyglass;
import com.dawnduskterminal.modules.equipment.content.PhantomShield;
import com.dawnduskterminal.modules.equipment.content.ScarletMolybdArmor;
import com.dawnduskterminal.modules.equipment.content.StringFishingRod;
import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.modules.equipment.entity.StringFishingHook;
import com.dawnduskterminal.modules.equipment.item.NightMothItem;
import com.dawnduskterminal.modules.experiment.block.Experiment059Block;
import com.dawnduskterminal.modules.experiment.client.CarminiteParticle;
import com.dawnduskterminal.modules.experiment.client.Experiment004Screen;
import com.dawnduskterminal.modules.experiment.client.Experiment011PlateRenderer;
import com.dawnduskterminal.modules.experiment.client.Experiment027Particle;
import com.dawnduskterminal.modules.experiment.client.Experiment028Renderer;
import com.dawnduskterminal.modules.experiment.client.Experiment045ShieldRenderer;
import com.dawnduskterminal.modules.experiment.client.Experiment051Screen;
import com.dawnduskterminal.modules.experiment.client.Experiment055Sounds;
import com.dawnduskterminal.modules.experiment.client.Experiment056Renderer;
import com.dawnduskterminal.modules.experiment.client.Experiment057BladeRenderer;
import com.dawnduskterminal.modules.experiment.client.Experiment076ItemRenderer;
import com.dawnduskterminal.modules.experiment.client.Experiment076Renderer;
import com.dawnduskterminal.modules.experiment.client.Experiment115PillarModel;
import com.dawnduskterminal.modules.experiment.client.Experiment115ShotRenderer;
import com.dawnduskterminal.modules.experiment.client.ExpowheelInput;
import com.dawnduskterminal.modules.experiment.client.ExpowheelRenderer;
import com.dawnduskterminal.modules.experiment.client.ExpowheelRingRenderer;
import com.dawnduskterminal.modules.experiment.client.ExpowheelSounds;
import com.dawnduskterminal.modules.experiment.client.JetFlameParticle;
import com.dawnduskterminal.modules.experiment.client.JukeboxRequiemSounds;
import com.dawnduskterminal.modules.experiment.client.RequiemNoteParticle;
import com.dawnduskterminal.modules.experiment.client.RequiemSounds;
import com.dawnduskterminal.modules.experiment.client.TowerArmorArt;
import com.dawnduskterminal.modules.experiment.client.UpgradeAppearance;
import com.dawnduskterminal.modules.experiment.client.UpgradeModel;
import com.dawnduskterminal.modules.experiment.client.UpgradeTooltip;
import com.dawnduskterminal.modules.experiment.client.model.ExperimentArmorModel;
import com.dawnduskterminal.modules.experiment.content.Experiment004;
import com.dawnduskterminal.modules.experiment.content.Experiment010;
import com.dawnduskterminal.modules.experiment.content.Experiment028;
import com.dawnduskterminal.modules.experiment.content.Experiment045;
import com.dawnduskterminal.modules.experiment.content.Experiment047;
import com.dawnduskterminal.modules.experiment.content.Experiment048;
import com.dawnduskterminal.modules.experiment.content.Experiment049;
import com.dawnduskterminal.modules.experiment.content.Experiment050;
import com.dawnduskterminal.modules.experiment.content.Experiment051;
import com.dawnduskterminal.modules.experiment.content.Experiment052;
import com.dawnduskterminal.modules.experiment.content.Experiment056;
import com.dawnduskterminal.modules.experiment.content.Experiment076;
import com.dawnduskterminal.modules.experiment.content.Experiment115Pillar;
import com.dawnduskterminal.modules.experiment.content.ExpowheelFleshbook;
import com.dawnduskterminal.modules.experiment.entity.ExpowheelRingEntity;
import com.dawnduskterminal.modules.machine.client.CampCarminiteFireRenderer;
import com.dawnduskterminal.modules.machine.client.E115RegeneratorScreen;
import com.dawnduskterminal.modules.machine.client.ScorchingTwilightFluidExtensions;
import com.dawnduskterminal.modules.machine.content.CampCarminiteFire;
import com.dawnduskterminal.modules.machine.content.DroneBuilt;
import com.dawnduskterminal.modules.machine.content.E115Regenerator;
import com.dawnduskterminal.modules.machine.content.TowerdevBuiltType2;
import com.dawnduskterminal.modules.material.client.CanopyBoatRenderer;
import com.dawnduskterminal.modules.material.content.CanopyBoat;
import com.dawnduskterminal.modules.material.content.LeatherBlocks;
import com.dawnduskterminal.modules.material.content.Materials;
import com.dawnduskterminal.modules.portal.block.CanocanGlassBlock;
import com.dawnduskterminal.modules.portal.client.CanocanRenderer;
import com.dawnduskterminal.modules.portal.client.PortalBubbleParticle;
import com.dawnduskterminal.modules.portal.client.PortalFluidExtensions;
import com.dawnduskterminal.modules.portal.client.PortalRainParticle;
import com.dawnduskterminal.modules.portal.client.PortalWaterfallDustParticle;
import com.dawnduskterminal.modules.portal.client.PortalWaterfallMesh;
import com.dawnduskterminal.modules.portal.client.PortalWaterfallRenderer;
import com.dawnduskterminal.modules.portal.content.Canocan;
import com.dawnduskterminal.modules.portal.content.PortalFluid;
import com.dawnduskterminal.modules.portal.content.PortalWaterfall;
import com.dawnduskterminal.modules.terrain.block.TowerWoodConnections;
import com.dawnduskterminal.modules.terrain.client.CharnockiteLichenColors;
import com.dawnduskterminal.modules.terrain.client.CountertopModel;
import com.dawnduskterminal.modules.terrain.client.CycadLeavesModel;
import com.dawnduskterminal.modules.terrain.client.EncasedTowerBeamSlabModel;
import com.dawnduskterminal.modules.terrain.client.GhoflowerProjectileRenderer;
import com.dawnduskterminal.modules.terrain.client.JupitroomsModel;
import com.dawnduskterminal.modules.terrain.client.MimicModel;
import com.dawnduskterminal.modules.terrain.client.MountedTowerWoodModel;
import com.dawnduskterminal.modules.terrain.client.PottedFlowerRenderer;
import com.dawnduskterminal.modules.terrain.client.SunflowerLeaves;
import com.dawnduskterminal.modules.terrain.client.SunflowerRenderer;
import com.dawnduskterminal.modules.terrain.client.TintIndexModel;
import com.dawnduskterminal.modules.terrain.client.TowerRuneSprites;
import com.dawnduskterminal.modules.terrain.client.TowerWoodColors;
import com.dawnduskterminal.modules.terrain.client.WroughtIronGlassModel;
import com.dawnduskterminal.modules.terrain.content.BloodOrange;
import com.dawnduskterminal.modules.terrain.content.Cycad;
import com.dawnduskterminal.modules.terrain.content.Jupitrooms;
import com.dawnduskterminal.modules.terrain.content.Lichen;
import com.dawnduskterminal.modules.terrain.content.LichenTuft;
import com.dawnduskterminal.modules.terrain.content.LunarLog;
import com.dawnduskterminal.modules.terrain.content.RosyGround;
import com.dawnduskterminal.modules.terrain.content.SkygatePine;
import com.dawnduskterminal.modules.terrain.content.SteeleafOre;
import com.dawnduskterminal.modules.terrain.content.Sunflowers;
import com.dawnduskterminal.modules.terrain.content.TowerWood;
import com.dawnduskterminal.modules.terrain.content.WroughtIronGlass;
import com.dawnduskterminal.modules.trophy.client.ArmorStatueRenderer;
import com.dawnduskterminal.modules.trophy.client.FallingArmorStatueRenderer;
import com.dawnduskterminal.modules.trophy.client.RangerFigurineEntityRenderer;
import com.dawnduskterminal.modules.trophy.content.ArmorStatue;
import com.dawnduskterminal.modules.trophy.content.Paintings;
import com.dawnduskterminal.modules.trophy.content.Trophies;
import com.dawnduskterminal.modules.trophy.registry.ModTrophies;
import com.dawnduskterminal.registry.ModBlockEntities;
import com.dawnduskterminal.registry.ModDimensions;
import com.dawnduskterminal.registry.ModParticles;
import com.dawnduskterminal.registry.ModPotions;
import com.dawnduskterminal.registry.ModScorchingTwilight;
import com.dawnduskterminal.world.ChronoLineState;
import com.dawnduskterminal.world.ChronoPlantTints;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.item.ItemColor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.particle.WakeParticle;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.PaintingRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.FoliageColor;
import net.minecraft.world.level.GrassColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.model.DynamicFluidContainerModel;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

import java.util.function.ToIntBiFunction;

public final class DdtClient {
    private static boolean checkedShaders;

    private DdtClient() {}

    private static void checkShaders(ClientTickEvent.Post event) {
        if (checkedShaders) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || client.level.dimension() != ModDimensions.CHRONO) return;
        checkedShaders = true;
        for (String id : new String[] {"iris", "oculus"}) {
            var mod = ModList.get().getModContainerById(id);
            if (mod.isPresent()) {
                client.player.displayClientMessage(
                        Component.translatable(
                                "message.dawnduskterminal.shader_warning",
                                mod.get().getModInfo().getDisplayName()),
                        false);
                return;
            }
        }
    }

    public static void init(IEventBus modBus) {
        // 只在断开连接时清：换维度仍属同一存档 群系注册表与晨昏线都没变 清了反而会短暂退回兜底值
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            checkedShaders = false;
            ChronoFoliageColors.clearCache();
            ChronoLineState.resetClientLine();
            ChronoMusic.clear();
            ChronoFilmCommand.clear();
            // 095 与 055 的循环音：断开之后不会再有哪一方来发停止包，不在这里清就会跟着下一次存档一起挂着
            RequiemSounds.clear();
            JukeboxRequiemSounds.clear();
            Experiment055Sounds.clear();
            // 血肉之书的持续音跟着弹体走，断开时弹体已经不在，实例自己也不会再收到 tick
            ExpowheelSounds.clear();
            ExpowheelInput.clear();
            ExpowheelRingRenderer.clear();
            GhastEliteTearParticles.clear();
            GhayelliupiterSound.clear();
            GreatHornSound.clear();
            RagdollDragClient.clear();
        });
        NeoForge.EVENT_BUS.addListener(DdtClient::checkShaders);
        NeoForge.EVENT_BUS.addListener(ChronoMusic::select);
        NeoForge.EVENT_BUS.addListener(ChronoFilmCommand::register);
        NeoForge.EVENT_BUS.addListener(ChronoLoadingScreen::onSkipKey);
        // 博览轮舞在生成时播放持续音，博览之环须先区分单击与长按。
        NeoForge.EVENT_BUS.addListener(ExpowheelSounds::onEntityJoin);
        NeoForge.EVENT_BUS.addListener(ExpowheelSounds::onRingTick);
        NeoForge.EVENT_BUS.addListener(ExpowheelInput::onAttack);
        NeoForge.EVENT_BUS.addListener(ExpowheelInput::tick);
        NeoForge.EVENT_BUS.addListener(ExpowheelRingRenderer::renderGuard);
        NeoForge.EVENT_BUS.addListener(ExpowheelRingRenderer::renderGuardInHand);
        NeoForge.EVENT_BUS.addListener(DeathRagdoll::onLeave);
        NeoForge.EVENT_BUS.addListener(DeathRagdoll::tick);
        NeoForge.EVENT_BUS.addListener(DeathRagdoll::render);
        NeoForge.EVENT_BUS.addListener(DeathRagdoll::unload);
        NeoForge.EVENT_BUS.addListener(RagdollDragClient::mouseButton);
        NeoForge.EVENT_BUS.addListener(RagdollDragClient::key);
        NeoForge.EVENT_BUS.addListener(RagdollDragClient::unload);
        NeoForge.EVENT_BUS.addListener(RagdollDragClient::tick);
        NeoForge.EVENT_BUS.addListener(RagdollDragClient::render);
        NeoForge.EVENT_BUS.addListener(ContinuousYaw::onTick);
        NeoForge.EVENT_BUS.addListener(GhastEliteTearParticles::onTick);
        NeoForge.EVENT_BUS.addListener(GhayelliupiterSound::onTick);
        NeoForge.EVENT_BUS.addListener(GhayelliupiterSound::onLeave);
        NeoForge.EVENT_BUS.addListener(GhastSpyglassScope::hideCrosshair);
        NeoForge.EVENT_BUS.addListener(GreatHornSound::onTick);
        NeoForge.EVENT_BUS.addListener(WhiteLandHolySwordPose::hideUsingHand);
        NeoForge.EVENT_BUS.addListener(WhiteLandHolySwordPose::tick);
        NeoForge.EVENT_BUS.addListener(WhiteLandHolySwordPose::renderBlades);
        NeoForge.EVENT_BUS.addListener(WhiteLandHolySwordPose::unload);
        NeoForge.EVENT_BUS.addListener(GhastEliteTearParticles::onUnload);
        NeoForge.EVENT_BUS.addListener(PortalWaterfallMesh::addSectionGeometry);
        NeoForge.EVENT_BUS.addListener(WildVoidFog::distance);
        WildVoidArtifacts wildVoidArtifacts = new WildVoidArtifacts();
        NeoForge.EVENT_BUS.addListener(wildVoidArtifacts::tick);
        NeoForge.EVENT_BUS.addListener(wildVoidArtifacts::turn);
        NeoForge.EVENT_BUS.addListener(wildVoidArtifacts::key);
        NeoForge.EVENT_BUS.addListener(wildVoidArtifacts::mouseButton);
        NeoForge.EVENT_BUS.addListener(wildVoidArtifacts::scroll);
        NeoForge.EVENT_BUS.addListener(wildVoidArtifacts::render);
        modBus.addListener(DdtClient::onClientSetup);
        modBus.addListener(DdtClient::registerFluidExtensions);
        modBus.addListener(DdtClient::registerItemExtensions);
        modBus.addListener(ArmorStatueRenderer::registerExtensions);
        modBus.addListener(DiracArmorTexture::register);
        modBus.addListener(ScarletMolybdenumArmorModel::registerLayerDefinitions);
        modBus.addListener(ExperimentArmorModel::registerLayerDefinitions);
        modBus.addListener(UpgradeModel::bake);
        modBus.addListener(UpgradeAppearance::hands);
        modBus.addListener(TowerArmorArt::textures);
        modBus.addListener(UpgradeTooltip::register);
        NeoForge.EVENT_BUS.addListener(UpgradeTooltip::gather);
        modBus.addListener(DdtClient::registerRenderBuffers);
        modBus.addListener(DdtClient::registerItemProperties);
        modBus.addListener(DdtClient::registerBlockColors);
        modBus.addListener(DdtClient::registerItemColors);
        modBus.addListener(DdtClient::onModifyBakingResult);
        modBus.addListener(WhiteLandHolySwordPose::applyPlantedPose);
        modBus.addListener(TowerRuneSprites::register);
        modBus.addListener(Experiment056Renderer::registerModel);
        modBus.addListener(ForestRangerRenderer::onRegisterRenderers);
        modBus.addListener(TowerGhastRenderer::onRegisterRenderers);
        modBus.addListener(StringRenderer::onRegisterRenderers);
        modBus.addListener(VirtualImageRenderer::onRegisterRenderers);
        modBus.addListener(GhastFruityRenderer::onRegisterRenderers);
        modBus.addListener(GhastEliteRenderer::onRegisterRenderers);
        modBus.addListener(GhayelliupiterRenderer::onRegisterRenderers);
        modBus.addListener(LivingArmorRenderer::onRegisterRenderers);
        modBus.addListener(GoblinKnightRenderer::onRegisterRenderers);
        modBus.addListener(SandmanRenderer::onRegisterRenderers);
        modBus.addListener(Experiment057BladeRenderer::onRegisterRenderers);
        modBus.addListener(ExpowheelRenderer::onRegisterRenderers);
        modBus.addListener(Experiment011PlateRenderer::onRegisterRenderers);
        modBus.addListener(DdtClient::onRegisterEntityRenderers);
        modBus.addListener(DdtClient::onRegisterParticleProviders);
        // 向日葵的叶片模板：资源包可以覆盖，读不到就退回内置的那几组
        modBus.addListener(SunflowerLeaves::register);
        // 这个维度的天气观感：雨天落地的水花改由 ChronoDimensionEffects 生成
        modBus.addListener(DdtClient::registerDimensionEffects);
        modBus.addListener(ChronoLoadingScreen::register);
        modBus.addListener(DdtClient::registerMenuScreens);
        modBus.addListener(YsmEntityReload::register);
    }

    /**
     * 绯色钼护甲的穿戴模型
     *
     * <p>四个槽位的专用几何在 {@link ScarletMolybdenumArmorModel}，贴图用
     * {@code ScarletMolybdArmorItem#getArmorTexture} 指到的 {@code textures/entities/carmarmort1.png}；
     * 这里只把「哪件物品换哪套模型」挂上去
     */
    private static final IClientItemExtensions SCARLET_MOLYBDENUM_ARMOR = new IClientItemExtensions() {
        @Override
        public HumanoidModel<?> getHumanoidArmorModel(
                LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
            return ScarletMolybdenumArmorModel.model(slot);
        }
    };

    /**
     * 四个槽位分别选择穿戴几何。物品根据自身的符文选择贴图。
     */
    private static final IClientItemExtensions EXPERIMENT_ARMOR = new IClientItemExtensions() {
        @Override
        public HumanoidModel<?> getHumanoidArmorModel(
                LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
            return ExperimentArmorModel.model(slot);
        }
    };

    /**
     * 试验物品 045 的盾面渲染器：原版盾的物品渲染写死在 {@code BlockEntityWithoutLevelRenderer} 里，
     * 判据是 {@code stack.is(Items.SHIELD)}，别的盾一律走不到那条分支；模型挂 {@code builtin/entity}
     * 之后再从这里取自定义渲染器，才是原版给模组留的口子（{@code IClientItemExtensions#getCustomRenderer}）
     *
     * <p>渲染器懒创建：事件触发时 {@code Minecraft} 实例在，但第一帧之前没必要先烘一遍盾模型
     *
     * <p>绯色钼护甲也在这个事件里挂：护甲层通过 {@code IClientItemExtensions#getGenericArmorModel}
     * 取每件物品的穿戴模型，与物品渲染器是同一张扩展表
     */
    private static void registerItemExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new ExpowheelRingRenderer.HandExtension(), ExpowheelFleshbook.RING.get());
        event.registerItem(new TearsOfBloodPose(), Weapons.TEARS_OF_BLOOD.get());
        event.registerItem(new GhastSpyglassScope(), GhastSpyglass.ITEM.get());
        event.registerItem(
                new IClientItemExtensions() {
                    @Nullable
                    private Experiment045ShieldRenderer renderer;

                    @Override
                    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                        if (renderer == null) {
                            renderer = new Experiment045ShieldRenderer();
                        }
                        return renderer;
                    }
                },
                Experiment045.ITEM.get());
        event.registerItem(
                new IClientItemExtensions() {
                    @Nullable
                    private PhantomShieldRenderer renderer;

                    @Override
                    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                        if (renderer == null) {
                            renderer = new PhantomShieldRenderer();
                        }
                        return renderer;
                    }
                },
                PhantomShield.ITEM.get());
        // 试验物品 076 的物品图标与手持：静态烘焙模型换不了贴图，整个交给 BEWLR 每帧现画，
        // 见 Experiment076ItemRenderer；世界里的方块那边是 Experiment076Renderer
        event.registerItem(
                new IClientItemExtensions() {
                    @Nullable
                    private Experiment076ItemRenderer renderer;

                    @Override
                    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                        if (renderer == null) {
                            renderer = new Experiment076ItemRenderer();
                        }
                        return renderer;
                    }
                },
                Experiment076.ITEM.get());
        FacetedArmorModel.register(event);
        event.registerItem(
                SCARLET_MOLYBDENUM_ARMOR,
                ScarletMolybdArmor.SCARLET_MOLYBD_HELMET.get(),
                ScarletMolybdArmor.SCARLET_MOLYBD_CHESTPLATE.get(),
                ScarletMolybdArmor.SCARLET_MOLYBD_LEGGINGS.get(),
                ScarletMolybdArmor.SCARLET_MOLYBD_BOOTS.get());
        event.registerItem(
                EXPERIMENT_ARMOR,
                Experiment047.ITEM.get(),
                Experiment048.ITEM.get(),
                Experiment049.ITEM.get(),
                Experiment050.ITEM.get());
    }

    /**
     * 盾面发光层单独占一条固定渲染缓冲
     *
     * <p>固定缓冲按注册顺序冲刷，原版那些（{@code entitySolid}、{@code entityCutout}、shield 图集……）都在
     * 这个事件之前登记好，所以这里加进来的类型排在最后、最后冲刷——木盾本体与旗面图案先落地，发光层再叠上去
     *
     * <p>不注册的话它会掉进共享缓冲，在下一类几何切进来时就被冲刷，反而排在本体之前、被本体盖掉
     */
    private static void registerRenderBuffers(RegisterRenderBuffersEvent event) {
        event.registerRenderBuffer(Experiment045ShieldRenderer.GLOW_LAYER);
    }

    /**
     * 举盾姿势的物品属性
     *
     * <p>原版只把 {@code blocking} 谓词注册给 {@code Items.SHIELD}（{@code ItemProperties} 的静态块），
     * 别的物品模型里写这个谓词永远命中不了，举盾时的第一/第三人称变换也就换不过去。判据照抄原版：
     * 正在用、并且用的就是这一栈
     *
     * <p>属性表是静态的，必须在客户端 setup 里补，不能放到注册期——那时 {@code ItemProperties} 还没意义
     */
    private static void registerItemProperties(FMLClientSetupEvent event) {
        event.enqueueWork(DdtClient::registerFishingRodProperties);
        event.enqueueWork(() -> ItemProperties.register(
                Trophies.UR_GHAST_TROPHY.get(),
                DawnDuskTerminal.id("root_trophy"),
                (stack, level, entity, seed) -> stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                                .contains("dawnduskterminal:root_trophies")
                        ? Math.floorMod(Util.getMillis() / 2000L, 3) * 0.5F
                        : 0.0F));
        ItemProperties.register(
                Weapons.NIGHT_MOTH.get(),
                DawnDuskTerminal.id("charge_stage"),
                (stack, level, entity, seed) -> NightMothItem.chargeStage(stack, entity));
        // 兼容仅区分普通与满蓄状态的资源包。
        ItemProperties.register(
                Weapons.NIGHT_MOTH.get(),
                DawnDuskTerminal.id("ready"),
                (stack, level, entity, seed) -> NightMothItem.isFullyCharged(stack, entity) ? 1.0F : 0.0F);
        ItemProperties.register(
                ExpowheelFleshbook.RING.get(), DawnDuskTerminal.id("orbiting"), (stack, level, entity, seed) -> {
                    if (level == null
                            || entity == null
                            || (entity.getMainHandItem() != stack && entity.getOffhandItem() != stack)) return 0;
                    if (entity.isUsingItem() && entity.getUseItem() == stack) return 1;
                    return level.getEntitiesOfClass(
                                            ExpowheelRingEntity.class,
                                            entity.getBoundingBox().inflate(4),
                                            ring -> ring.getOwner() == entity
                                                    && entity.getItemInHand(ring.hand()) == stack)
                                    .isEmpty()
                            ? 0
                            : 1;
                });
        for (var shield : java.util.List.of(Experiment045.ITEM.get(), PhantomShield.ITEM.get())) {
            ItemProperties.register(
                    shield,
                    ResourceLocation.withDefaultNamespace("blocking"),
                    (stack, level, entity, seed) ->
                            entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0F : 0.0F);
        }
    }

    private static void registerFishingRodProperties() {
        ResourceLocation cast = ResourceLocation.withDefaultNamespace("cast");
        ItemProperties.register(
                StringFishingRod.ITEM.get(),
                cast,
                (stack, level, entity, seed) ->
                        entity instanceof Player player && StringFishingHook.isCast(player, stack) ? 1.0F : 0.0F);
        // 双手分别持有两种钓竿时，以鱼钩所属的钓竿为准，避免主手遮蔽副手的抛竿状态。
        var original = ItemProperties.getProperty(Items.FISHING_ROD.getDefaultInstance(), cast);
        if (original != null) {
            ItemProperties.register(Items.FISHING_ROD, cast, (stack, level, entity, seed) -> {
                if (entity instanceof Player player && player.fishing != null) {
                    if (StringFishingHook.activeHand(player.fishing) != null) return 0.0F;
                    if (player.getMainHandItem().is(StringFishingRod.ITEM) && player.getOffhandItem() == stack) {
                        return 1.0F;
                    }
                }
                return original.call(stack, level, entity, seed);
            });
        }
    }

    /**
     * 试验物品 051 与 115 再生机的菜单类型由各自的模块注册，屏幕在此登记。
     *
     * <p>只有客户端才认这个事件，所以挂在 {@link #init} 里——那一层已经由主类按 {@code FMLEnvironment.dist}
     * 挡住，服务端不会走到这里
     */
    private static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ForestRanger.MENU.get(), RangerInventoryScreen::new);
        event.register(Experiment004.MENU.get(), Experiment004Screen::new);
        event.register(Experiment051.MENU.get(), Experiment051Screen::new);
        event.register(E115Regenerator.MENU.get(), E115RegeneratorScreen::new);
    }

    private static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        for (var wood : TowerWoodConnections.FULL_BLOCKS) {
            var connects = TowerWoodConnections.neighboursOf(wood.get());
            for (var state : wood.get().getStateDefinition().getPossibleStates()) {
                event.getModels()
                        .computeIfPresent(
                                BlockModelShaper.stateToModelLocation(state),
                                (location, model) -> new MountedTowerWoodModel(model, connects));
            }
        }
        event.getModels()
                .computeIfPresent(
                        new ModelResourceLocation(LeatherBlocks.CARMINITED_LEATHER.getId(), ""),
                        (location, model) -> new MountedTowerWoodModel(model));
        wrapCountertop(event, "dark_log_countertop");
        wrapCountertop(event, "stripped_dark_log_countertop");
        wrapGlassCtm(event, "wrought_iron_glass");
        wrapGlassTrapdoorCtm(event, "wrought_iron_glass_trapdoor");
        wrapGlassPaneCtm(event);
        wrapVerticalCtm(event, TowerWood.TOWERWOOD_WINDOW.getId(), false);
        wrapVerticalCtm(event, Experiment010.BLOCK.getId(), true);
        wrapEncasedSlabCtm(event);
        wrapEncasedStairsCtm(event);
        wrapEncasedWallCtm(event);
        wrapLoopTile(event, "experiment_059", Experiment059Block::tileAt);
        wrapTowerdevBuilt(event);
        wrapHueBands(event);
        event.getModels().replaceAll((location, model) -> {
            if (location.variant().equals(ModelResourceLocation.INVENTORY_VARIANT)) return model;
            if (location.id().equals(Canocan.BLOCK.getId()) || location.id().equals(Experiment028.BLOCK.getId())) {
                return new MountedTowerWoodModel(model, state -> state.getBlock() instanceof CanocanGlassBlock);
            }
            if (location.id().equals(Experiment115Pillar.PILLAR.getId())) return new Experiment115PillarModel(model);
            if (location.id().equals(Jupitrooms.LEAVES.getId())) return new JupitroomsModel(model);
            if (location.id().equals(Cycad.LEAVES.getId())) return new CycadLeavesModel(model);
            if (location.id().equals(Lichen.MIMIC.getId())) return new MimicModel(model);
            return model;
        });
        event.getModels().replaceAll((location, model) -> {
            if (location.id().equals(TowerWood.TOWERWOOD_SLAB.getId())
                    || location.id().equals(TowerWood.TOWERWOOD_WALL.getId())) {
                return new TintIndexModel(model);
            }
            return model;
        });
    }

    /**
     * 砷铅铁构建方块二型的连接纹理：按 id 把<b>两档</b>的键都包一遍
     *
     * <p>这一块只有 {@code on} 一条状态，于是烘出来是两个键（{@code towerdev_built_type2#on=false} 与
     * {@code #on=true}），各自指一份模型、各贴自己那一张 8x8 图集，不能像镶边塔木那样拿一个空变体去取。
     *
     * <p>包装器直接用 {@link MountedTowerWoodModel}：它按「邻居是同一种方块」算 47 格索引并逐面重映射 UV，
     * 与这一块要的判据一样（暗的那一片与绿的那一片各自连成一片，两片挨着的时候互相也算接上，
     * 各自的图集各画各的）。物品图标不在这条链上：{@code models/item/towerdev_built_type2.json} 是
     * {@code item/generated} 加那张 16x16 单图，没有图集可裁
     */
    private static void wrapTowerdevBuilt(ModelEvent.ModifyBakingResult event) {
        ResourceLocation id = DawnDuskTerminal.id("towerdev_built_type2");
        event.getModels()
                .replaceAll((location, model) ->
                        location.id().equals(id) && !location.variant().equals(ModelResourceLocation.INVENTORY_VARIANT)
                                ? new MountedTowerWoodModel(model)
                                : model);
    }

    /**
     * 蓝色沙漠三种植物的色相带：把带图的 UV 按坐标收到其中一条
     *
     * <p>{@code fairy_dianthus} 是一个 multipart（20 份竖柱 + 1 份连接柱，键形如
     * {@code dawnduskterminal:block/fairy_dianthus/fairy_dianthus_stem_0000}），矮的那一种是四份变体模型，
     * 夜光灌木是一份 cutout 交叉面——按 id 前缀一次全包住，不逐个列。
     * 小仙灵石竹与夜光灌木的盆栽模型同样贴带图，认名时先去掉 {@code potted_} 前缀。
     * 两种仙灵石竹的物品图标父在方块模型上，也在这一条里：物品那一侧拿不到坐标，落到原色那一档
     */
    private static void wrapHueBands(ModelEvent.ModifyBakingResult event) {
        event.getModels()
                .replaceAll((location, model) ->
                        isHueBanded(location) ? new HueBandModel(model, ChronoPlantTints::fairyDianthusBand) : model);
    }

    /** 哪些模型贴的是色相带图：按模型名的最后一段认，方块模型与物品模型都认得到；盆栽那两种去掉前缀再认 */
    private static boolean isHueBanded(ModelResourceLocation location) {
        String path = location.id().getPath();
        String name = path.substring(path.lastIndexOf('/') + 1);
        if (name.startsWith("potted_")) {
            name = name.substring("potted_".length());
        }
        return name.startsWith("fairy_dianthus") || name.equals("night_glow_bush");
    }

    /**
     * 黑木台面的顶面连接纹理：只换方块那一处，键是 {@code #}（无变体）
     *
     * <p>物品图标不走这条：{@code models/item/<id>.json} 是它自己的 {@code cube_bottom_top}，顶面贴的是
     * 16x16 的单图 {@code block/countertop_top}，没有 8x8 图集可裁
     */
    private static void wrapCountertop(ModelEvent.ModifyBakingResult event, String name) {
        ModelResourceLocation blockLoc = new ModelResourceLocation(DawnDuskTerminal.id(name), "");
        BakedModel original = event.getModels().get(blockLoc);
        if (original != null) {
            event.getModels().put(blockLoc, new CountertopModel(original));
        }
    }

    /**
     * 「锻铁玻璃」竖直连接纹理的模型替换：只换方块那一处，键是 {@code #}（无变体）
     *
     * <p>物品图标不走这条：{@code models/item/wrought_iron_glass.json} 是它自己的
     * {@code cube_bottom_top}，上下贴拆出来的 {@code block/wrought_iron_glass_top}、
     * 四面贴 {@code block/wrought_iron_glass_particle}，<b>完全不碰 48x48 九宫图</b>，
     * 所以这里也不能再去包 {@code #inventory}——那份模型没有九宫格可裁
     *
     * <p>包装器本身按「这个面是哪一面」选格子：上下两面取顶/底那一格、四个侧面按上下邻居接段
     */
    private static void wrapGlassCtm(ModelEvent.ModifyBakingResult event, String name) {
        ModelResourceLocation blockLoc = new ModelResourceLocation(DawnDuskTerminal.id(name), "");
        BakedModel original = event.getModels().get(blockLoc);
        if (original != null) {
            event.getModels().put(blockLoc, new WroughtIronGlassModel(original));
        }
    }

    /**
     * 锻铁玻璃活板门的模型替换：按 id 把<b>所有</b>键都包一遍
     *
     * <p>活板门是按 blockstate 变体烘的（{@code facing} × {@code half} × {@code open} 共 16 个键，
     * 形如 {@code wrought_iron_glass_trapdoor#facing=north,open=false,half=bottom}），不像锻铁玻璃那样只有
     * 一个空变体，所以不能拿固定键去取，得把 id 对得上的键全换掉——物品那个 {@code #inventory} 也在其中
     *
     * <p>规则与方块同一个：两块 16x16 的大面用九宫图，由包装器按「这个面是哪一面」裁格
     * （关着时那两块是顶底面 → 顶/底那一格；打开时是正反面 → 侧面那一格，再按上下邻居接段），
     * 四条薄边贴的是单面图 {@code block/wrought_iron_glass_particle}，包装器按 sprite 名认出来、不裁格
     *
     * <p>物品图标不在这条链上：{@code models/item/wrought_iron_glass_trapdoor.json} 是它自己的薄板模型，
     * 大面贴拆出来的 {@code block/wrought_iron_glass_top}、薄边贴 {@code block/wrought_iron_glass_particle}，
     * 一个像素都不来自 48x48 九宫图
     */
    private static void wrapGlassTrapdoorCtm(ModelEvent.ModifyBakingResult event, String name) {
        ResourceLocation id = DawnDuskTerminal.id(name);
        // 物品图标那一份（{@code #inventory}）不包：它自己贴的是拆出来的两张 16x16，没有九宫格可裁
        event.getModels()
                .replaceAll((location, model) ->
                        location.id().equals(id) && !location.variant().equals(ModelResourceLocation.INVENTORY_VARIANT)
                                ? new WroughtIronGlassModel(model)
                                : model);
    }

    /** 封装塔木梁台阶的上下两面连接纹理：只替换方块模型，物品图标使用独立的静态贴图模型 */
    /** 锻铁玻璃板：侧面大面使用九宫图竖向连接，细边保持单面贴图 */
    private static void wrapGlassPaneCtm(ModelEvent.ModifyBakingResult event) {
        ResourceLocation id = WroughtIronGlass.WROUGHT_IRON_GLASS_PANE.getId();
        event.getModels()
                .replaceAll((location, model) ->
                        location.id().equals(id) && !location.variant().equals(ModelResourceLocation.INVENTORY_VARIANT)
                                ? new WroughtIronGlassModel(model, false)
                                : model);
    }

    private static void wrapVerticalCtm(ModelEvent.ModifyBakingResult event, ResourceLocation id, boolean connectEnds) {
        event.getModels()
                .replaceAll((location, model) ->
                        location.id().equals(id) && !location.variant().equals(ModelResourceLocation.INVENTORY_VARIANT)
                                ? new VerticalConnectedModel(model, id, connectEnds)
                                : model);
    }

    private static void wrapEncasedSlabCtm(ModelEvent.ModifyBakingResult event) {
        ResourceLocation id = TowerWood.ENCASED_TOWERBEAM_SLAB.getId();
        event.getModels()
                .replaceAll((location, model) ->
                        location.id().equals(id) && !location.variant().equals(ModelResourceLocation.INVENTORY_VARIANT)
                                ? new EncasedTowerBeamSlabModel(model)
                                : model);
    }

    /**
     * 封装塔木梁楼梯按“假想的整根封装塔木梁”处理连接纹理。
     *
     * <p>把楼梯本身与相邻的封装塔木梁都算作连通，楼梯的每个面就从
     * {@code encased_towerbeam_connected} 的同一格取图，并按自身几何位置裁切。
     */
    private static void wrapEncasedStairsCtm(ModelEvent.ModifyBakingResult event) {
        ResourceLocation id = TowerWood.ENCASED_TOWERBEAM_STAIRS.getId();
        event.getModels()
                .replaceAll((location, model) -> location.id().equals(id)
                                && !location.variant().equals(ModelResourceLocation.INVENTORY_VARIANT)
                        ? new MountedTowerWoodModel(model, state -> state.is(TowerWood.ENCASED_TOWERBEAM_STAIRS.get()))
                        : model);
    }

    /** 封装塔木梁墙的连接纹理：只与同一种墙连接 */
    private static void wrapEncasedWallCtm(ModelEvent.ModifyBakingResult event) {
        ResourceLocation id = TowerWood.ENCASED_TOWERBEAM_WALL.getId();
        event.getModels()
                .replaceAll((location, model) -> location.id().equals(id)
                                && !location.variant().equals(ModelResourceLocation.INVENTORY_VARIANT)
                        ? new MountedTowerWoodModel(model, state -> state.is(TowerWood.ENCASED_TOWERBEAM_WALL.get()))
                        : model);
    }

    /**
     * 「按坐标取图组某一格」的模型替换：只换方块那一处，键是 {@code #}（无变体）
     *
     * <p>图组那张图按约定叫 {@code block/<id>_loop}。物品图标不走这条：
     * {@code models/item/<id>.json} 是 {@code item/generated} 加那张 16x16 的单图，
     * 没有 3x3 图组可裁，所以这里也不能去包 {@code #inventory}
     *
     * <p>哪一格由方块自己算：{@code tiles} 要坐标，也要面的朝向，于是六个面各按自己的平面铺 3x3，
     * 包装器只负责把格子号换成 UV
     */
    private static void wrapLoopTile(
            ModelEvent.ModifyBakingResult event, String name, ToIntBiFunction<BlockPos, Direction> tiles) {
        ModelResourceLocation blockLoc = new ModelResourceLocation(DawnDuskTerminal.id(name), "");
        BakedModel original = event.getModels().get(blockLoc);
        if (original != null) {
            event.getModels()
                    .put(blockLoc, new LoopTileModel(original, DawnDuskTerminal.id("block/" + name + "_loop"), tiles));
        }
    }

    private static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register(
                (state, level, pos, tintIndex) ->
                        level != null && pos != null && tintIndex == 0 ? ChronoPlantTints.lunarLogColor(pos) : -1,
                LunarLog.LOG.get());
        event.register(
                (state, level, pos, tintIndex) -> tintIndex == 0 ? CharnockiteLichenColors.current() : -1,
                Lichen.CHARNOCKITE_LICHEN.get(),
                LichenTuft.BLOCK.get(),
                Lichen.LICHEN_SHEET.get());
        event.register(
                (state, level, pos, tintIndex) -> {
                    if (tintIndex != 0) {
                        return -1;
                    }
                    if (level != null && pos != null) {
                        return BiomeColors.getAverageFoliageColor(level, pos);
                    }
                    return FoliageColor.getDefaultColor();
                },
                SkygatePine.SKYGATE_PINE_LEAVES.get(),
                BloodOrange.LEAVES.get());
        // 原版按方块逐个注册草色（BlockColors.createDefault 里的 GRASS_BLOCK、FERN 等），模组方块完全不
        // 上色，tintindex 0 的面会直接渲染成灰白贴图。这里用与原版相同的取色器，包含物品渲染器用的
        // level 为空时的兜底
        event.register(
                (state, level, pos, tintIndex) -> {
                    if (tintIndex != 0) {
                        return -1;
                    }
                    return level != null && pos != null
                            ? BiomeColors.getAverageGrassColor(level, pos)
                            : GrassColor.getDefaultColor();
                },
                RosyGround.ROSY_GRASS.get(),
                SteeleafOre.BLOCK.get());
        // 蓝色沙漠三种植物的色相不走取色器：顶点色是乘数，会把亮度压下去，也会把高光推到品红与黄。
        // 塔木台阶、塔木墙与镶边塔木的内层使用塔木木板贴图，按暮色森林塔木木板的坐标公式着色
        event.register(
                (state, level, pos, tintIndex) -> tintIndex == 0 ? TowerWoodColors.color(level, pos) : -1,
                TowerWood.TOWERWOOD_SLAB.get(),
                TowerWood.TOWERWOOD_WALL.get(),
                TowerWood.MOUNTED_TOWERWOOD.get());
        // 它们的色相偏移烘在贴图的色相带里，按坐标选带，见 onModifyBakingResult 的 wrapHueBands
    }

    private static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register(new DynamicFluidContainerModel.Colors(), Canocan.FILLED.get());
        event.register(
                (stack, tintIndex) -> tintIndex == 0 ? CharnockiteLichenColors.current() : -1,
                Lichen.CHARNOCKITE_LICHEN_ITEM.get(),
                LichenTuft.ITEM.get(),
                Lichen.LICHEN_SHEET_ITEM.get());
        // 原版 ItemColors 会以 level 为空把方块物品的颜色转回方块取色器（ItemColors.createDefault），
        // 缺了这条注册，模组草方块在背包和手里就是灰的。物品渲染的 level 恒为空，所以这里落到默认草色
        event.register(
                (stack, tintIndex) ->
                        tintIndex == 0 ? DyedItemColor.getOrDefault(stack, GrassColor.getDefaultColor()) : -1,
                RosyGround.ROSY_GRASS_ITEM.get());
        // 树叶在背包和手里渲染时 level 为空，所以落到原版默认树叶色（与上面方块取色器的兜底同一个值）
        event.register(
                (stack, tintIndex) -> tintIndex == 0 ? FoliageColor.getDefaultColor() : -1,
                SkygatePine.SKYGATE_PINE_LEAVES_ITEM.get(),
                BloodOrange.LEAVES_ITEM.get());
        event.register(
                (stack, tintIndex) -> tintIndex == 0 ? TowerWoodColors.DEFAULT_COLOR : -1,
                TowerWood.TOWERWOOD_SLAB_ITEM.get(),
                TowerWood.TOWERWOOD_WALL_ITEM.get(),
                TowerWood.MOUNTED_TOWERWOOD_ITEM.get());
        // 药水瓶的紫色不来自贴图：瓶子模型 {@code item/potion} 的 layer0 是那张白色液体遮罩 potion_overlay，
        // 颜色靠物品取色器往 tintindex 0 上刷。原版 ItemColors.createDefault 只给 Items.POTION /
        // SPLASH_POTION / LINGERING_POTION / TIPPED_ARROW 注册了这条（按 potion_contents 取色），
        // 模组药水瓶不在那张表里，不补就渲染成纯白。两种药水、各自三种瓶型，一次挂全
        ItemColor potionColor = (stack, tintIndex) -> tintIndex != 0
                ? -1
                : FastColor.ARGB32.opaque(stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY)
                        .getColor());
        event.register(
                potionColor,
                ModPotions.STABILITY_POTION.get(),
                ModPotions.STABILITY_SPLASH_POTION.get(),
                ModPotions.STABILITY_LINGERING_POTION.get(),
                ModPotions.COMPOUND_EROSION_POTION.get(),
                ModPotions.COMPOUND_EROSION_SPLASH_POTION.get(),
                ModPotions.COMPOUND_EROSION_LINGERING_POTION.get());
    }

    /**
     * 传送门流体的流动参数已经照抄了原版水（见 {@link com.dawnduskterminal.modules.portal.content.PortalFluid}），
     * 这里是同一套照抄的渲染侧
     *
     * <p>原版把 {@code Fluids.WATER} 与 {@code Fluids.FLOWING_WATER} 以 {@link RenderType#translucent()}
     * 放进 {@code ItemBlockRenderTypes.TYPE_BY_FLUID}（在 {@code ItemBlockRenderTypes} 的静态初始化里），
     * {@code SectionCompiler} 再查这张表决定流体表面属于哪个区块渲染层
     *
     * <p>不注册就会落到实体层，而实体层的着色器忽略 alpha 通道：{@code portal_fluid_still.png} 与
     * {@code portal_fluid_flow.png} 的 alpha 统一是 230/255，这正是它们看起来半透明的原因，落到实体层
     * 就会完全不透明
     *
     * <p>{@code setRenderLayer(Fluid, RenderType)} 只在客户端模组加载期（{@code ClientModLoader.isLoading()}）
     * 允许调用，所以这里是客户端 setup 监听，而不是更晚的客户端事件
     */
    private static void onClientSetup(FMLClientSetupEvent event) {
        ItemBlockRenderTypes.setRenderLayer(PortalFluid.FLUID.get(), RenderType.translucent());
        ItemBlockRenderTypes.setRenderLayer(PortalFluid.FLOWING.get(), RenderType.translucent());
        ItemBlockRenderTypes.setRenderLayer(ModScorchingTwilight.SOURCE.get(), RenderType.translucent());
        ItemBlockRenderTypes.setRenderLayer(ModScorchingTwilight.FLOWING.get(), RenderType.translucent());
        // 红篝火：原版把 minecraft:campfire / soul_campfire 以 cutout 写进 ItemBlockRenderTypes 的
        // TYPE_BY_BLOCK 里，火舌那两张贴图正是靠这一条才有透明度。本方块的模型只是继承了原版模板，
        // 渲染层却不在那张表里，不补这一行火舌就会落到 solid 上、透明像素变成不透明的黑块
        ItemBlockRenderTypes.setRenderLayer(CampCarminiteFire.BLOCK.get(), ChunkRenderTypeSet.of(RenderType.cutout()));
        // 砷铅铁构建方块二型：那一层格子除了框线全是透明像素。方块那一侧靠模型里的 render_type 已经够，
        // 手里那块物品走的是 ItemBlockRenderTypes 这张表，不在表里就落到 solid，透明像素渲染成不透明的黑底
        ItemBlockRenderTypes.setRenderLayer(TowerdevBuiltType2.BLOCK.get(), ChunkRenderTypeSet.of(RenderType.cutout()));
        ItemBlockRenderTypes.setRenderLayer(DroneBuilt.BLOCK.get(), ChunkRenderTypeSet.of(RenderType.translucent()));
        ItemBlockRenderTypes.setRenderLayer(
                Experiment047.BARRIER.get(), ChunkRenderTypeSet.of(RenderType.translucent()));
        // 空罐与 028 的原物品图含有多级透明度。方块物品的默认渲染路径会查询此表。
        ItemBlockRenderTypes.setRenderLayer(Canocan.BLOCK.get(), ChunkRenderTypeSet.of(RenderType.translucent()));
        ItemBlockRenderTypes.setRenderLayer(Experiment028.BLOCK.get(), ChunkRenderTypeSet.of(RenderType.translucent()));
        // 加载 native 并跑启动探针 不要在第一次渲染高塔恶魂时才做文件 IO
        NativeMesh.preload();
    }

    /**
     * 权杖弹体用原版的投掷物渲染器：它会把物品（也就是那个球）摆成朝镜头的面片，正是需要的效果。
     * 源 mod 为此写了模型类与实体渲染器，这里不需要
     *
     * <p>反应场没有模型，但必须注册渲染器：{@code EntityRenderDispatcher} 对没注册的实体类型
     * 拿到 null 后直接空指针崩客户端
     *
     * <p>原版画的渲染器认的是 Painting 而不是具体实体类型，按变体宽高切分贴图、按面光源着色、背板
     * 全是它算的，直接复用，十幅画都挂在它上面；它从 PaintingTextureManager（atlas minecraft:paintings）取
     * asset_id 对应的 sprite，所以贴图必须放 textures/painting/ 下
     */
    private static void onRegisterEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Ghaslime.ENTITY.get(), GhaslimeRenderer::new);
        event.registerEntityRenderer(Mosquito.ENTITY.get(), MosquitoRenderer::new);
        event.registerEntityRenderer(Ghaslime.HATCHLING.get(), GhaslimeRenderer::new);
        event.registerEntityRenderer(Ghaslime.FIREBALL.get(), context -> new ThrownItemRenderer<>(context, 1.0F, true));
        event.registerEntityRenderer(Experiment115Pillar.SHOT.get(), Experiment115ShotRenderer::new);
        event.registerEntityRenderer(Experiment052.CARMINITE_BALL.get(), ThrownItemRenderer::new);
        // 西瓜炮与南瓜炮的炮弹：一格大的方块，三个轴的初始旋转由实体同步，见 FruitProjectileRenderer
        event.registerEntityRenderer(Weapons.MELON_PROJECTILE.get(), FruitProjectileRenderer::new);
        event.registerEntityRenderer(Weapons.PUMPKIN_PROJECTILE.get(), FruitProjectileRenderer::new);
        event.registerEntityRenderer(Weapons.NIGHT_MOTH_ENTITY.get(), NightMothRenderer::new);
        event.registerEntityRenderer(Weapons.FEATHER_FAN_PROJECTILE.get(), NoopRenderer::new);
        // 被红石信号甩出去的游侠雕像：按出发时的方块状态画一格方块，见 RangerFigurineEntityRenderer
        event.registerEntityRenderer(ModTrophies.RANGER_FIGURINE.get(), RangerFigurineEntityRenderer::new);
        event.registerEntityRenderer(ArmorStatue.FALLING.get(), FallingArmorStatueRenderer::new);
        // 两瓶转换粉同样用投掷物渲染器：手上那张图标摆成朝镜头的面片，与喷溅药水一个观感
        event.registerEntityRenderer(Materials.POTENT_POWDER_PROJECTILE.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(Materials.REVERSED_POWDER_PROJECTILE.get(), ThrownItemRenderer::new);
        // 苍穹船：竹筏那套模型 + 自己那张 128x64 贴图，见 CanopyBoatRenderer
        event.registerEntityRenderer(CanopyBoat.CANOPY_BOAT_ENTITY.get(), CanopyBoatRenderer::new);
        event.registerEntityRenderer(Experiment052.CARMINITE_FIELD.get(), NoopRenderer::new);
        event.registerEntityRenderer(SurfaceAnomaly.ENTITY.get(), NoopRenderer::new);
        // 试验物品 052 的碎片不画贴图，外观只有每 tick 那几颗红石粒子，见 CarminiteShrapnelEntity
        event.registerEntityRenderer(Experiment052.CARMINITE_SHRAPNEL.get(), NoopRenderer::new);
        event.registerEntityRenderer(GhastElite.GHAST_ELITE_TEAR.get(), NoopRenderer::new);
        event.registerEntityRenderer(Paintings.PAINTING_GHAST_1.get(), PaintingRenderer::new);
        event.registerEntityRenderer(Paintings.PAINTING_GHAST_2.get(), PaintingRenderer::new);
        event.registerEntityRenderer(Paintings.PAINTING_GHAST_2_SUB.get(), PaintingRenderer::new);
        event.registerEntityRenderer(Paintings.PAINTING_GHAST_3.get(), PaintingRenderer::new);
        event.registerEntityRenderer(Paintings.PAINTING_GHAST_4.get(), PaintingRenderer::new);
        event.registerEntityRenderer(Paintings.PAINTING_GHAST_5.get(), PaintingRenderer::new);
        event.registerEntityRenderer(Paintings.PAINTING_GHAST_6.get(), PaintingRenderer::new);
        event.registerEntityRenderer(Paintings.PAINTING_GHAST_7.get(), PaintingRenderer::new);
        event.registerEntityRenderer(Paintings.PAINTING_GHAST_8.get(), PaintingRenderer::new);
        event.registerEntityRenderer(Paintings.PAINTING_GHAST_9.get(), PaintingRenderer::new);
        // 试验物品 076 的外观整个在这一边：每个面每 tick 抽一张贴图，见 Experiment076Renderer
        event.registerBlockEntityRenderer(Experiment076.BLOCK_ENTITY.get(), Experiment076Renderer::new);
        event.registerBlockEntityRenderer(ArmorStatue.BLOCK_ENTITY.get(), ArmorStatueRenderer::new);
        event.registerBlockEntityRenderer(Experiment028.BLOCK_ENTITY.get(), Experiment028Renderer::new);
        event.registerBlockEntityRenderer(Canocan.BLOCK_ENTITY.get(), CanocanRenderer::new);
        event.registerBlockEntityRenderer(Experiment056.BLOCK_ENTITY.get(), Experiment056Renderer::new);
        event.registerBlockEntityRenderer(PortalWaterfall.BLOCK_ENTITY.get(), PortalWaterfallRenderer::new);
        // 红篝火火堆上那四格食材：自带的渲染器，照原版 CampfireRenderer 的摆法画
        event.registerBlockEntityRenderer(CampCarminiteFire.BLOCK_ENTITY.get(), CampCarminiteFireRenderer::new);
        // 向日葵：柱身与叶片按株底坐标现算并缓存，花盘每帧朝向太阳或月亮
        event.registerBlockEntityRenderer(ModBlockEntities.SUNFLOWER.get(), SunflowerRenderer::new);
        // 花盆里的向日葵与月葵：同一套几何，按一格高的那株画，花盆本身仍走方块模型
        event.registerBlockEntityRenderer(ModBlockEntities.POTTED_FLOWER.get(), PottedFlowerRenderer::new);
        // 鬼花射弹：昼、夜两个实体类型，各自一份贴图，自绘一个面向镜头的四边形
        event.registerEntityRenderer(
                Sunflowers.GHOFLOWER_PROJECTILE.get(),
                context -> new GhoflowerProjectileRenderer(context, GhoflowerProjectileRenderer.DAY_TEXTURE));
        event.registerEntityRenderer(
                Sunflowers.GHOFLOWER_PROJECTILE_NIGHT.get(),
                context -> new GhoflowerProjectileRenderer(context, GhoflowerProjectileRenderer.NIGHT_TEXTURE));
    }

    /** 三种粒子共用一支实现，只差参数，见 {@link CarminiteParticle}；027 的红石点、043 的大火焰与 095 的音符各一支 */
    private static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.CARMINITE_BALL.get(), CarminiteParticle::ballProvider);
        event.registerSpriteSet(ModParticles.CARMINITE_TRACE.get(), CarminiteParticle::traceProvider);
        event.registerSpriteSet(ModParticles.CARMINITE_EFFECT.get(), CarminiteParticle::effectProvider);
        // 爆炸专用：同一套贴图、更慢的帧序，见 CarminiteParticle#blastProvider
        event.registerSpriteSet(ModParticles.CARMINITE_BLAST.get(), CarminiteParticle::blastProvider);
        // 博览轮舞到点那一圈：同一套贴图，摩擦压到 0.8 让它自己停下来
        event.registerSpriteSet(ModParticles.CARMINITE_RING.get(), CarminiteParticle::ringProvider);
        event.registerSpriteSet(ModParticles.EXPERIMENT_027.get(), Experiment027Particle::provider);
        // 砷铅铁余烬：火焰向上飘的星火与碎片拖的红线，见 CarminiteEmberParticle
        event.registerSpriteSet(ModParticles.CARMINITE_EMBER.get(), CarminiteEmberParticle::provider);
        event.registerSpriteSet(
                ModParticles.EXPOWHEEL_RING_EMBER.get(), sprites -> CarminiteEmberParticle.provider(sprites, 0.42F));
        event.registerSpriteSet(ModParticles.JET_FLAME.get(), JetFlameParticle::provider);
        // 095 那圈音符：物理照抄原版音符粒子，只是初速是服务端给的，见 RequiemNoteParticle
        event.registerSpriteSet(ModParticles.REQUIEM_NOTE.get(), RequiemNoteParticle::provider);
        // 棱镜射线上的光点：带颜色、恒满亮的 SpellParticle，见 PrismTraceParticle
        event.registerSpriteSet(ModParticles.PRISM_TRACE.get(), PrismTraceParticle.Provider::new);
        // 雨点、垂钓时的水花和尾流共用紫色贴图，各自保留原有的运动规律。
        event.registerSpriteSet(ModParticles.PORTAL_RAIN.get(), PortalRainParticle.Provider::new);
        event.registerSpriteSet(ModParticles.PORTAL_FISHING.get(), WakeParticle.Provider::new);
        event.registerSprite(ModParticles.PORTAL_BUBBLE.get(), PortalBubbleParticle::new);
        event.registerSpriteSet(ModParticles.WHITE_LAND_SPLASH.get(), PortalRainParticle.Provider::new);
        event.registerSpriteSet(ModParticles.PORTAL_WATERFALL_DUST.get(), PortalWaterfallDustParticle.Provider::new);
    }

    /**
     * 这个维度的天气观感：雨天落地的水花改由 {@link ChronoDimensionEffects} 生成
     *
     * <p>注册键要与 {@code data/dawnduskterminal/dimension_type/chrono.json} 的 {@code effects} 一致，
     * 两处写的是同一个 ID（{@code dawnduskterminal:chrono}）
     */
    private static void registerDimensionEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(DawnDuskTerminal.id("chrono"), ChronoDimensionEffects.INSTANCE);
    }

    private static void registerFluidExtensions(RegisterClientExtensionsEvent event) {
        event.registerFluidType(PortalFluidExtensions.INSTANCE, PortalFluid.TYPE.get());
        event.registerFluidType(ScorchingTwilightFluidExtensions.INSTANCE, ModScorchingTwilight.TYPE.get());
    }
}
