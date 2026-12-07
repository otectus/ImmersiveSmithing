package com.otectus.immersivesmithing.workpiece;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.minigame.EquipmentClassifier;
import com.otectus.immersivesmithing.registry.ModDataComponents;
import com.otectus.immersivesmithing.work.ProcessState;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Versioned NBT and DataComponent codec for {@link WorkpieceData}.
 */
public final class WorkpieceCodec {
    public static final String ROOT = "immersive_smithing";
    public static final String HELD = "HeldWorkpiece";
    public static final int VERSION = 3;

    private static final HolderLookup.Provider BUILTIN_REGISTRIES =
            RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);

    /** A decoded piece, or the reason it could not be decoded (the raw tag is the caller's to keep). */
    public record Read(@Nullable WorkpieceData data, @Nullable String problem, boolean migrated) {
        public boolean ok() {
            return data != null;
        }
    }

    public static HolderLookup.Provider defaultRegistries() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server != null ? server.registryAccess() : BUILTIN_REGISTRIES;
    }

    public static CompoundTag saveMeta(WorkpieceData data) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Version", VERSION);
        tag.putString("RecipeId", data.recipeId().toString());
        tag.putString("MaterialFamily", data.family().toString());
        tag.putInt("MetalUnits", data.metalUnits());
        tag.putInt("RecoverableUnits", data.recoverableUnits());
        tag.putInt("ForgeScore", data.forgeScore());
        tag.putInt("AnvilScore", data.anvilScore());
        tag.putBoolean("Faulty", data.faulty());
        tag.putString("State", data.state().name());
        tag.putString("AnvilPattern", data.anvilPattern().toString());
        tag.put("Process", data.process().saveMeta());
        return tag;
    }

    @Nullable
    public static WorkpieceData loadMeta(CompoundTag tag, ItemStack target, List<ProcessState.Socket> sockets) {
        if (target.isEmpty()) return null;
        ResourceLocation recipe = ResourceLocation.tryParse(tag.getString("RecipeId"));
        ResourceLocation family = ResourceLocation.tryParse(tag.getString("MaterialFamily"));
        ResourceLocation pattern = ResourceLocation.tryParse(tag.getString("AnvilPattern"));
        if (recipe == null) recipe = ImmersiveSmithing.id("unknown");
        if (family == null) family = ImmersiveSmithing.id("unknown");
        if (pattern == null || tag.getString("AnvilPattern").isEmpty()) pattern = EquipmentClassifier.classify(target);
        int units = Math.max(0, tag.getInt("MetalUnits"));
        int recoverable = tag.contains("RecoverableUnits", Tag.TAG_INT) ? Math.max(0, tag.getInt("RecoverableUnits")) : units;
        boolean faulty = tag.getBoolean("Faulty");
        ProcessState process = ProcessState.loadMeta(tag.getCompound("Process"), sockets);
        if (process == null) return null;
        int forge = Mth.clamp(tag.getInt("ForgeScore"), -1, 100);
        int anvil = Mth.clamp(tag.getInt("AnvilScore"), -1, 100);
        return new WorkpieceData(target, recipe, family, units, forge, anvil, faulty, pattern, recoverable, process);
    }

    public static CompoundTag save(WorkpieceData data) {
        return save(data, defaultRegistries());
    }

    public static CompoundTag save(WorkpieceData data, HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Version", VERSION);
        if (!data.target().isEmpty()) {
            tag.put("TargetStack", data.target().save(registries));
        }
        tag.putString("RecipeId", data.recipeId().toString());
        tag.putString("MaterialFamily", data.family().toString());
        tag.putInt("MetalUnits", data.metalUnits());
        tag.putInt("RecoverableUnits", data.recoverableUnits());
        tag.putInt("ForgeScore", data.forgeScore());
        tag.putInt("AnvilScore", data.anvilScore());
        tag.putBoolean("Faulty", data.faulty());
        tag.putString("State", data.state().name());
        tag.putString("AnvilPattern", data.anvilPattern().toString());
        tag.put("Process", data.process().save(registries));
        return tag;
    }

    public static Optional<WorkpieceData> load(CompoundTag tag) {
        return load(tag, defaultRegistries());
    }

    public static Optional<WorkpieceData> load(CompoundTag tag, HolderLookup.Provider registries) {
        return Optional.ofNullable(read(tag, registries).data());
    }

    public static Read read(CompoundTag tag) {
        return read(tag, defaultRegistries());
    }

    public static Read read(CompoundTag tag, HolderLookup.Provider registries) {
        try {
            int version = tag.contains("Version", Tag.TAG_INT) ? tag.getInt("Version") : 1;
            if (version > VERSION) return new Read(null, "saved by a newer version (workpiece schema " + version + ")", false);
            if (!tag.contains("TargetStack", Tag.TAG_COMPOUND)) return new Read(null, "no target item", false);
            ItemStack target = parseTargetStack(tag.getCompound("TargetStack"), registries);
            if (target.isEmpty()) {
                return new Read(null, "its item " + tag.getCompound("TargetStack").getString("id") + " no longer exists", false);
            }
            ResourceLocation recipe = ResourceLocation.tryParse(tag.getString("RecipeId"));
            ResourceLocation family = ResourceLocation.tryParse(tag.getString("MaterialFamily"));
            ResourceLocation pattern = ResourceLocation.tryParse(tag.getString("AnvilPattern"));
            if (recipe == null) recipe = ImmersiveSmithing.id("unknown");
            if (family == null) family = ImmersiveSmithing.id("unknown");
            if (pattern == null || tag.getString("AnvilPattern").isEmpty()) pattern = EquipmentClassifier.classify(target);
            int units = Math.max(0, tag.getInt("MetalUnits"));
            int recoverable = tag.contains("RecoverableUnits", Tag.TAG_INT) ? Math.max(0, tag.getInt("RecoverableUnits")) : units;
            boolean faulty = tag.getBoolean("Faulty");

            if (version <= 2) {
                return new Read(migrateLegacy(tag, target), null, true);
            }

            ProcessState process = ProcessState.load(tag.getCompound("Process"), registries);
            if (process == null) return new Read(null, "its process record does not decode (a component's mod may be missing)", false);
            int forge = Mth.clamp(tag.getInt("ForgeScore"), -1, 100);
            int anvil = Mth.clamp(tag.getInt("AnvilScore"), -1, 100);
            return new Read(new WorkpieceData(target, recipe, family, units, forge, anvil, faulty, pattern, recoverable, process), null, false);
        } catch (RuntimeException e) {
            return new Read(null, "unreadable: " + e, false);
        }
    }

    @Nullable
    static WorkpieceData migrateLegacy(CompoundTag tag, ItemStack target) {
        if (target.isEmpty()) return null;
        ResourceLocation recipe = ResourceLocation.tryParse(tag.getString("RecipeId"));
        ResourceLocation family = ResourceLocation.tryParse(tag.getString("MaterialFamily"));
        ResourceLocation pattern = ResourceLocation.tryParse(tag.getString("AnvilPattern"));
        if (recipe == null) recipe = ImmersiveSmithing.id("unknown");
        if (family == null) family = ImmersiveSmithing.id("unknown");
        if (pattern == null || tag.getString("AnvilPattern").isEmpty()) pattern = EquipmentClassifier.classify(target);
        int units = Math.max(0, tag.getInt("MetalUnits"));
        int recoverable = tag.contains("RecoverableUnits", Tag.TAG_INT) ? Math.max(0, tag.getInt("RecoverableUnits")) : units;
        boolean faulty = tag.getBoolean("Faulty");
        WorkpieceState state = WorkpieceState.byName(tag.getString("State"));
        if (state == null) return null;
        int forge = Mth.clamp(tag.getInt("ForgeScore"), 0, 100);
        int anvil = state == WorkpieceState.SHAPED ? Mth.clamp(tag.getInt("AnvilScore"), 0, 100) : -1;
        WorkpieceData migrated = new WorkpieceData(target, recipe, family, units, forge, anvil, faulty, state, pattern, recoverable);
        migrated.process().id = legacyId(tag);
        return migrated;
    }

    private static ItemStack parseTargetStack(CompoundTag raw, HolderLookup.Provider registries) {
        if (!raw.contains("count") && raw.contains("Count", Tag.TAG_ANY_NUMERIC)) {
            CompoundTag normalized = raw.copy();
            normalized.putInt("count", Math.max(1, normalized.getInt("Count")));
            normalized.remove("Count");
            return ItemStack.parseOptional(registries, normalized);
        }
        return ItemStack.parseOptional(registries, raw);
    }

    /** A stable identity for an old payload, so that repeated migration yields the same piece. */
    private static UUID legacyId(CompoundTag tag) {
        String key = tag.getString("RecipeId") + '|' + tag.getString("MaterialFamily") + '|' + tag.getInt("MetalUnits") + '|'
                + tag.getInt("ForgeScore") + '|' + tag.getInt("AnvilScore") + '|' + tag.getBoolean("Faulty") + '|'
                + tag.getString("State") + '|' + tag.getString("AnvilPattern") + '|' + tag.getInt("RecoverableUnits") + '|'
                + tag.getCompound("TargetStack");
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }

    /** The raw payload carried by tongs or a Hot Workpiece item, readable or not. */
    @Nullable
    public static CompoundTag rawHeld(ItemStack holder) {
        HeldWorkpiece hw = holder.get(ModDataComponents.HELD_WORKPIECE.get());
        if (hw == null) return null;
        if (hw.raw() != null) return hw.raw();
        WorkpieceData d = hw.data();
        return d == null ? null : save(d);
    }

    /** The workpiece carried by tongs or stored in a Hot Workpiece item, if it decodes. */
    public static Optional<WorkpieceData> getHeld(ItemStack holder) {
        return getHeld(holder, defaultRegistries());
    }

    public static Optional<WorkpieceData> getHeld(ItemStack holder, HolderLookup.Provider registries) {
        HeldWorkpiece hw = holder.get(ModDataComponents.HELD_WORKPIECE.get());
        if (hw == null) return Optional.empty();
        WorkpieceData d = hw.data();
        if (d != null) return Optional.of(d);
        CompoundTag raw = hw.raw();
        return raw == null ? Optional.empty() : load(raw, registries);
    }

    /** Whether the holder carries any payload at all, readable or not; such tongs are never treated as empty. */
    public static boolean isHolding(ItemStack holder) {
        return holder.has(ModDataComponents.HELD_WORKPIECE.get());
    }

    /** Whether the holder's payload is an older schema that should be rewritten as the current one. */
    public static boolean needsUpgrade(ItemStack holder) {
        return needsUpgrade(holder, defaultRegistries());
    }

    public static boolean needsUpgrade(ItemStack holder, HolderLookup.Provider registries) {
        HeldWorkpiece hw = holder.get(ModDataComponents.HELD_WORKPIECE.get());
        if (hw == null || hw.isDecoded()) return false;
        CompoundTag raw = hw.raw();
        return raw != null && (!raw.contains("Version", Tag.TAG_INT) || raw.getInt("Version") < VERSION)
                && load(raw, registries).isPresent();
    }

    public static void setHeld(ItemStack holder, WorkpieceData data) {
        holder.set(ModDataComponents.HELD_WORKPIECE.get(), HeldWorkpiece.of(data));
    }

    /** Puts an undecodable (or legacy) payload back exactly as it was. */
    public static void setRawHeld(ItemStack holder, CompoundTag raw) {
        holder.set(ModDataComponents.HELD_WORKPIECE.get(), HeldWorkpiece.ofRaw(raw));
    }

    public static void clearHeld(ItemStack holder) {
        holder.remove(ModDataComponents.HELD_WORKPIECE.get());
    }

    private WorkpieceCodec() {}
}
