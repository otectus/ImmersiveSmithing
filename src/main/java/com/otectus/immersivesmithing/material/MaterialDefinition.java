package com.otectus.immersivesmithing.material;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.JsonOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A material family as written in a datapack, before tags are resolved. With {@code sources_only} a file only adds
 * sources to a family another file defines (an add-on's plates for steel); its other fields are ignored. {@code casting}
 * is null when the file does not mention it.
 */
public record MaterialDefinition(
        ResourceLocation family,
        @Nullable Component displayName,
        List<SourceDefinition> sources,
        float meltMultiplier,
        boolean requiresIgnition,
        @Nullable TagKey<Item> requiredFuelTag,
        int tint,
        UpgradePolicy upgradePolicy,
        boolean sourcesOnly,
        @Nullable Casting casting) {

    public MaterialDefinition(ResourceLocation family, @Nullable Component displayName, List<SourceDefinition> sources, float meltMultiplier,
                              boolean requiresIgnition, @Nullable TagKey<Item> requiredFuelTag, int tint, UpgradePolicy upgradePolicy) {
        this(family, displayName, sources, meltMultiplier, requiresIgnition, requiredFuelTag, tint, upgradePolicy, false, null);
    }

    public MaterialDefinition(ResourceLocation family, @Nullable Component displayName, List<SourceDefinition> sources, float meltMultiplier,
                              boolean requiresIgnition, @Nullable TagKey<Item> requiredFuelTag, int tint, UpgradePolicy upgradePolicy,
                              boolean sourcesOnly) {
        this(family, displayName, sources, meltMultiplier, requiresIgnition, requiredFuelTag, tint, upgradePolicy, sourcesOnly, null);
    }

    /**
     * The file's {@code "casting"} entry: {@code false} switches casting off for the family; an object may name the
     * {@code ingot} and {@code nugget} to cast, which must be sources of the family worth 9 and 1 units.
     */
    public record Casting(boolean enabled, @Nullable ResourceLocation ingot, @Nullable ResourceLocation nugget) {}

    public record SourceDefinition(@Nullable TagKey<Item> tag, @Nullable ResourceLocation item, int units) {
        public String describe() {
            return tag != null ? "#" + tag.location() : String.valueOf(item);
        }
    }

    public static MaterialDefinition fromJson(JsonObject json) {
        ResourceLocation family = ResourceLocation.parse(GsonHelper.getAsString(json, "family"));
        Component name = null;
        if (json.has("display_name")) {
            JsonElement el = json.get("display_name");
            if (el.isJsonPrimitive()) {
                String s = el.getAsString();
                name = Component.translatableWithFallback(s, s);
            } else {
                name = ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, el).getOrThrow(JsonParseException::new);
            }
        }
        List<SourceDefinition> sources = new ArrayList<>();
        JsonArray arr = GsonHelper.getAsJsonArray(json, "sources");
        for (JsonElement e : arr) {
            JsonObject o = GsonHelper.convertToJsonObject(e, "source");
            int units = GsonHelper.getAsInt(o, "units");
            if (units <= 0) throw new JsonParseException("Source units must be positive");
            if (o.has("tag")) {
                sources.add(new SourceDefinition(ItemTags.create(ResourceLocation.parse(GsonHelper.getAsString(o, "tag"))), null, units));
            } else if (o.has("item")) {
                sources.add(new SourceDefinition(null, ResourceLocation.parse(GsonHelper.getAsString(o, "item")), units));
            } else {
                throw new JsonParseException("Source needs a 'tag' or an 'item'");
            }
        }
        float melt = GsonHelper.getAsFloat(json, "melt_time_multiplier", 1.0F);
        if (melt <= 0) throw new JsonParseException("melt_time_multiplier must be positive");
        boolean ignition = GsonHelper.getAsBoolean(json, "requires_ignition", true);
        TagKey<Item> fuelTag = json.has("required_fuel_tag")
                ? ItemTags.create(ResourceLocation.parse(GsonHelper.getAsString(json, "required_fuel_tag"))) : null;
        int tint = MaterialFamily.DEFAULT_TINT;
        if (json.has("tint")) {
            JsonElement t = json.get("tint");
            if (t.isJsonPrimitive() && t.getAsJsonPrimitive().isString()) {
                String s = t.getAsString().replace("#", "");
                tint = Integer.parseInt(s, 16);
            } else {
                tint = t.getAsInt();
            }
        }
        UpgradePolicy policy = json.has("upgrade_policy")
                ? UpgradePolicy.byId(GsonHelper.getAsString(json, "upgrade_policy")) : UpgradePolicy.SHAPE;
        return new MaterialDefinition(family, name, List.copyOf(sources), melt, ignition, fuelTag, tint & 0xFFFFFF, policy,
                GsonHelper.getAsBoolean(json, "sources_only", false), casting(json));
    }

    @Nullable
    private static Casting casting(JsonObject json) {
        if (!json.has("casting")) return null;
        JsonElement el = json.get("casting");
        if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isBoolean()) return new Casting(el.getAsBoolean(), null, null);
        JsonObject o = GsonHelper.convertToJsonObject(el, "casting");
        ResourceLocation ingot = o.has("ingot") ? ResourceLocation.parse(GsonHelper.getAsString(o, "ingot")) : null;
        ResourceLocation nugget = o.has("nugget") ? ResourceLocation.parse(GsonHelper.getAsString(o, "nugget")) : null;
        return new Casting(GsonHelper.getAsBoolean(o, "enabled", true), ingot, nugget);
    }

    /**
     * Combines two definitions of the same family: sources are merged, scalar fields come from {@code later} unless it
     * only adds sources. The result stays sources-only until a full definition joins it.
     */
    public MaterialDefinition merge(MaterialDefinition later) {
        List<SourceDefinition> merged = new ArrayList<>(sources);
        merged.addAll(later.sources);
        MaterialDefinition fields = later.sourcesOnly ? this : later;
        // Like the display name, a casting entry is kept until a later file sets one of its own.
        return new MaterialDefinition(family, fields.displayName != null ? fields.displayName : displayName, List.copyOf(merged),
                fields.meltMultiplier, fields.requiresIgnition, fields.requiredFuelTag, fields.tint, fields.upgradePolicy,
                sourcesOnly && later.sourcesOnly, fields.casting != null ? fields.casting : casting);
    }
}
