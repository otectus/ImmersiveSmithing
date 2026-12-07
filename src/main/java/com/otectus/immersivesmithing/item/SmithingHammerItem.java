package com.otectus.immersivesmithing.item;

import com.otectus.immersivesmithing.config.ServerConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Locale;

/** Required to shape a workpiece on the Smith's Anvil. */
public class SmithingHammerItem extends SmithingToolItem {

    public SmithingHammerItem(SmithingTier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.immersive_smithing.hammer").withStyle(ChatFormatting.GRAY));
        int recovery = switch (tier()) {
            case STONE -> ServerConfig.get(ServerConfig.STONE_BLOW_RECOVERY_TICKS);
            case IRON -> ServerConfig.get(ServerConfig.IRON_BLOW_RECOVERY_TICKS);
            case DIAMOND -> ServerConfig.get(ServerConfig.DIAMOND_BLOW_RECOVERY_TICKS);
            case NETHERITE -> ServerConfig.get(ServerConfig.NETHERITE_BLOW_RECOVERY_TICKS);
        };
        tooltip.add(Component.translatable("tooltip.immersive_smithing.hammer_recovery",
                String.format(Locale.ROOT, "%.2f", recovery / 20.0)).withStyle(ChatFormatting.DARK_GRAY));
    }
}
