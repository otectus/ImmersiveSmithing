package com.otectus.immersivesmithing.registry;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsTroughBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ImmersiveSmithing.MOD_ID);

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SmithsForgeBlockEntity>> SMITHS_FORGE = BLOCK_ENTITIES.register("smiths_forge",
            () -> BlockEntityType.Builder.of(SmithsForgeBlockEntity::new, ModBlocks.SMITHS_FORGE.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SmithsAnvilBlockEntity>> SMITHS_ANVIL = BLOCK_ENTITIES.register("smiths_anvil",
            () -> BlockEntityType.Builder.of(SmithsAnvilBlockEntity::new, ModBlocks.SMITHS_ANVIL.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SmithsTroughBlockEntity>> SMITHS_TROUGH = BLOCK_ENTITIES.register("smiths_trough",
            () -> BlockEntityType.Builder.of(SmithsTroughBlockEntity::new, ModBlocks.SMITHS_TROUGH.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SmithsGrindstoneBlockEntity>> SMITHS_GRINDSTONE = BLOCK_ENTITIES.register("smiths_grindstone",
            () -> BlockEntityType.Builder.of(SmithsGrindstoneBlockEntity::new, ModBlocks.SMITHS_GRINDSTONE.get()).build(null));

    private ModBlockEntities() {}
}
