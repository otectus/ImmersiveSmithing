package com.otectus.immersivesmithing.event;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.api.ImmersiveSmithingAPI;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.InterModProcessEvent;

/** Startup events (mod bus). */
@EventBusSubscriber(modid = ImmersiveSmithing.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class ModEvents {

    @SubscribeEvent
    public static void onProcessIMC(InterModProcessEvent event) {
        ImmersiveSmithingAPI.processIMC(event);
    }

    private ModEvents() {}
}
