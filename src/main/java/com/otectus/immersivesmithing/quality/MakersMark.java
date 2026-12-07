package com.otectus.immersivesmithing.quality;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.otectus.immersivesmithing.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The smith's mark on a finished piece: who forged it (stamped at the quench, never editable) and whether they
 * signed it with a title and an inscription. The mark lives in {@link ModDataComponents#MAKERS_MARK}; the title and
 * inscription themselves are written as vanilla {@link DataComponents#CUSTOM_NAME} and {@link DataComponents#LORE}
 * so every tooltip mod shows them.
 */
public record MakersMark(String smithName, UUID smithId, boolean signed) {
    public static final String SMITH_NAME = "SmithName";
    public static final String SMITH_UUID = "SmithUUID";
    public static final String SIGNED = "Signed";

    public static final Codec<MakersMark> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.STRING.fieldOf("smith_name").forGetter(MakersMark::smithName),
            UUIDUtil.CODEC.fieldOf("smith_id").forGetter(MakersMark::smithId),
            Codec.BOOL.optionalFieldOf("signed", false).forGetter(MakersMark::signed)
    ).apply(inst, MakersMark::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, MakersMark> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, MakersMark::smithName,
            UUIDUtil.STREAM_CODEC, MakersMark::smithId,
            ByteBufCodecs.BOOL, MakersMark::signed,
            MakersMark::new
    );

    public static Optional<MakersMark> get(ItemStack stack) {
        return Optional.ofNullable(stack.get(ModDataComponents.MAKERS_MARK.get()));
    }

    /** Records who forged the piece. Called once, at the quench. */
    public static void stamp(ItemStack stack, Player smith) {
        stack.set(ModDataComponents.MAKERS_MARK.get(), new MakersMark(smith.getGameProfile().getName(), smith.getUUID(), false));
    }

    /** Whether this player forged the piece and may sign or re-sign it. Faulty work is never signed. */
    public static boolean canSign(ItemStack stack, Player player, boolean allowRename) {
        Optional<MakersMark> mark = get(stack);
        Optional<QualityData> quality = QualityData.get(stack);
        if (mark.isEmpty() || quality.isEmpty() || quality.get().faulty()) return false;
        if (!mark.get().smithId().equals(player.getUUID())) return false;
        return allowRename || !mark.get().signed();
    }

    /**
     * Writes the title and inscription. An empty title restores the item's own name; an empty inscription clears
     * the lore. The strings must already be sanitised (see {@link #sanitise}).
     */
    public static void sign(ItemStack stack, String title, List<String> inscription) {
        SmithingQuality quality = QualityData.get(stack).map(QualityData::quality).orElse(SmithingQuality.STANDARD);
        if (title.isEmpty()) {
            stack.remove(DataComponents.CUSTOM_NAME);
        } else {
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(title).withStyle(s -> s.withItalic(false).withColor(quality.color())));
        }
        if (inscription.isEmpty()) {
            stack.remove(DataComponents.LORE);
        } else {
            List<Component> lines = new ArrayList<>(inscription.size());
            for (String line : inscription) {
                lines.add(Component.literal(line).withStyle(s -> s.withItalic(true).withColor(ChatFormatting.GRAY)));
            }
            stack.set(DataComponents.LORE, new ItemLore(lines));
        }
        get(stack).ifPresent(m -> stack.set(ModDataComponents.MAKERS_MARK.get(), new MakersMark(m.smithName(), m.smithId(), true)));
    }

    /** Copies the mark and, when signed, the title and inscription from one stack to another (upgrades, dyeing). */
    public static void copy(ItemStack from, ItemStack to) {
        Optional<MakersMark> mark = get(from);
        if (mark.isEmpty()) return;
        to.set(ModDataComponents.MAKERS_MARK.get(), mark.get());
        if (!mark.get().signed()) return;
        if (from.has(DataComponents.CUSTOM_NAME)) {
            to.set(DataComponents.CUSTOM_NAME, from.get(DataComponents.CUSTOM_NAME));
        }
        ItemLore lore = from.get(DataComponents.LORE);
        if (lore != null && !lore.lines().isEmpty()) {
            to.set(DataComponents.LORE, lore);
        }
    }

    /** The current title (empty when the item shows its own name) and inscription lines, for editing. */
    public static String title(ItemStack stack) {
        return stack.has(DataComponents.CUSTOM_NAME) ? stack.getHoverName().getString() : "";
    }

    public static List<String> inscription(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null) return List.of();
        List<String> lines = new ArrayList<>(lore.lines().size());
        for (Component c : lore.lines()) {
            lines.add(c.getString());
        }
        return lines;
    }

    /** Strips formatting codes and control characters, collapses whitespace and caps the length. */
    public static String sanitise(String text, int maxLength) {
        if (text == null) return "";
        StringBuilder sb = new StringBuilder();
        boolean space = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' || Character.isISOControl(c)) continue;
            if (Character.isWhitespace(c)) {
                space = true;
                continue;
            }
            if (space && !sb.isEmpty()) sb.append(' ');
            space = false;
            sb.append(c);
            if (sb.length() >= maxLength) break;
        }
        return sb.toString();
    }
}
