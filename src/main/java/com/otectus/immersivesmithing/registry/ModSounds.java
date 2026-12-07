package com.otectus.immersivesmithing.registry;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ImmersiveSmithing.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> FORGE_IGNITE = register("block.smiths_forge.ignite");
    public static final DeferredHolder<SoundEvent, SoundEvent> FORGE_ROAR = register("block.smiths_forge.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> FORGE_READY = register("block.smiths_forge.ready");
    public static final DeferredHolder<SoundEvent, SoundEvent> FORGE_DEPOSIT = register("block.smiths_forge.deposit");
    public static final DeferredHolder<SoundEvent, SoundEvent> FORGE_FUEL = register("block.smiths_forge.fuel");
    public static final DeferredHolder<SoundEvent, SoundEvent> FORGE_WORK = register("block.smiths_forge.work");
    public static final DeferredHolder<SoundEvent, SoundEvent> FORGE_CAST = register("block.smiths_forge.cast");
    public static final DeferredHolder<SoundEvent, SoundEvent> TONGS_GRAB = register("item.smithing_tongs.grab");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANVIL_STRIKE = register("block.smiths_anvil.strike");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANVIL_STRIKE_PERFECT = register("block.smiths_anvil.strike_perfect");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANVIL_MISS = register("block.smiths_anvil.miss");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANVIL_FINISH = register("block.smiths_anvil.finish");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUENCH = register("block.smiths_trough.quench");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROUGH_FILL = register("block.smiths_trough.fill");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRINDSTONE_REFINE = register("block.smiths_grindstone.refine");
    public static final DeferredHolder<SoundEvent, SoundEvent> ACTION_FAIL = register("ui.smithing.fail");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIMING_CUE = register("ui.smithing.timing_cue");
    public static final DeferredHolder<SoundEvent, SoundEvent> BELLOWS = register("block.smiths_forge.bellows");
    public static final DeferredHolder<SoundEvent, SoundEvent> BILLET_TURN = register("block.smiths_forge.billet_turn");
    public static final DeferredHolder<SoundEvent, SoundEvent> FORGE_FIRE_LOOP = register("block.smiths_forge.fire_loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANVIL_STRIKE_COLD = register("block.smiths_anvil.strike_cold");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANVIL_STRIKE_HEAVY = register("block.smiths_anvil.strike_heavy");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLIP = register("block.smiths_anvil.flip");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIT = register("block.smiths_anvil.fit");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAMP = register("block.smiths_anvil.stamp");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUENCH_LOOP = register("block.smiths_trough.quench_loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUENCH_SETTLE = register("block.smiths_trough.quench_settle");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIND_SCRAPE = register("block.smiths_grindstone.scrape");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORK_READY = register("ui.smithing.ready");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ImmersiveSmithing.id(name)));
    }

    private ModSounds() {}
}
