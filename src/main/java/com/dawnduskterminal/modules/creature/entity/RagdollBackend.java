package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.content.ForestRanger;
import com.dawnduskterminal.modules.creature.content.Ghasbigail;
import com.dawnduskterminal.modules.creature.content.GhasbigailCorpse;
import com.dawnduskterminal.modules.creature.content.Ghaslime;
import com.dawnduskterminal.modules.creature.content.GhaslimeCorpse;
import com.dawnduskterminal.modules.creature.content.GhaslimeHatchlingCorpse;
import com.dawnduskterminal.modules.creature.content.GhastElite;
import com.dawnduskterminal.modules.creature.content.GhastEliteCorpse;
import com.dawnduskterminal.modules.creature.content.GhastFruity;
import com.dawnduskterminal.modules.creature.content.GhastFruityCorpse;
import com.dawnduskterminal.modules.creature.content.Ghayelliupiter;
import com.dawnduskterminal.modules.creature.content.GhayelliupiterCorpse;
import com.dawnduskterminal.modules.creature.content.GoblinKnight;
import com.dawnduskterminal.modules.creature.content.GoblinKnightCorpse;
import com.dawnduskterminal.modules.creature.content.LivingArmor;
import com.dawnduskterminal.modules.creature.content.LivingArmorCorpse;
import com.dawnduskterminal.modules.creature.content.RangerCorpse;
import com.dawnduskterminal.modules.creature.content.TestGhast592;
import com.dawnduskterminal.modules.creature.content.TestGhast592Corpse;
import com.dawnduskterminal.modules.creature.content.TowerGhast;
import com.dawnduskterminal.modules.creature.content.TowerGhastCorpse;
import com.dawnduskterminal.modules.creature.content.VirtualImage;
import com.dawnduskterminal.modules.creature.content.VirtualImageCorpse;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Mode;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import twilightforest.init.TFEntities;

import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** 描述适配器已提供的接口，不将碰撞响应等同于已通过承重验收。客户端平台只能由目标客户端核对。 */
public enum RagdollBackend {
    FROSTFLEEE(Mode.SERVER, Map.of(Mode.SERVER, server(), Mode.CLIENT, local()));

    private static Capabilities server() {
        return new Capabilities(EnumSet.allOf(Kind.class), true, true, true, false);
    }

    public RagdollSolver openServer(Path gameDirectory) {
        return new FrostfleeeSolver();
    }

    private static Capabilities local() {
        return new Capabilities(EnumSet.allOf(Kind.class), true, true, false, false);
    }

    // 注册表冻结前不得解析实体类型。
    public enum Kind {
        FOREST_RANGER(
                () -> ForestRanger.FOREST_RANGER.get(), RagdollSkeleton.FOREST_RANGER, () -> RangerCorpse.TYPE.get()),
        LIVING_ARMOR(
                () -> LivingArmor.LIVING_ARMOR.get(), RagdollSkeleton.LIVING_ARMOR, () -> LivingArmorCorpse.TYPE.get()),
        GHAST_ELITE(() -> GhastElite.GHAST_ELITE.get(), RagdollSkeleton.GHAST_ELITE, () -> GhastEliteCorpse.TYPE.get()),
        GHAST_FRUITY(
                () -> GhastFruity.GHASTFRUITY.get(), RagdollSkeleton.GHAST_FRUITY, () -> GhastFruityCorpse.TYPE.get()),
        VIRTUAL_IMAGE(
                () -> VirtualImage.VIRTUAL_IMAGE.get(),
                RagdollSkeleton.VIRTUAL_IMAGE,
                () -> VirtualImageCorpse.TYPE.get()),
        TOWER_GHAST(() -> TowerGhast.TOWER_GHAST.get(), RagdollSkeleton.TOWER_GHAST, () -> TowerGhastCorpse.TYPE.get()),
        ZOMBIE(() -> EntityType.ZOMBIE, RagdollSkeleton.LIVING_ARMOR, () -> LivingArmorCorpse.TYPE.get()),
        LOYAL_ZOMBIE(
                () -> TFEntities.LOYAL_ZOMBIE.get(), RagdollSkeleton.LIVING_ARMOR, () -> LivingArmorCorpse.TYPE.get()),
        GHAYELLIUPITER(
                () -> Ghayelliupiter.MOTHER.get(),
                RagdollSkeleton.GHAYELLIUPITER,
                () -> GhayelliupiterCorpse.TYPE.get()),
        GHASBIGAIL(() -> Ghasbigail.DRONE.get(), RagdollSkeleton.GHASBIGAIL, () -> GhasbigailCorpse.TYPE.get()),
        GHASLIME(() -> Ghaslime.ENTITY.get(), RagdollSkeleton.GHASLIME, () -> GhaslimeCorpse.TYPE.get()),
        GHASLIME_HATCHLING(
                () -> Ghaslime.HATCHLING.get(),
                RagdollSkeleton.GHASLIME_HATCHLING,
                () -> GhaslimeHatchlingCorpse.TYPE.get()),
        TEST_GHAST_592(
                () -> TestGhast592.ENTITY.get(), RagdollSkeleton.TEST_GHAST_592, () -> TestGhast592Corpse.TYPE.get()),
        GOBLIN_KNIGHT(
                () -> GoblinKnight.ENTITY.get(), RagdollSkeleton.GOBLIN_KNIGHT, () -> GoblinKnightCorpse.TYPE.get());

