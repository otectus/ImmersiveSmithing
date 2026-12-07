package com.otectus.immersivesmithing.client.guide;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.guide.Lessons;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Which demonstration teaches a process: the Process Atlas lesson of a bundled process, or, for a datapack's own process,
 * the lesson a resource pack (or the mod adding the process) maps it to. Without a mapping, a process is taught by the
 * general shaping lesson and its own live card in the Process Atlas overview: never by another process's actions.
 *
 * <p>Mappings are client resources, {@code assets/<namespace>/immersive_smithing/lessons/<name>.json}:
 * <pre>{"lesson": "atlas_polearm_head", "profiles": ["mymod:spear_head", "mymod:trident_head"]}</pre>
 * The lesson is a {@link Lessons} id; an unknown lesson, or a mapping of a bundled process, is ignored with a warning.</p>
 */
public final class LessonMappings extends SimpleJsonResourceReloadListener {
    private static Map<ResourceLocation, Lessons> mapped = Map.of();

    public LessonMappings() {
        super(new com.google.gson.Gson(), ImmersiveSmithing.MOD_ID + "/lessons");
    }

    /** The lesson for a process: its atlas lesson when bundled, else a mapped one, else null (the general lesson applies). */
    @Nullable
    public static Lessons lessonFor(@Nullable ResourceLocation profile) {
        if (profile == null) return null;
        Lessons atlas = Lessons.forProfile(profile);
        return atlas != null ? atlas : mapped.get(profile);
    }

    /** Whether the process has its own page in the Process Atlas (a bundled process). */
    public static boolean inAtlas(@Nullable ResourceLocation profile) {
        return Lessons.forProfile(profile) != null;
    }

    /** The lesson that teaches a process with no lesson of its own: the general shaping lesson. */
    public static Lessons general() {
        return Lessons.ANVIL_BASICS;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, Lessons> next = new HashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> file : files.entrySet()) {
            try {
                JsonObject json = GsonHelper.convertToJsonObject(file.getValue(), "lesson mapping");
                String id = GsonHelper.getAsString(json, "lesson");
                Lessons lesson = Lessons.byId(id);
                if (lesson == null) {
                    ImmersiveSmithing.LOGGER.warn("Lesson mapping {} names an unknown lesson {}; ignored", file.getKey(), id);
                    continue;
                }
                for (JsonElement element : GsonHelper.getAsJsonArray(json, "profiles")) {
                    ResourceLocation profile = ResourceLocation.parse(GsonHelper.convertToString(element, "profile"));
                    if (Lessons.forProfile(profile) != null) {
                        ImmersiveSmithing.LOGGER.warn("Lesson mapping {} maps the bundled process {}, which has its own lesson; ignored",
                                file.getKey(), profile);
                        continue;
                    }
                    next.put(profile, lesson);
                }
            } catch (RuntimeException e) {
                ImmersiveSmithing.LOGGER.warn("Lesson mapping {} could not be read: {}", file.getKey(), e.getMessage());
            }
        }
        mapped = Map.copyOf(next);
    }
}
