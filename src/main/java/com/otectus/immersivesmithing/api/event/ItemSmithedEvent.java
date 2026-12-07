package com.otectus.immersivesmithing.api.event;

import com.otectus.immersivesmithing.quality.QualityData;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Posted on the NeoForge event bus once per finished piece, when it is completed: at the trough as it is lifted from a
 * correct quench (pieces without components, and pieces forged before 1.3.0), or at the anvil when its last component is
 * fitted.
 */
public class ItemSmithedEvent extends PlayerEvent {
    public enum Station { TROUGH, ANVIL }

    private final ItemStack result;
    private final QualityData quality;
    private final ResourceLocation recipeId;
    private final ResourceLocation family;
    private final int metalUnits;
    private final BlockPos troughPos;
    private final BlockPos completionPos;
    private final Station completedAt;

    public ItemSmithedEvent(ServerPlayer smith, ItemStack result, QualityData quality, ResourceLocation recipeId,
                            ResourceLocation family, int metalUnits, BlockPos troughPos) {
        this(smith, result, quality, recipeId, family, metalUnits, troughPos, troughPos, Station.TROUGH);
    }

    public ItemSmithedEvent(ServerPlayer smith, ItemStack result, QualityData quality, ResourceLocation recipeId,
                            ResourceLocation family, int metalUnits, BlockPos troughPos, BlockPos completionPos, Station completedAt) {
        super(smith);
        this.result = result;
        this.quality = quality;
        this.recipeId = recipeId;
        this.family = family;
        this.metalUnits = metalUnits;
        this.troughPos = troughPos;
        this.completionPos = completionPos;
        this.completedAt = completedAt;
    }

    @Override
    public ServerPlayer getEntity() {
        return (ServerPlayer) super.getEntity();
    }

    public ItemStack getItem() { return result; }
    public QualityData getQuality() { return quality; }
    public ResourceLocation getRecipeId() { return recipeId; }
    public ResourceLocation getFamily() { return family; }
    public int getMetalUnits() { return metalUnits; }
    public BlockPos getTroughPos() { return troughPos; }
    public BlockPos getCompletionPos() { return completionPos; }
    public Station getCompletedAt() { return completedAt; }
}
