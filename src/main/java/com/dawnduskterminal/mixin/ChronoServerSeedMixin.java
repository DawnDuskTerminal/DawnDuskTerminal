package com.dawnduskterminal.mixin;

import com.dawnduskterminal.registry.DimensionRegistry;
import com.dawnduskterminal.world.ChronoSeed;
import com.dawnduskterminal.world.ChronoSeedAccess;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.BiomeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** 在构造晨昏线维度前绑定原始种子，仅将混淆后的值传给群系采样器。 */
@Mixin(MinecraftServer.class)
public abstract class ChronoServerSeedMixin implements ChronoSeedAccess {
    @Unique
    private Long ddt$chronoSeedValue;

    @ModifyArgs(
            method = "createLevels",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerLevel;<init>(Lnet/minecraft/server/MinecraftServer;"
                                            + "Ljava/util/concurrent/Executor;Lnet/minecraft/world/level/storage/"
                                            + "LevelStorageSource$LevelStorageAccess;Lnet/minecraft/world/level/storage/"
                                            + "ServerLevelData;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/world/level/"
                                            + "dimension/LevelStem;Lnet/minecraft/server/level/progress/ChunkProgressListener;"
                                            + "ZJLjava/util/List;ZLnet/minecraft/world/RandomSequences;)V"))
    private void ddt$obfuscateChronoBiomeSeed(Args args) {
        if (!DimensionRegistry.CHRONO.equals(args.get(4))) {
            return;
        }
        if (this.ddt$chronoSeedValue == null) {
            this.ddt$chronoSeedValue = ChronoSeed.load((MinecraftServer) (Object) this);
        }
        args.set(8, BiomeManager.obfuscateSeed(this.ddt$chronoSeedValue));
    }

    @Override
    public long ddt$chronoSeed(long original) {
        return this.ddt$chronoSeedValue == null ? original : this.ddt$chronoSeedValue;
    }
}
