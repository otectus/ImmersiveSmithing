package com.otectus.immersivesmithing.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.material.MaterialResolver;
import com.otectus.immersivesmithing.minigame.EquipmentClassifier;
import com.otectus.immersivesmithing.quality.QualityData;
import com.otectus.immersivesmithing.quality.QualityEligibility;
import com.otectus.immersivesmithing.recipe.SmithingData;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import com.otectus.immersivesmithing.recipe.WeaponCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Forge 1.20.1 verification of Simple Weapons for Better Combat: full 105-item catalog, katar & crowbill forging,
 * all 8 combat mechanics (with & without Better Combat), quality multiplier isolation, and conditional add-ons.
 */
@GameTestHolder(ImmersiveSmithing.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SimpleWeaponsCompatGameTests {

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void catalogShapesForgingAndConditionalAddons(GameTestHelper h) {
        if (!ModList.get().isLoaded("simple_weapons")) {
            h.succeed();
            return;
        }
        JsonObject cat = WeaponCatalog.build("simple_weapons", h.getLevel().registryAccess());
        List<JsonElement> items = new java.util.ArrayList<>();
        cat.getAsJsonArray("items").forEach(items::add);
        h.assertTrue(items.size() == 104, "Expected 104 simple_weapons items (13 tiers x 8 weapon families), got " + items.size());
        List<String> missing = items.stream()
                .map(JsonElement::getAsJsonObject)
                .filter(o -> o.get("disposition").getAsString().equals("missing_support"))
                .map(o -> o.get("id").getAsString() + ": " + o.get("reason").getAsString())
                .toList();
        h.assertTrue(missing.isEmpty(), "Simple Weapons has missing_support items: " + missing);

        Item katarItem = BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", "iron_fist"));
        Item crowbillItem = BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", "iron_sickle"));
        h.assertTrue(EquipmentClassifier.classify(new ItemStack(katarItem)).equals(ImmersiveSmithing.id("katar")), "iron_fist classifies as katar");
        h.assertTrue(EquipmentClassifier.classify(new ItemStack(crowbillItem)).equals(ImmersiveSmithing.id("crowbill")), "iron_sickle classifies as crowbill");

        // Complete end-to-end shaping, quenching, and fitting on both unusual silhouettes (katar + crowbill).
        var player = TestSupport.player(h);
        ItemStack forgedKatar = SmithingRun.smith(h, player, SmithingRun.recipe(katarItem), ItemStack.EMPTY);
        h.assertTrue(forgedKatar.is(katarItem) && QualityData.has(forgedKatar), "Forged katar carries quality");
        ItemStack forgedCrowbill = SmithingRun.smith(h, player, SmithingRun.recipe(crowbillItem), ItemStack.EMPTY);
        h.assertTrue(forgedCrowbill.is(crowbillItem) && QualityData.has(forgedCrowbill), "Forged crowbill carries quality");

        // Netherite halberd upgrade preserves diamond_halberd -> netherite_halberd naming.
        Item netHalberd = BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", "netherite_halberd"));
        List<SmithingRecipe> halberdRecipes = SmithingData.current().recipesProducing(netHalberd);
        h.assertTrue(halberdRecipes.size() == 1 && halberdRecipes.get(0).anvilPattern().equals(ImmersiveSmithing.id("halberd")),
                "Netherite halberd uses halberd pattern");

        // Add-on variants
        checkAddonTier(h, "simplecorinthium", "corinthium_dagger", "forge_default", true);
        checkAddonTier(h, "oreganized", "electrum_dagger", "forge_default", true);
        checkAddonTier(h, "enlightened_end", "adamantite_dagger", "forge_default", true);
        if (ModList.get().isLoaded("enlightened_end")) {
            Item ada = BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", "adamantite_dagger"));
            h.assertTrue(QualityEligibility.canCarryQuality(new ItemStack(ada)), "Adamantite dagger eligible for quality via tag despite 0 maxDamage");
        }
        if (ModList.get().isLoaded("twilightforest")) {
            Item ironwoodScim = BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", "ironwood_scimitar"));
            ItemStack iw = SmithingRun.smith(h, player, SmithingRun.recipe(ironwoodScim), ItemStack.EMPTY);
            h.assertTrue(iw.getEnchantmentLevel(Enchantments.KNOCKBACK) >= 1, "Forged simple_weapons ironwood preserves Knockback I");
            Item steeleaf = BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", "steeleaf_dagger"));
            h.assertTrue(MaterialResolver.recyclingValue(new ItemStack(steeleaf)).isEmpty(), "Steeleaf weapon not recyclable");
        } else {
            checkAddonTier(h, "twilightforest", "ironwood_dagger", "material_unavailable", false);
        }
        // Pendorite requires BYG (not on 1.20.1): must explicitly report material_unavailable.
        String pendoriteDisp = items.stream().map(JsonElement::getAsJsonObject)
                .filter(o -> o.get("id").getAsString().equals("simple_weapons:pendorite_dagger"))
                .findFirst().orElseThrow().get("disposition").getAsString();
        h.assertTrue(pendoriteDisp.equals("material_unavailable"), "Pendorite absent on 1.20.1 reports material_unavailable, got " + pendoriteDisp);
        h.succeed();
    }

    private static void checkAddonTier(GameTestHelper h, String modId, String itemPath, String activeDisp, boolean checkRec) {
        Item item = BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", itemPath));
        boolean loaded = ModList.get().isLoaded(modId);
        List<SmithingRecipe> recs = SmithingData.current().recipesProducing(item);
        if (loaded && checkRec) {
            h.assertTrue(recs.size() == 1, "Expected smithing recipe for " + itemPath + " with " + modId + " loaded");
        } else if (!loaded) {
            h.assertTrue(recs.isEmpty(), itemPath + " stays inactive without " + modId);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void allEightWeaponBehaviorsAndQualityIsolation(GameTestHelper h) throws Exception {
        if (!ModList.get().isLoaded("simple_weapons")) {
            h.succeed();
            return;
        }
        var fighter = realFighter(h);
        var critChanceAttr = ModList.get().isLoaded("random_crits")
                ? BuiltInRegistries.ATTRIBUTE.get(new ResourceLocation("random_crits", "critchance"))
                : null;
        double origCritChance = critChanceAttr != null && fighter.getAttribute(critChanceAttr) != null
                ? fighter.getAttribute(critChanceAttr).getBaseValue()
                : 0.0;
        if (critChanceAttr != null && fighter.getAttribute(critChanceAttr) != null) {
            fighter.getAttribute(critChanceAttr).setBaseValue(0.0);
        }

        // 0. Neutral quality matches native un-graded weapon damage; high vs low quality scales direct hit once (using Scythe: no direct proc override).
        Item ironScytheItem = BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", "iron_scythe"));
        ItemStack natScythe = new ItemStack(ironScytheItem);
        ItemStack neutScythe = new ItemStack(ironScytheItem);
        new QualityData(50, 50, false).apply(neutScythe);
        ItemStack mwScythe = new ItemStack(ironScytheItem);
        new QualityData(100, 100, false).apply(mwScythe);
        ItemStack lowScythe = new ItemStack(ironScytheItem);
        new QualityData(0, 0, false).apply(lowScythe);

        var t0 = TestSupport.dummy(h);
        float dNat = hitDamage(fighter, t0, natScythe);
        float dNeut = hitDamage(fighter, t0, neutScythe);
        float dMw = hitDamage(fighter, t0, mwScythe);
        float dLow = hitDamage(fighter, t0, lowScythe);
        h.assertTrue(Math.abs(dNat - dNeut) < 0.02F, "Neutral quality matches native scythe control: " + dNat + " vs " + dNeut);
        h.assertTrue(Math.abs(dMw - dNat * 1.15F) < 0.05F && Math.abs(dLow - dNat * 0.85F) < 0.05F,
                "Quality scales direct hit once (0.85x / 1.0x / 1.15x): " + dLow + " < " + dNat + " < " + dMw);
        if (critChanceAttr != null && fighter.getAttribute(critChanceAttr) != null) {
            fighter.getAttribute(critChanceAttr).setBaseValue(1.0);
            float dCrit = hitDamage(fighter, t0, mwScythe);
            h.assertTrue(Math.abs(dCrit - dMw * 1.5F) < 0.08F,
                    "Random Crits 1.5x multiplier applies cleanly atop Masterwork Simple Weapon (" + dCrit + " vs " + dMw + ")");
            fighter.getAttribute(critChanceAttr).setBaseValue(0.0);
        }
        t0.discard();

        // 1. Scythe: bleed triggers once, tier-dependent duration (iron 55t vs diamond 80t), and bleed tick ignores held quality.
        MobEffect bleeding = BuiltInRegistries.MOB_EFFECT.get(new ResourceLocation("simple_weapons", "bleeding"));
        h.assertTrue(bleeding != null, "simple_weapons:bleeding effect registered");
        var ironScythe = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", "iron_scythe")));
        new QualityData(100, 100, false).apply(ironScythe);
        var diamondScythe = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", "diamond_scythe")));
        var tScytheIron = TestSupport.dummy(h);
        var tScytheDia = TestSupport.dummy(h);
        hitDamage(fighter, tScytheIron, ironScythe);
        hitDamage(fighter, tScytheDia, diamondScythe);
        var bIron = tScytheIron.getEffect(bleeding);
        var bDia = tScytheDia.getEffect(bleeding);
        h.assertTrue(bIron != null && bDia != null && bDia.getDuration() > bIron.getDuration(),
                "Diamond scythe bleed lasts longer than iron: " + (bIron == null ? 0 : bIron.getDuration()) + " vs " + (bDia == null ? 0 : bDia.getDuration()));
        // Prove bleed effect tick deals fixed damage without inheriting Masterwork direct-hit multiplier.
        TestSupport.hold(fighter, ironScythe, ItemStack.EMPTY);
        tScytheIron.invulnerableTime = 0;
        float hpBeforeTick = tScytheIron.getHealth();
        bleeding.applyEffectTick(tScytheIron, 0);
        float tickLoss = hpBeforeTick - tScytheIron.getHealth();
        h.assertTrue(tickLoss <= 1.05F, "Bleed tick must not inherit Masterwork direct-hit multiplier (lost " + tickLoss + ")");
        tScytheIron.discard();
        tScytheDia.discard();

        // 2. Greatsword: 3rd-hit damage bonus occurs strictly on the third strike (Overpower 0 -> 1 -> 2 -> 0 * 1.4).
        var greatsword = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", "iron_greatsword")));
        var tGreat = TestSupport.dummy(h);
        float g1 = hitDamage(fighter, tGreat, greatsword);
        float g2 = hitDamage(fighter, tGreat, greatsword);
        float g3 = hitDamage(fighter, tGreat, greatsword);
        h.assertTrue(Math.abs(g1 - g2) < 0.05F && g3 > g1 * 1.3F,
                "Greatsword 3rd hit triggers 1.4x Overpower bonus strictly on hit 3 (" + g1 + ", " + g2 + ", " + g3 + ")");
        tGreat.discard();

        // 3. Katar: lifesteal heals +1 per target hit, independent of Masterwork multiplier.
        var katar = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", "iron_fist")));
        new QualityData(100, 100, false).apply(katar);
        var k1 = TestSupport.dummy(h);
        var k2 = TestSupport.dummy(h);
        fighter.setHealth(10.0F);
        hitDamage(fighter, k1, katar);
        float after1 = fighter.getHealth();
        hitDamage(fighter, k2, katar);
        float after2 = fighter.getHealth();
        h.assertTrue(Math.abs((after1 - 10.0F) - 1.0F) < 0.05F && Math.abs((after2 - after1) - 1.0F) < 0.05F,
                "Masterwork Katar heals +1.0 per target without scaling heal: " + after1 + ", " + after2);
        k1.discard();
        k2.discard();

        // 4. Scimitar: IronVengeance adds (attackerMaxHp - attackerHp) / 3.0 + 4.5 while Sharpness adds on direct hit.
        Item ironScim = BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", "iron_scimitar"));
        ItemStack mwScim = new ItemStack(ironScim);
        new QualityData(100, 100, false).apply(mwScim);
        var scimSharp = mwScim.copy();
        scimSharp.enchant(Enchantments.SHARPNESS, 3);
        var tVeng = TestSupport.dummy(h);
        fighter.setHealth(fighter.getMaxHealth());
        float plainFullHp = hitDamage(fighter, tVeng, mwScim);
        float sharpFullHp = hitDamage(fighter, tVeng, scimSharp);
        h.assertTrue(sharpFullHp > plainFullHp + 1.5F,
                "Sharpness III adds cleanly to Masterwork Scimitar (" + sharpFullHp + " > " + plainFullHp + ")");
        fighter.setHealth(4.0F);
        float sharpLowAttackerHp = hitDamage(fighter, tVeng, scimSharp);
        fighter.setHealth(fighter.getMaxHealth());
        h.assertTrue(sharpLowAttackerHp > sharpFullHp + 1.5F,
                "Scimitar Vengeance missing-health bonus stacks cleanly above Sharpness hit (" + sharpLowAttackerHp + " > " + sharpFullHp + ")");
        tVeng.discard();

        // 5. Katana: consecutive hits build attack speed (Moxie +0.2 -> +0.4) and switching to a non-katana resets it.
        var katana = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", "iron_katana")));
        var tKat = TestSupport.dummy(h);
        TestSupport.hold(fighter, ItemStack.EMPTY, ItemStack.EMPTY);
        double unarmedSpeed = fighter.getAttributeValue(Attributes.ATTACK_SPEED);
        TestSupport.hold(fighter, katana, ItemStack.EMPTY);
        double speedHeldBase = fighter.getAttributeValue(Attributes.ATTACK_SPEED);
        fighter.charge();
        tKat.invulnerableTime = 0;
        fighter.attack(tKat);
        double speedHit1 = fighter.getAttributeValue(Attributes.ATTACK_SPEED);
        fighter.charge();
        tKat.invulnerableTime = 0;
        fighter.attack(tKat);
        double speedHit2 = fighter.getAttributeValue(Attributes.ATTACK_SPEED);
        h.assertTrue(speedHit1 > speedHeldBase + 0.15 && speedHit2 > speedHit1 + 0.15,
                "Katana Moxie builds attack speed across hits (" + speedHeldBase + " -> " + speedHit1 + " -> " + speedHit2 + ")");
        // Switching away from a katana and attacking fires KatanaSwitchProcedure on LivingAttackEvent.
        TestSupport.hold(fighter, ItemStack.EMPTY, ItemStack.EMPTY);
        fighter.charge();
        tKat.invulnerableTime = 0;
        fighter.attack(tKat);
        double speedAfterReset = fighter.getAttributeValue(Attributes.ATTACK_SPEED);
        h.assertTrue(Math.abs(speedAfterReset - unarmedSpeed) < 0.01,
                "Katana switch resets Moxie attack speed modifier (" + speedAfterReset + " vs " + unarmedSpeed + ")");
        tKat.discard();

        // 6. Better Combat integration check when bettercombat is loaded: presets preserved & C2S packet hits multi-targets.
        if (ModList.get().isLoaded("bettercombat")) {
            Class<?> reg = Class.forName("net.bettercombat.logic.WeaponRegistry");
            var getAttr = reg.getMethod("getAttributes", ItemStack.class);
            Object nativePreset = getAttr.invoke(null, new ItemStack(ironScim));
            h.assertTrue(nativePreset != null && java.util.Objects.equals(nativePreset, getAttr.invoke(null, mwScim)),
                    "Better Combat weapon preset preserved across quality grading");
            // Execute real Better Combat server packet on Katar multi-target pair
            var bc1 = TestSupport.dummy(h);
            var bc2 = TestSupport.dummy(h);
            bc1.setPos(fighter.position().add(0, 0, 1));
            bc2.setPos(fighter.position().add(0.4, 0, 1));
            TestSupport.hold(fighter, katar, ItemStack.EMPTY);
            fighter.setHealth(12.0F);
            fighter.charge();
            Class<?> pktCls = Class.forName("net.bettercombat.network.Packets$C2S_AttackRequest");
            Object pkt = pktCls.getConstructor(int.class, boolean.class, int.class, int[].class)
                    .newInstance(0, false, fighter.getInventory().selected, new int[]{bc1.getId(), bc2.getId()});
            FriendlyByteBuf buf = (FriendlyByteBuf) pktCls.getMethod("write").invoke(pkt);
            var useVanilla = pktCls.getField("UseVanillaPacket");
            boolean origFlag = useVanilla.getBoolean(null);
            try {
                useVanilla.setBoolean(null, false);
                Class<?> netCls = Class.forName("net.bettercombat.fabricmc.fabric.api.networking.v1.ServerPlayNetworking");
                Map<?, ?> handlers = (Map<?, ?>) netCls.getField("HANDLERS").get(null);
                Object receiver = handlers.get(pktCls.getField("ID").get(null));
                Class<?> handlerCls = Class.forName("net.bettercombat.fabricmc.fabric.api.networking.v1.ServerPlayNetworking$PlayChannelHandler");
                handlerCls.getMethods()[0].invoke(receiver, h.getLevel().getServer(), fighter, fighter.connection, buf, null);
            } finally {
                useVanilla.setBoolean(null, origFlag);
                buf.release();
            }
            h.assertTrue(fighter.getHealth() >= 13.9F, "Better Combat multi-target katar heals +1 per target struck: " + fighter.getHealth());
            bc1.discard();
            bc2.discard();
        }

        // 7 & 8. Spear mounted vs unmounted, Dagger backstab/stagger/reduced knockback, and Crowbill slowness vs armored bonus.
        var spear = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", "iron_spear")));
        var tSpearUnmounted = TestSupport.dummy(h);
        hitDamage(fighter, tSpearUnmounted, spear);
        Horse horse = h.spawn(EntityType.HORSE, TestSupport.STATION);
        horse.setTamed(true);
        fighter.startRiding(horse, true);
        var tSpearMounted = TestSupport.dummy(h);
        hitDamage(fighter, tSpearMounted, spear);

        fighter.stopRiding();
        horse.discard();
        Zombie unawareZombie = h.spawn(EntityType.ZOMBIE, TestSupport.STATION.above());
        unawareZombie.setNoAi(true);
        unawareZombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        unawareZombie.setHealth(200);
        unawareZombie.setTarget(null);
        Zombie alertZombie = h.spawn(EntityType.ZOMBIE, TestSupport.STATION.above());
        alertZombie.setNoAi(true);
        alertZombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        alertZombie.setHealth(200);
        alertZombie.setTarget(fighter);
        var dagger = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", "iron_dagger")));
        hitDamage(fighter, unawareZombie, dagger);
        alertZombie.setTarget(fighter);
        hitDamage(fighter, alertZombie, dagger);

        var unarmoredPig = TestSupport.dummy(h);
        var armoredPig = TestSupport.dummy(h);
        armoredPig.getAttribute(Attributes.ARMOR).setBaseValue(2.0);
        var crowbill = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("simple_weapons", "iron_sickle")));
        hitDamage(fighter, unarmoredPig, crowbill);
        hitDamage(fighter, armoredPig, crowbill);

        h.runAfterDelay(5, () -> {
            float spearUnmountedLoss = tSpearUnmounted.getMaxHealth() - tSpearUnmounted.getHealth();
            float spearMountedLoss = tSpearMounted.getMaxHealth() - tSpearMounted.getHealth();
            h.assertTrue(spearMountedLoss > spearUnmountedLoss + 2.5F,
                    "Mounted spear deals +3.0 bonus damage over unmounted control (" + spearMountedLoss + " vs " + spearUnmountedLoss + ")");

            float unawareLoss = 200.0F - unawareZombie.getHealth();
            float alertLoss = 200.0F - alertZombie.getHealth();
            h.assertTrue(unawareLoss > alertLoss + 1.5F,
                    "Dagger backstab deals extra damage vs alerted control (" + unawareLoss + " vs " + alertLoss + ")");
            h.assertTrue(unawareZombie.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && !alertZombie.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                    "Dagger stagger slows only unaware target");
            h.assertTrue(unawareZombie.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 0.39,
                    "Dagger reduces knockback on target (+0.4 knockback_resistance)");

            float unarmoredLoss = unarmoredPig.getMaxHealth() - unarmoredPig.getHealth();
            float armoredLoss = armoredPig.getMaxHealth() - armoredPig.getHealth();
            h.assertTrue(unarmoredPig.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && armoredPig.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                    "Crowbill applies Slowness to both unarmored and armored targets");
            h.assertTrue(armoredLoss > unarmoredLoss + 2.0F,
                    "Crowbill deals +3.0 anti-armor bonus strictly against armored target (" + armoredLoss + " vs " + unarmoredLoss + ")");

            tSpearUnmounted.discard();
            tSpearMounted.discard();
            unawareZombie.discard();
            alertZombie.discard();
            unarmoredPig.discard();
            armoredPig.discard();
            TestSupport.hold(fighter, ItemStack.EMPTY, ItemStack.EMPTY);
            if (critChanceAttr != null && fighter.getAttribute(critChanceAttr) != null) {
                fighter.getAttribute(critChanceAttr).setBaseValue(origCritChance);
            }
            h.succeed();
        });
    }

    private static float hitDamage(RealTestPlayer player, LivingEntity target, ItemStack weapon) {
        TestSupport.hold(player, weapon, ItemStack.EMPTY);
        target.invulnerableTime = 0;
        target.hurtTime = 0;
        target.setHealth(target.getMaxHealth());
        player.charge();
        float before = target.getHealth();
        player.attack(target);
        float dealt = before - target.getHealth();
        TestSupport.hold(player, ItemStack.EMPTY, ItemStack.EMPTY);
        return dealt;
    }

    /** Real ServerPlayer (not FakePlayer) so Simple Weapons attaches PLAYER_VARIABLES_CAPABILITY (Overpower / Moxie). */
    private static RealTestPlayer realFighter(GameTestHelper h) {
        RealTestPlayer player = new RealTestPlayer(h.getLevel());
        BlockPos pos = h.absolutePos(TestSupport.STATION);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.5);
        return player;
    }

    private static final class RealTestPlayer extends ServerPlayer {
        RealTestPlayer(ServerLevel level) {
            super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "SimpleWeaponsFighter"));
            this.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), this) {
                @Override
                public void send(Packet<?> packet) {}

                @Override
                public void send(Packet<?> packet, PacketSendListener listener) {}

                @Override
                public void disconnect(Component reason) {}
            };
        }

        @Override
        public boolean hasDisconnected() {
            return false;
        }

        void charge() {
            this.attackStrengthTicker = 10_000;
            this.setOnGround(true);
            this.fallDistance = 0F;
            this.setSprinting(false);
        }
    }

    private SimpleWeaponsCompatGameTests() {}
}
