package com.otectus.immersivesmithing.client.station;

import com.google.gson.JsonParser;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.work.WorkViewScene;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

import java.io.Reader;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * The stations' work-view scenes ({@link WorkViewScene}), read from {@code assets/immersive_smithing/work_views/<station>.json}
 * with every resource reload, so a resource pack can reframe a station. A station whose file is missing or broken has no
 * view: it is worked in World view, and the game log says why.
 */
public final class WorkViewScenes extends SimplePreparableReloadListener<Map<WorkLeases.Station, WorkViewScene>> {
    public static final WorkViewScenes INSTANCE = new WorkViewScenes();
    private static final String DIR = "work_views/";
    private volatile Map<WorkLeases.Station, WorkViewScene> scenes = Map.of();

    /** The file name of a station's scene: {@code smiths_forge} and so on. */
    public static String name(WorkLeases.Station kind) {
        return "smiths_" + kind.name().toLowerCase(Locale.ROOT);
    }

    @Override
    protected Map<WorkLeases.Station, WorkViewScene> prepare(ResourceManager manager, ProfilerFiller profiler) {
        Map<WorkLeases.Station, WorkViewScene> out = new EnumMap<>(WorkLeases.Station.class);
        for (WorkLeases.Station kind : WorkLeases.Station.values()) {
            ResourceLocation file = ImmersiveSmithing.id(DIR + name(kind) + ".json");
            manager.getResource(file).ifPresentOrElse(resource -> {
                try (Reader reader = resource.openAsReader()) {
                    out.put(kind, WorkViewScene.parse(JsonParser.parseReader(reader).getAsJsonObject()));
                } catch (Exception e) {
                    ImmersiveSmithing.LOGGER.warn("The work view scene {} is broken ({}): the {} is worked in World view", file, e.getMessage(),
                            name(kind));
                }
            }, () -> ImmersiveSmithing.LOGGER.warn("The work view scene {} is missing: the {} is worked in World view", file, name(kind)));
        }
        return out;
    }

    @Override
    protected void apply(Map<WorkLeases.Station, WorkViewScene> loaded, ResourceManager manager, ProfilerFiller profiler) {
        scenes = Map.copyOf(loaded);
    }

    /** The scene of a station, or null when its file is missing or broken. */
    @Nullable
    public WorkViewScene scene(WorkLeases.Station kind) {
        return scenes.get(kind);
    }

    /** Test seam: puts other scenes in place and returns those before (the client pack test puts them back). */
    public Map<WorkLeases.Station, WorkViewScene> load(Map<WorkLeases.Station, WorkViewScene> replacement) {
        Map<WorkLeases.Station, WorkViewScene> before = scenes;
        scenes = Map.copyOf(replacement);
        return before;
    }

    private WorkViewScenes() {}
}
