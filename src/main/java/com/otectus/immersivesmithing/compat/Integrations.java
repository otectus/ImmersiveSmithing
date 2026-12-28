package com.otectus.immersivesmithing.compat;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.config.ServerConfig;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The built-in integrations and their server-config switches.
 *
 * <ul>
 *   <li>Spartan Weaponry's switch only turns its generated recipes off; automatic detection then takes over.</li>
 *   <li>Every other switch turns the whole integration off: its built-in recipes, automatic detection and suppression of
 *   the mod's recipes, and quality on its loot pieces, so the mod is left exactly as it ships. Already graded stacks
 *   keep their quality either way.</li>
 *   <li>A <em>curated</em> integration's equipment comes only from Immersive Smithing's bundled recipes: automatic
 *   detection never guesses for its namespaces (a gilding upgrade would otherwise become a cheap gold forging), and an
 *   item the bundled data does not cover keeps its native recipe and is reported by the coverage catalog.</li>
 *   <li>TerraFirmaCraft and Epic Knights of TerraFirma keep their own metalworking: they are left alone unless the
 *   server opts in.</li>
 * </ul>
 */
public final class Integrations {
    public static final String SPARTAN_WEAPONRY = "spartanweaponry";
    public static final String SPARTAN_SHIELDS = "spartanshields";
    public static final String SPARTAN_FIRE = "spartanfire";
    public static final String SPARTAN_CATACLYSM = "spartancataclysm";
    public static final String EPIC_FIGHT = "epicfight";
    public static final String SIMPLY_SWORDS = "simplyswords";
    public static final String EPIC_KNIGHTS = "epicknights";
    public static final String TERRAFIRMACRAFT = "terrafirmacraft";
    public static final String OVERGEARED = "overgeared";
    public static final String MAZUS_FURNACES = "mazusfurnaces";
    public static final String SIMPLE_WEAPONS = "simple_weapons";
    public static final String ADVANCED_NETHERITE = "advancednetherite";
    public static final String TWILIGHT_FOREST = "twilightforest";
    public static final String ICE_AND_FIRE = "iceandfire";
    public static final String CATACLYSM = "cataclysm";
    public static final String BOTANIA = "botania";
    public static final String IRONS_SPELLBOOKS = "irons_spellbooks";
    public static final String SILENT_GEAR = "silentgear";
    public static final String TETRA = "tetra";
    public static final String TINKERS_CONSTRUCT = "tconstruct";

    /** A switchable integration: the item namespaces it covers and whether only its bundled recipes forge them. */
    public record Integration(String id, String displayName, List<String> namespaces, boolean curated) {}

    /** The Epic Knights ecosystem: the base mod and the content add-ons whose equipment the bundled data covers. */
    public static final List<String> EPIC_KNIGHTS_NAMESPACES = List.of("magistuarmory", "magistuarmoryaddon", "slavicarmory",
            "antiquelegacy", "epic_knights_ice_and_fire", "epic_knights_ores_and_alloys", "darkagesarmory", "epicknights_open_helms",
            "artillery_addon", "medieval_boomsticks", "ekotsk", "thirtyyearswar", "fletchery",
            "epic_knights__japanese_armory", "bronzeaddition_epicknights");

    public static final List<Integration> ALL = List.of(
            new Integration(EPIC_FIGHT, "Epic Fight", List.of(EPIC_FIGHT), true),
            new Integration(SIMPLY_SWORDS, "Simply Swords", List.of(SIMPLY_SWORDS), false),
            new Integration(EPIC_KNIGHTS, "Epic Knights", EPIC_KNIGHTS_NAMESPACES, true),
            // Not curated: Immersive Smithing ships no TerraFirmaCraft data, so opting in means automatic detection.
            new Integration(TERRAFIRMACRAFT, "TerraFirmaCraft", List.of("tfc", "knightsofterrafirma"), false),
            new Integration(OVERGEARED, "Overgeared", List.of("overgeared", "overgearedspartan", "overgearedxsimplyswords", "overgeared_epic_knights"), true),
            new Integration(MAZUS_FURNACES, "Mazu's Furnaces", List.of("mazusfurnaces", "mazusfurnaces_overgeared_compat", "mazusfurnaces_overgeared"), true),
            new Integration(SIMPLE_WEAPONS, "Simple Weapons for Better Combat", List.of(SIMPLE_WEAPONS), true),
            new Integration(ADVANCED_NETHERITE, "Advanced Netherite", List.of(ADVANCED_NETHERITE), false),
            new Integration(TWILIGHT_FOREST, "The Twilight Forest", List.of(TWILIGHT_FOREST), false),
            new Integration(ICE_AND_FIRE, "Ice and Fire", List.of(ICE_AND_FIRE), false),
            new Integration(CATACLYSM, "L_Ender's Cataclysm", List.of(CATACLYSM), false),
            new Integration(BOTANIA, "Botania", List.of(BOTANIA, "ironsbotany"), false),
            new Integration(IRONS_SPELLBOOKS, "Iron's Spells 'n Spellbooks", List.of(IRONS_SPELLBOOKS), false),
            new Integration(SILENT_GEAR, "Silent Gear", List.of(SILENT_GEAR), true),
            new Integration(TETRA, "Tetra", List.of(TETRA), true),
            new Integration(TINKERS_CONSTRUCT, "Tinkers' Construct", List.of(TINKERS_CONSTRUCT, "tinker"), true));

