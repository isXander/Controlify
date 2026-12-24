/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.gametest.tests;

import dev.isxander.controlify.api.InputMode;
import dev.isxander.controlify.api.screenop.SnapPoint;
import dev.isxander.controlify.gametest.framework.TestUnitWorldContext;
import dev.isxander.controlify.gametest.framework.controller.ControlifyGameTestContext;
import dev.isxander.controlify.gametest.framework.controller.TestControllerContext;
import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.impl.screenop.ScreenRuntime;
import dev.isxander.controlify.impl.screenop.behaviours.vanilla.ContainerScreenBehaviour;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import dev.isxander.controlify.mixins.feature.guide.screen.AbstractContainerScreenAccessor;
import dev.isxander.sdl.SdlGamepad;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector2d;

import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;

/// Exercises double-pressing `INV_SELECT` in containers to collect matching items via `PICKUP_ALL`.
@SuppressWarnings("UnstableApiUsage")
public class ContainerDoubleClickTests implements FabricClientGameTest {
	private static final int CRAFT_SLOT_1 = 1;
	private static final int INV_SLOT_0 = 10;
	private static final int INV_SLOT_1 = 11;
	private static final int INV_SLOT_2 = 12;
	private static final int INV_SLOT_3 = 13;

	@Override
	public void runTest(ClientGameTestContext context) {
		var controlify = new ControlifyGameTestContext(context);
		controlify.resetSettings();

		try (var controller = controlify.virtualControllerBuilder().withXbox().attach();
			var world = new TestUnitWorldContext(context);
			var region = world.allocateRegion(3, 3, 3)) {
			var tablePos = new BlockPos(1, 1, 2);
			region.setBlock(tablePos, Blocks.CRAFTING_TABLE);
			region.runOnServer((_, player) -> player.setGameMode(GameType.SURVIVAL));

			context.runOnClient(client -> {
				client.player.getRecipeBook().setOpen(RecipeBookType.CRAFTING, false);
				Controlify.instance().setCurrentController(controller.getControllerImpl(), true);
				Controlify.instance().setInputMode(InputMode.CONTROLLER);
			});
			region.runOnServer((level, player) -> {
				var pos = region.absolutePos(tablePos);
				player.openMenu(level.getBlockState(pos).getMenuProvider(level, pos));
			});
			context.waitForScreen(CraftingScreen.class);

			// 1. Empty-hand double-press on a scattered stack collects all matching items.
			resetContainer(context, region, menu -> {
				menu.getSlot(INV_SLOT_0).set(new ItemStack(Items.COBBLESTONE, 10));
				menu.getSlot(INV_SLOT_1).set(new ItemStack(Items.COBBLESTONE, 12));
				menu.getSlot(INV_SLOT_2).set(new ItemStack(Items.COBBLESTONE, 8));
			});
			context.waitFor(_ -> clientCarriedEmpty() && clientSlotCount(INV_SLOT_0) == 10 && clientSlotCount(INV_SLOT_2) == 8);
			hoverSlot(context, INV_SLOT_0);
			doubleTapSelect(context, controller);
			waitForCarriedAndSlots(context, region, Items.COBBLESTONE, 30, 0, 0, 0);

			// 2. Holding a partial stack and double-pressing an empty slot collects all matching items.
			resetContainer(context, region, menu -> {
				menu.getSlot(INV_SLOT_1).set(new ItemStack(Items.COBBLESTONE, 15));
				menu.getSlot(INV_SLOT_2).set(new ItemStack(Items.COBBLESTONE, 10));
				menu.getSlot(INV_SLOT_3).set(new ItemStack(Items.COBBLESTONE, 7));
			});
			context.waitFor(_ -> clientCarriedEmpty() && clientSlotCount(INV_SLOT_0) == 0 && clientSlotCount(INV_SLOT_2) == 10);
			hoverSlot(context, INV_SLOT_2);
			controller.tapButton(SdlGamepad.SDL_GAMEPAD_BUTTON_SOUTH);
			context.waitFor(_ -> clientCarriedIs(Items.COBBLESTONE, 10) && clientSlotCount(INV_SLOT_2) == 0, 20);
			hoverSlot(context, INV_SLOT_0);
			doubleTapSelect(context, controller);
			waitForCarriedAndSlots(context, region, Items.COBBLESTONE, 32, 0, 0, 0);
			context.waitFor(_ -> clientSlotCount(INV_SLOT_3) == 0, 20);

			// 3. Two presses spaced past the 250 ms threshold pick up and place back without collecting.
			resetContainer(context, region, menu -> {
				menu.getSlot(INV_SLOT_0).set(new ItemStack(Items.COBBLESTONE, 10));
				menu.getSlot(INV_SLOT_1).set(new ItemStack(Items.COBBLESTONE, 12));
			});
			context.waitFor(_ -> clientCarriedEmpty() && clientSlotCount(INV_SLOT_0) == 10 && clientSlotCount(INV_SLOT_1) == 12);
			hoverSlot(context, INV_SLOT_0);
			controller.tapButton(SdlGamepad.SDL_GAMEPAD_BUTTON_SOUTH);
			context.waitFor(_ -> clientCarriedIs(Items.COBBLESTONE, 10) && clientSlotCount(INV_SLOT_0) == 0, 20);
			waitForDoubleClickWindowToExpire(context);
			controller.tapButton(SdlGamepad.SDL_GAMEPAD_BUTTON_SOUTH);
			waitForCarriedAndSlots(context, region, Items.AIR, 0, 10, 12, 0);

			// 4. Double-pressing an unstackable item places it back rather than sending a no-op PICKUP_ALL.
			resetContainer(context, region, menu -> {
				menu.getSlot(INV_SLOT_0).set(new ItemStack(Items.DIAMOND_SWORD, 1));
			});
			context.waitFor(_ -> clientCarriedEmpty() && clientSlotCount(INV_SLOT_0) == 1);
			hoverSlot(context, INV_SLOT_0);
			controller.holdButton(SdlGamepad.SDL_GAMEPAD_BUTTON_SOUTH);
			context.waitTick();
			controller.releaseButton(SdlGamepad.SDL_GAMEPAD_BUTTON_SOUTH);
			context.waitFor(_ -> clientCarriedIs(Items.DIAMOND_SWORD, 1) && clientSlotCount(INV_SLOT_0) == 0, 20);
			controller.holdButton(SdlGamepad.SDL_GAMEPAD_BUTTON_SOUTH);
			context.waitTick();
			controller.releaseButton(SdlGamepad.SDL_GAMEPAD_BUTTON_SOUTH);
			waitForCarriedAndSlots(context, region, Items.AIR, 0, 1, 0, 0);

			// 5. Rapidly pressing select on a crafting result slot crafts multiple times instead of PICKUP_ALL.
			resetContainer(context, region, menu -> {
				menu.getSlot(CRAFT_SLOT_1).set(new ItemStack(Items.OAK_LOG, 2));
			});
			context.waitFor(_ -> clientCarriedEmpty() && clientSlotCount(CraftingMenu.RESULT_SLOT) == 4);
			hoverSlot(context, CraftingMenu.RESULT_SLOT);
			doubleTapSelect(context, controller);
			context.waitFor(_ -> clientCarriedIs(Items.OAK_PLANKS, 8)
				&& clientSlotCount(CRAFT_SLOT_1) == 0, 20);
			waitForServerCarried(context, region, Items.OAK_PLANKS, 8);

			// 6. Pressing select (A), placing one item with take-half (X), then pressing select (A)
			// within 250 ms places the remaining stack back without triggering PICKUP_ALL.
			resetContainer(context, region, menu -> {
				menu.getSlot(INV_SLOT_0).set(new ItemStack(Items.COBBLESTONE, 10));
				menu.getSlot(INV_SLOT_1).set(new ItemStack(Items.COBBLESTONE, 12));
			});
			context.waitFor(_ -> clientCarriedEmpty() && clientSlotCount(INV_SLOT_0) == 10 && clientSlotCount(INV_SLOT_1) == 12);
			hoverSlot(context, INV_SLOT_0);
			controller.holdButton(SdlGamepad.SDL_GAMEPAD_BUTTON_SOUTH);
			context.waitTick();
			controller.releaseButton(SdlGamepad.SDL_GAMEPAD_BUTTON_SOUTH);
			context.waitFor(_ -> clientCarriedIs(Items.COBBLESTONE, 10) && clientSlotCount(INV_SLOT_0) == 0, 20);
			controller.holdButton(SdlGamepad.SDL_GAMEPAD_BUTTON_WEST);
			context.waitTick();
			controller.releaseButton(SdlGamepad.SDL_GAMEPAD_BUTTON_WEST);
			context.waitFor(_ -> clientCarriedIs(Items.COBBLESTONE, 9) && clientSlotCount(INV_SLOT_0) == 1, 20);
			controller.holdButton(SdlGamepad.SDL_GAMEPAD_BUTTON_SOUTH);
			context.waitTick();
			controller.releaseButton(SdlGamepad.SDL_GAMEPAD_BUTTON_SOUTH);
			waitForCarriedAndSlots(context, region, Items.AIR, 0, 10, 12, 0);
		} finally {
			controlify.resetSettings();
		}
	}

