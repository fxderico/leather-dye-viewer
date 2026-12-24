package io.github.fxderico.leatherdyeviewer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import org.jspecify.annotations.Nullable;

/**
 * The dyes that were really used on an item, one step per crafting operation.
 *
 * <p>Stored inside the vanilla {@code custom_data} component rather than a component of our own, so players without the
 * mod can still join a server that has it.
 *
 * @param startColor the color the item already had when recording began, if it had one
 */
public record DyeRecord(OptionalInt startColor, List<Step> steps) {
	/** Older steps get folded into the start color past this point, so item data can't grow forever. */
	public static final int MAX_STEPS = 16;
	/** A 3x3 grid minus the armor. */
	private static final int MAX_DYES_PER_STEP = 8;

	private static final String KEY = "leather_dye_viewer";
	private static final String START = "start";
	private static final String STEPS = "steps";
	private static final String DYES = "dyes";
	private static final String COLOR = "color";

	/** @param color the item's color after this step */
	public record Step(List<DyeColor> dyes, int color) {
		public Step {
			dyes = List.copyOf(dyes);
		}
	}

	public DyeRecord {
		steps = List.copyOf(steps);
	}

	/** Returns the record, or null if there is none or the color was changed by something we didn't see. */
	public static @Nullable DyeRecord read(ItemStack stack) {
		DyedItemColor current = stack.get(DataComponents.DYED_COLOR);
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (current == null || data == null) {
			return null;
		}

		CompoundTag tag = data.copyTag().getCompoundOrEmpty(KEY);
		ListTag stepTags = tag.getListOrEmpty(STEPS);
		if (stepTags.isEmpty() || stepTags.size() > MAX_STEPS) {
			return null;
		}

		List<Step> steps = new ArrayList<>(stepTags.size());
		for (int i = 0; i < stepTags.size(); i++) {
			CompoundTag stepTag = stepTags.getCompoundOrEmpty(i);
			int[] ids = stepTag.getIntArray(DYES).orElse(new int[0]);
			OptionalInt color = readInt(stepTag, COLOR);
			if (ids.length == 0 || ids.length > MAX_DYES_PER_STEP || color.isEmpty()
				|| Arrays.stream(ids).anyMatch(id -> id < 0 || id >= DyeColor.values().length)) {
				return null;
			}
			steps.add(new Step(Arrays.stream(ids).mapToObj(DyeColor::byId).toList(), color.getAsInt()));
		}

		if (rgb(steps.getLast().color()) != rgb(current.rgb())) {
			return null;
		}
		return new DyeRecord(readInt(tag, START), steps);
	}

	/** Adds a dyeing step to {@code result}, continuing whatever history {@code input} had. */
	public static void append(ItemStack input, ItemStack result, List<DyeColor> dyes) {
		DyedItemColor newColor = result.get(DataComponents.DYED_COLOR);
		if (newColor == null || dyes.isEmpty() || dyes.size() > MAX_DYES_PER_STEP) {
			return;
		}

		DyeRecord previous = read(input);
		DyedItemColor oldColor = input.get(DataComponents.DYED_COLOR);
		List<Step> steps = new ArrayList<>(previous == null ? List.of() : previous.steps());
		OptionalInt start = previous != null ? previous.startColor()
			: oldColor != null ? OptionalInt.of(rgb(oldColor.rgb())) : OptionalInt.empty();

		steps.add(new Step(dyes, rgb(newColor.rgb())));
		while (steps.size() > MAX_STEPS) {
			start = OptionalInt.of(steps.removeFirst().color());
		}
		new DyeRecord(start, steps).write(result);
	}

	public static void clear(ItemStack stack) {
		if (stack.has(DataComponents.CUSTOM_DATA)) {
			CustomData.update(DataComponents.CUSTOM_DATA, stack, root -> root.remove(KEY));
		}
	}

	private void write(ItemStack stack) {
		CompoundTag tag = new CompoundTag();
		startColor.ifPresent(color -> tag.putInt(START, color));
		ListTag stepTags = new ListTag();
		for (Step step : steps) {
			CompoundTag stepTag = new CompoundTag();
			stepTag.putIntArray(DYES, step.dyes().stream().mapToInt(DyeColor::getId).toArray());
			stepTag.putInt(COLOR, step.color());
			stepTags.add(stepTag);
		}
		tag.put(STEPS, stepTags);
		CustomData.update(DataComponents.CUSTOM_DATA, stack, root -> root.put(KEY, tag));
	}

	private static OptionalInt readInt(CompoundTag tag, String key) {
		return tag.getInt(key).map(OptionalInt::of).orElse(OptionalInt.empty());
	}

	private static int rgb(int color) {
		return color & 0xFFFFFF;
	}
}
