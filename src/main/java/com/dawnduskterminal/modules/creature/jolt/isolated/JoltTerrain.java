package com.dawnduskterminal.modules.creature.jolt.isolated;

import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;

/** 同一层连续实心方块的并集。全部盒使用同一地形材料，不从世界查询或补齐缺失坐标。 */
final class JoltTerrain {
    private record Cell(int x, int z) implements Comparable<Cell> {
        @Override
        public int compareTo(Cell other) {
            int row = Integer.compare(z, other.z);
            return row == 0 ? Integer.compare(x, other.x) : row;
        }
    }

    private static final class Layer {
        final Map<Cell, Integer> occupied = new HashMap<>();
        final Map<AABB, Runnable> live = new LinkedHashMap<>();

        Set<AABB> rectangles(int y) {
            var remaining = new TreeSet<>(occupied.keySet());
            Set<AABB> result = new LinkedHashSet<>();
            while (!remaining.isEmpty()) {
                Cell start = remaining.first();
                int right = start.x + 1;
                while (remaining.contains(new Cell(right, start.z))) right++;
                int end = start.z;
                rows:
                while (true) {
                    for (int x = start.x; x < right; x++) if (!remaining.contains(new Cell(x, end))) break rows;
                    for (int x = start.x; x < right; x++) remaining.remove(new Cell(x, end));
                    end++;
                }
                result.add(new AABB(start.x, y, start.z, right, y + 1, end));
            }
            return result;
        }
    }

    private final Map<Integer, Layer> layers = new TreeMap<>();
    private final Set<Integer> dirty = new TreeSet<>();
    private final Function<AABB, Runnable> install;

    JoltTerrain(Function<AABB, Runnable> install) {
        this.install = install;
    }

    private static boolean unit(double min, double max) {
        return min == Math.floor(min) && max == min + 1;
    }

    Runnable add(AABB box, Runnable changed) {
        if (!unit(box.minX, box.maxX) || !unit(box.minY, box.maxY) || !unit(box.minZ, box.maxZ)) {
            var remove = install.apply(box);
            changed.run();
            return () -> {
                remove.run();
                changed.run();
            };
        }
        int y = (int) box.minY;
        Cell cell = new Cell((int) box.minX, (int) box.minZ);
        Layer layer = layers.computeIfAbsent(y, ignored -> new Layer());
        if (layer.occupied.merge(cell, 1, Integer::sum) == 1) {
            dirty.add(y);
            changed.run();
        }
        return () -> {
            int count = layer.occupied.get(cell);
            if (count == 1) {
                layer.occupied.remove(cell);
                dirty.add(y);
                changed.run();
            } else layer.occupied.put(cell, count - 1);
        };
    }

    /** 试放、窄相查询及步进前统一更新。拆分或重组本身不是地形变化，不产生唤醒。 */
    void flush() {
        if (dirty.isEmpty()) return;
        for (int y : dirty) {
            Layer layer = layers.get(y);
            var rectangles = layer.rectangles(y);
            layer.live.entrySet().removeIf(entry -> {
                if (rectangles.contains(entry.getKey())) return false;
                entry.getValue().run();
                return true;
            });
            for (AABB rect : rectangles) layer.live.computeIfAbsent(rect, install);
            if (layer.occupied.isEmpty()) layers.remove(y);
        }
        dirty.clear();
    }
}
