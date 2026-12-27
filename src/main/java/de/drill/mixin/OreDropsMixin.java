package de.drill.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.util.RandomSource;

import de.drill.DrillMod;

/** Fortune III + Drill: Erze geben gleichverteilt 1x bis 5x, im Schnitt 3x (Vanilla IV: ca. 2,67x). */
@Mixin(targets = "net.minecraft.world.level.storage.loot.functions.ApplyBonusCount$OreDrops")
public class OreDropsMixin {
	@Inject(method = "calculateNewCount", at = @At("HEAD"), cancellable = true)
	private void drill$tripleAverage(RandomSource random, int count, int level, CallbackInfoReturnable<Integer> cir) {
		if (DrillMod.fortuneBoosted && level == 4) {
			cir.setReturnValue(count * (1 + random.nextInt(5)));
		}
	}
}
