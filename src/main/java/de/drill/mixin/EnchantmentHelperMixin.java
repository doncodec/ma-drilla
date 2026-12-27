package de.drill.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import de.drill.DrillMod;

/** Mending repariert mit Drill doppelt so viel pro XP. */
@Mixin(EnchantmentHelper.class)
public class EnchantmentHelperMixin {
	@ModifyReturnValue(method = "modifyDurabilityToRepairFromXp", at = @At("RETURN"))
	private static int drill$doubleMending(int repair, @Local(argsOnly = true) ItemStack stack) {
		return DrillMod.hasDrill(stack) ? repair * 2 : repair;
	}
}
