/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.gui.components;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractContainerWidget;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.Layout;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.navigation.ScreenAxis;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/// Stands in for vanilla's `ScrollableLayout` and `AbstractScrollArea`, which 1.21.1 doesn't have.
/// Shows a layout through a viewport with a scrollbar, keeping vanilla's methods so the screens using it match main.
/// The scrollbar's space is reserved on the right only, without spacing, which is what main asks vanilla's for.
public class ScrollableLayout implements Layout {
	private static final int SCROLLBAR_WIDTH = 6;
	private static final int SCROLLER_MIN_HEIGHT = 32;
	private static final int SCROLL_RATE = 10;

	private static final ResourceLocation SCROLLER_SPRITE = ResourceLocation.withDefaultNamespace("widget/scroller");
	private static final ResourceLocation SCROLLER_BACKGROUND_SPRITE = ResourceLocation.withDefaultNamespace("widget/scroller_background");

	private final Layout content;
	private final Container container;
	private int minWidth;
	private int minHeight;
	private int maxHeight;

	public ScrollableLayout(Minecraft minecraft, Layout content, int maxHeight) {
		this.content = content;
		this.maxHeight = maxHeight;
		this.container = new Container(minecraft, maxHeight);
	}

	public void setMinWidth(int minWidth) {
		this.minWidth = minWidth;
		this.updateSize();
	}

	public void setMinHeight(int minHeight) {
		this.minHeight = minHeight;
		this.updateSize();
	}

	public void setMaxHeight(int maxHeight) {
		this.maxHeight = maxHeight;
		this.updateSize();
	}

	private void updateSize() {
		this.container.setWidth(Math.max(this.content.getWidth(), this.minWidth) + SCROLLBAR_WIDTH);
		this.container.setHeight(Math.max(Math.min(this.content.getHeight(), this.maxHeight), this.minHeight));
		this.container.setScrollAmount(this.container.scrollAmount);
	}

	@Override
	public void arrangeElements() {
		this.content.arrangeElements();
		this.updateSize();
	}

	@Override
	public void visitChildren(@NonNull Consumer<LayoutElement> visitor) {
		visitor.accept(this.container);
	}

	@Override
	public void setX(int x) {
		this.container.setX(x);
	}

	@Override
	public void setY(int y) {
		this.container.setY(y);
	}

	@Override
	public int getX() {
		return this.container.getX();
	}

	@Override
	public int getY() {
		return this.container.getY();
	}

	@Override
	public int getWidth() {
		return this.container.getWidth();
	}

	@Override
	public int getHeight() {
		return this.container.getHeight();
	}

	private class Container extends AbstractContainerWidget {
		private final Minecraft minecraft;
		private final List<AbstractWidget> children = new ArrayList<>();
		private double scrollAmount;
		private boolean scrolling;
		private @Nullable NarratableEntry lastNarrated;

		private Container(Minecraft minecraft, int height) {
			super(0, 0, 0, height, CommonComponents.EMPTY);
			this.minecraft = minecraft;
			content.visitWidgets(this.children::add);
		}

		@Override
		public @NonNull List<? extends GuiEventListener> children() {
			return this.children;
		}

		@Override
		public void setX(int x) {
			super.setX(x);
			content.setX(x);
		}

		@Override
		public void setY(int y) {
			super.setY(y);
			this.positionContent();
		}

		private void positionContent() {
			content.setY(this.getY() - (int) this.scrollAmount);
		}

		private int maxScrollAmount() {
			return Math.max(0, content.getHeight() - this.getHeight());
		}

		private void setScrollAmount(double scrollAmount) {
			this.scrollAmount = Mth.clamp(scrollAmount, 0, this.maxScrollAmount());
			this.positionContent();
		}

		private int scrollbarX() {
			return this.getRight() - SCROLLBAR_WIDTH;
		}

		private int scrollerHeight() {
			int proportional = this.getHeight() * this.getHeight() / content.getHeight();
			return Math.min(Math.max(proportional, SCROLLER_MIN_HEIGHT), this.getHeight() - 8);
		}

		@Override
		protected void renderWidget(@NonNull GuiGraphics graphics, int mouseX, int mouseY, float a) {
			graphics.enableScissor(this.getX(), this.getY(), this.getRight(), this.getBottom());
			for (AbstractWidget child : this.children) {
				child.render(graphics, mouseX, mouseY, a);
			}
			graphics.disableScissor();

			int maxScroll = this.maxScrollAmount();
			if (maxScroll > 0) {
				int scrollerHeight = this.scrollerHeight();
				int scrollerY = this.getY() + (int) this.scrollAmount * (this.getHeight() - scrollerHeight) / maxScroll;
				RenderSystem.enableBlend();
				graphics.blitSprite(SCROLLER_BACKGROUND_SPRITE, this.scrollbarX(), this.getY(), SCROLLBAR_WIDTH, this.getHeight());
				graphics.blitSprite(SCROLLER_SPRITE, this.scrollbarX(), scrollerY, SCROLLBAR_WIDTH, scrollerHeight);
				RenderSystem.disableBlend();
			}
		}

