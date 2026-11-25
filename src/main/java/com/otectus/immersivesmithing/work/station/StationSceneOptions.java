package com.otectus.immersivesmithing.work.station;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/**
 * Lays a player's work-view options over an authored station scene (Diegesis scene JSON), before Diegesis parses it: the
 * field of view, the speed of every camera flight (in and out, over to a neighbouring station, a glance; 0 cuts, and blocks in
 * the camera's way then go at once instead of fading), reduced motion (cuts and no HUD slide) and the preferred side (LEFT
 * mirrors the shots across the block's middle). Pure JSON work with no client classes, so the GameTests check every
 * combination against the library's codec.
 */
public final class StationSceneOptions {
    /** The flight time used where the player asked for cuts: Diegesis's shortest flight in and out, and to a glance. */
    public static final float CUT = 0.01F;
    /** The shortest flight over to a neighbouring station Diegesis accepts. */
    public static final float NEIGHBOR_CUT = 0.05F;
    /** The longest flights Diegesis accepts (a very slow transition speed stops there). */
    private static final float MAX_FLIGHT = 10F, MAX_NEIGHBOR_FLIGHT = 5F;
    private static final float DEFAULT_TRANSITION = 0.4F;
    private static final float DEFAULT_GLANCE_TIME = 0.45F;
    private static final float DEFAULT_NEIGHBOR_TIME = 0.45F;

    /** The options that change a scene: field of view (degrees), transition speed (0 cuts), reduced motion, mirrored. */
    public record Options(int fov, double transitionSpeed, boolean reducedMotion, boolean mirror) {}

    /** Changes {@code json} in place and returns it. */
    public static JsonObject apply(JsonObject json, Options options) {
        boolean cut = options.reducedMotion() || options.transitionSpeed() <= 0;
        JsonObject camera = object(json, "camera");
        camera.addProperty("fov", options.fov());
        camera.addProperty("transition", time(camera, "transition", DEFAULT_TRANSITION, cut, options.transitionSpeed(), CUT, MAX_FLIGHT));
        if (options.mirror()) {
            mirror(camera, "position");
            mirror(camera, "target");
        }
        if (camera.has("glances") && camera.get("glances").isJsonArray()) {
            for (JsonElement element : camera.getAsJsonArray("glances")) {
                if (!element.isJsonObject()) continue;
                JsonObject glance = element.getAsJsonObject();
                glance.addProperty("time", time(glance, "time", DEFAULT_GLANCE_TIME, cut, options.transitionSpeed(), CUT, MAX_FLIGHT));
                if (options.mirror()) {
                    mirror(glance, "position");
                    mirror(glance, "target");
                }
            }
        }
        JsonObject neighbors = object(camera, "neighbors");
        neighbors.addProperty("time", time(neighbors, "time", DEFAULT_NEIGHBOR_TIME, cut, options.transitionSpeed(), NEIGHBOR_CUT,
                MAX_NEIGHBOR_FLIGHT));
        if (cut) object(json, "clear_view").addProperty("fade", 0F);
        if (options.reducedMotion()) object(json, "hud").addProperty("slide", false);
        return json;
    }

    /** A flight time at the player's speed, within the range Diegesis accepts for that field. */
    private static float time(JsonObject object, String key, float fallback, boolean cut, double speed, float min, float max) {
        if (cut) return min;
        float authored = object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsFloat() : fallback;
        return Math.max(min, Math.min(max, (float) (authored / speed)));
    }

    private static JsonObject object(JsonObject parent, String key) {
        if (!parent.has(key) || !parent.get(key).isJsonObject()) parent.add(key, new JsonObject());
        return parent.getAsJsonObject(key);
    }

    /** Mirrors a point in scene pixels across the block's middle (x = 8). */
    private static void mirror(JsonObject object, String key) {
        if (!object.has(key) || !object.get(key).isJsonArray()) return;
        JsonArray point = object.getAsJsonArray(key);
        if (point.size() != 3) return;
        point.set(0, new JsonPrimitive(16F - point.get(0).getAsFloat()));
    }

    private StationSceneOptions() {}
}
