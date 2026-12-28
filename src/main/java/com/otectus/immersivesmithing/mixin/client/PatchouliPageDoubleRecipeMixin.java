package com.otectus.immersivesmithing.mixin.client;

import com.otectus.immersivesmithing.client.guide.PatchouliReplacedRecipes;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vazkii.patchouli.client.book.BookContentsBuilder;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.client.book.page.abstr.PageDoubleRecipe;
import vazkii.patchouli.client.book.page.abstr.PageWithText;

@Mixin(value = PageDoubleRecipe.class, remap = false)
public abstract class PatchouliPageDoubleRecipeMixin<T> extends PageWithText {

    @Shadow(remap = false)
    protected transient T recipe1;

    @Shadow(remap = false)
    protected transient T recipe2;

    @Shadow(remap = false)
    protected abstract int getRecipeHeight();

    @Shadow(remap = false)
    protected abstract int getX();

    @Shadow(remap = false)
    protected abstract int getY();

    @Inject(method = "build", at = @At("HEAD"), remap = false, require = 0)
    private void immersiveSmithing$clearReplacedRecipes(
            Level level,
            BookEntry entry,
            BookContentsBuilder builder,
            int pageNum,
            CallbackInfo ci) {
        PatchouliReplacedRecipes.clearPage(this);
    }

    @Inject(method = "render", at = @At("HEAD"), require = 0)
    private void immersiveSmithing$renderReplacedRecipes(
            GuiGraphics graphics,
            int mouseX,
            int mouseY,
            float pticks,
            CallbackInfo ci) {
        PatchouliReplacedRecipes.renderReplacedSlots(
                this, graphics, mouseX, mouseY, this.recipe1, this.recipe2, this.getX(), this.getY(), this.getRecipeHeight());
    }

    @Inject(method = "getTextHeight", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void immersiveSmithing$adjustReplacedTextHeight(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(PatchouliReplacedRecipes.adjustTextHeight(
                this, this.recipe1, this.recipe2, this.getY(), this.getRecipeHeight(), cir.getReturnValueI()));
    }
}
