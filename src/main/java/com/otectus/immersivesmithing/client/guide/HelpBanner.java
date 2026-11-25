package com.otectus.immersivesmithing.client.guide;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsTroughBlockEntity;
import com.otectus.immersivesmithing.guide.GuideData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import vazkii.patchouli.api.PatchouliAPI;

import java.util.List;

/**
 * Reading does not stop the world: after help from a station, a line across the top of the Smithing Guide says what keeps
 * going there while the page is open (the forge's fire and the billet's heat, a piece cooling on the anvil, a piece left in
 * the water). Worked out from the station each frame, so it disappears when nothing is left there; gone once the player
 * is back in the world. Drawn over the book through Forge's screen event, the book's own screen untouched.
 */
@Mod.EventBusSubscriber(modid = ImmersiveSmithing.MOD_ID, value = Dist.CLIENT)
public final class HelpBanner {
    @Nullable
    private static BlockPos station;
    private static boolean seenBook;

    static void show(BlockPos pos) {
        station = pos.immutable();
        seenBook = false;
    }

    static void clear() {
        station = null;
        seenBook = false;
    }

    /** Client tick: back in the world after reading, the banner has done its work. */
    static void tick() {
        if (station == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) seenBook = true;
        else if (seenBook) clear();
    }

    /** What keeps going at the station now, or null when nothing does. */
    @Nullable
    public static Component message(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof SmithsForgeBlockEntity forge && (forge.job() != null || forge.restOccupied()) && forge.fireOn()) {
            return Component.translatable("help.immersive_smithing.while_reading.forge");
        }
        if (be instanceof SmithsAnvilBlockEntity anvil && anvil.workpiece() != null && !anvil.workpiece().stage().quenched()) {
            return Component.translatable("help.immersive_smithing.while_reading.anvil");
        }
        if (be instanceof SmithsTroughBlockEntity trough && trough.occupied()) {
            return Component.translatable("help.immersive_smithing.while_reading.trough");
        }
        return null;
    }

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        BlockPos pos = station;
        Minecraft mc = Minecraft.getInstance();
        if (pos == null || mc.level == null || !GuideData.BOOK.equals(PatchouliAPI.get().getOpenBookGui())) return;
        Component text = message(mc.level, pos);
        if (text == null) return;
        GuiGraphics g = event.getGuiGraphics();
        Font font = mc.font;
        int width = event.getScreen().width;
        List<FormattedCharSequence> lines = font.split(text, Math.max(120, Math.min(width - 24, 360)));
        int lineWidth = 0;
        for (FormattedCharSequence line : lines) lineWidth = Math.max(lineWidth, font.width(line));
        int top = 4;
        int left = (width - lineWidth) / 2;
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(left - 5, top - 3, left + lineWidth + 5, top + lines.size() * 10 + 1, 0xC0101010);
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), (width - font.width(lines.get(i))) / 2, top + i * 10, 0xFFFFD890, false);
        }
        g.pose().popPose();
    }

    private HelpBanner() {}
}
