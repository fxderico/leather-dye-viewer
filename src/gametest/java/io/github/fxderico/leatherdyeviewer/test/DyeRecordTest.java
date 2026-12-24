package io.github.fxderico.leatherdyeviewer.test;

import io.github.fxderico.leatherdyeviewer.DyeRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;

public class DyeRecordTest {
	/** Dyes an item through the real crafting recipe. */
	private static ItemStack craft(GameTestHelper helper, ItemStack armor, DyeColor... dyes) {
		List<ItemStack> grid = new ArrayList<>();
		grid.add(armor);
		for (DyeColor dye : dyes) {
			grid.add(new ItemStack(DyeItem.byColor(dye)));
		}
		while (grid.size() < 9) {
			grid.add(ItemStack.EMPTY);
		}
		CraftingInput input = CraftingInput.of(3, 3, grid);
		var level = helper.getLevel();
		return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow()
			.value().assemble(input, level.registryAccess());
	}

	@GameTest
	public void recordsEveryCraft(GameTestHelper helper) {
		ItemStack once = craft(helper, new ItemStack(Items.LEATHER_CHESTPLATE), DyeColor.RED, DyeColor.BLUE, DyeColor.RED);
		ItemStack twice = craft(helper, once, DyeColor.WHITE);
		DyeRecord record = DyeRecord.read(twice);
		helper.assertTrue(record != null, "record missing");
		helper.assertValueEqual(record.steps().stream().map(DyeRecord.Step::dyes).toList(),
			List.of(List.of(DyeColor.RED, DyeColor.BLUE, DyeColor.RED), List.of(DyeColor.WHITE)), "steps");
		helper.assertValueEqual(record.startColor(), OptionalInt.empty(), "start color");
		helper.succeed();
	}

	@GameTest
	public void remembersUnknownStartColor(GameTestHelper helper) {
		ItemStack armor = new ItemStack(Items.LEATHER_BOOTS);
		armor.set(DataComponents.DYED_COLOR, new DyedItemColor(0x123456));
		DyeRecord record = DyeRecord.read(craft(helper, armor, DyeColor.LIME));
		helper.assertTrue(record != null, "record missing");
		helper.assertValueEqual(record.startColor(), OptionalInt.of(0x123456), "start color");
		helper.succeed();
	}

	@GameTest
	public void ignoresRecordWhenColorChangedElsewhere(GameTestHelper helper) {
		ItemStack armor = craft(helper, new ItemStack(Items.LEATHER_HELMET), DyeColor.RED);
		armor.set(DataComponents.DYED_COLOR, new DyedItemColor(0x00FF00));
		helper.assertTrue(DyeRecord.read(armor) == null, "stale record was trusted");
		helper.succeed();
	}

	@GameTest
	public void foldsOldStepsIntoStartColor(GameTestHelper helper) {
		ItemStack armor = craft(helper, new ItemStack(Items.LEATHER_LEGGINGS), DyeColor.CYAN);
		int firstColor = armor.get(DataComponents.DYED_COLOR).rgb();
		for (int i = 0; i < DyeRecord.MAX_STEPS; i++) {
			armor = craft(helper, armor, DyeColor.PINK);
		}
		DyeRecord record = DyeRecord.read(armor);
		helper.assertTrue(record != null, "record missing");
		helper.assertValueEqual(record.steps().size(), DyeRecord.MAX_STEPS, "step count");
		helper.assertValueEqual(record.startColor(), OptionalInt.of(firstColor), "start color");
		helper.succeed();
	}

	@GameTest
	public void washingRemovesRecord(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, craft(helper, new ItemStack(Items.LEATHER_CHESTPLATE), DyeColor.RED));
		helper.useBlock(pos, player);
		helper.assertTrue(ItemStack.isSameItemSameComponents(player.getMainHandItem(), new ItemStack(Items.LEATHER_CHESTPLATE)),
			"washed armor should be identical to fresh armor");
		helper.succeed();
	}
}
