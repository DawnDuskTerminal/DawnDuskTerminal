package com.dawnduskterminal.mixin;

import com.dawnduskterminal.world.ChronoDimensionProbe;
import com.dawnduskterminal.world.structure.TwilightOakTreehouses;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import twilightforest.init.TFStructures;
import twilightforest.world.components.structures.type.HollowTreeStructure;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * 在晨昏线维度为高大暮色橡树追加竖井，并按条件改用树屋组装
 *
 * <p>原结构 {@code twilightforest:hollow_tree} 动态规划树干、枝条与树根，而不是读取模板。
 * 此处包装 {@code findGenerationPoint} 返回的 {@code GenerationStub}，在原件规划完成后调用
 * {@link TwilightOakTreehouses}，统一处理树屋接管与独立的竖井抽签。
 *
 * <p>每个新增结构件具有完整包围盒，原版 {@code StructureStart#placeInChunk} 因而会在所有受影响的
 * 区块分别调用它。仅修改晨昏线维度，其他维度保持原状。
 *
 * <p>两条入口都要补：自然生成走 {@code findGenerationPoint}，树苗长出来走 {@code generateFromSapling}，
 * 后者拿到的是一份已经装好的件列表，只能换一份新的 {@code StructureStart}。
 *
 * <p>只认 {@code twilightforest:hollow_tree}：{@code twilightforest:swamp_hollow_tree} 用的是同一套件，
 * 但那份结构换了木头，井壁不该跟着变；那张结构本来也被排除在晨昏线维度之外，这里再钉一次。
 */
@Mixin(HollowTreeStructure.class)
public abstract class HollowTreeShaftMixin {
    @Inject(method = "findGenerationPoint", at = @At("RETURN"), cancellable = true)
    private void ddt$extendHollowTreeDownwards(
            Structure.GenerationContext context, CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        Optional<Structure.GenerationStub> found = cir.getReturnValue();
        if (found == null || found.isEmpty() || !ChronoDimensionProbe.isChrono(context)) {
            return;
        }
        boolean isHollowTree = TFStructures.HOLLOW_TREE
                .location()
                .equals(context.registryAccess()
                        .registryOrThrow(Registries.STRUCTURE)
                        .getKey((Structure) (Object) this));
        if (!isHollowTree) {
            return;
        }
        Structure.GenerationStub stub = found.get();
        Optional<Consumer<StructurePiecesBuilder>> consumer = stub.generator().left();
        if (consumer.isEmpty()) {
            // 件已经装好了（Either 的另一边），只能往现成的构建器里补
            stub.generator()
                    .right()
                    .ifPresent(builder -> ddt$assemble(
                            builder, context.structureTemplateManager(), context.seed(), context.heightAccessor()));
            return;
        }
        cir.setReturnValue(Optional.of(new Structure.GenerationStub(stub.position(), builder -> {
            consumer.get().accept(builder);
            ddt$assemble(builder, context.structureTemplateManager(), context.seed(), context.heightAccessor());
        })));
    }

    /**
     * 树苗长出来的巨树也要有井：这条路径不经过 {@code findGenerationPoint}，件在
     * {@code generateFromSapling} 里一次装好，只能把那份 {@code StructureStart} 换成多一件的那一份
     *
     * <p>暮色森林的 {@code StructureTreeGrower} 随后按 {@code StructureStart#getBoundingBox} 逐区块摆件。
     * 新的包围盒包含完整树冠、阳台与竖井，不沿用原树的缓存边界。
     */
    @Inject(method = "generateFromSapling", at = @At("RETURN"), cancellable = true)
    private void ddt$extendGrownHollowTree(
            RegistryAccess registryAccess,
            ChunkGenerator generator,
            BiomeSource biomeSource,
            RandomState randomState,
            StructureTemplateManager templateManager,
            long seed,
            BlockPos pos,
            LevelHeightAccessor heightAccessor,
            CallbackInfoReturnable<StructureStart> cir) {
        StructureStart start = cir.getReturnValue();
        if (start == null
                || start == StructureStart.INVALID_START
                || !start.isValid()
                || !ChronoDimensionProbe.isChrono(generator)
                || !TFStructures.HOLLOW_TREE
                        .location()
                        .equals(registryAccess
                                .registryOrThrow(Registries.STRUCTURE)
                                .getKey(start.getStructure()))) {
            return;
        }
        List<StructurePiece> pieces =
                TwilightOakTreehouses.extend(start.getPieces(), templateManager, seed, heightAccessor);
        cir.setReturnValue(new StructureStart(
                start.getStructure(), start.getChunkPos(), start.getReferences(), new PiecesContainer(pieces)));
    }

    private static void ddt$assemble(
            StructurePiecesBuilder builder,
            StructureTemplateManager templates,
            long seed,
            LevelHeightAccessor heights) {
        if (builder.isEmpty()) {
            return;
        }
        List<StructurePiece> pieces =
                TwilightOakTreehouses.extend(builder.build().pieces(), templates, seed, heights);
        builder.clear();
        pieces.forEach(builder::addPiece);
    }
}