        private static final Kind[] ALL = values();
        private final Supplier<EntityType<?>> source;
        private final RagdollSkeleton skeleton;
        private final Supplier<EntityType<RagdollCorpseEntity>> corpse;

        Kind(
                Supplier<EntityType<?>> source,
                RagdollSkeleton skeleton,
                Supplier<EntityType<RagdollCorpseEntity>> corpse) {
            this.source = source;
            this.skeleton = skeleton;
            this.corpse = corpse;
        }

        public boolean standardZombie() {
            return this == ZOMBIE || this == LOYAL_ZOMBIE;
        }

        public boolean snapshotEquipment() {
            return standardZombie() || this == GOBLIN_KNIGHT;
        }

        public RagdollSkeleton serverSkeleton() {
            return skeleton;
        }

        EntityType<RagdollCorpseEntity> corpseType() {
            return corpse.get();
        }

        static Kind forType(EntityType<?> type) {
            for (Kind kind : ALL) {
                if (kind.source.get() == type) return kind;
            }
            return null;
        }

        public static Kind of(Mob mob) {
            Kind kind = forType(mob.getType());
            if (kind != null && kind.standardZombie() && (mob.isBaby() || mob.getScale() != 1.0f)) return null;
            return kind;
        }

        boolean withinTerrainBudget(Mob source) {
            return this != GHASLIME || skeleton.withinTerrainBudget(appearance(source));
        }

        int appearance(Mob source) {
            return switch (this) {
                case FOREST_RANGER ->
                    ((ForestRangerEntity) source).getAppearance().ordinal();
                case GOBLIN_KNIGHT ->
                    ((GoblinKnightEntity) source).getAppearance().ordinal();
                case LIVING_ARMOR, ZOMBIE, LOYAL_ZOMBIE -> HumanoidAppearance.encode(this, source.isLeftHanded());
                case GHAST_FRUITY -> {
                    var fruity = (GhastFruityEntity) source;
                    yield GhastFruityEntity.encodeAppearance(fruity.getHeldBlock(), fruity.isIgnited());
                }
                case VIRTUAL_IMAGE -> Float.floatToIntBits(((VirtualImageEntity) source).getRenderScale());
                case GHASLIME -> ((GhaslimeEntity) source).getSize();
                case TOWER_GHAST, TEST_GHAST_592, GHAST_ELITE, GHAYELLIUPITER, GHASBIGAIL, GHASLIME_HATCHLING -> 0;
            };
        }

        private String description() {
            return switch (this) {
                case ZOMBIE -> "standard adult minecraft:zombie";
                case LOYAL_ZOMBIE -> "standard adult twilightforest:loyal_zombie";
                case GHAST_FRUITY -> GhastFruity.ID + " (" + skeleton.id() + ")";
                default -> name().toLowerCase(Locale.ROOT);
            };
        }
    }

    String supportedKinds(Mode mode) {
        return capabilities(mode).skeletons.stream()
                .sorted()
                .map(Kind::description)
                .collect(Collectors.joining(", "));
    }

    public record Capabilities(
            Set<Kind> skeletons, boolean terrain, boolean interCorpse, boolean livingContact, boolean verifiedSupport) {
        public Capabilities {
            skeletons = Set.copyOf(skeletons);
        }
    }

    private final Mode defaultMode;
    private final Map<Mode, Capabilities> adapters;

    RagdollBackend(Mode defaultMode, Map<Mode, Capabilities> adapters) {
        this.defaultMode = defaultMode;
        this.adapters = adapters;
    }

    public Mode defaultMode() {
        return defaultMode;
    }

    public boolean supports(Mode mode) {
        return adapters.containsKey(mode);
    }

    public Capabilities capabilities(Mode mode) {
        if (!supports(mode)) throw new IllegalStateException(name() + " does not support " + mode.id());
        return adapters.get(mode);
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public void checkMode(Mode requested) {
        Mode mode = requested == Mode.OFF ? defaultMode : requested;
        var capabilities = capabilities(mode);
        if (!capabilities.terrain
                || !capabilities.interCorpse
                || (mode == Mode.SERVER && !capabilities.livingContact)) {
            throw new IllegalStateException(
                    id() + " lacks required terrain, corpse or living contact for " + mode.id());
        }
        for (Kind kind : capabilities.skeletons) requireRoute(mode, kind, kind.serverSkeleton() != null);
    }

    public Mode requireRoute(Mode mode, Kind kind, boolean hasServerSkeleton) {
        if (mode == Mode.OFF) return mode;
        if (mode == Mode.SERVER && !hasServerSkeleton) {
            throw new IllegalStateException(name() + " missing server skeleton: " + kind);
        }
        if (kind == null || !capabilities(mode).skeletons.contains(kind)) {
            throw new IllegalStateException(name() + " does not support " + mode.id() + " skeleton: " + kind);
        }
        return mode;
    }
}
