package com.otectus.immersivesmithing.work;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * How a station's work view is framed, as authored in {@code assets/immersive_smithing/work_views/<station>.json}: the camera
 * shot and its close-ups ("glances", the anvil's {@code fitting}), how long the camera's flights take, how far the stations
 * beside it are looked for, and the zone where the item the station's renderer draws (the finished piece, the pinned drawing)
 * shows its tooltip. Points are in the station's own pixels, 0 to 16 across the block, with the model facing north (its
 * front at z = 0), as {@link StationLayout} turns them. The player's work-view options are laid over it here (the favoured
 * side mirrors the shots across the block's middle; the transition speed scales the flights; 0, or reduced motion, cuts),
 * with no client classes, so the GameTests check every scene and every option.
 *
 * <pre>{@code
 * {
 *   "camera": {"position": [11.52, 33.83, -3.01], "target": [8.0, 16.32, 8.8]},
 *   "transition": 0.4,
 *   "glances": {"fitting": {"position": [9.92, 31.15, 2.51], "target": [8.0, 16.32, 10.4], "time": 0.45}},
 *   "neighbors": {"range": 3, "time": 0.45},
 *   "item_zone": {"from": [3.2, 15.04, 4.48], "to": [12.8, 18.88, 14.08]}
 * }
 * }</pre>
 */