	private static void waitForCarriedAndSlots(
		ClientGameTestContext context,
		TestUnitWorldContext.TestRegionContext region,
		Item expectedCarriedItem,
		int expectedCarriedCount,
		int expectedSlot0,
		int expectedSlot1,
		int expectedSlot2
	) {
		context.waitFor(_ -> (expectedCarriedCount == 0 ? clientCarriedEmpty() : clientCarriedIs(expectedCarriedItem, expectedCarriedCount))
			&& clientSlotCount(INV_SLOT_0) == expectedSlot0
			&& clientSlotCount(INV_SLOT_1) == expectedSlot1
			&& clientSlotCount(INV_SLOT_2) == expectedSlot2, 20);
		waitForServerCarried(context, region, expectedCarriedItem, expectedCarriedCount);
	}

	private static void waitForServerCarried(
		ClientGameTestContext context,
		TestUnitWorldContext.TestRegionContext region,
		Item expectedItem,
		int expectedCount
	) {
		for (int i = 0; i < 20; i++) {
			boolean matches = region.computeOnServer((_, player) -> {
				var carried = player.containerMenu.getCarried();
				return expectedCount == 0
					? carried.isEmpty()
					: carried.getItem() == expectedItem && carried.getCount() == expectedCount;
			});
			if (matches) {
				return;
			}
			context.waitTick();
		}
		throw new AssertionError("Timed out waiting for server carried item " + expectedItem + " x" + expectedCount);
	}

