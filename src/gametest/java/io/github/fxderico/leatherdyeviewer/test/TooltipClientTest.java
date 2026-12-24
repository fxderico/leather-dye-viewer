package io.github.fxderico.leatherdyeviewer.test;

import io.github.fxderico.leatherdyeviewer.client.DyeSolver;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.DyedItemColor;

public class TooltipClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			solverAgreesWithVanilla();

			ItemStack recorded = dye(new ItemStack(Items.LEATHER_CHESTPLATE), DyeColor.RED, DyeColor.BLUE, DyeColor.RED);
			ItemStack unrecorded = recorded.copy();
			unrecorded.remove(DataComponents.CUSTOM_DATA);
			ItemStack recordedTwice = dye(recorded, DyeColor.WHITE, DyeColor.LIGHT_BLUE);
			ItemStack arbitrary = new ItemStack(Items.LEATHER_CHESTPLATE);
			arbitrary.set(DataComponents.DYED_COLOR, new DyedItemColor(0x00FF00));
			ItemStack dyedOver = dye(arbitrary, DyeColor.PINK);

			show(context, world, "recorded", recorded, "Dyes used:", "Red Dye ×2", "Blue Dye");
			show(context, world, "calculated", unrecorded, "One way to make this color:", "Red Dye ×2", "Blue Dye");
			show(context, world, "recorded-twice", recordedTwice, "Dyes used:", "1. ", "2. ", "White Dye");
			show(context, world, "closest", arbitrary, "No exact recipe found, closest is #");
			show(context, world, "dyed-over", dyedOver, "Was already #00FF00", "Then dyed with:", "Pink Dye");
			check(!lines(context, new ItemStack(Items.LEATHER_CHESTPLATE)).contains("Dye"), "undyed armor got extra lines");
		}
	}

	private static ItemStack dye(ItemStack stack, DyeColor... dyes) {
		List<DyeItem> items = new ArrayList<>();
		for (DyeColor dye : dyes) {
			items.add(DyeItem.byColor(dye));
		}
		return DyedItemColor.applyDyes(stack, items);
	}

	/** Dyes armor at random with vanilla code, then replays the solver's answer through vanilla code as well. */
	private static void solverAgreesWithVanilla() {
		DyeSolver solver = new DyeSolver();
		Random random = new Random(42);
		int solved = 0;
		int total = 60;
		for (int i = 0; i < total; i++) {
			ItemStack stack = new ItemStack(Items.LEATHER_HELMET);
			int crafts = 1 + i % 2;
			for (int craft = 0; craft < crafts; craft++) {
				stack = dye(stack, random.ints(1 + random.nextInt(8), 0, 16).mapToObj(DyeColor::byId).toArray(DyeColor[]::new));
			}
			int color = stack.get(DataComponents.DYED_COLOR).rgb() & 0xFFFFFF;

			DyeSolver.Solution solution = solver.solve(color);
			ItemStack replay = new ItemStack(Items.LEATHER_HELMET);
			for (List<DyeColor> craft : solution.crafts()) {
				replay = dye(replay, craft.toArray(DyeColor[]::new));
			}
			int replayed = replay.get(DataComponents.DYED_COLOR).rgb() & 0xFFFFFF;
			check(replayed == solution.color(), "solver mixes colors differently from vanilla");
			check(solution.exact() == (replayed == color), "solver mislabelled its answer");
			check(crafts > 1 || solution.exact(), "a single craft must always be solvable");
			solved += solution.exact() ? 1 : 0;
		}
		System.out.println("Solver found exact dyes for " + solved + "/" + total + " random colors");
		check(solved >= total * 9 / 10, "solver found only " + solved + "/" + total);
	}

	private static void show(ClientGameTestContext context, TestSingleplayerContext world, String name, ItemStack stack, String... expected) {
		world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().getInventory().setItem(9, stack.copy()));
		context.waitFor(client -> ItemStack.matches(client.player.getInventory().getItem(9), stack));
		context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
		context.waitForScreen(InventoryScreen.class);
		// Slot 9 is the top left of the main inventory, whose 176x166 panel is centered.
		double[] cursor = context.computeOnClient(client -> {
			double scale = client.getWindow().getGuiScale();
			return new double[] {
				((client.getWindow().getGuiScaledWidth() - 176) / 2 + 16) * scale,
				((client.getWindow().getGuiScaledHeight() - 166) / 2 + 92) * scale
			};
		});
		context.getInput().setCursorPos(cursor[0], cursor[1]);
		context.waitFor(client -> !text(client, stack).contains("Working out"), 600);
		String text = lines(context, stack);
		for (String part : expected) {
			check(text.contains(part), name + " is missing '" + part + "' in:\n" + text);
		}
		context.waitTicks(2);
		context.takeScreenshot(name);
		context.setScreen(() -> null);
	}

	private static String lines(ClientGameTestContext context, ItemStack stack) {
		return context.computeOnClient(client -> text(client, stack));
	}

	private static String text(Minecraft client, ItemStack stack) {
		StringBuilder text = new StringBuilder();
		stack.getTooltipLines(Item.TooltipContext.of(client.level), client.player, TooltipFlag.NORMAL)
			.forEach(line -> text.append(line.getString()).append('\n'));
		return text.toString();
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
