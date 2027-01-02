package com.dawnduskterminal.modules.material.item;

import com.dawnduskterminal.modules.portal.logic.PortalTeleporter;
import com.dawnduskterminal.registry.DimensionRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import twilightforest.init.TFDimension;

import java.util.List;
import java.util.Set;

public final class OuroborosWormItem extends Item {
    private static final int RADIUS = 1000;

    public OuroborosWormItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
        ItemStack remaining = super.finishUsingItem(stack, level, eater);
        if (level instanceof ServerLevel source && source.dimension() == DimensionRegistry.CHRONO) {
            RandomSource random = eater.getRandom();
            var destination = switch (random.nextInt(20)) {
                case 0 -> Level.OVERWORLD;
                case 1 -> TFDimension.DIMENSION_KEY;
                case 2 -> Level.NETHER;
                case 3 -> Level.END;
                default -> DimensionRegistry.CHRONO;
            };
            ServerLevel target = source.getServer().getLevel(destination);
            if (target != null) {
                Vec3 landing = findLanding(target, eater, random);
                if (landing != null
                        && eater.teleportTo(
                                target, landing.x, landing.y, landing.z, Set.of(), eater.getYRot(), eater.getXRot())) {
                    eater.resetFallDistance();
                }
            }
        }
        return remaining;
    }

    private static Vec3 findLanding(ServerLevel target, LivingEntity eater, RandomSource random) {
        boolean local = target.dimension() == DimensionRegistry.CHRONO;
        boolean nether = target.dimension() == Level.NETHER;
        double scale = nether ? 0.125 : 1.0;
        // 末地以主岛为目标，避免在远离主岛的虚空中寻找落点。
        double x = target.dimension() == Level.END ? 32 : eater.getX() * scale;
        double z = target.dimension() == Level.END ? 0 : eater.getZ() * scale;
        for (int attempt = 0; attempt < 4; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = Math.sqrt(random.nextDouble()) * (local ? RADIUS : 16);
            BlockPos center = target.getWorldBorder()
                    .clampToBounds(x + Math.cos(angle) * distance, 0, z + Math.sin(angle) * distance);
            // 先在同一区块内重试，限制同步生成的区块数量。
            for (int i = 0; i < 16; i++) {
                int cx = i == 0 ? center.getX() : (center.getX() & ~15) + random.nextInt(16);
                int cz = i == 0 ? center.getZ() : (center.getZ() & ~15) + random.nextInt(16);
                if (local
                        && (Math.hypot(cx + 0.5 - x, cz + 0.5 - z) > RADIUS
                                || eater.blockPosition().getX() == cx
                                        && eater.blockPosition().getZ() == cz)) continue;
                target.getChunk(cx >> 4, cz >> 4);
                int top = nether ? 126 : target.getHeight(Heightmap.Types.MOTION_BLOCKING, cx, cz);
                for (int y = top; y > target.getMinBuildHeight(); y--) {
                    if (!target.isEmptyBlock(new BlockPos(cx, y, cz))) continue;
                    Vec3 landing = PortalTeleporter.checkedLanding(target, eater, new BlockPos(cx, y - 1, cz));
                    if (landing != null) return landing;
                }
            }
        }
        return null;
    }
}
