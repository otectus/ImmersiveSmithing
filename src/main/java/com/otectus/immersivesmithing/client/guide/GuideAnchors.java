package com.otectus.immersivesmithing.client.guide;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.guide.GuideData;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;

import java.io.Reader;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Page anchors of the Smithing Guide, read from the entry files the book itself is built from (the client's resources,
 * so a resource pack that rewrites an entry moves its anchors with it). Help and links name a page by its anchor, never by
 * a number that a reordered entry would silently break. Patchouli's public API opens an entry at a page index; this turns
 * the anchor into that index. Cached until resources reload.
 */
public final class GuideAnchors {
    private static final String FALLBACK_LANGUAGE = "en_us";
    private static final Map<String, Integer> CACHE = new ConcurrentHashMap<>();

    /** The page of {@code entry} carrying {@code anchor}, or 0 (the entry's start) when it has none. */
    public static int page(ResourceLocation entry, @Nullable String anchor) {
        int found = find(entry, anchor);
        return Math.max(0, found);
    }

    /**
     * The page index of {@code anchor} in {@code entry}: 0 for no anchor, -1 when the entry or the anchor is missing
     * (the client pack test and the content audit treat that as a broken link).
     */
    public static int find(ResourceLocation entry, @Nullable String anchor) {
        if (anchor == null || anchor.isEmpty()) return exists(entry) ? 0 : -1;
        String language = Minecraft.getInstance().getLanguageManager().getSelected();
        return CACHE.computeIfAbsent(language + '|' + entry + '#' + anchor, key -> lookup(entry, anchor, language));
    }

    /** Whether the book has the entry at all (in the selected language or English). */
    public static boolean exists(ResourceLocation entry) {
        String language = Minecraft.getInstance().getLanguageManager().getSelected();
        return CACHE.computeIfAbsent(language + '|' + entry, key -> pages(entry, language) != null ? 0 : -1) >= 0;
    }

    /** How many pages the entry has (0 when it is missing): the client pack test pages through every spread. */
    public static int pageCount(ResourceLocation entry) {
        JsonArray pages = pages(entry, Minecraft.getInstance().getLanguageManager().getSelected());
        return pages == null ? 0 : pages.size();
    }

    public static void clear() {
        CACHE.clear();
    }

    private static int lookup(ResourceLocation entry, String anchor, String language) {
        JsonArray pages = pages(entry, language);
        if (pages == null) return -1;
        for (int i = 0; i < pages.size(); i++) {
            JsonElement page = pages.get(i);
            if (page.isJsonObject() && anchor.equals(GsonHelper.getAsString(page.getAsJsonObject(), "anchor", ""))) return i;
        }
        return -1;
    }

    /** The entry's pages as Patchouli would load them: the selected language's file, else the English one. */
    @Nullable
    private static JsonArray pages(ResourceLocation entry, String language) {
        for (String lang : language.equals(FALLBACK_LANGUAGE) ? new String[]{FALLBACK_LANGUAGE} : new String[]{language, FALLBACK_LANGUAGE}) {
            ResourceLocation file = new ResourceLocation(entry.getNamespace(),
                    "patchouli_books/" + GuideData.BOOK.getPath() + "/" + lang + "/entries/" + entry.getPath() + ".json");
            Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(file);
            if (resource.isEmpty()) continue;
            try (Reader reader = resource.get().openAsReader()) {
                JsonObject json = GsonHelper.parse(reader);
                return GsonHelper.getAsJsonArray(json, "pages", new JsonArray());
            } catch (Exception e) {
                ImmersiveSmithing.LOGGER.warn("Could not read Smithing Guide entry {}: {}", file, e.toString());
                return null;
            }
        }
        return null;
    }

    private GuideAnchors() {}
}
