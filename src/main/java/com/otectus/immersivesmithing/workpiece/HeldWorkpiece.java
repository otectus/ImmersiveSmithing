package com.otectus.immersivesmithing.workpiece;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.otectus.immersivesmithing.work.ProcessState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Immutable Data Component value storing a carried workpiece (either decoded {@link WorkpieceData} or an unreadable
 * raw NBT payload kept untouched). Preserves unreadable target and socket items from uninstalled optional mods and
 * automatically recovers when those item IDs become available again.
 */
public final class HeldWorkpiece {
    private record RawDecoded(ItemStack target, List<ProcessState.Socket> sockets, CompoundTag meta) {}

    private static final Codec<HeldWorkpiece> DECODED_CODEC = RecordCodecBuilder.<RawDecoded>create(inst -> inst.group(
            ItemStack.OPTIONAL_CODEC.fieldOf("target").forGetter(RawDecoded::target),
            ProcessState.Socket.CODEC.listOf().fieldOf("sockets").forGetter(RawDecoded::sockets),
            CompoundTag.CODEC.fieldOf("meta").forGetter(RawDecoded::meta)
    ).apply(inst, RawDecoded::new)).flatXmap(
            raw -> {
                WorkpieceData decoded = WorkpieceCodec.loadMeta(raw.meta(), raw.target(), raw.sockets());
                return decoded != null
                        ? DataResult.success(new HeldWorkpiece(decoded, null))
                        : DataResult.error(() -> "HeldWorkpiece metadata or target could not decode");
            },
            hw -> hw.data != null
                    ? DataResult.success(new RawDecoded(hw.data.target(), hw.data.process().sockets, WorkpieceCodec.saveMeta(hw.data)))
                    : DataResult.error(() -> "Not a decoded HeldWorkpiece")
    );

    private static final Codec<HeldWorkpiece> RAW_CODEC = CompoundTag.CODEC.fieldOf("unreadable_raw")
            .xmap(raw -> new HeldWorkpiece(null, raw.copy()), hw -> hw.raw == null ? new CompoundTag() : hw.raw.copy())
            .codec();

    public static final Codec<HeldWorkpiece> CODEC = new Codec<>() {
        @Override
        public <T> DataResult<Pair<HeldWorkpiece, T>> decode(DynamicOps<T> ops, T input) {
            DataResult<Pair<HeldWorkpiece, T>> direct = DECODED_CODEC.decode(ops, input);
            if (direct.result().isPresent() && direct.result().get().getFirst().isDecoded()) {
                return direct;
            }
            DataResult<Pair<CompoundTag, T>> rawResult = CompoundTag.CODEC.decode(ops, input);
            if (rawResult.result().isEmpty()) {
                return direct;
            }
            Pair<CompoundTag, T> pair = rawResult.result().get();
            CompoundTag normalized = normalizeRawTag(pair.getFirst());
            WorkpieceData recovered = tryRecover(normalized, ops);
            if (recovered != null) {
                return DataResult.success(Pair.of(HeldWorkpiece.of(recovered), pair.getSecond()));
            }
            return DataResult.success(Pair.of(HeldWorkpiece.ofRaw(normalized), pair.getSecond()));
        }

        @Override
        public <T> DataResult<T> encode(HeldWorkpiece value, DynamicOps<T> ops, T prefix) {
            if (value.data != null) {
                return DECODED_CODEC.encode(value, ops, prefix);
            }
            return RAW_CODEC.encode(value, ops, prefix);
        }
    };

    private static CompoundTag normalizeRawTag(CompoundTag tag) {
        if (tag.contains("unreadable_raw", Tag.TAG_COMPOUND)) {
            return tag.getCompound("unreadable_raw").copy();
        }
        if (tag.contains("meta", Tag.TAG_COMPOUND)) {
            CompoundTag full = tag.getCompound("meta").copy();
            if (tag.contains("target", Tag.TAG_COMPOUND)) {
                full.put("TargetStack", tag.getCompound("target").copy());
            }
            if (tag.contains("sockets", Tag.TAG_LIST)) {
                CompoundTag process = full.contains("Process", Tag.TAG_COMPOUND)
                        ? full.getCompound("Process").copy()
                        : new CompoundTag();
                ListTag rawSockets = tag.getList("sockets", Tag.TAG_COMPOUND);
                ListTag procSockets = new ListTag();
                for (int i = 0; i < rawSockets.size(); i++) {
                    CompoundTag s = rawSockets.getCompound(i);
                    CompoundTag ps = new CompoundTag();
                    ps.putString("Name", s.getString("name"));
                    ps.putBoolean("Attached", s.getBoolean("attached"));
                    ps.put("Stacks", s.getList("stacks", Tag.TAG_COMPOUND).copy());
                    procSockets.add(ps);
                }
                process.put("Sockets", procSockets);
                full.put("Process", process);
            }
            return full;
        }
        return tag.copy();
    }

    @Nullable
    private static <T> WorkpieceData tryRecover(CompoundTag full, DynamicOps<T> ops) {
        try {
            int version = full.contains("Version", Tag.TAG_INT) ? full.getInt("Version") : 1;
            if (version > WorkpieceCodec.VERSION) return null;
            if (!full.contains("TargetStack", Tag.TAG_COMPOUND)) return null;
            ItemStack target = parseItemWithOps(ops, full.getCompound("TargetStack"));
            if (target == null || target.isEmpty()) return null;
            if (version <= 2) {
                return WorkpieceCodec.migrateLegacy(full, target);
            }
            CompoundTag procTag = full.getCompound("Process");
            ListTag socketList = procTag.getList("Sockets", Tag.TAG_COMPOUND);
            List<ProcessState.Socket> sockets = new ArrayList<>();
            for (int i = 0; i < Math.min(socketList.size(), ProcessState.MAX_SOCKETS); i++) {
                CompoundTag c = socketList.getCompound(i);
                ListTag stacks = c.getList("Stacks", Tag.TAG_COMPOUND);
                List<ItemStack> items = new ArrayList<>();
                for (int j = 0; j < Math.min(stacks.size(), ProcessState.MAX_STACKS_PER_SOCKET); j++) {
                    ItemStack st = parseItemWithOps(ops, stacks.getCompound(j));
                    if (st == null || st.isEmpty()) return null;
                    items.add(st);
                }
                sockets.add(new ProcessState.Socket(c.getString("Name"), List.copyOf(items), c.getBoolean("Attached")));
            }
            return WorkpieceCodec.loadMeta(full, target, sockets);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Nullable
    private static <T> ItemStack parseItemWithOps(DynamicOps<T> ops, CompoundTag rawStack) {
        if (rawStack.isEmpty()) return null;
        CompoundTag normalized = rawStack;
        if (!rawStack.contains("count") && rawStack.contains("Count", Tag.TAG_ANY_NUMERIC)) {
            normalized = rawStack.copy();
            normalized.putInt("count", Math.max(1, normalized.getInt("Count")));
            normalized.remove("Count");
        }
        T converted = NbtOps.INSTANCE.convertTo(ops, normalized);
        return ItemStack.OPTIONAL_CODEC.parse(ops, converted).result().filter(s -> !s.isEmpty()).orElse(null);
    }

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
