package io.github.fxderico.leatherdyeviewer.client;

import io.github.fxderico.leatherdyeviewer.DyeRecord;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.TooltipDisplay;

final class DyeTooltip {
	private static final int DYES_PER_LINE = 3;

	private DyeTooltip() {
	}

	static void append(ItemStack stack, TooltipFlag flag, List<Component> lines) {
		DyedItemColor dyed = stack.get(DataComponents.DYED_COLOR);
		if (dyed == null) {
			return;
		}

		// With F3+H on, vanilla already prints the hex code.
		boolean vanillaShowsHex = flag.isAdvanced()
			&& stack.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT).shows(DataComponents.DYED_COLOR);
		if (!vanillaShowsHex) {
			lines.add(Component.translatable("item.color", hex(dyed.rgb())).withStyle(ChatFormatting.GRAY));
		}

		DyeRecord record = DyeRecord.read(stack);
		if (record == null) {
			appendCalculated(dyed.rgb(), lines);
			return;
		}

		lines.add(text("recorded").withStyle(ChatFormatting.GREEN));
		if (record.startColor().isPresent()) {
			int start = record.startColor().getAsInt();
			lines.add(text("started_as", hex(start)).withStyle(ChatFormatting.GRAY));
			appendCalculated(start, lines);
			lines.add(text("then_added").withStyle(ChatFormatting.GREEN));
		}
		appendCrafts(record.steps().stream().map(DyeRecord.Step::dyes).toList(), lines);
	}

	private static void appendCalculated(int rgb, List<Component> lines) {
		DyeSolver.Solution solution = DyeLookup.get(rgb);
		if (solution == null) {
			lines.add(text("calculating").withStyle(ChatFormatting.DARK_GRAY));
			return;
		}
		lines.add(solution.exact()
			? text("calculated").withStyle(ChatFormatting.YELLOW)
			: text("closest", hex(solution.color())).withStyle(ChatFormatting.GOLD));
		appendCrafts(solution.crafts(), lines);
	}

	private static void appendCrafts(List<List<DyeColor>> crafts, List<Component> lines) {
		// One craft gets a line per dye. Several crafts would get too tall, so those pack dyes together.
		int perLine = crafts.size() == 1 ? 1 : DYES_PER_LINE;
		for (int craft = 0; craft < crafts.size(); craft++) {
			List<Component> dyes = countedDyes(crafts.get(craft));
			for (int from = 0; from < dyes.size(); from += perLine) {
				MutableComponent line = Component.literal(" ").withStyle(ChatFormatting.GRAY);
				if (crafts.size() > 1) {
					line.append(from == 0 ? (craft + 1) + ". " : "   ");
				}
				for (int i = from; i < Math.min(from + perLine, dyes.size()); i++) {
					line.append(i > from ? "  " : "").append(dyes.get(i));
				}
				lines.add(line);
			}
		}
	}

	private static List<Component> countedDyes(List<DyeColor> dyes) {
		Map<DyeColor, Integer> counts = new EnumMap<>(DyeColor.class);
		dyes.forEach(dye -> counts.merge(dye, 1, Integer::sum));

		List<Component> result = new ArrayList<>(counts.size());
		counts.forEach((dye, count) -> {
			Identifier sprite = Identifier.withDefaultNamespace("item/" + dye.getName() + "_dye");
			MutableComponent entry = Component.empty()
				.append(Component.object(new AtlasSprite(AtlasIds.ITEMS, sprite)).withStyle(ChatFormatting.WHITE))
				.append(" ")
				.append(DyeItem.byColor(dye).getName());
			result.add(count > 1 ? entry.append(" ×" + count) : entry);
		});
		return result;
	}

	private static MutableComponent text(String key, Object... args) {
		return Component.translatable("tooltip.leather_dye_viewer." + key, args);
	}

	private static String hex(int rgb) {
		return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
	}
}
