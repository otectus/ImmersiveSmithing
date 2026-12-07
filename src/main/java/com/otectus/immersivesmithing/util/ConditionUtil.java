package com.otectus.immersivesmithing.util;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.JsonOps;
import net.neoforged.neoforge.common.conditions.ICondition;

import java.util.List;

/** Evaluates datapack resource conditions (NeoForge {@code neoforge:conditions} and legacy {@code conditions}). */
public final class ConditionUtil {
    private ConditionUtil() {}

    public static boolean shouldLoad(JsonObject json, ICondition.IContext context) {
        String key = json.has("neoforge:conditions") ? "neoforge:conditions"
                : json.has("conditions") ? "conditions"
                : null;
        if (key == null) return true;
        JsonElement raw = json.get(key);
        if (raw == null || raw.isJsonNull()) return true;
        List<ICondition> conditions = ICondition.LIST_CODEC.parse(JsonOps.INSTANCE, raw)
                .getOrThrow(JsonParseException::new);
        for (ICondition condition : conditions) {
            if (!condition.test(context)) return false;
        }
        return true;
    }
}