		@Override
		public boolean mouseClicked(double mouseX, double mouseY, int button) {
			// 1.21.1 offers clicks to every child, so rows scrolled out of view would take clicks meant for the header or footer
			if (!this.isMouseOver(mouseX, mouseY)) {
				return false;
			}
			this.scrolling = button == 0 && this.maxScrollAmount() > 0 && mouseX >= this.scrollbarX();
			return super.mouseClicked(mouseX, mouseY, button) || this.scrolling;
		}

		@Override
		public boolean mouseReleased(double mouseX, double mouseY, int button) {
			if (button == 0) {
				this.scrolling = false;
			}
			return super.mouseReleased(mouseX, mouseY, button);
		}

		@Override
		public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
			if (!this.scrolling) {
				return super.mouseDragged(mouseX, mouseY, button, dx, dy);
			}
			if (mouseY < this.getY()) {
				this.setScrollAmount(0);
			} else if (mouseY > this.getBottom()) {
				this.setScrollAmount(this.maxScrollAmount());
			} else {
				double contentPerPixel = (double) this.maxScrollAmount() / (this.getHeight() - this.scrollerHeight());
				this.setScrollAmount(this.scrollAmount + dy * Math.max(1, contentPerPixel));
			}
			return true;
		}

		@Override
		public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
			if (!this.visible) {
				return false;
			}
			this.setScrollAmount(this.scrollAmount - scrollY * SCROLL_RATE);
			return true;
		}

		@Override
		public void setFocused(@Nullable GuiEventListener focused) {
			super.setFocused(focused);
			if (focused == null || !this.minecraft.getLastInputType().isKeyboard()) {
				return;
			}
			ScreenRectangle target = focused.getRectangle();
			if (target.top() < this.getY()) {
				this.setScrollAmount(this.scrollAmount + target.top() - this.getY() - SCROLL_RATE);
			} else if (target.bottom() > this.getBottom()) {
				this.setScrollAmount(this.scrollAmount + target.bottom() - this.getBottom() + SCROLL_RATE);
			}
		}

		/// 1.21.1 doesn't say where arrow navigation came from, and would always enter at the first row.
		/// Entering from the side goes to the row level with the element being left, as later versions do.
		@Override
		public @Nullable ComponentPath nextFocusPath(@NonNull FocusNavigationEvent event) {
			if (this.getFocused() == null
				&& event instanceof FocusNavigationEvent.ArrowNavigation arrow
				&& arrow.direction().getAxis() == ScreenAxis.HORIZONTAL) {
				ScreenRectangle origin = this.currentScreenFocus();
				if (origin != null) {
					int originY = origin.getCenterInAxis(ScreenAxis.VERTICAL);
					ComponentPath level = this.children.stream()
							.filter(child -> child.getRectangle().overlapsInAxis(origin, ScreenAxis.VERTICAL))
							.sorted(Comparator.comparingInt(child ->
									Math.abs(child.getRectangle().getCenterInAxis(ScreenAxis.VERTICAL) - originY)))
							.map(child -> child.nextFocusPath(event))
							.filter(path -> path != null)
							.findFirst()
							.orElse(null);
					if (level != null) {
						return ComponentPath.path(this, level);
					}
				}
			}
			return super.nextFocusPath(event);
		}

		private @Nullable ScreenRectangle currentScreenFocus() {
			Screen screen = this.minecraft.screen;
			ComponentPath path = screen == null ? null : screen.getCurrentFocusPath();
			while (path instanceof ComponentPath.Path parent) {
				path = parent.childPath();
			}
			return path == null ? null : path.component().getRectangle();
		}

		/// 1.21.1 only narrates a screen's direct children, so the container speaks for its own.
		@Override
		protected void updateWidgetNarration(@NonNull NarrationElementOutput output) {
			Screen.NarratableSearchResult result = Screen.findNarratableWidget(this.children, this.lastNarrated);
			if (result != null) {
				if (result.priority.isTerminal()) {
					this.lastNarrated = result.entry;
				}
				result.entry.updateNarration(output.nest());
			}
		}
	}
}
