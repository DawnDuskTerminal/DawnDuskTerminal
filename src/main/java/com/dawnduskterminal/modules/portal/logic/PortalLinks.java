package com.dawnduskterminal.modules.portal.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 传送门结构之间的成对绑定。
 *
 * <p>一方门结构通过 {@link #canonicalAnchor} 认领自己的规范坐标，传送时若绑定的另一端仍存在就直达该门；
 * 另一端失效时链接会被清除并重新寻找。绑定存入主世界的数据存储，重启后仍有效。
 */
final class PortalLinks extends SavedData {
    private static final String DATA_NAME = "ddt_portal_links";
    private static final SavedData.Factory<PortalLinks> FACTORY =
            new SavedData.Factory<>(PortalLinks::new, PortalLinks::load, null);

    private final Map<Key, Target> links = new HashMap<>();

    private PortalLinks() {}

    static PortalLinks get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    /**
     * 为一座门结构求出规范坐标：同一种门方块组成的连通体取其中最西北的一格。
     * 单格与不足四格的连通体也按最小坐标绑定；只有超过 64 格的整片流体返回 {@code null}。
     */
    static BlockPos canonicalAnchor(ServerLevel level, BlockPos start, Block block) {
        BlockPos origin = start.immutable();
        if (!level.getBlockState(origin).is(block)) {
            return null;
        }
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> pending = new ArrayDeque<>();
        seen.add(origin);
        pending.add(origin);
        BlockPos anchor = origin;
        while (!pending.isEmpty()) {
            BlockPos pos = pending.poll();
            if (pos.getX() < anchor.getX()
                    || pos.getX() == anchor.getX() && pos.getY() < anchor.getY()
                    || pos.getX() == anchor.getX() && pos.getY() == anchor.getY() && pos.getZ() < anchor.getZ()) {
                anchor = pos.immutable();
            }
            for (Direction direction : Direction.values()) {
                BlockPos side = pos.relative(direction);
                if (seen.contains(side) || !level.getBlockState(side).is(block)) {
                    continue;
                }
                if (seen.size() >= PortalShape.MAX_WATER) {
                    return null;
                }
                seen.add(side);
                pending.add(side);
            }
        }
        return anchor;
    }

    Target partner(ServerLevel level, BlockPos anchor) {
        return links.get(new Key(level.dimension().location().toString(), anchor));
    }

    void link(ResourceLocation fromDim, BlockPos from, ResourceLocation toDim, BlockPos to) {
        unlink(fromDim, from);
        unlink(toDim, to);
        links.put(new Key(fromDim.toString(), from), new Target(toDim.toString(), to));
        links.put(new Key(toDim.toString(), to), new Target(fromDim.toString(), from));
        setDirty();
    }

    void unlink(ResourceLocation fromDim, BlockPos from) {
        Target partner = links.remove(new Key(fromDim.toString(), from));
        if (partner != null) {
            // 只有对端仍指向当前入口时才删除回程记录，以免误删对端后来建立的连接。
            links.remove(new Key(partner.dimension(), partner.pos()), new Target(fromDim.toString(), from));
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (Map.Entry<Key, Target> entry : links.entrySet()) {
            CompoundTag link = new CompoundTag();
            link.putString("from_dim", entry.getKey().dimension());
            link.putLong("from_pos", entry.getKey().pos().asLong());
            link.putString("to_dim", entry.getValue().dimension());
            link.putLong("to_pos", entry.getValue().pos().asLong());
            list.add(link);
        }
        tag.put("links", list);
        return tag;
    }

    private static PortalLinks load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider provider) {
        PortalLinks data = new PortalLinks();
        for (Tag element : tag.getList("links", Tag.TAG_COMPOUND)) {
            CompoundTag link = (CompoundTag) element;
            Key from = new Key(link.getString("from_dim"), BlockPos.of(link.getLong("from_pos")));
            Target to = new Target(link.getString("to_dim"), BlockPos.of(link.getLong("to_pos")));
            data.links.put(from, to);
            // 旧版把可变坐标存成了键，可能留下只有单向的记录；读档时补齐反方向
            data.links.putIfAbsent(new Key(to.dimension(), to.pos()), new Target(from.dimension(), from.pos()));
        }
        return data;
    }

    record Key(String dimension, BlockPos pos) {
        Key {
            pos = pos.immutable();
        }
    }

    record Target(String dimension, BlockPos pos) {
        Target {
            pos = pos.immutable();
        }
    }
}
