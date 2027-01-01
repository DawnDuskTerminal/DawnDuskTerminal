package com.dawnduskterminal.mixin;

import com.dawnduskterminal.registry.DimensionRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.Properties;

/** 在 Iris 解析光影包维度映射时，将晨昏线维度并入专有的主世界映射。 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.shaderpack.ShaderPack", remap = false)
public abstract class IrisShaderPackMixin {
    @Inject(
            method = "parseDimensionMap(Ljava/util/Properties;Ljava/lang/String;Ljava/lang/String;)Ljava/util/Map;",
            at = @At("HEAD"),
            require = 0)
    private static void ddt$mapChronoToOverworld(
            Properties properties, String prefix, String fileName, CallbackInfoReturnable<Map<?, ?>> cir) {
        ddt$alignChronoDimension(properties, prefix);
    }

    private static void ddt$alignChronoDimension(Properties properties, String prefix) {
        String chrono = DimensionRegistry.CHRONO.location().toString();
        String wildcardKey = null;
        String overworldKey = null;
        for (Map.Entry<Object, Object> entry : properties.entrySet()) {
            if (!(entry.getKey() instanceof String key) || !key.startsWith(prefix)) {
                continue;
            }
            if (!(entry.getValue() instanceof String value)) {
                continue;
            }
            for (String token : value.trim().split("\\s+")) {
                if (token.equals(chrono)) {
                    return;
                }
                if (token.equals("*")) {
                    wildcardKey = key;
                } else if (token.equals("minecraft:overworld") || token.equals("overworld")) {
                    overworldKey = key;
                }
            }
        }
        if (wildcardKey == null || overworldKey == null || wildcardKey.equals(overworldKey)) {
            return;
        }
        properties.setProperty(overworldKey, properties.getProperty(overworldKey) + " " + chrono);
    }
}