    /** The integration covering an item namespace, if any. */
    public static Optional<Integration> forNamespace(String namespace) {
        for (Integration integration : ALL) {
            if (integration.namespaces().contains(namespace)) return Optional.of(integration);
        }
        return Optional.empty();
    }

    /** Whether Immersive Smithing may handle the mod with this namespace. True for every namespace without a switch. */
    public static boolean enabled(String namespace) {
        if (com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.owns(namespace)) return false;
        return switch (forNamespace(namespace).map(Integration::id).orElse("")) {
            case EPIC_FIGHT -> ServerConfig.get(ServerConfig.EPIC_FIGHT_INTEGRATION);
            case SIMPLY_SWORDS -> ServerConfig.get(ServerConfig.SIMPLY_SWORDS_INTEGRATION);
            case EPIC_KNIGHTS -> ServerConfig.get(ServerConfig.EPIC_KNIGHTS_INTEGRATION)
                    && !ServerConfig.list(ServerConfig.EPIC_KNIGHTS_DISABLED_ADDONS).contains(namespace);
            case TERRAFIRMACRAFT -> ServerConfig.get(ServerConfig.TERRAFIRMACRAFT_INTEGRATION);
            case OVERGEARED -> ServerConfig.get(ServerConfig.OVERGEARED_INTEGRATION);
            case MAZUS_FURNACES -> ServerConfig.get(ServerConfig.MAZUS_FURNACES_INTEGRATION);
            case SIMPLE_WEAPONS -> ServerConfig.get(ServerConfig.SIMPLE_WEAPONS_INTEGRATION);
            case ADVANCED_NETHERITE -> ServerConfig.get(ServerConfig.ADVANCED_NETHERITE_INTEGRATION);
            case TWILIGHT_FOREST -> ServerConfig.get(ServerConfig.TWILIGHT_FOREST_INTEGRATION);
            case ICE_AND_FIRE -> ServerConfig.get(ServerConfig.ICE_AND_FIRE_INTEGRATION);
            case CATACLYSM -> ServerConfig.get(ServerConfig.CATACLYSM_INTEGRATION);
            case BOTANIA -> ServerConfig.get(ServerConfig.BOTANIA_INTEGRATION);
            case IRONS_SPELLBOOKS -> ServerConfig.get(ServerConfig.IRONS_SPELLBOOKS_INTEGRATION);
            case SILENT_GEAR -> ServerConfig.get(ServerConfig.SILENT_GEAR_INTEGRATION);
            case TETRA -> ServerConfig.get(ServerConfig.TETRA_INTEGRATION);
            case TINKERS_CONSTRUCT -> ServerConfig.get(ServerConfig.TINKERS_CONSTRUCT_INTEGRATION);
            default -> true;
        };
    }

    /** Item namespaces that automatic detection, suppression and loot quality skip because their integration is off. */
    public static Set<String> disabledNamespaces() {
        Set<String> out = new LinkedHashSet<>();
        out.addAll(com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.namespaces());
        for (Integration integration : ALL) {
            for (String namespace : integration.namespaces()) {
                if (!enabled(namespace)) out.add(namespace);
            }
        }
        return out;
    }

    /** Namespaces of switched-on curated integrations: forged only from bundled recipes, never auto-detected. */
    public static Set<String> curatedNamespaces() {
        Set<String> out = new LinkedHashSet<>();
        for (Integration integration : ALL) {
            if (!integration.curated()) continue;
            for (String namespace : integration.namespaces()) {
                if (enabled(namespace)) out.add(namespace);
            }
        }
        return out;
    }

