package com.dawnduskterminal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.world.structure.CampPlacement;
import com.dawnduskterminal.world.structure.ChronoHollowHillStructure;
import com.dawnduskterminal.world.structure.ChronoMineshaftPieces;
import com.dawnduskterminal.world.structure.ChronoMineshaftStructure;
import com.dawnduskterminal.world.structure.HollowTreeShaftPiece;
import com.dawnduskterminal.world.structure.LunarTreeStructure;
import com.dawnduskterminal.world.structure.MiningHutStructure;
import com.dawnduskterminal.world.structure.TowerwoodDecoGateStructure;
import com.dawnduskterminal.world.structure.TowerwoodHospitalStructure;
import com.dawnduskterminal.world.structure.TowerwoodWarehouseStructure;
import com.dawnduskterminal.world.structure.TowerwoodWatchtowerStructure;
import com.dawnduskterminal.world.structure.TwilightOakTreehousePiece;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class StructureRegistry {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, DawnDuskTerminal.MOD_ID);

    private static final DeferredRegister<StructurePlacementType<?>> PLACEMENT_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, DawnDuskTerminal.MOD_ID);
    public static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<CampPlacement>>
            CAMP_PLACEMENT = PLACEMENT_TYPES.register("camp", () -> () -> CampPlacement.CODEC);

    /** 区块重载时，结构件类型负责从存档恢复各个结构件。 */
    public static final DeferredRegister<StructurePieceType> PIECE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, DawnDuskTerminal.MOD_ID);

    static {
        for (var size : ChronoHollowHillStructure.Size.values()) {
            STRUCTURE_TYPES.register(size.id, () -> size.type);
            PIECE_TYPES.register(size.id, () -> size.pieceType);
        }
    }

    public static final DeferredHolder<StructureType<?>, StructureType<?>> LUNAR_TREE = STRUCTURE_TYPES.register(
            LunarTreeStructure.ID, () -> (StructureType<LunarTreeStructure>) () -> LunarTreeStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> LUNAR_TREE_PIECE =
            PIECE_TYPES.register(LunarTreeStructure.ID, () -> (context, tag) -> new LunarTreeStructure.Piece(tag));

    public static final DeferredHolder<StructureType<?>, StructureType<?>> MINING_HUT = STRUCTURE_TYPES.register(
            "mining_hut", () -> (StructureType<MiningHutStructure>) () -> MiningHutStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<?>> TOWERWOOD_DECO_GATE =
            STRUCTURE_TYPES.register(TowerwoodDecoGateStructure.ID, () ->
                    (StructureType<TowerwoodDecoGateStructure>) () -> TowerwoodDecoGateStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<?>> TOWERWOOD_HOSPITAL =
            STRUCTURE_TYPES.register(TowerwoodHospitalStructure.ID, () ->
                    (StructureType<TowerwoodHospitalStructure>) () -> TowerwoodHospitalStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<?>> TOWERWOOD_WAREHOUSE =
            STRUCTURE_TYPES.register(TowerwoodWarehouseStructure.ID, () ->
                    (StructureType<TowerwoodWarehouseStructure>) () -> TowerwoodWarehouseStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<?>> TOWERWOOD_WATCHTOWER =
            STRUCTURE_TYPES.register(TowerwoodWatchtowerStructure.ID, () ->
                    (StructureType<TowerwoodWatchtowerStructure>) () -> TowerwoodWatchtowerStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<?>> MINESHAFT = STRUCTURE_TYPES.register(
            "mineshaft", () -> (StructureType<ChronoMineshaftStructure>) () -> ChronoMineshaftStructure.CODEC);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> MINESHAFT_ROOM = PIECE_TYPES.register(
            "mineshaft_room", () -> (context, tag) -> new ChronoMineshaftPieces.MineShaftRoom(tag));

    public static final DeferredHolder<StructurePieceType, StructurePieceType> MINESHAFT_CORRIDOR =
            PIECE_TYPES.register(
                    "mineshaft_corridor", () -> (context, tag) -> new ChronoMineshaftPieces.MineShaftCorridor(tag));

    public static final DeferredHolder<StructurePieceType, StructurePieceType> MINESHAFT_CROSSING =
            PIECE_TYPES.register(
                    "mineshaft_crossing", () -> (context, tag) -> new ChronoMineshaftPieces.MineShaftCrossing(tag));

    public static final DeferredHolder<StructurePieceType, StructurePieceType> MINESHAFT_STAIRS = PIECE_TYPES.register(
            "mineshaft_stairs", () -> (context, tag) -> new ChronoMineshaftPieces.MineShaftStairs(tag));

    /** 高大暮色橡树底下的竖井；它挂在暮色森林的结构上，但件本身是本模组的 */
    public static final DeferredHolder<StructurePieceType, StructurePieceType> HOLLOW_TREE_SHAFT =
            PIECE_TYPES.register("hollow_tree_shaft", () -> (context, tag) -> new HollowTreeShaftPiece(context, tag));

    public static final DeferredHolder<StructurePieceType, StructurePieceType> TWILIGHT_OAK_TREEHOUSE =
            PIECE_TYPES.register("twilight_oak_treehouse", () -> TwilightOakTreehousePiece::new);

    private StructureRegistry() {}

    public static void register(IEventBus bus) {
        STRUCTURE_TYPES.register(bus);
        PLACEMENT_TYPES.register(bus);
        PIECE_TYPES.register(bus);
    }
}
