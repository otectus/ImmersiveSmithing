package com.otectus.immersivesmithing.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.conditions.ICondition;
import org.apache.maven.artifact.versioning.InvalidVersionSpecificationException;
import org.apache.maven.artifact.versioning.VersionRange;

/**
 * {@code {"type": "immersive_smithing:mod_version", "modid": "medieval_boomsticks", "versions": "[1.2,)"}}: true when the
 * mod is loaded in a version inside the Maven range. Built-in data that only matches some versions of a mod (the same
 * recipe id with different ingredients) uses it, so an untested version keeps its own recipes instead of getting ours.
 */
public record ModVersionCondition(String modid, String versions) implements ICondition {
    public static final MapCodec<ModVersionCondition> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            Codec.STRING.fieldOf("modid").forGetter(ModVersionCondition::modid),
            Codec.STRING.fieldOf("versions").forGetter(ModVersionCondition::versions)
    ).apply(inst, ModVersionCondition::new));

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }

    @Override
    public boolean test(IContext context) {
        return ModList.get().getModContainerById(modid).map(c -> {
            try {
                return VersionRange.createFromVersionSpec(versions).containsVersion(c.getModInfo().getVersion());
            } catch (InvalidVersionSpecificationException e) {
                ImmersiveSmithing.LOGGER.error("Invalid version range {} for {}", versions, modid);
                return false;
            }
        }).orElse(false);
    }

    @Override
    public String toString() {
        return "mod_version(\"" + modid + "\" " + versions + ")";
    }
}
