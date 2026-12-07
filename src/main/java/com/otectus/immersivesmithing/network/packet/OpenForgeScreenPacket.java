package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Opens the forge's pattern book: every recipe of the forge's metal, each flagged with what keeps it from being made now
 * (shown dimmed with that reason), complete ingredient alternatives, the plan already pinned, and cast outputs. Molten units
 * are the free ones (a committed job's reservation excluded). Protocol 6.
 */
public record OpenForgeScreenPacket(int sessionId, BlockPos pos, Component familyName, int moltenUnits,
                                    @Nullable ResourceLocation plan, List<Entry> entries, List<CastOption> castOptions)
        implements CustomPacketPayload {

    public static final int AFFORDABLE = 1;
    public static final int HAS_COMPONENTS = 2;
    public static final int ALLOWED = 4;

    public static final Type<OpenForgeScreenPacket> TYPE = new Type<>(ImmersiveSmithing.id("open_forge_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenForgeScreenPacket> STREAM_CODEC =
            StreamCodec.ofMember(OpenForgeScreenPacket::encode, OpenForgeScreenPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** One offered recipe. Choosable when every flag is set; otherwise {@code reason} says why not. */
    public record Entry(ResourceLocation recipeId, ItemStack result, int metalUnits, List<ItemStack> auxiliary, int flags,
                        int shortfall, Component reason, List<List<ItemStack>> alternatives, boolean upgrade) {
        public Entry(ResourceLocation recipeId, ItemStack result, int metalUnits, List<ItemStack> auxiliary, int flags,
                     int shortfall, Component reason) {
            this(recipeId, result, metalUnits, auxiliary, flags, shortfall, reason, auxiliary.stream().map(List::of).toList(), false);
        }

        public ItemStack displayAuxiliary(int index, long second) {
            List<ItemStack> choices = index < alternatives.size() ? alternatives.get(index) : List.of();
            return choices.isEmpty() ? auxiliary.get(index) : choices.get(Math.floorMod(second, choices.size()));
        }

        public Component componentNames(int index) {
            var name = Component.empty();
            List<ItemStack> choices = index < alternatives.size() ? alternatives.get(index) : List.of(auxiliary.get(index));
            for (ItemStack choice : choices) {
                if (!name.getString().isEmpty()) name.append(" / ");
                name.append(choice.getHoverName());
            }
            return name;
        }

        public boolean selectable() {
            return flags == (AFFORDABLE | HAS_COMPONENTS | ALLOWED);
        }

        public boolean affordable() {
            return (flags & AFFORDABLE) != 0;
        }
    }

    /** A cast output: the item, the units one costs, and how many the smith can cast right now (metal and inventory room). */
    public record CastOption(ItemStack item, int unitsEach, int max) {}

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(sessionId);
        buf.writeBlockPos(pos);
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, familyName);
        buf.writeVarInt(moltenUnits);
        buf.writeBoolean(plan != null);
        if (plan != null) buf.writeResourceLocation(plan);
        writeEntries(buf, entries);
        writeCastOptions(buf, castOptions);
    }

    public static OpenForgeScreenPacket decode(RegistryFriendlyByteBuf buf) {
        int id = buf.readVarInt();
        BlockPos pos = buf.readBlockPos();
        Component name = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
        int molten = buf.readVarInt();
        ResourceLocation plan = buf.readBoolean() ? buf.readResourceLocation() : null;
        List<Entry> entries = readEntries(buf);
        List<CastOption> casts = readCastOptions(buf);
        return new OpenForgeScreenPacket(id, pos, name, molten, plan, entries, casts);
    }

    static void writeEntries(RegistryFriendlyByteBuf buf, List<Entry> entries) {
        buf.writeVarInt(entries.size());
        for (Entry e : entries) {
            buf.writeResourceLocation(e.recipeId());
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, e.result());
            buf.writeVarInt(e.metalUnits());
            buf.writeVarInt(e.auxiliary().size());
            for (ItemStack aux : e.auxiliary()) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, aux);
            }
            buf.writeByte(e.flags());
            buf.writeVarInt(e.shortfall());
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, e.reason());
            buf.writeVarInt(e.alternatives().size());
            for (List<ItemStack> choices : e.alternatives()) {
                buf.writeVarInt(choices.size());
                for (ItemStack choice : choices) {
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, choice);
                }
            }
            buf.writeBoolean(e.upgrade());
        }
    }

    static List<Entry> readEntries(RegistryFriendlyByteBuf buf) {
        int count = buf.readVarInt();
        List<Entry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            ResourceLocation recipeId = buf.readResourceLocation();
            ItemStack result = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
            int metalUnits = buf.readVarInt();
            int auxCount = buf.readVarInt();
            List<ItemStack> aux = new ArrayList<>(auxCount);
            for (int j = 0; j < auxCount; j++) {
                aux.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
            }
            int flags = buf.readByte();
            int shortfall = buf.readVarInt();
            Component reason = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
            int altCount = buf.readVarInt();
            List<List<ItemStack>> alternatives = new ArrayList<>(altCount);
            for (int j = 0; j < altCount; j++) {
                int choiceCount = buf.readVarInt();
                List<ItemStack> choices = new ArrayList<>(choiceCount);
                for (int k = 0; k < choiceCount; k++) {
                    choices.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
                }
                alternatives.add(List.copyOf(choices));
            }
            boolean upgrade = buf.readBoolean();
            entries.add(new Entry(recipeId, result, metalUnits, List.copyOf(aux), flags, shortfall, reason, List.copyOf(alternatives), upgrade));
        }
        return List.copyOf(entries);
    }

    static void writeCastOptions(RegistryFriendlyByteBuf buf, List<CastOption> options) {
        buf.writeVarInt(options.size());
        for (CastOption o : options) {
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, o.item());
            buf.writeVarInt(o.unitsEach());
            buf.writeVarInt(o.max());
        }
    }

    static List<CastOption> readCastOptions(RegistryFriendlyByteBuf buf) {
        int count = buf.readVarInt();
        List<CastOption> options = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            options.add(new CastOption(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readVarInt()));
        }
        return List.copyOf(options);
    }
}
