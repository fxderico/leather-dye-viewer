package io.github.fxderico.leatherdyeviewer.mixin;

import io.github.fxderico.leatherdyeviewer.DyeRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Washing armor in a cauldron wipes the record too, so clean armor is truly clean. */
@Mixin(CauldronInteraction.class)
interface CauldronInteractionMixin {
	@Inject(
		method = "dyedItemIteration",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;awardStat(Lnet/minecraft/resources/Identifier;)V")
	)
	private static void leatherDyeViewer$clearRecord(BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, ItemStack stack, CallbackInfoReturnable<InteractionResult> cir) {
		DyeRecord.clear(stack);
	}
}
