package com.otectus.immersivesmithing.registry;

import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsTroughBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

public final class ModCapabilities {

    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.SMITHS_FORGE.get(),
                SmithsForgeBlockEntity::itemHandlerForSide);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.SMITHS_TROUGH.get(),
                SmithsTroughBlockEntity::fluidHandlerForSide);
    }

    private ModCapabilities() {}
}
