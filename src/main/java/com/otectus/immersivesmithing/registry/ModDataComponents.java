package com.otectus.immersivesmithing.registry;

import com.mojang.serialization.Codec;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.material.RecyclingData;
import com.otectus.immersivesmithing.quality.MakersMark;
import com.otectus.immersivesmithing.quality.QualityData;
import com.otectus.immersivesmithing.workpiece.HeldWorkpiece;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ImmersiveSmithing.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<QualityData>> QUALITY =
            DATA_COMPONENTS.registerComponentType("quality", builder -> builder
                    .persistent(QualityData.CODEC)
                    .networkSynchronized(QualityData.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Double>> DURABILITY_CARRY =
            DATA_COMPONENTS.registerComponentType("durability_carry", builder -> builder
                    .persistent(Codec.DOUBLE)
                    .networkSynchronized(ByteBufCodecs.DOUBLE));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MakersMark>> MAKERS_MARK =
            DATA_COMPONENTS.registerComponentType("makers_mark", builder -> builder
                    .persistent(MakersMark.CODEC)
                    .networkSynchronized(MakersMark.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RecyclingData.Entry>> RECYCLING =
            DATA_COMPONENTS.registerComponentType("recycling", builder -> builder
                    .persistent(RecyclingData.Entry.CODEC)
                    .networkSynchronized(RecyclingData.Entry.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<HeldWorkpiece>> HELD_WORKPIECE =
            DATA_COMPONENTS.registerComponentType("held_workpiece", builder -> builder
                    .persistent(HeldWorkpiece.CODEC)
                    .networkSynchronized(HeldWorkpiece.STREAM_CODEC));

    private ModDataComponents() {}
}