    /** The server-config option that switches a namespace's integration off, as the report names selectors. */
    public static String configKey(String namespace) {
        if (com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.owns(namespace)) return "external workflow owner";
        if (namespace.equals(SPARTAN_WEAPONRY) || namespace.equals("spartan_weaponry_unofficial") || namespace.equals(SPARTAN_FIRE)
                || namespace.equals(SPARTAN_SHIELDS) || namespace.equals(SPARTAN_CATACLYSM)) {
            return "integrations.spartanWeaponry = false";
        }
        return switch (forNamespace(namespace).map(Integration::id).orElse("")) {
            case EPIC_FIGHT -> "integrations.epicFight = false";
            case SIMPLY_SWORDS -> "integrations.simplySwords = false";
            case EPIC_KNIGHTS -> ServerConfig.get(ServerConfig.EPIC_KNIGHTS_INTEGRATION)
                    ? "integrations.epicKnightsDisabledAddons = " + namespace : "integrations.epicKnights = false";
            case TERRAFIRMACRAFT -> "integrations.terraFirmaCraft = false";
            case OVERGEARED -> "integrations.overgeared = false";
            case MAZUS_FURNACES -> "integrations.mazusFurnaces = false";
            case SIMPLE_WEAPONS -> "integrations.simpleWeapons = false";
            case ADVANCED_NETHERITE -> "integrations.advancedNetherite = false";
            case TWILIGHT_FOREST -> "integrations.twilightForest = false";
            case ICE_AND_FIRE -> "integrations.iceAndFire = false";
            case CATACLYSM -> "integrations.cataclysm = false";
            case BOTANIA -> "integrations.botania = false";
            case IRONS_SPELLBOOKS -> "integrations.ironsSpellbooks = false";
            case SILENT_GEAR -> "integrations.silentGear = false";
            case TETRA -> "integrations.tetra = false";
            case TINKERS_CONSTRUCT -> "integrations.tinkersConstruct = false";
            default -> "integrations (" + namespace + ")";
        };
    }

    /** The mod a built-in recipe under {@code immersive_smithing:compat/<modid>/} belongs to, or null. */
    @Nullable
    public static String compatModOf(ResourceLocation recipeId) {
        if (!recipeId.getNamespace().equals(ImmersiveSmithing.MOD_ID) || !recipeId.getPath().startsWith("compat/")) return null;
        String rest = recipeId.getPath().substring("compat/".length());
        int slash = rest.indexOf('/');
        return slash > 0 ? rest.substring(0, slash) : null;
    }

    /** Null when a built-in compat recipe (smithing or crafting) may be active, otherwise why it is switched off. */
    @Nullable
    public static String compatRecipeDisabled(ResourceLocation recipeId) {
        String modId = compatModOf(recipeId);
        if (modId == null) return null;
        if (com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.owns(modId)) return com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.reason();
        if ((modId.equals(SPARTAN_WEAPONRY) || modId.equals("spartan_weaponry_unofficial") || modId.equals(SPARTAN_FIRE)
                || modId.equals(SPARTAN_SHIELDS) || modId.equals(SPARTAN_CATACLYSM))
                && !ServerConfig.get(ServerConfig.SPARTAN_WEAPONRY_INTEGRATION)) {
            return "Spartan Weaponry integration is disabled in the config";
        }
        if (modId.equals(SPARTAN_CATACLYSM) && !ServerConfig.get(ServerConfig.CATACLYSM_INTEGRATION)) {
            return "L_Ender's Cataclysm integration is disabled in the config (spartancataclysm)";
        }
        if ((modId.equals("mazusfurnaces_overgeared") || modId.equals("mazusfurnaces_overgeared_compat"))
                && (!ServerConfig.get(ServerConfig.MAZUS_FURNACES_INTEGRATION) || !ServerConfig.get(ServerConfig.OVERGEARED_INTEGRATION))) {
            return "Mazu's Furnaces / Overgeared integration is disabled in the config";
        }
        if (enabled(modId)) return null;
        return forNamespace(modId).map(i -> i.displayName() + " integration is disabled in the config (" + modId + ")")
                .orElse(modId + " integration is disabled in the config");
    }

    private Integrations() {}
}
