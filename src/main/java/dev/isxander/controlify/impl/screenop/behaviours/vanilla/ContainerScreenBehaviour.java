/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.screenop.behaviours.vanilla;

import dev.isxander.controlify.api.contextual.ContainerContext;
import dev.isxander.controlify.api.contextual.GuideInstance;
import dev.isxander.controlify.api.controller.Controller;
import dev.isxander.controlify.api.screenop.ScreenBehaviour;
import dev.isxander.controlify.api.screenop.ScreenContext;
import dev.isxander.controlify.api.screenop.SnapPoint;
import dev.isxander.controlify.impl.action.ControlifyActions;
import dev.isxander.controlify.impl.contextual.ContextualDomains;
import dev.isxander.controlify.impl.controller.ControllerImpl;
import dev.isxander.controlify.impl.gui.guide.GuideRenderer;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import dev.isxander.controlify.mixins.feature.guide.screen.AbstractContainerScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.ItemSlotMouseAction;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/// Inventory interaction, slot snap targets and the contextual inventory guide.
/// Recipe books and creative tabs add independent behaviours to this one.
public final class ContainerScreenBehaviour implements ScreenBehaviour {
	private static final long DOUBLE_CLICK_THRESHOLD_NANOS = 250_000_000L;

	private final ScreenContext<? extends AbstractContainerScreen<?>> context;
	private final AbstractContainerScreen<?> screen;
	private final Access access;
	private final AbstractContainerScreenAccessor geometry;
	private final GuideInstance<ContainerContext> guide;
	private final GuideRenderer.Renderable guideRenderer;
	private @Nullable Slot previousSlot;
	private @Nullable LastSelect lastSelect;

	public ContainerScreenBehaviour(ScreenContext<? extends AbstractContainerScreen<?>> context) {
		this.context = context;
		this.screen = context.screen();
		this.access = (Access) screen;
		this.geometry = (AbstractContainerScreenAccessor) screen;
		this.guide = ContextualDomains.INSTANCE.container().createGuideInstance(Minecraft.getInstance().font);
		this.guideRenderer = (GuideRenderer.Renderable) guide.renderable(true, false);
	}

	@Override
	public void handleInteraction(Controller controller, Runnable next) {
		if (!context.isVirtualMouseEnabled()) {
			lastSelect = null;
			next.run();
			return;
		}
		var slot = access.controlify$getHoveredSlot();
		boolean slotActionTaken = false;
		if (slot != null) {
			if (slot.hasItem() && access.controlify$handleItemSlotActions((ControllerImpl) controller)) {
				// Handled pulses are consumed; still continue so back/tab are not swallowed.
				next.run();
				return;
			}
			while (MinecraftUtil.getScreen() == screen && ControlifyActions.INV_SELECT.on(controller).pulse().consumePulse()) {
				handleSelect(slot);
				context.playNavigationHaptic(controller);
			}
			boolean slotHasItem = slot.hasItem();
			while (MinecraftUtil.getScreen() == screen && ControlifyActions.INV_QUICK_MOVE.on(controller).pulse().consumePulse()) {
				access.controlify$clickSlot(slot, slot.index, 0, ContainerInput.QUICK_MOVE);
				context.playNavigationHaptic(controller);
				slotActionTaken |= slotHasItem;
			}
			if (ControlifyActions.INV_TAKE_HALF.on(controller).pulse().consumeAllPulses()) {
				access.controlify$clickSlot(slot, slot.index, 1, ContainerInput.PICKUP);
				context.playNavigationHaptic(controller);
			}
			if (ControlifyActions.INV_SWAP_OFFHAND.on(controller).pulse().consumeAllPulses()
					&& screen.getMenu().getCarried().isEmpty()) {
				access.controlify$clickSlot(slot, slot.index, 40, ContainerInput.SWAP);
				context.playNavigationHaptic(controller);
			}
		} else {
			context.virtualMouse().emulateClicks(controller);
		}
		if (MinecraftUtil.getScreen() == screen && !screen.getMenu().getCarried().isEmpty()) {
			// Quick move shares a button with drop: a quick move this tick must not also drop the carried stack.
			boolean drop = ControlifyActions.DROP_INVENTORY.on(controller).pulse().consumeAllPulses();
			if (drop && !slotActionTaken) {
				access.controlify$clickSlot(null, -999, 0, ContainerInput.PICKUP);
				context.playNavigationHaptic(controller);
			}
		}
		next.run();
	}

