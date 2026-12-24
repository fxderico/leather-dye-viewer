package io.github.fxderico.leatherdyeviewer.mixin;

import io.github.fxderico.leatherdyeviewer.DyeRecord;
import java.util.List;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every way vanilla applies dyes (crafting, crafters, leatherworker trades) goes through this method. */
@Mixin(DyedItemColor.class)
abstract class DyedItemColorMixin {
	@Inject(method = "applyDyes", at = @At("RETURN"))
	private static void leatherDyeViewer$record(ItemStack input, List<DyeItem> dyes, CallbackInfoReturnable<ItemStack> cir) {
		ItemStack result = cir.getReturnValue();
		if (!result.isEmpty()) {
			DyeRecord.append(input, result, dyes.stream().map(DyeItem::getDyeColor).toList());
		}
	}
}
