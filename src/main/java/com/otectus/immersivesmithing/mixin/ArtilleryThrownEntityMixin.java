package com.otectus.immersivesmithing.mixin;

import com.otectus.immersivesmithing.compat.epicknights.ArtilleryThrow;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"net.mcreator.artilleryaddon.entity.JavelinProectileEntity", "net.mcreator.artilleryaddon.entity.ThrowingCrossProEntity"}, remap = false)
public abstract class ArtilleryThrownEntityMixin implements IEntityWithComplexSpawn {
    @Inject(method = {"getPickupItem", "m_7941_"}, at = @At("HEAD"), cancellable = true)
    private void immersive_smithing$recoverStack(CallbackInfoReturnable<ItemStack> ci) {
        ItemStack stored = ArtilleryThrow.stored((Entity) (Object) this);
        if (!stored.isEmpty()) ci.setReturnValue(stored);
    }

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buffer) {
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, ArtilleryThrow.stored((Entity) (Object) this));
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buffer) {
        Entity self = (Entity) (Object) this;
        ItemStack stack = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
        self.getPersistentData().put(ArtilleryThrow.STACK, stack.saveOptional(self.registryAccess()));
    }
}
