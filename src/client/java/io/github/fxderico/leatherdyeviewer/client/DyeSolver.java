package io.github.fxderico.leatherdyeviewer.client;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.DyeColor;

/**
 * Works backwards from a color to dyes that produce it.
 *
 * <p>One craft holds up to 8 dyes and their order doesn't matter, which leaves 735,470 combinations. Those are all
 * indexed up front. Colors that need re-dyeing are found by trying one more craft on top of every indexed color.
 */
public final class DyeSolver {
	private static final int MAX_DYES = 8;
	/** Dyes tried in the second craft. Going to 3 costs seconds and finds next to nothing extra. */
	private static final int MAX_SECOND_CRAFT_DYES = 2;

	private static final DyeColor[] DYES = DyeColor.values();

	/** @param exact false if no recipe was found and this is only the nearest color */
	public record Solution(List<List<DyeColor>> crafts, int color, boolean exact) {
	}

	/** Color to combo. A combo packs one dye per 4 bits, with the number of dyes above bit 32. */
	private final Int2LongOpenHashMap combos = new Int2LongOpenHashMap(620_000);
	/** Every key of {@link #combos}, fewest dyes first. */
	private final int[] colors;
	private final List<Mix> secondCrafts = new ArrayList<>();

	public DyeSolver() {
		IntArrayList found = new IntArrayList(620_000);
		for (int size = 1; size <= MAX_DYES; size++) {
			enumerate(Mix.EMPTY, 0, size, mix -> {
				int color = mix.color();
				if (!combos.containsKey(color)) {
					combos.put(color, mix.packed());
					found.add(color);
				}
			});
		}
		combos.trim();
		colors = found.toIntArray();

		for (int size = 1; size <= MAX_SECOND_CRAFT_DYES; size++) {
			enumerate(Mix.EMPTY, 0, size, secondCrafts::add);
		}
	}

	public Solution solve(int rgb) {
		int target = rgb & 0xFFFFFF;
		if (combos.containsKey(target)) {
			return new Solution(List.of(unpack(combos.get(target))), target, true);
		}

		for (Mix second : secondCrafts) {
			for (int first : colors) {
				if (second.colorOver(first) == target) {
					return new Solution(List.of(unpack(combos.get(first)), unpack(second.packed())), target, true);
				}
			}
		}

		int nearest = colors[0];
		long best = Long.MAX_VALUE;
		for (int color : colors) {
			long distance = distance(color, target);
			if (distance < best) {
				best = distance;
				nearest = color;
			}
		}
		return new Solution(List.of(unpack(combos.get(nearest))), nearest, false);
	}

	private interface Visitor {
		void visit(Mix mix);
	}

	private static void enumerate(Mix mix, int firstDye, int remaining, Visitor visitor) {
		if (remaining == 0) {
			visitor.visit(mix);
			return;
		}
		for (int dye = firstDye; dye < DYES.length; dye++) {
			enumerate(mix.plus(dye), dye, remaining - 1, visitor);
		}
	}

	private static List<DyeColor> unpack(long packed) {
		int size = (int) (packed >>> 32);
		List<DyeColor> dyes = new ArrayList<>(size);
		for (int i = size - 1; i >= 0; i--) {
			dyes.add(DYES[(int) (packed >>> (i * 4)) & 15]);
		}
		return dyes;
	}

	/** "Redmean", a cheap approximation of how different two colors look. */
	private static long distance(int a, int b) {
		long redMean = (red(a) + red(b)) / 2;
		long r = red(a) - red(b);
		long g = green(a) - green(b);
		long bl = blue(a) - blue(b);
		return (512 + redMean) * r * r + 1024 * g * g + (767 - redMean) * bl * bl;
	}

	private static int red(int color) {
		return color >> 16 & 255;
	}

	private static int green(int color) {
		return color >> 8 & 255;
	}

	private static int blue(int color) {
		return color & 255;
	}

	private static int brightest(int color) {
		return Math.max(red(color), Math.max(green(color), blue(color)));
	}

	/** Running totals for a set of dyes, as kept by {@code DyedItemColor.applyDyes}. */
	private record Mix(int red, int green, int blue, int brightest, int count, long packed) {
		static final Mix EMPTY = new Mix(0, 0, 0, 0, 0, 0);

		Mix plus(int dye) {
			int color = DYES[dye].getTextureDiffuseColor();
			long dyes = (packed & 0xFFFFFFFFL) << 4 | dye;
			return new Mix(red + DyeSolver.red(color), green + DyeSolver.green(color), blue + DyeSolver.blue(color),
				brightest + DyeSolver.brightest(color), count + 1, (long) (count + 1) << 32 | dyes);
		}

		int color() {
			return mix(red, green, blue, brightest, count);
		}

		/** The result of applying these dyes to an item that is already dyed. */
		int colorOver(int base) {
			return mix(red + DyeSolver.red(base), green + DyeSolver.green(base), blue + DyeSolver.blue(base),
				brightest + DyeSolver.brightest(base), count + 1);
		}

		/** Must match vanilla bit for bit, including float rounding. */
		private static int mix(int red, int green, int blue, int brightest, int count) {
			int r = red / count;
			int g = green / count;
			int b = blue / count;
			float averageBrightest = (float) brightest / count;
			float brightestAverage = Math.max(r, Math.max(g, b));
			r = (int) (r * averageBrightest / brightestAverage);
			g = (int) (g * averageBrightest / brightestAverage);
			b = (int) (b * averageBrightest / brightestAverage);
			return r << 16 | g << 8 | b;
		}
	}
}
