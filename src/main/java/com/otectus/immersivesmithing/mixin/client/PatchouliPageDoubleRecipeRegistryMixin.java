package com.otectus.immersivesmithing.mixin.client;

import com.otectus.immersivesmithing.client.guide.PatchouliReplacedRecipes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vazkii.patchouli.client.book.BookContentsBuilder;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.client.book.BookPage;
import vazkii.patchouli.client.book.page.abstr.PageDoubleRecipeRegistry;

@Mixin(value = PageDoubleRecipeRegistry.class, remap = false)
public abstract class PatchouliPageDoubleRecipeRegistryMixin extends BookPage {

    @Inject(
            method = "loadRecipe(Lnet/minecraft/world/level/Level;Lvazkii/patchouli/client/book/BookContentsBuilder;Lvazkii/patchouli/client/book/BookEntry;Lnet/minecraft/resources/ResourceLocation;Z)Lnet/minecraft/world/item/crafting/Recipe;",
            at = @At(
                    value = "INVOKE",
                    target = "Lorg/apache/logging/log4j/Logger;warn(Ljava/lang/String;Ljava/lang/Object;Ljava/lang/Object;)V"),
            cancellable = true,
            remap = false,
            require = 0)
    private void immersiveSmithing$handleReplacedRecipe(
            Level level,
            BookContentsBuilder builder,
            BookEntry entry,
            ResourceLocation id,
            boolean linkRecipe,
            CallbackInfoReturnable<Recipe<?>> cir) {
        if (PatchouliReplacedRecipes.onMissingRecipe(this, level, builder, entry, this.pageNum, id, linkRecipe)) {
            cir.setReturnValue(null);
        }
    }
}