	private void handleSelect(Slot slot) {
		long now = System.nanoTime();
		var menu = screen.getMenu();
		var carried = menu.getCarried();
		boolean doubleClick = lastSelect != null && lastSelect.matches(slot, now, carried, slot.getItem());
		lastSelect = null;

		if (doubleClick && menu.canTakeItemForPickAll(ItemStack.EMPTY, slot)) {
			if (tryPickupAll(slot, carried)) {
				return;
			}
			if (carried.isEmpty() && slot.hasItem()) {
				access.controlify$clickSlot(slot, slot.index, 0, ContainerInput.PICKUP);
				if (MinecraftUtil.getScreen() == screen) {
					tryPickupAll(slot, menu.getCarried());
				}
				return;
			}
		}

		access.controlify$clickSlot(slot, slot.index, 0, ContainerInput.PICKUP);
		if (!doubleClick && MinecraftUtil.getScreen() == screen && (!menu.getCarried().isEmpty() || slot.hasItem())) {
			lastSelect = new LastSelect(slot, now, menu.getCarried().copy(), slot.getItem().copy());
		}
	}

	private boolean tryPickupAll(Slot slot, ItemStack carried) {
		if (!carried.isEmpty() && carried.getCount() < carried.getMaxStackSize() && !slot.hasItem()) {
			access.controlify$clickSlot(slot, slot.index, 0, ContainerInput.PICKUP_ALL);
			return true;
		}
		return false;
	}

	@Override
	public void onScreenActiveChanged(boolean active) {
		if (!active) {
			lastSelect = null;
		}
	}

	private record LastSelect(Slot slot, long timeNanos, ItemStack carried, ItemStack slotItem) {
		boolean matches(Slot slot, long nowNanos, ItemStack carried, ItemStack slotItem) {
			return this.slot == slot
					&& nowNanos - this.timeNanos <= DOUBLE_CLICK_THRESHOLD_NANOS
					&& ItemStack.matches(this.carried, carried)
					&& ItemStack.matches(this.slotItem, slotItem);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, float tickDelta, Controller controller, Runnable next) {
		next.run();
		if (MinecraftUtil.getScreen() != screen || !context.inputMode().isController()) {
			return;
		}
		var slot = access.controlify$getHoveredSlot();
		if (slot != previousSlot) {
			if (slot != null) {
				context.playNavigationHaptic(controller);
			}
			previousSlot = slot;
		}
		var settings = ((ControllerImpl) controller).settings().generic.guide;
		if (!settings.showScreenGuides) {
			return;
		}
		var mouse = context.virtualMouse();
		guide.update(new ContainerContext(
				Minecraft.getInstance().player, slot, screen.getMenu().getCarried(),
				access.controlify$hasClickedOutside(mouse.getCurrentX(1f), mouse.getCurrentY(1f)),
				controller
		));
		guideRenderer.setGuiScale(settings.screenGuiScale);
		//? if >=26.4 {
		guideRenderer.extractRenderState(graphics);
		//?} else {
		//guideRenderer.extractRenderState(graphics, (int) mouse.getCurrentX(tickDelta), (int) mouse.getCurrentY(tickDelta), tickDelta);
		//?}
	}

	@Override
	public void collectSnapPoints(Consumer<SnapPoint> output, Runnable next) {
		for (var slot : screen.getMenu().slots) {
			if (slot.isActive()) {
				output.accept(new SnapPoint(geometry.controlify$getLeftPos() + slot.x + 8,
						geometry.controlify$getTopPos() + slot.y + 8, 17));
			}
		}
		next.run();
	}

	public interface Access {
		@Nullable Slot controlify$getHoveredSlot();

		boolean controlify$hasClickedOutside(double mouseX, double mouseY);

		void controlify$clickSlot(@Nullable Slot slot, int slotId, int button, ContainerInput input);

		boolean controlify$handleItemSlotActions(ControllerImpl controller);
	}

	/// Implemented on 26.4's `SlotWidget`, which owns each slot's item action.
	public interface SlotWidgetAccess {
		ItemSlotMouseAction controlify$getItemSlotMouseAction();
	}
}
