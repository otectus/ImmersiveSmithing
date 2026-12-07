package com.otectus.immersivesmithing;

import com.otectus.immersivesmithing.client.ClientSetup;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(value = ImmersiveSmithing.MOD_ID, dist = Dist.CLIENT)
public class ImmersiveSmithingClient {
    public ImmersiveSmithingClient(IEventBus modBus) {
        ClientSetup.init(modBus);
    }
}
