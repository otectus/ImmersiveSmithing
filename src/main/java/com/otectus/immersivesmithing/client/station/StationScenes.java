package com.otectus.immersivesmithing.client.station;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.work.station.StationSceneOptions;
import com.otectus.immersivesmithing.work.station.SmithingStations;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.scene.SceneDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

import java.io.Reader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The smithing stations' Diegesis scenes. They are authored in the library's own scene format under
 * {@code assets/immersive_smithing/diegesis/stations/<station>.json} and registered as code scenes once this player's
 * work-view options are laid over them ({@link StationSceneOptions}: field of view, transition speed, reduced motion,
 * side). A resource pack that wants a scene of its own puts a plain
 * Diegesis scene at {@code assets/immersive_smithing/diegesis/scenes/<station>.json}, which Diegesis prefers; it then sets
 * those options itself. The scenes draw nothing of their own: the stations' renderers draw the forge, the piece and the
 * tools, as in World view; a scene's only node is an unseen hover zone for the tooltip of an item they draw.
 */
public final class StationScenes extends SimplePreparableReloadListener<Map<ResourceLocation, JsonObject>> {
    public static final StationScenes INSTANCE = new StationScenes();
    private static final String DIR = "diegesis/stations/";
    private Map<ResourceLocation, JsonObject> authored = Map.of();
    /** The stations whose scene is registered as authored now. */
    private final Set<ResourceLocation> ready = new HashSet<>();

    @Override
    protected Map<ResourceLocation, JsonObject> prepare(ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, JsonObject> out = new HashMap<>();
        for (WorkLeases.Station kind : WorkLeases.Station.values()) {
            var type = SmithingStations.type(kind);
            if (type == null) continue;
            ResourceLocation station = type.id();
            ResourceLocation file = new ResourceLocation(station.getNamespace(), DIR + station.getPath() + ".json");
            manager.getResource(file).ifPresentOrElse(resource -> {
                try (Reader reader = resource.openAsReader()) {
                    out.put(station, JsonParser.parseReader(reader).getAsJsonObject());
                } catch (Exception e) {
                    ImmersiveSmithing.LOGGER.error("Could not read the work view scene {}", file, e);
                }
            }, () -> ImmersiveSmithing.LOGGER.error("The work view scene {} is missing", file));
        }
        return out;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonObject> loaded, ResourceManager manager, ProfilerFiller profiler) {
        load(loaded);
    }

    /** Takes over authored scenes and registers them; returns those before (the client pack test puts them back). */
    public Map<ResourceLocation, JsonObject> load(Map<ResourceLocation, JsonObject> loaded) {
        Map<ResourceLocation, JsonObject> before = authored;
        authored = loaded;
        ready.clear();
        refresh();
        return before;
    }

    /** Registers every scene again with the current options (after a resource reload or a change of the client config). */
    public void refresh() {
        authored.forEach((station, json) -> {
            SceneDefinition scene = build(station, json.deepCopy());
            if (scene == null) return;
            DiegesisClient.registerScene(station, scene);
            ready.add(station);
        });
    }

    /**
     * Whether a station's work view has its scene. Where its file is missing or broken (a resource pack's, written for another
     * Diegesis), the view does not open and the station is worked in World view.
     */
    public boolean ready(ResourceLocation station) {
        return ready.contains(station);
    }

    /** The scene of a station as it is registered now, before Diegesis parses it; for the client pack test. */
    @Nullable
    public JsonObject withOptions(ResourceLocation station) {
        JsonObject json = authored.get(station);
        return json == null ? null : StationSceneOptions.apply(json.deepCopy(), options());
    }

    @Nullable
    private static SceneDefinition build(ResourceLocation station, JsonObject json) {
        var result = SceneDefinition.CODEC.parse(JsonOps.INSTANCE, StationSceneOptions.apply(json, options()));
        result.error().ifPresent(error -> ImmersiveSmithing.LOGGER.error("The work view scene {} is broken: {}", station, error.message()));
        return result.result().orElse(null);
    }

    /** The player's work-view options as they change a scene. */
    static StationSceneOptions.Options options() {
        return new StationSceneOptions.Options(ClientConfig.get(ClientConfig.CAMERA_FOV), ClientConfig.get(ClientConfig.CAMERA_TRANSITION_SPEED),
                ClientConfig.get(ClientConfig.REDUCED_MOTION), ClientConfig.get(ClientConfig.CAMERA_SIDE) == ClientConfig.Side.LEFT);
    }

    private StationScenes() {}
}