public record WorkViewScene(Shot camera, float transition, Map<String, Glance> glances, int neighborRange, float neighborTime,
                            @Nullable Zone itemZone) {
    /** The longest flight in or out, or to a glance, in seconds (a very slow transition speed stops there). */
    public static final float MAX_FLIGHT = 10F;
    /** The longest flight over to a station beside it. */
    public static final float MAX_NEIGHBOR_FLIGHT = 5F;
    /** Stations beside the one worked at are looked for this far at most, in blocks, each way. */
    public static final int MAX_NEIGHBOR_RANGE = 6;
    private static final float DEFAULT_TRANSITION = 0.4F, DEFAULT_GLANCE_TIME = 0.45F, DEFAULT_NEIGHBOR_TIME = 0.45F;
    private static final int DEFAULT_NEIGHBOR_RANGE = 3;

    /** Where the camera stands and what it looks at, in station pixels. */
    public record Shot(Vec3 position, Vec3 target) {
        /** Mirrored across the block's middle (x = 8), for the left side. */
        public Shot mirrored() {
            return new Shot(new Vec3(16 - position.x, position.y, position.z), new Vec3(16 - target.x, target.y, target.z));
        }
    }

    public record Glance(Shot shot, float time) {}

    /** A box in station pixels. */
    public record Zone(Vec3 from, Vec3 to) {
        public boolean contains(Vec3 pixels) {
            return pixels.x > from.x && pixels.x < to.x && pixels.y > from.y && pixels.y < to.y && pixels.z > from.z && pixels.z < to.z;
        }
    }

    /** The player's options that change a view: the transition speed (0 cuts), reduced motion (cuts) and the left side (mirrors). */
    public record Options(double transitionSpeed, boolean reducedMotion, boolean mirror) {
        public static final Options DEFAULT = new Options(1.0, false, false);

        boolean cuts() {
            return reducedMotion || transitionSpeed <= 0;
        }
    }

    /** The camera shot for these options. */
    public Shot shot(Options options) {
        return options.mirror() ? camera.mirrored() : camera;
    }

    /** A glance's shot for these options, or null when the scene has none of that name. */
    @Nullable
    public Shot glance(String id, Options options) {
        Glance glance = glances.get(id);
        if (glance == null) return null;
        return options.mirror() ? glance.shot().mirrored() : glance.shot();
    }

    /** Seconds of the flight in and out at these options; 0 cuts. */
    public float transitionSeconds(Options options) {
        return seconds(transition, options, MAX_FLIGHT);
    }

    /** Seconds of the flight to and from a glance; 0 cuts. */
    public float glanceSeconds(String id, Options options) {
        Glance glance = glances.get(id);
        return seconds(glance == null ? DEFAULT_GLANCE_TIME : glance.time(), options, MAX_FLIGHT);
    }

    /** Seconds of the flight over to a station beside it; 0 cuts. */
    public float neighborSeconds(Options options) {
        return seconds(neighborTime, options, MAX_NEIGHBOR_FLIGHT);
    }

    private static float seconds(float authored, Options options, float max) {
        if (options.cuts()) return 0F;
        return (float) Math.min(max, authored / options.transitionSpeed());
    }

    /** Reads a scene; anything malformed is an {@link IllegalArgumentException} naming the field. Unknown fields are ignored. */
    public static WorkViewScene parse(JsonObject json) {
        JsonObject camera = object(json, "camera");
        Shot shot = shot(camera, "camera");
        float transition = number(json, "transition", DEFAULT_TRANSITION, 0F, MAX_FLIGHT);
        Map<String, Glance> glances = new LinkedHashMap<>();
        if (json.has("glances")) {
            for (Map.Entry<String, JsonElement> entry : object(json, "glances").entrySet()) {
                String id = entry.getKey().toLowerCase(Locale.ROOT);
                if (!entry.getValue().isJsonObject()) throw new IllegalArgumentException("glances." + id + " must be an object");
                JsonObject glance = entry.getValue().getAsJsonObject();
                glances.put(id, new Glance(shot(glance, "glances." + id), number(glance, "time", DEFAULT_GLANCE_TIME, 0F, MAX_FLIGHT)));
            }
        }
        int range = DEFAULT_NEIGHBOR_RANGE;
        float neighborTime = DEFAULT_NEIGHBOR_TIME;
        if (json.has("neighbors")) {
            JsonObject neighbors = object(json, "neighbors");
            range = Math.round(number(neighbors, "range", DEFAULT_NEIGHBOR_RANGE, 0F, MAX_NEIGHBOR_RANGE));
            neighborTime = number(neighbors, "time", DEFAULT_NEIGHBOR_TIME, 0F, MAX_NEIGHBOR_FLIGHT);
        }
        Zone zone = null;
        if (json.has("item_zone")) {
            JsonObject box = object(json, "item_zone");
            Vec3 from = point(box, "from", "item_zone"), to = point(box, "to", "item_zone");
            zone = new Zone(new Vec3(Math.min(from.x, to.x), Math.min(from.y, to.y), Math.min(from.z, to.z)),
                    new Vec3(Math.max(from.x, to.x), Math.max(from.y, to.y), Math.max(from.z, to.z)));
        }
        return new WorkViewScene(shot, transition, Map.copyOf(glances), range, neighborTime, zone);
    }

    private static Shot shot(JsonObject object, String where) {
        Vec3 position = point(object, "position", where), target = point(object, "target", where);
        if (position.distanceToSqr(target) < 1e-6) throw new IllegalArgumentException(where + ": the camera stands on its target");
        return new Shot(position, target);
    }

    private static JsonObject object(JsonObject parent, String key) {
        if (!parent.has(key) || !parent.get(key).isJsonObject()) throw new IllegalArgumentException(key + " must be an object");
        return parent.getAsJsonObject(key);
    }

    private static Vec3 point(JsonObject object, String key, String where) {
        JsonElement element = object.get(key);
        if (element == null || !element.isJsonArray() || element.getAsJsonArray().size() != 3) {
            throw new IllegalArgumentException(where + "." + key + " must be three numbers");
        }
        JsonArray array = element.getAsJsonArray();
        double[] v = new double[3];
        for (int i = 0; i < 3; i++) {
            if (!array.get(i).isJsonPrimitive() || !array.get(i).getAsJsonPrimitive().isNumber()) {
                throw new IllegalArgumentException(where + "." + key + " must be three numbers");
            }
            v[i] = array.get(i).getAsDouble();
            if (!Double.isFinite(v[i]) || Math.abs(v[i]) > 16 * 8) throw new IllegalArgumentException(where + "." + key + " is out of range");
        }
        return new Vec3(v[0], v[1], v[2]);
    }

    private static float number(JsonObject object, String key, float fallback, float min, float max) {
        if (!object.has(key)) return fallback;
        JsonElement element = object.get(key);
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException(key + " must be a number");
        float value = element.getAsFloat();
        if (!Float.isFinite(value) || value < min || value > max) throw new IllegalArgumentException(key + " must be between " + min + " and " + max);
        return value;
    }
}
