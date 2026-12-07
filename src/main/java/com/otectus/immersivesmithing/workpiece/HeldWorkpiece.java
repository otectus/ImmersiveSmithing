package com.otectus.immersivesmithing.workpiece;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.otectus.immersivesmithing.work.ProcessState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Immutable Data Component value storing a carried workpiece (either decoded {@link WorkpieceData} or an unreadable
 * raw NBT payload kept untouched).
 */
public final class HeldWorkpiece {
    private static final Codec<HeldWorkpiece> DECODED_CODEC = RecordCodecBuilder.<HeldWorkpiece>create(inst -> inst.group(
            ItemStack.OPTIONAL_CODEC.fieldOf("target").forGetter(hw -> hw.data.target()),
            ProcessState.Socket.CODEC.listOf().fieldOf("sockets").forGetter(hw -> hw.data.process().sockets),
            CompoundTag.CODEC.fieldOf("meta").forGetter(hw -> WorkpieceCodec.saveMeta(hw.data))
    ).apply(inst, (target, sockets, meta) -> {
        WorkpieceData decoded = WorkpieceCodec.loadMeta(meta, target, sockets);
        if (decoded == null) {
            return new HeldWorkpiece(null, meta.copy());
        }
        return new HeldWorkpiece(decoded, null);
    }));

    private static final Codec<HeldWorkpiece> RAW_CODEC = CompoundTag.CODEC.fieldOf("unreadable_raw")
            .xmap(raw -> new HeldWorkpiece(null, raw.copy()), hw -> hw.raw == null ? new CompoundTag() : hw.raw.copy())
            .codec();

    public static final Codec<HeldWorkpiece> CODEC = Codec.either(DECODED_CODEC, RAW_CODEC).comapFlatMap(
            either -> DataResult.success(either.map(d -> d, r -> r)),
            hw -> hw.data != null ? Either.left(hw) : Either.right(hw)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, HeldWorkpiece> STREAM_CODEC = StreamCodec.of(
            (buf, hw) -> {
                if (hw.data != null) {
                    buf.writeBoolean(true);
                    ByteBufCodecs.TRUSTED_COMPOUND_TAG.encode(buf, WorkpieceCodec.save(hw.data, buf.registryAccess()));
                } else {
                    buf.writeBoolean(false);
                    ByteBufCodecs.TRUSTED_COMPOUND_TAG.encode(buf, hw.raw != null ? hw.raw : new CompoundTag());
                }
            },
            buf -> {
                boolean decoded = buf.readBoolean();
                CompoundTag tag = ByteBufCodecs.TRUSTED_COMPOUND_TAG.decode(buf);
                if (decoded) {
                    var read = WorkpieceCodec.read(tag, buf.registryAccess());
                    if (read.ok()) return new HeldWorkpiece(read.data(), null);
                }
                return new HeldWorkpiece(null, tag);
            }
    );

    @Nullable
    private final WorkpieceData data;
    @Nullable
    private final CompoundTag raw;

    private HeldWorkpiece(@Nullable WorkpieceData data, @Nullable CompoundTag raw) {
        this.data = data == null ? null : data.copy();
        this.raw = raw == null ? null : raw.copy();
    }

    public static HeldWorkpiece of(WorkpieceData data) {
        return new HeldWorkpiece(Objects.requireNonNull(data), null);
    }

    public static HeldWorkpiece ofRaw(CompoundTag raw) {
        return new HeldWorkpiece(null, Objects.requireNonNull(raw));
    }

    @Nullable
    public WorkpieceData data() {
        return data == null ? null : data.copy();
    }

    @Nullable
    public CompoundTag raw() {
        return raw == null ? null : raw.copy();
    }

    public boolean isDecoded() {
        return data != null;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof HeldWorkpiece other)) return false;
        if (this.data != null && other.data != null) {
            return this.data.contentEquals(other.data);
        }
        return this.data == null && other.data == null && Objects.equals(this.raw, other.raw);
    }

    @Override
    public int hashCode() {
        return data != null ? data.contentHashCode() : Objects.hashCode(raw);
    }
}
