package com.dawnduskterminal.modules.ysm;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** 一次替换整个同步快照，避免换包与清理旧动作、外观之间出现中间状态。 */
public interface YsmPackUser {
    Pattern OPTION = Pattern.compile("[a-zA-Z0-9_.+-]{1,64}");

    YsmModel defaultYsmModel();

    SynchedEntityData getEntityData();

    EntityDataAccessor<CompoundTag> ysmData();

    private CompoundTag state() {
        return getEntityData().get(ysmData());
    }

    default String ysmPackId() {
        return state().getString("pack");
    }

    default int ysmPackSeq() {
        return state().getInt("packSeq");
    }

    default ResourceLocation resolvedPack() {
        String id = ysmPackId();
        if (id.isEmpty()) return defaultYsmModel().id();
        if (id.indexOf(':') < 0) {
            ResourceLocation local = DawnDuskTerminal.id(id);
            if (YsmModel.builtIn(local) != null) return local;
        }
        return ResourceLocation.parse(id);
    }

    static boolean validPackId(String id) {
        if (id == null || id.length() > 256 || id.startsWith(":")) return false;
        if (id.isEmpty()) return true;
        ResourceLocation parsed = ResourceLocation.tryParse(id);
        if (parsed == null
                || parsed.getNamespace().equals(".")
                || parsed.getNamespace().equals("..")) return false;
        for (String part : parsed.getPath().split("/", -1)) {
            if (part.isEmpty() || part.equals(".") || part.equals("..")) return false;
        }
        return true;
    }

    /** 同包重选也会重建客户端实例。序号不归零，以免漏掉同一同步周期内的新动作。 */
    default boolean setYsmPack(String id) {
        if (!validPackId(id)) return false;
        CompoundTag next = new CompoundTag();
        next.putString("pack", id);
        next.putInt("packSeq", ysmPackSeq() + 1);
        next.putInt("actionSeq", actionSeq() + 1);
        next.putInt("roamingSeq", roamingSeq() + 1);
        getEntityData().set(ysmData(), next);
        return true;
    }

    default String actionKey() {
        return state().getString("action");
    }

    default int actionSeq() {
        return state().getInt("actionSeq");
    }

    default boolean playAction(String key) {
        if (key == null || key.length() > 256 || key.isBlank() || key.chars().anyMatch(Character::isISOControl)) {
            return false;
        }
        return changeAction(key);
    }

    default boolean stopAction() {
        return changeAction("");
    }

    private boolean changeAction(String key) {
        CompoundTag next = state().copy();
        next.putString("action", key);
        next.putInt("actionSeq", actionSeq() + 1);
        getEntityData().set(ysmData(), next);
        return true;
    }

    default String roamingBlob() {
        return state().getString("roaming");
    }

    default int roamingSeq() {
        return state().getInt("roamingSeq");
    }

    default boolean setRoaming(String key, double value) {
        if (key == null || !OPTION.matcher(key).matches() || !Float.isFinite((float) value)) return false;
        if (key.startsWith("roaming.")) key = key.substring("roaming.".length());
        if (key.isEmpty()) return false;
        // 客户端在序号变化时重建整组选项，因此修改单项时也须保留其余已同步的值。
        Map<String, Double> values = parseRoaming(roamingBlob());
        values.put(key, value);
        if (values.size() > 64) return false;
        StringBuilder merged = new StringBuilder();
        values.forEach((name, number) -> {
            if (!merged.isEmpty()) {
                merged.append(';');
            }
            merged.append(name).append('=').append(number);
        });
        CompoundTag next = state().copy();
        next.putString("roaming", merged.toString());
        next.putInt("roamingSeq", roamingSeq() + 1);
        getEntityData().set(ysmData(), next);
        return true;
    }

    static Map<String, Double> parseRoaming(String blob) {
        Map<String, Double> values = new LinkedHashMap<>();
        for (String entry : blob.split(";")) {
            int split = entry.indexOf('=');
            if (split <= 0) {
                continue;
            }
            try {
                double number = Double.parseDouble(entry.substring(split + 1));
                if (Double.isFinite(number)) values.put(entry.substring(0, split), number);
            } catch (NumberFormatException ignored) {
                // 忽略格式不正确的同步项。
            }
        }
        return values;
    }
}
