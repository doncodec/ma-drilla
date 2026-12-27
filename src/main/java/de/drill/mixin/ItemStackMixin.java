package de.drill.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;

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

	/** Unbreaking zählt ein Level höher: Verlustchance 1/(n+2) statt 1/(n+1). */
	@ModifyReturnValue(method = "processDurabilityChange", at = @At("RETURN"))
	private int drill$betterUnbreaking(int damage, @Local(argsOnly = true) ServerLevel level) {
		ItemStack stack = (ItemStack) (Object) this;
		if (damage <= 0 || !DrillMod.hasDrill(stack)) {
			return damage;
		}
		int unbreaking = DrillMod.enchantmentLevel(stack, Enchantments.UNBREAKING);
		if (unbreaking == 0) {
			return damage;
		}
		float keep = (unbreaking + 1.0F) / (unbreaking + 2.0F);
		int result = 0;
		for (int i = 0; i < damage; i++) {
			if (level.getRandom().nextFloat() < keep) {
				result++;
			}
		}
		return result;
	}
}
