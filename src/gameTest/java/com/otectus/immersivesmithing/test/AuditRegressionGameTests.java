package com.otectus.immersivesmithing.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.block.SmithsForgeBlock;
import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsTroughBlockEntity;
import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.item.SmithingTier;
import com.otectus.immersivesmithing.minigame.ForgePattern;
import com.otectus.immersivesmithing.network.packet.WorkActionPacket;
import com.otectus.immersivesmithing.quality.MakersMark;
import com.otectus.immersivesmithing.quality.QualityData;
import com.otectus.immersivesmithing.quality.SigningService;
import com.otectus.immersivesmithing.recipe.AuxInventory;
import com.otectus.immersivesmithing.recipe.AuxiliaryIngredient;
import com.otectus.immersivesmithing.recipe.EscrowInputs;
import com.otectus.immersivesmithing.recipe.ForgeRecipeSelection;
import com.otectus.immersivesmithing.recipe.ResultAssembler;
import com.otectus.immersivesmithing.recipe.SmithingData;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import com.otectus.immersivesmithing.recipe.SmithingRecipeSerializer;
import com.otectus.immersivesmithing.registry.ModBlocks;
import com.otectus.immersivesmithing.registry.ModItems;
import com.otectus.immersivesmithing.work.AnvilActions;
import com.otectus.immersivesmithing.work.ForgeActions;
import com.otectus.immersivesmithing.work.ForgeJob;
import com.otectus.immersivesmithing.work.GrindstoneActions;
import com.otectus.immersivesmithing.work.ProcessProfile;
import com.otectus.immersivesmithing.work.ProcessResolver;
import com.otectus.immersivesmithing.work.ProcessState;
import com.otectus.immersivesmithing.work.SmithingActionService;
import com.otectus.immersivesmithing.work.StationLayout;
import com.otectus.immersivesmithing.work.ThermalRules;
import com.otectus.immersivesmithing.work.WorkAction;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.workpiece.HeldWorkpiece;
import com.otectus.immersivesmithing.workpiece.WorkpieceCodec;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import io.netty.buffer.Unpooled;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/** Targeted regressions for defects 1-4, NeoForge 1.21.1 serialization/persistence fixes, and wider invariants. */
@GameTestHolder(ImmersiveSmithing.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AuditRegressionGameTests {
    private static final ResourceLocation IRON = ResourceLocation.fromNamespaceAndPath("minecraft", "iron");
    private static final AtomicInteger SEQUENCE = new AtomicInteger(1000);

    private static final class Smith extends FakePlayer {
        final List<String> toldKeys = new ArrayList<>();
        final List<Component> toldRaw = new ArrayList<>();

        Smith(GameTestHelper h, BlockPos station) {
            super(h.getLevel(), new GameProfile(UUID.randomUUID(), "AuditSmith"));
            BlockPos abs = h.absolutePos(station);
            setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 1.5);
            lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(abs));
        }

        @Override
        public boolean hasDisconnected() {
            return false;
        }

        @Override
        public void displayClientMessage(Component message, boolean actionBar) {
            toldRaw.add(message);
            if (message.getContents() instanceof TranslatableContents contents) {
                String key = contents.getKey();
                toldKeys.add(key.startsWith("message.immersive_smithing.") ? key.substring("message.immersive_smithing.".length()) : key);
            }
        }

        void clearMessages() {
            toldKeys.clear();
            toldRaw.clear();
        }
    }

    private static ItemStack named(Item item, String name, int count) {
        ItemStack stack = new ItemStack(item, count);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private static List<ItemStack> allItemsIn(Smith smith) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < smith.getInventory().getContainerSize(); i++) {
            ItemStack st = smith.getInventory().getItem(i);
            if (!st.isEmpty()) out.add(st.copy());
        }
        return out;
    }

    private static void copyDirectory(Path src, Path dst) throws IOException {
        try (Stream<Path> walk = Files.walk(src)) {
            for (Path p : walk.toList()) {
                Path rel = src.relativize(p);
                Path target = dst.resolve(rel.toString());
                if (Files.isDirectory(p)) Files.createDirectories(target);
                else {
                    Files.createDirectories(target.getParent());
                    Files.copy(p, target);
                }
            }
        }
    }

    private static void deleteRecursively(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            List<Path> paths = walk.sorted((a, b) -> b.compareTo(a)).toList();
            for (Path p : paths) Files.deleteIfExists(p);
        }
    }

    private static void reloadPack(MinecraftServer server) {
        PackRepository repo = server.getPackRepository();
        CompletableFuture<?> future = server.reloadResources(repo.getSelectedIds());
        server.managedBlock(future::isDone);
        SmithingData.rebuild(server);
    }

    private static AutoCloseable loadTemporaryDatapack(MinecraftServer server, String packName, ThrowingConsumer<Path> writer) throws Exception {
        PackRepository repo = server.getPackRepository();
        Collection<String> before = List.copyOf(repo.getSelectedIds());
        Path packDir = server.getWorldPath(LevelResource.DATAPACK_DIR).resolve(packName);
        deleteRecursively(packDir);
        Files.createDirectories(packDir);
        Files.writeString(packDir.resolve("pack.mcmeta"), """
                {
                  "pack": {
                    "pack_format": 48,
                    "description": "Audit Temporary Datapack"
                  }
                }
                """, StandardCharsets.UTF_8);
        writer.accept(packDir);
        repo.reload();
        List<String> selected = new ArrayList<>(before);
        String id = "file/" + packName;
        if (!selected.contains(id)) selected.add(id);
        repo.setSelected(selected);
        reloadPack(server);
        return () -> {
            deleteRecursively(packDir);
            repo.reload();
            repo.setSelected(before);
            reloadPack(server);
        };
    }

    @FunctionalInterface
    private interface ThrowingConsumer<T> {
        void accept(T t) throws Exception;
    }

    private static SmithsForgeBlockEntity resetForge(GameTestHelper h, ServerLevel level, BlockPos relPos) {
        BlockPos abs = h.absolutePos(relPos);
        level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(3)).forEach(ItemEntity::discard);
        h.setBlock(relPos, Blocks.AIR.defaultBlockState());
        h.setBlock(relPos, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        return (SmithsForgeBlockEntity) level.getBlockEntity(abs);
    }

    // ---------------------------------------------------------------- Defect 1

    @GameTest(template = "empty", timeoutTicks = 400, batch = "audit_reload")
    public static void reservedFittingComponentsSurviveLifecycleAndRefuseOverflow(GameTestHelper h) throws Exception {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        String[] nineRoleItems = {
                "minecraft:stick", "minecraft:oak_planks", "minecraft:birch_planks",
                "minecraft:spruce_planks", "minecraft:jungle_planks", "minecraft:acacia_planks",
                "minecraft:dark_oak_planks", "minecraft:mangrove_planks", "minecraft:cherry_planks"
        };
        try (AutoCloseable ignored = loadTemporaryDatapack(server, "audit_defect1", pack -> {
            Path recipes = pack.resolve("data/immersive_smithing/recipe");
            Files.createDirectories(recipes);
            Files.writeString(recipes.resolve("audit_nine_stacks.json"), """
                    {
                      "type": "immersive_smithing:smithing",
                      "material": "minecraft:iron",
                      "metal_units": 9,
                      "auxiliary": [
                        { "ingredient": { "tag": "minecraft:planks" }, "count": 9 }
                      ],
                      "result": { "id": "minecraft:iron_shovel" },
                      "forge_pattern": "immersive_smithing:standard",
                      "anvil_pattern": "immersive_smithing:shovel"
                    }
                    """, StandardCharsets.UTF_8);
            StringBuilder rolesJson = new StringBuilder();
            for (int i = 0; i < nineRoleItems.length; i++) {
                if (i > 0) rolesJson.append(',');
                rolesJson.append("{\"ingredient\":{\"item\":\"").append(nineRoleItems[i]).append("\"},\"count\":1}");
            }
            Files.writeString(recipes.resolve("audit_nine_roles.json"), """
                    {
                      "type": "immersive_smithing:smithing",
                      "material": "minecraft:iron",
                      "metal_units": 9,
                      "auxiliary": [%s],
                      "result": { "id": "minecraft:iron_shovel" },
                      "forge_pattern": "immersive_smithing:standard",
                      "anvil_pattern": "immersive_smithing:shovel"
                    }
                    """.formatted(rolesJson), StandardCharsets.UTF_8);
            Files.writeString(recipes.resolve("audit_merge_70.json"), """
                    {
                      "type": "immersive_smithing:smithing",
                      "material": "minecraft:iron",
                      "metal_units": 9,
                      "auxiliary": [
                        { "ingredient": { "item": "minecraft:stick" }, "count": 70 }
                      ],
                      "result": { "id": "minecraft:iron_shovel" },
                      "forge_pattern": "immersive_smithing:standard",
                      "anvil_pattern": "immersive_smithing:shovel"
                    }
                    """, StandardCharsets.UTF_8);
            Files.writeString(recipes.resolve("audit_base_plus_fittings.json"), """
                    {
                      "type": "immersive_smithing:smithing",
                      "material": "minecraft:iron",
                      "metal_units": 9,
                      "auxiliary": [
                        { "ingredient": { "item": "minecraft:iron_shovel" }, "count": 1, "consume_equipment": true },
                        { "ingredient": { "item": "minecraft:oak_planks" }, "count": 1 },
                        { "ingredient": { "item": "minecraft:birch_planks" }, "count": 1 }
                      ],
                      "result": { "id": "minecraft:iron_shovel" },
                      "forge_pattern": "immersive_smithing:standard",
                      "anvil_pattern": "immersive_smithing:shovel"
                    }
                    """, StandardCharsets.UTF_8);
            StringBuilder sixtyFive = new StringBuilder();
            for (int i = 0; i < ForgeJob.MAX_ESCROW_STACKS + 1; i++) {
                if (i > 0) sixtyFive.append(',');
                sixtyFive.append("{\"ingredient\":{\"item\":\"minecraft:stick\"},\"count\":1}");
            }
            Files.writeString(recipes.resolve("audit_65_roles.json"), """
                    {
                      "type": "immersive_smithing:smithing",
                      "material": "minecraft:iron",
                      "metal_units": 9,
                      "auxiliary": [%s],
                      "result": { "id": "minecraft:iron_shovel" },
                      "forge_pattern": "immersive_smithing:standard",
                      "anvil_pattern": "immersive_smithing:shovel"
                    }
                    """.formatted(sixtyFive), StandardCharsets.UTF_8);
        })) {
            // A: 9 individually named plank stacks in one fitting role across commit -> save/reload -> draw -> item round-trip -> recycle.
            BlockPos forgePos = h.absolutePos(SmithingRun.FORGE);
            h.setBlock(SmithingRun.FORGE, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
            SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) level.getBlockEntity(forgePos);
            forge.refundCast(18, IRON);
            SmithingRun.light(forge);
            Smith smith = new Smith(h, SmithingRun.FORGE);
            smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.tongs(SmithingTier.NETHERITE)));
            for (int i = 0; i < 9; i++) {
                smith.getInventory().setItem(1 + i, named(Items.OAK_PLANKS, "NamedPlank-" + (i + 1), 1));
            }
            forge.setPlan(ImmersiveSmithing.id("audit_nine_stacks"));
            ForgeActions.commit(smith, forge, InteractionHand.MAIN_HAND);
            h.assertTrue(forge.job() != null, "Nine-stack single fitting committed");
            h.assertTrue(forge.job().escrow.size() == 9, "All 9 stacks stored in escrow, got " + forge.job().escrow.size());
            h.assertTrue(forge.job().sockets.size() == 1 && forge.job().sockets.get(0).stacks().size() == 9,
                    "All 9 distinct stacks stored in socket 0");
            for (int i = 0; i < 9; i++) {
                h.assertTrue(forge.job().sockets.get(0).stacks().get(i).getHoverName().getString().equals("NamedPlank-" + (i + 1)),
                        "Socket preserved metadata for stack " + (i + 1));
            }
            // Reload forge before draw and test draw + item save/load
            CompoundTag savedForge = forge.saveWithFullMetadata(level.registryAccess());
            level.removeBlockEntity(forgePos);
            forge = (SmithsForgeBlockEntity) BlockEntity.loadStatic(forgePos, level.getBlockState(forgePos), savedForge, level.registryAccess());
            level.setBlockEntity(forge);
            Arrays.fill(forge.job().heat, ThermalRules.LEGACY_HEAT);
            ForgeActions.draw(smith, forge, InteractionHand.MAIN_HAND, -1);
            Tag savedTongs = smith.getMainHandItem().save(level.registryAccess());
            ItemStack roundTrippedTongs = ItemStack.parseOptional(level.registryAccess(), (CompoundTag) savedTongs);
            smith.setItemInHand(InteractionHand.MAIN_HAND, roundTrippedTongs);
            WorkpieceData drawn = WorkpieceCodec.getHeld(roundTrippedTongs).orElseThrow();
            h.assertTrue(drawn.process().sockets.get(0).stacks().size() == 9, "Drawn workpiece kept all 9 stacks");
            int moltenBeforeRecycle = forge.moltenUnits();
            ForgeActions.recycle(smith, forge, InteractionHand.MAIN_HAND);
            ForgeActions.recycle(smith, forge, InteractionHand.MAIN_HAND);
            h.assertTrue(forge.moltenUnits() == moltenBeforeRecycle + drawn.recoverableNow(), "Recycle restored metal");
            for (int i = 1; i <= 9; i++) {
                String expectedName = "NamedPlank-" + i;
                h.assertTrue(allItemsIn(smith).stream().anyMatch(s -> s.is(Items.OAK_PLANKS) && s.getCount() == 1
                        && s.getHoverName().getString().equals(expectedName)), "Recycle refunded " + expectedName);
            }

            // A2: cancellation before draw refunds all 9 distinct stacks from job.escrow.
            ForgeActions.commit(smith, forge, InteractionHand.MAIN_HAND);
            h.assertTrue(forge.job() != null, "Second 9-stack job committed");
            ForgeActions.cancel(smith, forge);
            ForgeActions.cancel(smith, forge);
            h.assertTrue(forge.job() == null && forge.availableUnits() == forge.moltenUnits(), "Cancel released metal and job");
            for (int i = 1; i <= 9; i++) {
                String expectedName = "NamedPlank-" + i;
                h.assertTrue(allItemsIn(smith).stream().anyMatch(s -> s.is(Items.OAK_PLANKS) && s.getHoverName().getString().equals(expectedName)),
                        "Cancel refunded " + expectedName);
            }

            // B: 9 distinct fitting roles (all 9 sockets stored, fitted on anvil, and assembled cleanly).
            smith.getInventory().clearContent();
            smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.tongs(SmithingTier.NETHERITE)));
            SmithingRecipe nineRoles = SmithingData.current().recipe(ImmersiveSmithing.id("audit_nine_roles"));
            h.assertTrue(nineRoles != null, "audit_nine_roles loaded");
            int slot = 9;
            for (AuxiliaryIngredient aux : nineRoles.auxiliary()) {
                smith.getInventory().setItem(slot++, aux.displayStack());
            }
            forge = resetForge(h, level, SmithingRun.FORGE);
            forge.refundCast(9, IRON);
            SmithingRun.light(forge);
            forge.setPlan(nineRoles.getId());
            ForgeActions.commit(smith, forge, InteractionHand.MAIN_HAND);
            h.assertTrue(forge.job() != null && forge.job().sockets.size() == 9,
                    "All 9 socket roles preserved, got " + (forge.job() == null ? -1 : forge.job().sockets.size()));
            ForgeActions.cancel(smith, forge);
            ForgeActions.cancel(smith, forge);
            ItemStack finishedNine = SmithingRun.smith(h, smith, nineRoles, ItemStack.EMPTY);
            h.assertTrue(finishedNine.is(Items.IRON_SHOVEL), "9-role recipe smithed cleanly end-to-end");

            // C: merge identical stacks up to item maxStackSize (70 sticks -> 64 + 6).
            forge = resetForge(h, level, SmithingRun.FORGE);
            forge.refundCast(9, IRON);
            smith.getInventory().clearContent();
            smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.tongs(SmithingTier.NETHERITE)));
            smith.getInventory().setItem(1, new ItemStack(Items.STICK, 64));
            smith.getInventory().setItem(2, new ItemStack(Items.STICK, 6));
            forge.setPlan(ImmersiveSmithing.id("audit_merge_70"));
            ForgeActions.commit(smith, forge, InteractionHand.MAIN_HAND);
            h.assertTrue(forge.job() != null && forge.job().sockets.size() == 1, "Merged 70 sticks into one socket");
            List<ItemStack> mergedSticks = forge.job().sockets.get(0).stacks();
            int totalSticks = mergedSticks.stream().mapToInt(ItemStack::getCount).sum();
            h.assertTrue(mergedSticks.size() == 2 && totalSticks == 70
                    && mergedSticks.stream().allMatch(s -> s.getCount() <= s.getMaxStackSize()),
                    "Merged stack counts respect maxStackSize=64: " + mergedSticks);

            // D: consumed equipment base + normal fittings (base assimilated into target, sockets keep ONLY fittings).
            forge = resetForge(h, level, SmithingRun.FORGE);
            forge.refundCast(18, IRON);
            SmithingRun.light(forge);
            smith.getInventory().clearContent();
            smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.tongs(SmithingTier.NETHERITE)));
            ItemStack oldShovel = named(Items.IRON_SHOVEL, "Relic Shovel", 1);
            oldShovel.setDamageValue(50);
            Holder<Enchantment> eff = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY);
            oldShovel.enchant(eff, 2);
            smith.getInventory().setItem(1, oldShovel);
            smith.getInventory().setItem(2, named(Items.OAK_PLANKS, "FitOak", 1));
            smith.getInventory().setItem(3, named(Items.BIRCH_PLANKS, "FitBirch", 1));
            forge.setPlan(ImmersiveSmithing.id("audit_base_plus_fittings"));
            ForgeActions.commit(smith, forge, InteractionHand.MAIN_HAND);
            h.assertTrue(forge.job() != null && forge.job().escrow.size() == 3 && forge.job().sockets.size() == 2,
                    "Base+fittings escrowed 3 items and exposed 2 fitting sockets");
            h.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(eff, forge.job().target) == 2
                    && forge.job().target.getHoverName().getString().equals("Relic Shovel"),
                    "Assimilated equipment base kept metadata on target");
            Arrays.fill(forge.job().heat, ThermalRules.LEGACY_HEAT);
            ForgeActions.draw(smith, forge, InteractionHand.MAIN_HAND, -1);
            ForgeActions.recycle(smith, forge, InteractionHand.MAIN_HAND);
            ForgeActions.recycle(smith, forge, InteractionHand.MAIN_HAND);
            h.assertTrue(smith.getInventory().countItem(Items.IRON_SHOVEL) == 0, "Consumed base is NOT refunded after draw/recycle");
            h.assertTrue(allItemsIn(smith).stream().anyMatch(s -> s.getHoverName().getString().equals("FitOak")), "FitOak refunded");
            h.assertTrue(allItemsIn(smith).stream().anyMatch(s -> s.getHoverName().getString().equals("FitBirch")), "FitBirch refunded");

            // E: representation overflow (>64 escrow/sockets) gives specific refusal BEFORE taking inventory or reserving metal.
            forge = resetForge(h, level, SmithingRun.FORGE);
            forge.refundCast(9, IRON);
            smith.getInventory().clearContent();
            smith.clearMessages();
            smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.tongs(SmithingTier.NETHERITE)));
            smith.getInventory().setItem(1, new ItemStack(Items.STICK, 64));
            smith.getInventory().setItem(2, new ItemStack(Items.STICK, 1));
            forge.setPlan(ImmersiveSmithing.id("audit_65_roles"));
            ForgeActions.commit(smith, forge, InteractionHand.MAIN_HAND);
            h.assertTrue(forge.job() == null && forge.availableUnits() == 9, "Overflow refused before reserving metal or job");
            h.assertTrue(smith.getInventory().countItem(Items.STICK) == 65, "Overflow refused before taking any inventory items");
            h.assertTrue(smith.toldKeys.contains("too_many_components"), "Specific refusal too_many_components sent: " + smith.toldKeys);
        }
        h.succeed();
    }

    // ---------------------------------------------------------------- Defect 2

    @GameTest(template = "empty", batch = "audit_reload")
    public static void auxAllocationOrderIndependentAcrossAllStages(GameTestHelper h) throws Exception {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        try (AutoCloseable ignored = loadTemporaryDatapack(server, "audit_defect2", pack -> {
            Path recipes = pack.resolve("data/immersive_smithing/recipe");
            Files.createDirectories(recipes);
            Files.writeString(recipes.resolve("audit_overlap.json"), """
                    {
                      "type": "immersive_smithing:smithing",
                      "material": "minecraft:iron",
                      "metal_units": 9,
                      "auxiliary": [
                        { "ingredient": { "tag": "minecraft:planks" }, "count": 1 },
                        { "ingredient": { "item": "minecraft:oak_planks" }, "count": 1 }
                      ],
                      "result": { "id": "minecraft:iron_shovel" },
                      "forge_pattern": "immersive_smithing:standard",
                      "anvil_pattern": "immersive_smithing:shovel"
                    }
                    """, StandardCharsets.UTF_8);
        })) {
            SmithingRecipe overlap = SmithingData.current().recipe(ImmersiveSmithing.id("audit_overlap"));
            h.assertTrue(overlap != null, "audit_overlap recipe loaded");
            BlockPos forgePos = h.absolutePos(SmithingRun.FORGE);
            h.setBlock(SmithingRun.FORGE, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
            SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) level.getBlockEntity(forgePos);
            forge.refundCast(9, IRON);
            ProcessProfile profile = ProcessResolver.resolve(overlap);

            for (boolean oakFirst : new boolean[]{true, false}) {
                Smith smith = new Smith(h, SmithingRun.FORGE);
                smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.tongs(SmithingTier.NETHERITE)));
                smith.getInventory().setItem(1, new ItemStack(oakFirst ? Items.OAK_PLANKS : Items.BIRCH_PLANKS));
                smith.getInventory().setItem(2, new ItemStack(oakFirst ? Items.BIRCH_PLANKS : Items.OAK_PLANKS));
                int protectedSlot = ForgeRecipeSelection.protectedSlot(smith, InteractionHand.MAIN_HAND);
                h.assertTrue(AuxInventory.hasAll(smith, overlap.auxiliary(), protectedSlot), "hasAll true for oakFirst=" + oakFirst);
                h.assertTrue(AuxInventory.firstMissing(smith, overlap.auxiliary(), protectedSlot).isEmpty(), "firstMissing empty for oakFirst=" + oakFirst);
                ForgeRecipeSelection.Offer offer = ForgeRecipeSelection.offers(smith, forge, protectedSlot).stream()
                        .filter(o -> o.recipe().getId().equals(overlap.getId())).findFirst().orElseThrow();
                h.assertTrue(offer.selectable(), "Book offer selectable for oakFirst=" + oakFirst);
                List<ItemStack> preview = AuxInventory.preview(smith, overlap.auxiliary(), protectedSlot).orElseThrow();
                h.assertTrue(EscrowInputs.bind(overlap, preview).isPresent(), "EscrowInputs.bind succeeds for preview");
                List<ProcessState.Socket> previewSockets = ProcessResolver.sockets(overlap, preview, profile);
                h.assertTrue(previewSockets.size() == 2
                        && previewSockets.get(0).stacks().get(0).is(Items.BIRCH_PLANKS)
                        && previewSockets.get(1).stacks().get(0).is(Items.OAK_PLANKS),
                        "Sockets deterministically assign Birch->#planks, Oak->oak_planks");
                List<ItemStack> taken = AuxInventory.take(smith, overlap.auxiliary(), protectedSlot);
                h.assertTrue(taken != null && taken.size() == 2, "take removed 2 stacks");
                h.assertTrue(EscrowInputs.bind(overlap, taken).isPresent(), "EscrowInputs.bind agrees with take");
                h.assertTrue(ResultAssembler.assemble(overlap, taken).isPresent(), "ResultAssembler agrees");
                h.assertTrue(ResultAssembler.recovery(overlap, taken, overlap.metalUnits()) == overlap.metalUnits(), "Recovery agrees");
            }

            SmithingRecipe equalOverlap = new SmithingRecipe(
                    ImmersiveSmithing.id("equal_overlap"), IRON, 9,
                    List.of(new AuxiliaryIngredient(Ingredient.of(Items.OAK_PLANKS, Items.BIRCH_PLANKS), 1),
                            new AuxiliaryIngredient(Ingredient.of(Items.BIRCH_PLANKS, Items.SPRUCE_PLANKS), 1)),
                    new ItemStack(Items.IRON_SHOVEL), ForgePattern.STANDARD, null, false, null);
            Smith equalSmith = new Smith(h, SmithingRun.FORGE);
            equalSmith.getInventory().setItem(0, new ItemStack(Items.BIRCH_PLANKS));
            equalSmith.getInventory().setItem(1, new ItemStack(Items.OAK_PLANKS));
            h.assertTrue(AuxInventory.hasAll(equalSmith, equalOverlap.auxiliary(), -1),
                    "Overlapping equal-size tags resolve Birch->role1, Oak->role0");

            SmithingRecipe splitAndOffhand = new SmithingRecipe(
                    ImmersiveSmithing.id("split_offhand"), IRON, 9,
                    List.of(new AuxiliaryIngredient(Ingredient.of(Items.OAK_PLANKS), 4),
                            new AuxiliaryIngredient(Ingredient.of(ItemTags.PLANKS), 1)),
                    new ItemStack(Items.IRON_SHOVEL), ForgePattern.STANDARD, null, false, null);
            Smith splitSmith = new Smith(h, SmithingRun.FORGE);
            splitSmith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_PLANKS, 2));
            splitSmith.getInventory().setItem(5, new ItemStack(Items.OAK_PLANKS, 2));
            splitSmith.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BIRCH_PLANKS, 1));
            int mainSlot = ForgeRecipeSelection.protectedSlot(splitSmith, InteractionHand.MAIN_HAND);
            h.assertTrue(mainSlot == -1, "Non-tongs main hand is NOT protected");
            List<ItemStack> splitTaken = AuxInventory.take(splitSmith, splitAndOffhand.auxiliary(), mainSlot);
            h.assertTrue(splitTaken != null && splitSmith.getMainHandItem().isEmpty() && splitSmith.getOffhandItem().isEmpty(),
                    "Split counts and offhand slot consumed cleanly");

            SmithingRecipe equipRecipe = new SmithingRecipe(
                    ImmersiveSmithing.id("equip_alloc"), IRON, 9,
                    List.of(new AuxiliaryIngredient(Ingredient.of(Items.IRON_SHOVEL), 1, true)),
                    new ItemStack(Items.IRON_SHOVEL), ForgePattern.STANDARD, null, false, null);
            Smith equipSmith = new Smith(h, SmithingRun.FORGE);
            ItemStack damaged = named(Items.IRON_SHOVEL, "NamedTool", 1);
            damaged.setDamageValue(42);
            equipSmith.getInventory().setItem(4, damaged);
            List<ItemStack> equipTaken = AuxInventory.take(equipSmith, equipRecipe.auxiliary(), -1);
            h.assertTrue(equipTaken != null && equipTaken.size() == 1 && equipTaken.get(0).getDamageValue() == 42
                    && equipTaken.get(0).getHoverName().getString().equals("NamedTool"),
                    "Damaged named equipment base matches and retains metadata");

            Smith failSmith = new Smith(h, SmithingRun.FORGE);
            failSmith.getInventory().setItem(1, named(Items.BIRCH_PLANKS, "KeepBirch", 1));
            failSmith.getInventory().setItem(2, named(Items.SPRUCE_PLANKS, "KeepSpruce", 1));
            h.assertTrue(!AuxInventory.hasAll(failSmith, overlap.auxiliary(), -1), "Unsatisfiable returns false");
            h.assertTrue(AuxInventory.firstMissing(failSmith, overlap.auxiliary(), -1)
                    .map(a -> a.ingredient().test(new ItemStack(Items.OAK_PLANKS))).orElse(false),
                    "firstMissing reports Oak Planks");
            h.assertTrue(AuxInventory.take(failSmith, overlap.auxiliary(), -1) == null, "Unsatisfiable take returns null");
            h.assertTrue(failSmith.getInventory().getItem(1).getHoverName().getString().equals("KeepBirch")
                    && failSmith.getInventory().getItem(2).getHoverName().getString().equals("KeepSpruce"),
                    "Unsatisfiable inventory stays completely intact");
        }
        h.succeed();
    }

    // ---------------------------------------------------------------- Defect 3

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void secondSmithTakeoverDoesNotRestartOwnerPriority(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos forgePos = h.absolutePos(SmithingRun.FORGE);
        h.setBlock(SmithingRun.FORGE, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) level.getBlockEntity(forgePos);
        forge.refundCast(36, IRON);
        SmithingRun.light(forge);

        Smith smithA = new Smith(h, SmithingRun.FORGE);
        Smith smithB = new Smith(h, SmithingRun.FORGE);
        smithA.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.tongs(SmithingTier.NETHERITE)));
        smithA.getInventory().setItem(1, new ItemStack(Items.STICK, 2));
        smithB.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.tongs(SmithingTier.NETHERITE)));

        SmithingRecipe sword = SmithingRun.recipe(Items.IRON_SWORD);
        forge.setPlan(sword.getId());
        ForgeActions.commit(smithA, forge, InteractionHand.MAIN_HAND);
        h.assertTrue(forge.job() != null && forge.job().owner.equals(smithA.getUUID()), "smithA owns committed job");
        long t0 = forge.job().lastTouch;

        var cfg = TestSupport.isolateServerConfig();
        int origPriority = ServerConfig.WORK_JOB_PRIORITY_SECONDS.get();
        ServerConfig.WORK_JOB_PRIORITY_SECONDS.set(1);
        try {
            smithB.clearMessages();
            ForgeActions.pump(smithB, forge, 1);
            ForgeActions.turn(smithB, forge, 0, 2);
            ForgeActions.draw(smithB, forge, InteractionHand.MAIN_HAND, 3);
            ForgeActions.cancel(smithB, forge);
            h.assertTrue(forge.job().lastTouch == t0, "Early pump/turn/draw/cancel by smithB must not touch lastTouch");
            h.assertTrue(smithB.toldKeys.contains("job_owned"), "smithB refused with job_owned during priority window");
        } finally {
            ServerConfig.WORK_JOB_PRIORITY_SECONDS.set(origPriority);
            TestSupport.restoreServerConfig(cfg);
        }

        h.runAfterDelay(25, () -> {
            var cfg2 = TestSupport.isolateServerConfig();
            int orig2 = ServerConfig.WORK_JOB_PRIORITY_SECONDS.get();
            ServerConfig.WORK_JOB_PRIORITY_SECONDS.set(1);
            try {
                SmithsForgeBlockEntity liveForge = (SmithsForgeBlockEntity) level.getBlockEntity(forgePos);
                h.assertTrue(liveForge != null && liveForge.job() != null, "Job still present after delay");
                h.assertTrue(ForgeActions.mayWork(smithB, liveForge.job()), "Priority expired after 25 ticks");
                long touchBeforeTakeover = liveForge.job().lastTouch;

                ForgeActions.pump(smithB, liveForge, 10);
                ForgeActions.turn(smithB, liveForge, 0, 11);
                h.assertTrue(liveForge.job().owner.equals(smithA.getUUID()), "Takeover keeps original owner A");
                h.assertTrue(liveForge.job().lastTouch == touchBeforeTakeover, "B pumping/turning does not restart A's priority window");
                h.assertTrue(ForgeActions.mayWork(smithB, liveForge.job()), "B can still draw after turning");

                CompoundTag saved = liveForge.saveWithFullMetadata(level.registryAccess());
                level.removeBlockEntity(forgePos);
                liveForge = (SmithsForgeBlockEntity) BlockEntity.loadStatic(forgePos, level.getBlockState(forgePos), saved, level.registryAccess());
                level.setBlockEntity(liveForge);
                h.assertTrue(liveForge.job() != null && liveForge.job().lastTouch == touchBeforeTakeover, "Reload preserved lastTouch");
                h.assertTrue(ForgeActions.mayWork(smithB, liveForge.job()), "Reloaded station allows B to draw");

                Arrays.fill(liveForge.job().heat, ThermalRules.LEGACY_HEAT);
                ForgeActions.draw(smithB, liveForge, InteractionHand.MAIN_HAND, 12);
                h.assertTrue(liveForge.job() == null && WorkpieceCodec.isHolding(smithB.getMainHandItem()), "B drew the billet cleanly");

                liveForge.setPlan(sword.getId());
                ForgeActions.commit(smithA, liveForge, InteractionHand.MAIN_HAND);
                h.assertTrue(liveForge.job() != null, "Second job committed by A");
                liveForge.job().lastTouch = level.getGameTime() - 30;
                h.assertTrue(ForgeActions.mayWork(smithB, liveForge.job()), "B eligible once expired");
                ForgeActions.turn(smithA, liveForge, 0, 13);
                h.assertTrue(!ForgeActions.mayWork(smithB, liveForge.job()), "A returning and turning refreshes A's priority");

                liveForge.job().lastTouch = level.getGameTime() - 30;
                ForgeActions.cancel(smithB, liveForge);
                ForgeActions.cancel(smithB, liveForge);
                int droppedSticks = level.getEntitiesOfClass(ItemEntity.class, new AABB(forgePos).inflate(2)).stream()
                        .mapToInt(e -> e.getItem().is(Items.STICK) ? e.getItem().getCount() : 0).sum();
                h.assertTrue(liveForge.job() == null && smithB.getInventory().countItem(Items.STICK) == 0
                        && smithA.getInventory().countItem(Items.STICK) == 0 && droppedSticks == 1,
                        "Expired takeover cancel drops escrow cleanly at station without giving to non-owner");
                h.succeed();
            } finally {
                ServerConfig.WORK_JOB_PRIORITY_SECONDS.set(orig2);
                TestSupport.restoreServerConfig(cfg2);
            }
        });
    }

    // ---------------------------------------------------------------- Defect 4

    @GameTest(template = "empty")
    public static void workViewAndWorldViewCommitResolveTongsHandAndProtectSlot(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos forgePos = h.absolutePos(SmithingRun.FORGE);
        h.setBlock(SmithingRun.FORGE, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) level.getBlockEntity(forgePos);
        forge.refundCast(72, IRON);
        SmithingRecipe sword = SmithingRun.recipe(Items.IRON_SWORD);

        Smith smith = new Smith(h, SmithingRun.FORGE);

        smith.getInventory().clearContent();
        smith.clearMessages();
        smith.getInventory().selected = 2;
        smith.getInventory().setItem(2, new ItemStack(Items.STICK, 1));
        smith.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.tongs(SmithingTier.NETHERITE)));
        int tongsSlot = ForgeRecipeSelection.protectedSlot(smith, InteractionHand.OFF_HAND);
        h.assertTrue(tongsSlot == 40, "Offhand tongs protects slot 40, leaving main-hand slot 2 available");
        h.assertTrue(ForgeRecipeSelection.eligible(smith, forge, tongsSlot).stream().anyMatch(r -> r.getId().equals(sword.getId())),
                "Book selection agrees stick in main hand is available");

        forge.setPlan(sword.getId());
        SmithingActionService.handle(smith, new WorkActionPacket(forgePos, forge.instanceId(), WorkAction.BOOK,
                SEQUENCE.incrementAndGet(), -1, 0F, 0F, 0));
        SmithingActionService.handle(smith, new WorkActionPacket(forgePos, forge.instanceId(), WorkAction.COMMIT,
                SEQUENCE.incrementAndGet(), -1, 0F, 0F, 0));
        WorkLeases.release(smith, null);
        h.assertTrue(forge.job() != null && smith.getInventory().countItem(Items.STICK) == 0,
                "Work-view COMMIT with offhand tongs used main-hand stick");
        ForgeActions.cancel(smith, forge);
        ForgeActions.cancel(smith, forge);

        smith.getInventory().clearContent();
        smith.getInventory().selected = 2;
        smith.getInventory().setItem(2, new ItemStack(Items.STICK, 1));
        smith.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.tongs(SmithingTier.NETHERITE)));
        BlockState state = level.getBlockState(forgePos);
        Vec3 trayWorld = StationLayout.toWorld(forgePos, state.getValue(SmithsForgeBlock.FACING), StationLayout.TRAY_CENTER);
        state.useItemOn(smith.getMainHandItem(), level, smith, InteractionHand.MAIN_HAND,
                new BlockHitResult(trayWorld, Direction.UP, forgePos, false));
        h.assertTrue(forge.job() != null && smith.getInventory().countItem(Items.STICK) == 0
                && !smith.toldKeys.contains("fuel_goes_below"),
                "World-view click on tray with offhand tongs committed using main-hand stick");
        ForgeActions.cancel(smith, forge);
        ForgeActions.cancel(smith, forge);

        smith.getInventory().clearContent();
        smith.getInventory().selected = 0;
        smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.tongs(SmithingTier.NETHERITE)));
        smith.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STICK, 1));
        forge.setPlan(sword.getId());
        SmithingActionService.handle(smith, new WorkActionPacket(forgePos, forge.instanceId(), WorkAction.COMMIT,
                SEQUENCE.incrementAndGet(), -1, 0F, 0F, 0));
        WorkLeases.release(smith, null);
        h.assertTrue(forge.job() != null && smith.getInventory().countItem(Items.STICK) == 0,
                "Work-view COMMIT with main-hand tongs used offhand stick");

        Arrays.fill(forge.job().heat, ThermalRules.LEGACY_HEAT);
        ForgeActions.draw(smith, forge, InteractionHand.MAIN_HAND, -1);
        ItemStack loadedTongs = smith.getMainHandItem().copy();
        smith.setItemInHand(InteractionHand.MAIN_HAND, loadedTongs);
        smith.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        smith.getInventory().setItem(5, new ItemStack(Items.STICK, 1));
        smith.clearMessages();
        int availBefore = forge.availableUnits();
        forge.setPlan(sword.getId());
        SmithingActionService.handle(smith, new WorkActionPacket(forgePos, forge.instanceId(), WorkAction.COMMIT,
                SEQUENCE.incrementAndGet(), -1, 0F, 0F, 0));
        WorkLeases.release(smith, null);
        h.assertTrue(forge.job() == null && forge.availableUnits() == availBefore && smith.getInventory().countItem(Items.STICK) == 1,
                "Loaded tongs cannot commit");
        h.assertTrue(smith.toldKeys.contains("empty_tongs_needed"), "Loaded tongs commit refused with empty_tongs_needed");

        smith.getInventory().clearContent();
        smith.getInventory().setItem(5, new ItemStack(Items.STICK, 1));
        smith.clearMessages();
        SmithingActionService.handle(smith, new WorkActionPacket(forgePos, forge.instanceId(), WorkAction.BOOK,
                SEQUENCE.incrementAndGet(), -1, 0F, 0F, 0));
        h.assertTrue(!smith.toldKeys.contains("empty_tongs_needed"), "Empty-hand book browsing still succeeds");
        SmithingActionService.handle(smith, new WorkActionPacket(forgePos, forge.instanceId(), WorkAction.COMMIT,
                SEQUENCE.incrementAndGet(), -1, 0F, 0F, 0));
        WorkLeases.release(smith, null);
        h.assertTrue(forge.job() == null && smith.toldKeys.contains("empty_tongs_needed"), "Empty-hand commit refuses with empty_tongs_needed");

        smith.getInventory().clearContent();
        smith.getInventory().selected = 1;
        smith.getInventory().setItem(1, new ItemStack(Items.DIRT));
        smith.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.tongs(SmithingTier.NETHERITE)));
        ForgeActions.pinPlan(smith, forge, sword);
        smith.getInventory().selected = 4;
        smith.getInventory().setItem(4, new ItemStack(Items.STICK, 1));
        SmithingActionService.handle(smith, new WorkActionPacket(forgePos, forge.instanceId(), WorkAction.COMMIT,
                SEQUENCE.incrementAndGet(), -1, 0F, 0F, 0));
        WorkLeases.release(smith, null);
        h.assertTrue(forge.job() != null && smith.getInventory().getItem(4).isEmpty(),
                "Changing selected slot between pin and commit protects actual tongs hand and consumes newly selected stick");
        h.succeed();
    }

    // ---------------------------------------------------------------- NeoForge Serialization & Persistence

    @GameTest(template = "empty", timeoutTicks = 400, batch = "audit_reload")
    public static void recipeSerializerPreservesProvenanceAndStreamOmitsIt(GameTestHelper h) throws Exception {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        RegistryAccess registries = level.registryAccess();
        DynamicOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registries);

        // Derived-only provenance round-trips through JSON RegistryOps and is omitted over STREAM_CODEC.
        JsonElement derivedJson = JsonParser.parseString("""
                {
                  "type": "immersive_smithing:smithing",
                  "material": "minecraft:iron",
                  "metal_units": 18,
                  "auxiliary": [
                    { "ingredient": { "item": "minecraft:stick" }, "count": 3 }
                  ],
                  "result": { "id": "minecraft:iron_sword" },
                  "forge_pattern": "immersive_smithing:standard",
                  "anvil_pattern": "immersive_smithing:sword",
                  "derived_from": ["epicfight:iron_spear"]
                }
                """);
        SmithingRecipe decoded = SmithingRecipeSerializer.CODEC.codec().parse(ops, derivedJson).getOrThrow();
        decoded.setId(ImmersiveSmithing.id("test_derived"));
        JsonElement encoded = SmithingRecipeSerializer.CODEC.codec().encodeStart(ops, decoded).getOrThrow();
        SmithingRecipe roundTripped = SmithingRecipeSerializer.CODEC.codec().parse(ops, encoded).getOrThrow();
        h.assertTrue(roundTripped.derivedFrom().equals(List.of(ResourceLocation.fromNamespaceAndPath("epicfight", "iron_spear"))),
                "Codec encode->decode preserved derived_from, got " + roundTripped.derivedFrom());

        // Replaces-only and both lists together round-trip accurately.
        JsonElement bothJson = JsonParser.parseString("""
                {
                  "type": "immersive_smithing:smithing",
                  "material": "minecraft:iron",
                  "metal_units": 18,
                  "auxiliary": [
                    { "ingredient": { "item": "minecraft:stick" }, "count": 1 }
                  ],
                  "result": { "id": "minecraft:iron_sword" },
                  "forge_pattern": "immersive_smithing:standard",
                  "anvil_pattern": "immersive_smithing:sword",
                  "replaces": ["minecraft:iron_sword"],
                  "derived_from": ["epicfight:iron_spear", "minecraft:iron_axe"]
                }
                """);
        SmithingRecipe bothDecoded = SmithingRecipeSerializer.CODEC.codec().parse(ops, bothJson).getOrThrow();
        bothDecoded.setId(ImmersiveSmithing.id("test_both"));
        JsonElement bothEncoded = SmithingRecipeSerializer.CODEC.codec().encodeStart(ops, bothDecoded).getOrThrow();
        SmithingRecipe bothRt = SmithingRecipeSerializer.CODEC.codec().parse(ops, bothEncoded).getOrThrow();
        h.assertTrue(bothRt.replaces().equals(List.of(ResourceLocation.fromNamespaceAndPath("minecraft", "iron_sword")))
                && bothRt.derivedFrom().size() == 2, "Both replaces and derived_from round-tripped");

        // STREAM_CODEC omits server-only provenance while preserving display/result/units.
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        SmithingRecipeSerializer.STREAM_CODEC.encode(buf, bothRt);
        SmithingRecipe clientCopy = SmithingRecipeSerializer.STREAM_CODEC.decode(buf);
        h.assertTrue(clientCopy.replaces().isEmpty() && clientCopy.derivedFrom().isEmpty(),
                "Network STREAM_CODEC keeps provenance server-only");
        h.assertTrue(clientCopy.metalUnits() == 18 && clientCopy.result().is(Items.IRON_SWORD),
                "Network STREAM_CODEC preserves client recipe fields");

        // When Epic Fight is loaded, round-trip the actual shipped epicfight/iron_spear.json resource.
        if (ModList.get().isLoaded("epicfight")) {
            try (InputStream in = SmithingRecipeSerializer.class.getResourceAsStream("/data/immersive_smithing/recipe/compat/epicfight/iron_spear.json")) {
                h.assertTrue(in != null, "Shipped epicfight/iron_spear.json fixture present");
                JsonElement spearJson = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                SmithingRecipe spear = SmithingRecipeSerializer.CODEC.codec().parse(ops, spearJson).getOrThrow();
                JsonElement spearOut = SmithingRecipeSerializer.CODEC.codec().encodeStart(ops, spear).getOrThrow();
                SmithingRecipe spearRt = SmithingRecipeSerializer.CODEC.codec().parse(ops, spearOut).getOrThrow();
                h.assertTrue(spearRt.derivedFrom().equals(List.of(ResourceLocation.fromNamespaceAndPath("epicfight", "iron_spear"))),
                        "Shipped Epic Fight spear fixture round-trips derived_from cleanly");
            }
        }

        // Removing a native source recipe removes the derived smithing alternative on datapack reload.
        PackRepository repo = server.getPackRepository();
        Collection<String> before = List.copyOf(repo.getSelectedIds());
        Path packDir = server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("audit_derived_removal");
        try {
            deleteRecursively(packDir);
            Files.createDirectories(packDir.resolve("data/immersive_smithing/recipe"));
            Files.writeString(packDir.resolve("pack.mcmeta"), """
                    { "pack": { "pack_format": 48, "description": "Derived Removal Audit" } }
                    """, StandardCharsets.UTF_8);
            Path nativeFile = packDir.resolve("data/immersive_smithing/recipe/audit_temp_native_shovel.json");
            Files.writeString(nativeFile, """
                    {
                      "type": "minecraft:crafting_shapeless",
                      "category": "equipment",
                      "ingredients": [
                        { "item": "minecraft:iron_ingot" },
                        { "item": "minecraft:stick" }
                      ],
                      "result": { "id": "minecraft:iron_shovel", "count": 1 }
                    }
                    """, StandardCharsets.UTF_8);
            Files.writeString(packDir.resolve("data/immersive_smithing/recipe/audit_derived_from_native.json"), """
                    {
                      "type": "immersive_smithing:smithing",
                      "material": "minecraft:iron",
                      "metal_units": 9,
                      "auxiliary": [
                        { "ingredient": { "item": "minecraft:stick" }, "count": 1 }
                      ],
                      "result": { "id": "minecraft:iron_shovel" },
                      "forge_pattern": "immersive_smithing:standard",
                      "anvil_pattern": "immersive_smithing:shovel",
                      "derived_from": ["immersive_smithing:audit_temp_native_shovel"]
                    }
                    """, StandardCharsets.UTF_8);
            repo.reload();
            List<String> selected = new ArrayList<>(before);
            selected.add("file/audit_derived_removal");
            repo.setSelected(selected);
            reloadPack(server);
            h.assertTrue(SmithingData.current().recipe(ImmersiveSmithing.id("audit_derived_from_native")) != null,
                    "Derived recipe is active while native source exists");

            Files.deleteIfExists(nativeFile);
            reloadPack(server);
            h.assertTrue(SmithingData.current().recipe(ImmersiveSmithing.id("audit_derived_from_native")) == null,
                    "Removing native source removes derived smithing alternative after reload");
        } finally {
            deleteRecursively(packDir);
            repo.reload();
            repo.setSelected(before);
            reloadPack(server);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void heldWorkpieceCodecPreservesMissingModItemsAndAutoRecovers(GameTestHelper h) {
        RegistryAccess registries = h.getLevel().registryAccess();
        DynamicOps<Tag> nbtOps = RegistryOps.create(NbtOps.INSTANCE, registries);

        SmithingRecipe sword = SmithingRun.recipe(Items.IRON_SWORD);
        ProcessProfile profile = ProcessResolver.resolve(sword);
        ProcessState.Socket socket = new ProcessState.Socket("handle", List.of(new ItemStack(Items.STICK, 1)), false);
        ProcessState ps = ProcessState.fresh(profile, ProcessResolver.thermal(IRON, profile), 1000, List.of(socket));
        ps.work[0] = 65;
        WorkpieceData wp = new WorkpieceData(named(Items.IRON_SWORD, "Modded Blade", 1),
                sword.getId(), IRON, 18, -1, -1, false, ImmersiveSmithing.id("sword"), 18, ps);

        CompoundTag encoded = (CompoundTag) HeldWorkpiece.CODEC.encodeStart(nbtOps, HeldWorkpiece.of(wp)).getOrThrow();
        CompoundTag mutated = encoded.copy();
        mutated.getCompound("target").putString("id", "uninstalled_mod:lost_halberd");
        mutated.getList("sockets", Tag.TAG_COMPOUND).getCompound(0)
                .getList("stacks", Tag.TAG_COMPOUND).getCompound(0)
                .putString("id", "uninstalled_mod:lost_haft");

        HeldWorkpiece unloaded = HeldWorkpiece.CODEC.parse(nbtOps, mutated).getOrThrow();
        h.assertTrue(!unloaded.isDecoded() && unloaded.raw() != null, "Missing-mod HeldWorkpiece falls back cleanly to raw");
        CompoundTag reEncoded = (CompoundTag) HeldWorkpiece.CODEC.encodeStart(nbtOps, unloaded).getOrThrow();
        CompoundTag raw = reEncoded.getCompound("unreadable_raw");
        h.assertTrue(raw.getCompound("TargetStack").getString("id").equals("uninstalled_mod:lost_halberd"),
                "Preserved missing-mod TargetStack ID");
        h.assertTrue(raw.getCompound("Process").getList("Sockets", Tag.TAG_COMPOUND).getCompound(0)
                .getList("Stacks", Tag.TAG_COMPOUND).getCompound(0).getString("id").equals("uninstalled_mod:lost_haft"),
                "Preserved missing-mod socket item ID");

        CompoundTag restoredInput = reEncoded.copy();
        CompoundTag rawCopy = restoredInput.getCompound("unreadable_raw");
        rawCopy.getCompound("TargetStack").putString("id", "minecraft:iron_sword");
        rawCopy.getCompound("Process").getList("Sockets", Tag.TAG_COMPOUND).getCompound(0)
                .getList("Stacks", Tag.TAG_COMPOUND).getCompound(0).putString("id", "minecraft:stick");

        HeldWorkpiece recovered = HeldWorkpiece.CODEC.parse(nbtOps, restoredInput).getOrThrow();
        h.assertTrue(recovered.isDecoded() && recovered.data() != null, "HeldWorkpiece auto-recovers once missing IDs return");
        h.assertTrue(recovered.data().target().is(Items.IRON_SWORD)
                && recovered.data().process().sockets.get(0).stacks().get(0).is(Items.STICK)
                && recovered.data().process().work[0] == 65,
                "Recovered workpiece preserves target, socket, and work progress");
        h.succeed();
    }

    // ---------------------------------------------------------------- Wider Audit

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void survivalIronSwordLifecycleReloadCollectAndRefine(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos forgePos = h.absolutePos(SmithingRun.FORGE);
        BlockPos anvilPos = h.absolutePos(SmithingRun.ANVIL);
        BlockPos troughPos = h.absolutePos(SmithingRun.TROUGH);
        BlockPos stonePos = h.absolutePos(new BlockPos(3, 1, 3));
        h.setBlock(SmithingRun.FORGE, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        h.setBlock(SmithingRun.ANVIL, ModBlocks.SMITHS_ANVIL.get().defaultBlockState());
        h.setBlock(SmithingRun.TROUGH, ModBlocks.SMITHS_TROUGH.get().defaultBlockState());
        h.setBlock(new BlockPos(3, 1, 3), ModBlocks.SMITHS_GRINDSTONE.get().defaultBlockState());

        SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) level.getBlockEntity(forgePos);
        SmithsAnvilBlockEntity anvil = (SmithsAnvilBlockEntity) level.getBlockEntity(anvilPos);
        SmithsTroughBlockEntity trough = (SmithsTroughBlockEntity) level.getBlockEntity(troughPos);
        SmithsGrindstoneBlockEntity stone = (SmithsGrindstoneBlockEntity) level.getBlockEntity(stonePos);

        Smith smith = new Smith(h, SmithingRun.FORGE);
        smith.setGameMode(GameType.SURVIVAL);
        smith.giveExperienceLevels(30);

        h.assertTrue(forge.insertMetal(new ItemStack(Items.IRON_INGOT, 2), 2, false, null) == 2, "Inserted 2 iron ingots");
        h.assertTrue(forge.insertFuel(new ItemStack(Items.COAL, 16), 16, false, null) == 16, "Inserted coal");
        forge.ignite();
        int maxMeltTicks = forge.requiredMeltTicks() + 10;
        SmithingRun.tick(h, forge, maxMeltTicks);
        h.assertTrue(forge.moltenUnits() == 18 && forge.deposits().isEmpty(), "Ingots melted cleanly into 18 units");

        BlockEvent.BreakEvent occupiedForgeBreak = new BlockEvent.BreakEvent(level, forgePos, level.getBlockState(forgePos), smith);
        NeoForge.EVENT_BUS.post(occupiedForgeBreak);
        h.assertTrue(occupiedForgeBreak.isCanceled(), "Occupied forge cannot be broken in survival");

        SmithingRecipe sword = SmithingRun.recipe(Items.IRON_SWORD);
        smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.tongs(SmithingTier.NETHERITE)));
        smith.getInventory().setItem(9, new ItemStack(Items.STICK, 1));
        forge.setPlan(sword.getId());
        ForgeActions.commit(smith, forge, InteractionHand.MAIN_HAND);
        SmithingRun.heatEvenly(h, smith, forge);
        ForgeActions.draw(smith, forge, InteractionHand.MAIN_HAND, -1);

        CompoundTag savedForge = forge.saveWithFullMetadata(level.registryAccess());
        level.removeBlockEntity(forgePos);
        forge = (SmithsForgeBlockEntity) BlockEntity.loadStatic(forgePos, level.getBlockState(forgePos), savedForge, level.registryAccess());
        level.setBlockEntity(forge);

        AnvilActions.place(smith, anvil, InteractionHand.MAIN_HAND);
        CompoundTag savedAnvil = anvil.saveWithFullMetadata(level.registryAccess());
        level.removeBlockEntity(anvilPos);
        anvil = (SmithsAnvilBlockEntity) BlockEntity.loadStatic(anvilPos, level.getBlockState(anvilPos), savedAnvil, level.registryAccess());
        level.setBlockEntity(anvil);
        h.assertTrue(anvil.hasWorkpiece(), "Anvil piece survives save/reload");

        SmithingRun.shape(h, smith, forge, anvil);
        ItemStack tongsWithShaped = smith.getOffhandItem();
        smith.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        smith.setItemInHand(InteractionHand.MAIN_HAND, tongsWithShaped);
        AnvilActions.take(smith, anvil, InteractionHand.MAIN_HAND);
        trough.addBucket();
        SmithingRun.quench(h, smith, trough);
        AnvilActions.place(smith, anvil, InteractionHand.MAIN_HAND);
        AnvilActions.fit(smith, anvil, -1, 0);
        h.assertTrue(anvil.hasOutput(), "Completed iron sword resting on anvil");

        for (int i = 0; i < 36; i++) smith.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
        smith.clearMessages();
        AnvilActions.collect(smith, anvil);
        h.assertTrue(anvil.hasOutput() && smith.toldKeys.contains("inventory_full_collect"),
                "Full inventory refuses collect cleanly without losing finished output");

        smith.getInventory().setItem(0, ItemStack.EMPTY);
        AnvilActions.collect(smith, anvil);
        h.assertTrue(!anvil.hasOutput(), "Sword collected once space freed");
        ItemStack collected = smith.getInventory().getItem(0);
        h.assertTrue(collected.is(Items.IRON_SWORD) && QualityData.get(collected).isPresent(), "Sword carries QualityData");

        SigningService.sign(smith, 0, "Audit Edge", List.of("Proven by test"));
        collected = smith.getInventory().getItem(0);
        h.assertTrue(MakersMark.get(collected).map(MakersMark::signed).orElse(false), "Maker's Mark signed");
        h.assertTrue(collected.getHoverName().getString().equals("Audit Edge"), "Custom title applied");

        int scoreBefore = QualityData.get(collected).orElseThrow().forgeScore();
        smith.getInventory().selected = 0;
        GrindstoneActions.use(smith, stone, InteractionHand.MAIN_HAND, collected);
        h.assertTrue(!stone.piece().isEmpty(), "Sword placed on grindstone");
        int ticks = stone.passTicks() + 2;
        BlockState stoneState = level.getBlockState(stonePos);
        for (int t = 0; t < ticks; t++) {
            if (t % 5 == 0) GrindstoneActions.hold(smith, stone);
            SmithsGrindstoneBlockEntity.serverTick(level, stonePos, stoneState, stone);
        }
        smith.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        GrindstoneActions.take(smith, stone);
        ItemStack ground = smith.getInventory().getItem(0);
        h.assertTrue(ground.is(Items.IRON_SWORD) && QualityData.get(ground).orElseThrow().forgeScore() >= scoreBefore,
                "Grindstone pass preserved/improved durability score from " + scoreBefore);
        WorkLeases.release(smith, null);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void unreadableStationDataPreservedAndBlocksBreak(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        RegistryAccess registries = level.registryAccess();
        BlockPos forgePos = h.absolutePos(SmithingRun.FORGE);
        BlockPos anvilPos = h.absolutePos(SmithingRun.ANVIL);
        BlockPos stonePos = h.absolutePos(new BlockPos(3, 1, 3));
        h.setBlock(SmithingRun.FORGE, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        h.setBlock(SmithingRun.ANVIL, ModBlocks.SMITHS_ANVIL.get().defaultBlockState());
        h.setBlock(new BlockPos(3, 1, 3), ModBlocks.SMITHS_GRINDSTONE.get().defaultBlockState());

        SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) level.getBlockEntity(forgePos);
        SmithsAnvilBlockEntity anvil = (SmithsAnvilBlockEntity) level.getBlockEntity(anvilPos);
        SmithsGrindstoneBlockEntity stone = (SmithsGrindstoneBlockEntity) level.getBlockEntity(stonePos);

        CompoundTag missingItem = new CompoundTag();
        missingItem.putString("id", "nonexistent_mod:phantom_blade");
        missingItem.putInt("count", 1);

        CompoundTag forgeTag = forge.saveWithFullMetadata(registries);
        CompoundTag badJob = new CompoundTag();
        badJob.putUUID("Id", UUID.randomUUID());
        badJob.putUUID("Owner", UUID.randomUUID());
        badJob.putString("Recipe", "nonexistent_mod:phantom");
        badJob.putString("Family", "minecraft:iron");
        badJob.putString("Pattern", "immersive_smithing:sword");
        badJob.put("Target", missingItem.copy());
        forgeTag.put("Job", badJob);
        forge = (SmithsForgeBlockEntity) BlockEntity.loadStatic(forgePos, level.getBlockState(forgePos), forgeTag, registries);
        level.setBlockEntity(forge);

        CompoundTag anvilTag = anvil.saveWithFullMetadata(registries);
        anvilTag.put("Output", missingItem.copy());
        anvil = (SmithsAnvilBlockEntity) BlockEntity.loadStatic(anvilPos, level.getBlockState(anvilPos), anvilTag, registries);
        level.setBlockEntity(anvil);

        CompoundTag stoneTag = stone.saveWithFullMetadata(registries);
        stoneTag.put("Piece", missingItem.copy());
        stone = (SmithsGrindstoneBlockEntity) BlockEntity.loadStatic(stonePos, level.getBlockState(stonePos), stoneTag, registries);
        level.setBlockEntity(stone);

        h.assertTrue(forge.hasUnreadableJob(), "Forge detects unreadable job");
        h.assertTrue(anvil.hasUnreadableOutput(), "Anvil detects unreadable output");
        h.assertTrue(stone.hasUnreadablePiece(), "Grindstone detects unreadable piece");

        h.assertTrue(forge.saveWithFullMetadata(registries).getCompound("Job").getCompound("Target").getString("id")
                .equals("nonexistent_mod:phantom_blade"), "Forge preserves raw Job NBT");
        h.assertTrue(anvil.saveWithFullMetadata(registries).getCompound("Output").getString("id")
                .equals("nonexistent_mod:phantom_blade"), "Anvil preserves raw Output NBT");
        h.assertTrue(stone.saveWithFullMetadata(registries).getCompound("Piece").getString("id")
                .equals("nonexistent_mod:phantom_blade"), "Grindstone preserves raw Piece NBT");

        Smith smith = new Smith(h, SmithingRun.FORGE);
        smith.setGameMode(GameType.SURVIVAL);
        smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.tongs(SmithingTier.NETHERITE)));
        ForgeActions.useTongs(smith, forge, InteractionHand.MAIN_HAND, StationLayout.ForgePart.TRAY, false);
        AnvilActions.collect(smith, anvil);
        GrindstoneActions.use(smith, stone, InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.assertTrue(smith.toldKeys.contains("job_unreadable") && smith.toldKeys.contains("workpiece_unreadable"),
                "Refusals report unreadable job/workpiece: " + smith.toldKeys);

        for (BlockPos p : List.of(forgePos, anvilPos, stonePos)) {
            BlockEvent.BreakEvent ev = new BlockEvent.BreakEvent(level, p, level.getBlockState(p), smith);
            NeoForge.EVENT_BUS.post(ev);
            h.assertTrue(ev.isCanceled(), "Survival break canceled for unreadable station at " + p);
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "audit_reload")
    public static void bundledDatapackOverrideLoadsAndRestores(GameTestHelper h) throws Exception {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        Path exampleSrc = null;
        String manifestDir = System.getProperty("immersive_smithing.manifestDir");
        if (manifestDir != null) {
            Path p = Path.of(manifestDir).toAbsolutePath().normalize().getParent().getParent().resolve("examples/datapack_override");
            if (Files.isDirectory(p)) exampleSrc = p;
        }
        for (Path dir = Path.of("").toAbsolutePath().normalize(); exampleSrc == null && dir != null; dir = dir.getParent()) {
            Path candidate = dir.resolve("docs/examples/datapack_override");
            if (Files.isDirectory(candidate)) exampleSrc = candidate;
        }
        h.assertTrue(exampleSrc != null && Files.isDirectory(exampleSrc), "Bundled datapack override exists at " + exampleSrc);

        SmithingRecipe defaultSword = SmithingRun.recipe(Items.IRON_SWORD);
        h.assertTrue(defaultSword.metalUnits() == 18, "Default iron_sword takes 18 units before override");
        ResourceLocation goldenHoeId = ResourceLocation.fromNamespaceAndPath("minecraft", "golden_hoe");
        h.assertTrue(server.getRecipeManager().byKey(goldenHoeId).isEmpty(), "Default golden_hoe vanilla crafting suppressed");

        PackRepository repo = server.getPackRepository();
        Collection<String> before = List.copyOf(repo.getSelectedIds());
        Path packDir = server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("audit_bundled_override");
        try {
            deleteRecursively(packDir);
            copyDirectory(exampleSrc, packDir);
            repo.reload();
            List<String> selected = new ArrayList<>(before);
            selected.add("file/audit_bundled_override");
            repo.setSelected(selected);
            reloadPack(server);

            SmithingRecipe overridden = SmithingRun.recipe(Items.IRON_SWORD);
            h.assertTrue(overridden.metalUnits() == 27, "Bundled datapack override raised iron_sword metal_units to 27, got " + overridden.metalUnits());
            h.assertTrue(server.getRecipeManager().byKey(goldenHoeId).isPresent(), "Bundled non_smithable_equipment tag restored golden_hoe crafting");
        } finally {
            deleteRecursively(packDir);
            repo.reload();
            repo.setSelected(before);
            reloadPack(server);
        }

        h.assertTrue(SmithingRun.recipe(Items.IRON_SWORD).metalUnits() == 18, "Default 18-unit iron_sword restored after pack removal");
        h.assertTrue(server.getRecipeManager().byKey(goldenHoeId).isEmpty(), "Default golden_hoe suppression restored");
        h.succeed();
    }

    private AuditRegressionGameTests() {}
}
