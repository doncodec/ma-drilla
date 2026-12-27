package de.drill.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.item.ItemStack;

import de.drill.DrillMod;

/** Nur der angeschlagene Block kostet Haltbarkeit, die 8 Nachbarn nicht. */
@Mixin(ItemStack.class)
public class ItemStackMixin {
	@Inject(method = "mineBlock", at = @At("HEAD"), cancellable = true)
	private void drill$freeNeighbours(CallbackInfo ci) {
		if (DrillMod.drilling) {
			ci.cancel();
		}
	}
}
