package com.otectus.immersivesmithing.client.guide;

import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.item.SmithingTier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;
import vazkii.patchouli.api.IComponentRenderContext;
import vazkii.patchouli.api.IVariable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;

/**
 * Live facts for one topic, from the server's synchronised settings: the numbers a pack can change, kept out of the
 * translated prose so a page never states a default the server does not use. Topics: {@code forge}, {@code trough},
 * {@code tools}, {@code work}, {@code automation}, {@code signing}, {@code casting}, {@code integrations}. Page JSON:
 * {@code "topic": "trough"}.
 */
public class LiveFacts extends GuideCard {
    String topic;

    @Override
    protected void resolve(UnaryOperator<IVariable> lookup) {
        topic = variable(lookup, topic);
    }

    @Override
    protected void draw(GuiGraphics graphics, IComponentRenderContext context, float partialTick, int mouseX, int mouseY) {
        int top = provenance(this, graphics, context, false, y) + 2;
        int color = context.getTextColor();
        for (Component line : facts(topic == null ? "" : topic)) {
            top = text(graphics, context, Component.literal("• ").append(line), x, top, GuideCard.PAGE_WIDTH, color) + 1;
        }
    }

    static List<Component> facts(String topic) {
        List<Component> out = new ArrayList<>();
        switch (topic) {
            case "forge" -> {
                out.add(fact("forge.capacity", ServerConfig.get(ServerConfig.FORGE_CAPACITY_UNITS) / 9));
                out.add(fact("forge.lava", ServerConfig.get(ServerConfig.MAX_LAVA_BUCKETS)));
                out.add(fact(ServerConfig.get(ServerConfig.ACCEPT_ANY_FURNACE_FUEL) ? "forge.any_fuel" : "forge.tag_fuel"));
                out.add(fact("forge.reach", String.format(Locale.ROOT, "%.1f", ServerConfig.get(ServerConfig.MAX_STATION_DISTANCE))));
            }
            case "trough" -> {
                out.add(fact("trough.quenches", ServerConfig.get(ServerConfig.TROUGH_QUENCHES_PER_BUCKET)));
                out.add(fact("trough.capacity", ServerConfig.get(ServerConfig.TROUGH_CAPACITY_BUCKETS)));
                out.add(fact("trough.time", Math.round(ServerConfig.get(ServerConfig.TROUGH_QUENCH_TIME_MULTIPLIER) * 100)));
            }
            case "tools" -> {
                for (SmithingTier tier : SmithingTier.values()) {
                    int recovery = switch (tier) {
                        case STONE -> ServerConfig.get(ServerConfig.STONE_BLOW_RECOVERY_TICKS);
                        case IRON -> ServerConfig.get(ServerConfig.IRON_BLOW_RECOVERY_TICKS);
                        case DIAMOND -> ServerConfig.get(ServerConfig.DIAMOND_BLOW_RECOVERY_TICKS);
                        case NETHERITE -> ServerConfig.get(ServerConfig.NETHERITE_BLOW_RECOVERY_TICKS);
                    };
                    out.add(fact("tools.tier", Component.translatable("tier.immersive_smithing." + tier.getSerializedName()), tier.durability(),
                            String.format(Locale.ROOT, "%.2f", recovery / 20.0)));
                }
            }
            case "work" -> {
                out.add(fact("work.priority", Math.round(ServerConfig.get(ServerConfig.WORK_JOB_PRIORITY_SECONDS) / 60F)));
                out.add(fact("work.idle", ServerConfig.get(ServerConfig.WORK_LEASE_IDLE_SECONDS)));
                out.add(fact(ServerConfig.get(ServerConfig.WORK_OVERHEAT_BURNS) ? "work.burns_on" : "work.burns_off"));
            }
            case "automation" -> {
                if (!ServerConfig.get(ServerConfig.ENABLE_AUTOMATION)) {
                    out.add(fact("automation.off"));
                } else {
                    out.add(fact("automation.metal", String.join(", ", list(ServerConfig.FORGE_METAL_FACES))));
                    out.add(fact("automation.fuel", String.join(", ", list(ServerConfig.FORGE_FUEL_FACES))));
                    out.add(fact(ServerConfig.get(ServerConfig.TROUGH_FLUID_INPUT) ? "automation.water_on" : "automation.water_off"));
                }
            }
            case "signing" -> {
                if (!ServerConfig.get(ServerConfig.ENABLE_SIGNING)) {
                    out.add(fact("signing.off"));
                } else {
                    out.add(fact("signing.limits", ServerConfig.get(ServerConfig.MAX_TITLE_LENGTH), ServerConfig.get(ServerConfig.MAX_INSCRIPTION_LINES),
                            ServerConfig.get(ServerConfig.MAX_INSCRIPTION_LINE_LENGTH)));
                    out.add(fact(ServerConfig.get(ServerConfig.ALLOW_RESIGNING) ? "signing.resign_on" : "signing.resign_off"));
                }
            }
            case "casting" -> {
                out.add(fact(ServerConfig.get(ServerConfig.CASTING_ENABLED) ? "casting.on" : "casting.off"));
                out.add(fact(ServerConfig.get(ServerConfig.CASTING_ALLOW_NUGGETS) ? "casting.nuggets_on" : "casting.nuggets_off"));
            }
            case "integrations" -> {
                out.add(fact("integrations.spartan", onOff(ServerConfig.get(ServerConfig.SPARTAN_WEAPONRY_INTEGRATION))));
                out.add(fact("integrations.epic_fight", onOff(ServerConfig.get(ServerConfig.EPIC_FIGHT_INTEGRATION))));
                out.add(fact("integrations.epic_knights", onOff(ServerConfig.get(ServerConfig.EPIC_KNIGHTS_INTEGRATION))));
                out.add(fact("integrations.simply_swords", onOff(ServerConfig.get(ServerConfig.SIMPLY_SWORDS_INTEGRATION))));
                out.add(fact("integrations.terrafirmacraft", onOff(ServerConfig.get(ServerConfig.TERRAFIRMACRAFT_INTEGRATION))));
            }
            default -> out.add(Component.translatable("book.immersive_smithing.card.unavailable"));
        }
        return out;
    }

    private static Component onOff(boolean on) {
        return Component.translatable(on ? "options.on" : "options.off");
    }

    private static Component fact(String key, Object... args) {
        return Component.translatable("book.immersive_smithing.fact." + key, args);
    }

    private static List<? extends String> list(ForgeConfigSpec.ConfigValue<List<? extends String>> value) {
        return ServerConfig.SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    @Override
    protected String describe() {
        return topic;
    }
}
