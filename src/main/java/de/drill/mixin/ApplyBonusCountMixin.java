package de.drill.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import de.drill.DrillMod;

/** Fortune zählt mit Drill ein Level höher. */
@Mixin(ApplyBonusCount.class)
public class ApplyBonusCountMixin {
	@Shadow
	@Final
	private Holder<Enchantment> enchantment;

	@ModifyExpressionValue(method = "run", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getItemEnchantmentLevel"))
	private int drill$boostFortune(int level, @Local(argsOnly = true) LootContext context) {
		ItemInstance tool = context.getOptional(LootContextParams.TOOL);
		DrillMod.fortuneBoosted = level > 0 && tool != null
				&& enchantment.is(Enchantments.FORTUNE) && DrillMod.hasDrill(tool);
		return DrillMod.fortuneBoosted ? level + 1 : level;
	}
}