	private static void resetContainer(
		ClientGameTestContext context,
		TestUnitWorldContext.TestRegionContext region,
		Consumer<CraftingMenu> setup
	) {
		region.runOnServer((_, player) -> {
			var menu = (CraftingMenu) player.containerMenu;
			menu.setCarried(ItemStack.EMPTY);
			player.getInventory().clearContent();
			for (int i = CRAFT_SLOT_1; i < INV_SLOT_0; i++) {
				menu.getSlot(i).set(ItemStack.EMPTY);
			}
			setup.accept(menu);
			player.getInventory().setChanged();
			menu.broadcastFullState();
		});
		// Ensure previous test clicks cannot pair with the next scenario.
		waitForDoubleClickWindowToExpire(context);
	}

	private static void waitForDoubleClickWindowToExpire(ClientGameTestContext context) {
		long deadline = System.nanoTime() + 300_000_000L;
		while (System.nanoTime() < deadline) {
			LockSupport.parkNanos(10_000_000L);
			context.waitTick();
		}
	}

	private static void hoverSlot(ClientGameTestContext context, int slotIndex) {
		context.runOnClient(client -> {
			var screen = (AbstractContainerScreen<?>) MinecraftUtil.getScreen();
			var slot = screen.getMenu().getSlot(slotIndex);
			var geometry = (AbstractContainerScreenAccessor) screen;
			var window = client.getWindow();
			var scaleFactor = new Vector2d(
				(double) window.getGuiScaledWidth() / (double) window.getScreenWidth(),
				(double) window.getGuiScaledHeight() / (double) window.getScreenHeight()
			);
			var point = new SnapPoint(geometry.controlify$getLeftPos() + slot.x + 8, geometry.controlify$getTopPos() + slot.y + 8, 17);
			ScreenRuntime.virtualMouse().orElseThrow().snapToPoint(point, scaleFactor);
		});
		context.waitFor(_ -> {
			var screen = (AbstractContainerScreen<?>) MinecraftUtil.getScreen();
			Slot hovered = ((ContainerScreenBehaviour.Access) screen).controlify$getHoveredSlot();
			return hovered != null && hovered.index == slotIndex;
		}, 20);
	}

	private static void doubleTapSelect(ClientGameTestContext context, TestControllerContext<?> controller) {
		controller.holdButton(SdlGamepad.SDL_GAMEPAD_BUTTON_SOUTH);
		context.waitTick();
		controller.releaseButton(SdlGamepad.SDL_GAMEPAD_BUTTON_SOUTH);
		context.waitTick();
		controller.holdButton(SdlGamepad.SDL_GAMEPAD_BUTTON_SOUTH);
		context.waitTick();
		controller.releaseButton(SdlGamepad.SDL_GAMEPAD_BUTTON_SOUTH);
		context.waitTick();
	}

	private static boolean clientCarriedEmpty() {
		var screen = (AbstractContainerScreen<?>) MinecraftUtil.getScreen();
		return screen.getMenu().getCarried().isEmpty();
	}

	private static boolean clientCarriedIs(Item item, int count) {
		var screen = (AbstractContainerScreen<?>) MinecraftUtil.getScreen();
		var carried = screen.getMenu().getCarried();
		return carried.getItem() == item && carried.getCount() == count;
	}

	private static int clientSlotCount(int slotIndex) {
		var screen = (AbstractContainerScreen<?>) MinecraftUtil.getScreen();
		return screen.getMenu().getSlot(slotIndex).getItem().getCount();
	}
}
