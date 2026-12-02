package com.dawnduskterminal.mixin;

import com.dawnduskterminal.world.ChronoDimensionProbe;
import com.dawnduskterminal.world.structure.HollowTreeShaftPiece;
import com.dawnduskterminal.world.structure.HollowTreeShafts;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * 让晨昏线维度里的高大暮色橡树在底下多接一口竖井
 *
 * <p>巨树是暮色森林的结构 {@code twilightforest:hollow_tree}，几何全部由 {@code HollowTreeTrunk} 现算，
 * 没有模板可以改，所以只能在件列表算完那一刻补一件进去：{@code findGenerationPoint} 返回的
 * {@code GenerationStub} 里装的是「把件装进构建器」的消费函数，这里把它包一层，让它在树干与枝条摆完之后
 * 再问一次 {@link HollowTreeShafts}。
 *
 * <p>补进去的件自己带包围盒，向下覆盖整口井，因此原版 {@code StructureStart#placeInChunk} 会在每一个被井
 * 穿过的区块里分别调用它一次，跨区块的井才写得下去。只在晨昏线维度里补：别的维度不进这段代码。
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
            stub.generator().right().ifPresent(builder -> HollowTreeShafts.attach(builder, context.seed()));
            return;
        }
        cir.setReturnValue(Optional.of(new Structure.GenerationStub(stub.position(), builder -> {
            consumer.get().accept(builder);
            HollowTreeShafts.attach(builder, context.seed());
        })));
    }

    /**
     * 树苗长出来的巨树也要有井：这条路径不经过 {@code findGenerationPoint}，件在
     * {@code generateFromSapling} 里一次装好，只能把那份 {@code StructureStart} 换成多一件的那一份
     *
     * <p>暮色森林的 {@code StructureTreeGrower} 随后按 {@code StructureStart#getBoundingBox} 逐区块摆件，
     * 包围盒已经含这一件，因此井的下半截也会落地。井只占树干自己那几列，跨不出区块，不存在区块没加载的问题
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
                || !ChronoDimensionProbe.isChrono(generator)) {
            return;
        }
        HollowTreeShaftPiece shaft = HollowTreeShafts.shaftFor(start.getPieces(), seed);
        if (shaft == null) {
            return;
        }
        List<StructurePiece> pieces = new ArrayList<>(start.getPieces());
        pieces.add(shaft);
        cir.setReturnValue(new StructureStart(
                start.getStructure(), start.getChunkPos(), start.getReferences(), new PiecesContainer(pieces)));
    }
}
