/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.gui.screen;

import dev.isxander.controlify.impl.gui.MenuTextures;
import com.mojang.blaze3d.platform.InputConstants;
import dev.isxander.controlify.api.action.Action;
import dev.isxander.controlify.api.gui.ButtonGuidePredicate;
import dev.isxander.controlify.api.controller.Controller;
import dev.isxander.controlify.api.screenop.ScreenBehaviour;
import dev.isxander.controlify.api.screenop.ScreenContext;
import dev.isxander.controlify.api.screenop.VirtualMouseMode;
import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.impl.action.ControlifyActions;
import dev.isxander.controlify.impl.gui.radial.RadialIcon;
import dev.isxander.controlify.impl.gui.radial.RadialIconExtractor;
import dev.isxander.controlify.impl.controller.ControllerImpl;
import dev.isxander.controlify.impl.feedback.BuiltinFeedback;
import dev.isxander.controlify.impl.feedback.FeedbackEventImpl;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ScrollableLayout;
//? if >=26.4
//import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.Layout;
import net.minecraft.client.gui.layouts.LayoutSettings;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.ScreenDirection;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import dev.isxander.controlify.impl.utils.render.GuiPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jspecify.annotations.NonNull;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

public class RadialMenuEditScreen extends Screen {
	private static final int COLUMN_GAP = 8;
	private static final int COLUMN_PADDING = 4;
	private static final int COLUMN_HEADER_HEIGHT = 24;
	private static final int SECTION_HEIGHT = 19;
	private static final int ACTION_HEIGHT = 26;
	private static final int FOOTER_BUTTON_WIDTH = 200;
	private static final int ROW_GAP = 2;

	private final Screen parent;
	private final ControllerImpl controller;
	private final RadialMenuEditModel model;
	private final List<Action> candidates;
	private final Map<ResourceLocation, Action> candidatesById;

	private HeaderAndFooterLayout layout;
	private ContainerEventHandler availableContainer;
	private ContainerEventHandler equippedContainer;
	private final Map<ResourceLocation, ActionEntry> availableEntries = new LinkedHashMap<>();
	private final Map<ResourceLocation, ActionEntry> equippedEntries = new LinkedHashMap<>();
	private ResourceLocation focusAfterRebuild;
	private int equippedInsertionIndex;

	public RadialMenuEditScreen(Screen parent, ControllerImpl controller) {
		super(Component.translatable("controlify.radial_menu.editor.title"));
		this.parent = parent;
		this.controller = controller;
		this.model = new RadialMenuEditModel(controller.settings().input.radialMenu.radialActions);
		this.candidates = controller.input().getAllActions().stream()
				.<Action>map(action -> action)
				.filter(action -> action.spec().shouldExpose().test(controller))
				.filter(action -> Controlify.instance().radialIconManager().isRadialCandidate(action.spec().id()))
				.toList();
		this.candidatesById = candidates.stream().collect(Collectors.toMap(
				a -> a.spec().id(),
				Function.identity(),
				(first, ignored) -> first,
				LinkedHashMap::new
		));
		this.equippedInsertionIndex = model.actions().size();
	}

	@Override
	protected void init() {
		availableEntries.clear();
		equippedEntries.clear();
		availableContainer = null;
		equippedContainer = null;

		layout = new HeaderAndFooterLayout(this);
		layout.addTitleHeader(title, font);

		int columnWidth = Math.max(100, (width - COLUMN_GAP - 16) / 2);
		GridLayout columns = new GridLayout().columnSpacing(COLUMN_GAP);
		GridLayout.RowHelper row = columns.createRowHelper(2);
		row.addChild(createAvailableColumn(columnWidth));
		row.addChild(createEquippedColumn(columnWidth));
		columns.arrangeElements();
		layout.addToContents(columns, LayoutSettings::alignHorizontallyCenter);

		LinearLayout footer = LinearLayout.horizontal();
		Button done = footer.addChild(Button.builder(CommonComponents.GUI_DONE, unused -> commitAndClose())
				.width(FOOTER_BUTTON_WIDTH)
				.build());
		dev.isxander.controlify.impl.screenop.ScreenContextImpl.get(this).buttonGuide().addGuideToButton(done, ControlifyActions.GUI_BACK, ButtonGuidePredicate.always());
		layout.addToFooter(footer);

		layout.visitWidgets(this::addRenderableWidget);
		repositionElements();
	}

	private LinearLayout createAvailableColumn(int width) {
		LinearLayout column = LinearLayout.vertical().spacing(4);
		long availableCount = candidates.stream().filter(action -> !model.actions().contains(action.spec().id())).count();
		column.addChild(new ColumnHeader(
				width,
				Component.translatable("controlify.radial_menu.editor.available"),
				availableCount
		));

		int entryWidth = width - COLUMN_PADDING * 2;
		LinearLayout content = LinearLayout.vertical().spacing(ROW_GAP);
		if (model.carriedIsEquipped()) {
			content.addChild(new TransferTarget(
					entryWidth,
					Component.translatable("controlify.radial_menu.editor.remove"),
					false,
					this::finishUnequip
			));
		}

		Map<Component, List<Action>> grouped = candidates.stream()
				.filter(action -> !model.actions().contains(action.spec().id()))
				.collect(Collectors.groupingBy(a -> a.spec().category(), LinkedHashMap::new, Collectors.toList()));
		grouped.forEach((category, bindings) -> {
			content.addChild(new SectionDivider(entryWidth, category, false));
			for (Action action : bindings) {
				ActionEntry entry = new ActionEntry(action.spec().id(), action.spec().name(), false, -1, entryWidth);
				availableEntries.put(action.spec().id(), entry);
				content.addChild(entry);
			}
		});
		if (grouped.isEmpty()) {
			content.addChild(new EmptyState(
					entryWidth,
					Component.translatable("controlify.radial_menu.editor.none_available")
			));
		}

		ScrollableLayout scrollable = createScrollable(padded(content), width);
		scrollable.visitWidgets(widget -> {
			if (widget instanceof ContainerEventHandler container) {
				availableContainer = container;
			}
		});
		column.addChild(scrollable);
		return column;
	}

	private LinearLayout createEquippedColumn(int width) {
		LinearLayout column = LinearLayout.vertical().spacing(4);
		column.addChild(new ColumnHeader(
				width,
				Component.translatable("controlify.radial_menu.editor.equipped"),
				model.actions().size()
		));

		int entryWidth = width - COLUMN_PADDING * 2;
		LinearLayout content = LinearLayout.vertical().spacing(ROW_GAP);

		List<ResourceLocation> actions = model.actions();
		for (int index = 0; index < actions.size(); index++) {
			if (index % 8 == 0) {
				content.addChild(new SectionDivider(
						entryWidth,
						Component.translatable("controlify.radial_menu.editor.page", index / 8 + 1),
						true
				));
			}

			ResourceLocation id = actions.get(index);
			Action action = candidatesById.get(id);
			Component name = action == null
					? Component.translatable("controlify.radial_menu.editor.missing", id.toString()).withStyle(ChatFormatting.RED)
					: action.spec().name();
			ActionEntry entry = new ActionEntry(id, name, true, index, entryWidth);
			equippedEntries.put(id, entry);
			content.addChild(entry);
		}

		if (model.isCarrying()) {
			content.addChild(new TransferTarget(
					entryWidth,
					Component.translatable(
							model.carriedIsEquipped()
									? "controlify.radial_menu.editor.move_to_end"
									: "controlify.radial_menu.editor.add_to_end"
					),
					true,
					this::finishAtEnd
			));
		} else if (actions.isEmpty()) {
			content.addChild(new EmptyState(entryWidth, Component.translatable("controlify.radial_menu.editor.none")));
		}

		ScrollableLayout scrollable = createScrollable(padded(content), width);
		scrollable.visitWidgets(widget -> {
			if (widget instanceof ContainerEventHandler container) {
				equippedContainer = container;
			}
		});
		column.addChild(scrollable);
		return column;
	}

	private GridLayout padded(LinearLayout content) {
		GridLayout padded = new GridLayout();
		padded.addChild(content, 0, 0, settings -> settings.paddingHorizontal(COLUMN_PADDING).paddingVertical(4));
		padded.arrangeElements();
		return padded;
	}

	private ScrollableLayout createScrollable(Layout content, int width) {
		int height = layout.getContentHeight() - COLUMN_HEADER_HEIGHT - 4;
		//? if >=26.4 {
		/*ScrollableLayout scrollable = new ScrollableLayout(
				minecraft,
				content,
				height,
				AbstractScrollArea.defaultSettings(10),
				0,
				ScrollableLayout.ReserveStrategy.RIGHT,
				null
		);
		*///?} else if >=26.2 {
		/*ScrollableLayout scrollable = new ScrollableLayout(
				minecraft,
				content,
				height,
				ScrollableLayout.ReserveStrategy.RIGHT
		);
		scrollable.setScrollbarSpacing(0);
		*///?} else {
		ScrollableLayout scrollable = new ScrollableLayout(minecraft, content, height);
		//?}
		scrollable.setMinWidth(width);
		scrollable.setMaxHeight(height);
		scrollable.setMinHeight(height);
		return scrollable;
	}

	private void activate(ResourceLocation id, boolean equipped) {
		if (!model.isCarrying()) {
			model.pickUp(id);
			if (equipped) {
				equippedInsertionIndex = model.actions().indexOf(id);
			}
			focusAfterRebuild = id;
			rebuildWidgets();
		} else if (Objects.equals(id, model.carried())) {
			model.drop();
			focusAfterRebuild = id;
			rebuildWidgets();
		} else if (equipped) {
			int destination = model.actions().indexOf(id);
			if (model.carriedIsEquipped()) {
				model.moveCarriedTo(destination);
			} else {
				model.equipCarried(destination);
			}
			focusAfterRebuild = model.carried();
			model.drop();
			rebuildWidgets();
		} else if (model.carriedIsEquipped()) {
			model.unequipCarried();
			focusAfterRebuild = model.carried();
			model.drop();
			rebuildWidgets();
		}
	}

	private boolean moveCarried(ScreenDirection direction) {
		ResourceLocation carried = model.carried();
		if (carried == null) {
			return false;
		}

		boolean changed = switch (direction) {
			case LEFT -> {
				if (model.carriedIsEquipped()) {
					equippedInsertionIndex = model.unequipCarried();
					yield true;
				}
				yield false;
			}
			case RIGHT -> model.equipCarried(equippedInsertionIndex);
			case UP -> model.moveCarried(-1);
			case DOWN -> model.moveCarried(1);
		};

		if (changed) {
			if (model.carriedIsEquipped()) {
				equippedInsertionIndex = model.actions().indexOf(carried);
			}
			focusAfterRebuild = carried;
			rebuildWidgets();
		}
		return changed;
	}

	private void dropCarried() {
		ResourceLocation carried = model.carried();
		model.drop();
		focusAfterRebuild = carried;
		rebuildWidgets();
	}

	private void finishUnequip() {
		ResourceLocation carried = model.carried();
		model.unequipCarried();
		model.drop();
		focusAfterRebuild = carried;
		rebuildWidgets();
	}

	private void finishAtEnd() {
		ResourceLocation carried = model.carried();
		if (model.carriedIsEquipped()) {
			model.moveCarriedTo(model.actions().size() - 1);
		} else {
			model.equipCarried(model.actions().size());
		}
		model.drop();
		focusAfterRebuild = carried;
		rebuildWidgets();
	}

	@Override
	protected void setInitialFocus() {
		ActionEntry target = focusAfterRebuild == null ? null : equippedEntries.get(focusAfterRebuild);
		ContainerEventHandler container = equippedContainer;
		if (target == null && focusAfterRebuild != null) {
			target = availableEntries.get(focusAfterRebuild);
			container = availableContainer;
		}
		focusAfterRebuild = null;

		if (target != null && container != null) {
			setFocused(container);
			container.setFocused(target);
		} else {
			super.setInitialFocus();
		}
	}

	@Override
	protected void repositionElements() {
		layout.arrangeElements();
	}

	@Override
	public void render(@NonNull GuiGraphics graphics/*? if <26.4 {*/, int mouseX, int mouseY, float partialTick/*?}*/) {
		super.render(graphics/*? if <26.4 {*/, mouseX, mouseY, partialTick/*?}*/);

		ResourceLocation headerTexture = minecraft.level == null ? Screen.HEADER_SEPARATOR : MenuTextures.INWORLD_HEADER_SEPARATOR;
		graphics.blit(
				GuiPipelines.GUI_TEXTURED,
				headerTexture,
				0, layout.getHeaderHeight(),
				0.0F, 0.0F,
				width, 2,
				32, 2
		);
		ResourceLocation footerTexture = minecraft.level == null ? Screen.FOOTER_SEPARATOR : MenuTextures.INWORLD_FOOTER_SEPARATOR;
		graphics.blit(
				GuiPipelines.GUI_TEXTURED,
				footerTexture,
				0, height - layout.getFooterHeight(),
				0.0F, 0.0F,
				width, 2,
				32, 2
		);
	}

	@Override
	public boolean keyPressed(@NonNull KeyEvent event) {
		if (model.isCarrying()) {
			if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_SPACE) {
				dropCarried();
				return true;
			}
			if (event.key() == InputConstants.KEY_LEFT) {
				moveCarried(ScreenDirection.LEFT);
				return true;
			}
			if (event.key() == InputConstants.KEY_RIGHT) {
				moveCarried(ScreenDirection.RIGHT);
				return true;
			}
			if (event.key() == InputConstants.KEY_UP) {
				moveCarried(ScreenDirection.UP);
				return true;
			}
			if (event.key() == InputConstants.KEY_DOWN) {
				moveCarried(ScreenDirection.DOWN);
				return true;
			}
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		commitAndClose();
	}

	private void commitAndClose() {
		List<ResourceLocation> configured = controller.settings().input.radialMenu.radialActions;
		if (!configured.equals(model.actions())) {
			configured.clear();
			configured.addAll(model.actions());
			Controlify.instance().config().markDirty();
			Controlify.instance().config().saveIfDirty();
		}
		MinecraftUtil.setScreen(parent);
	}

	private Component trim(Component text, int maxWidth) {
		String value = text.getString();
		if (font.width(value) <= maxWidth) {
			return text;
		}

		int ellipsisWidth = font.width("...");
		return Component.literal(font.plainSubstrByWidth(value, Math.max(0, maxWidth - ellipsisWidth)) + "...");
	}

	private class ColumnHeader extends AbstractWidget {
		private final long count;

		private ColumnHeader(int width, Component message, long count) {
			super(0, 0, width, COLUMN_HEADER_HEIGHT, message);
			this.count = count;
			this.active = false;
		}

		@Override
		protected void renderWidget(
				@NonNull GuiGraphics graphics
				//? if <26.4
				, int mouseX, int mouseY, float partialTick
		) {
			String countLabel = Long.toString(count);
			int countWidth = font.width(countLabel);
			int textY = getY() + 3;
			Component heading = trim(
					getMessage().copy().withStyle(ChatFormatting.BOLD),
					getWidth() - countWidth - 24
			);
			graphics.drawString(font, heading, getX() + 2, textY, 0xFFFFFFFF);
			graphics.drawString(font, countLabel, getRight() - countWidth - 2, textY, 0xFF909090);
			graphics.fill(getX(), getBottom() - 3, getRight(), getBottom() - 2, 0x88555555);
			graphics.fill(getX(), getBottom() - 3, getX() + Math.min(40, getWidth()), getBottom() - 2, 0xFFFFAA00);
		}

		@Override
		protected void updateWidgetNarration(@NonNull NarrationElementOutput output) {
		}
	}

	private class SectionDivider extends AbstractWidget {
		private final boolean equipped;

		private SectionDivider(int width, Component message, boolean equipped) {
			super(0, 0, width, SECTION_HEIGHT, message);
			this.equipped = equipped;
		}

		@Override
		protected void renderWidget(
				@NonNull GuiGraphics graphics
				//? if <26.4
				, int mouseX, int mouseY, float partialTick
		) {
			Component label = trim(getMessage(), getWidth() - 20);
			int textY = getY() + (getHeight() - font.lineHeight) / 2;
			int lineY = getY() + getHeight() / 2;
			int textWidth = font.width(label);
			boolean columnFocused = getFocused() == (equipped ? equippedContainer : availableContainer);
			boolean focused = isFocused() && columnFocused;
			if (focused) {
				graphics.fill(getX(), getY() + 1, getRight(), getBottom() - 1, 0x88303030);
				graphics.fill(getX() + 1, getY() + 2, getX() + 3, getBottom() - 2, 0xFFFFCC44);
			}
			graphics.drawString(font, label, getX() + 5, textY, focused ? 0xFFFFFFFF : 0xFFFFAA00);
			graphics.fill(
					getX() + textWidth + 12,
					lineY,
					getRight() - 5,
					lineY + 1,
					focused ? 0xFFAAAAAA : 0x88555555
			);
		}

		@Override
		protected void updateWidgetNarration(@NonNull NarrationElementOutput output) {
			output.add(NarratedElementType.TITLE, getMessage());
		}
	}

	private class EmptyState extends AbstractWidget {
		private EmptyState(int width, Component message) {
			super(0, 0, width, ACTION_HEIGHT * 2, message);
			this.active = false;
		}

		@Override
		protected void renderWidget(
				@NonNull GuiGraphics graphics
				//? if <26.4
				, int mouseX, int mouseY, float partialTick
		) {
			graphics.drawCenteredString(
					font,
					trim(getMessage(), getWidth() - 16),
					getX() + getWidth() / 2,
					getY() + (getHeight() - font.lineHeight) / 2,
					0xFF777777
			);
		}

		@Override
		protected void updateWidgetNarration(@NonNull NarrationElementOutput output) {
		}
	}

	private class ActionEntry extends AbstractButton {
		private final ResourceLocation id;
		private final boolean equipped;
		private final int position;
		private final RadialIcon icon;

		private ActionEntry(ResourceLocation id, Component name, boolean equipped, int position, int width) {
			super(0, 0, width, ACTION_HEIGHT, name);
			this.id = id;
			this.equipped = equipped;
			this.position = position;

			Action action = candidatesById.get(id);
			this.icon = action == null
					? RadialIcon.EMPTY
					: Controlify.instance().radialIconManager().getIcon(action.spec().id());
		}

		@Override
		public void onPress(InputWithModifiers input) {
			activate(id, equipped);
		}

		@Override
		protected void extractContents(@NonNull GuiGraphics graphics/*? if <26.4 {*/, int mouseX, int mouseY, float partialTick/*?}*/) {
			boolean columnFocused = getFocused() == (equipped ? equippedContainer : availableContainer);
			boolean focused = isFocused() && columnFocused;
			boolean carried = Objects.equals(id, model.carried());
			int background = focused
					? 0xDD303030
					: isHovered() ? 0xCC252525 : 0xAA101010;
			int border = carried
					? 0xFFFFCC44
					: focused ? 0xFFFFFFFF : isHovered() ? 0xFFAAAAAA : 0xFF555555;

			graphics.fill(getX() + 1, getY() + 1, getRight() - 1, getBottom() - 1, background);
			graphics.renderOutline(getX(), getY(), getWidth(), getHeight(), border);
			if (carried) {
				graphics.fill(getX() + 2, getY() + 2, getX() + 5, getBottom() - 2, 0xFFFFCC44);
			} else if (equipped) {
				graphics.fill(getX() + 2, getY() + 2, getX() + 4, getBottom() - 2, 0xFF5599DD);
			}

			RadialIconExtractor.extract(graphics, icon, getX() + 7, getY() + 5);
			int textX = getX() + 28;
			int rightPadding = equipped ? 27 : 8;
			int textY = getY() + (getHeight() - font.lineHeight) / 2;
			int textColor = carried ? 0xFFFFDD66 : 0xFFFFFFFF;
			graphics.drawString(font, trim(getMessage(), getRight() - textX - rightPadding), textX, textY, textColor);

			if (equipped) {
				String slot = Integer.toString(position % 8 + 1);
				graphics.drawString(font, slot, getRight() - font.width(slot) - 8, textY, 0xFF888888);
			}
		}

		@Override
		protected void updateWidgetNarration(@NonNull NarrationElementOutput output) {
			defaultButtonNarrationText(output);
		}
	}

	private class TransferTarget extends AbstractButton {
		private final boolean equipped;
		private final Runnable action;

		private TransferTarget(int width, Component message, boolean equipped, Runnable action) {
			super(0, 0, width, ACTION_HEIGHT, message);
			this.equipped = equipped;
			this.action = action;
		}

		@Override
		public void onPress(InputWithModifiers input) {
			action.run();
		}

		@Override
		protected void extractContents(@NonNull GuiGraphics graphics/*? if <26.4 {*/, int mouseX, int mouseY, float partialTick/*?}*/) {
			boolean columnFocused = getFocused() == (equipped ? equippedContainer : availableContainer);
			boolean focused = isFocused() && columnFocused;
			int background = focused
					? 0xBB303030
					: isHovered() ? 0xAA252525 : 0x66101010;
			int border = focused ? 0xFFFFFFFF : isHovered() ? 0xFFAAAAAA : 0xFF777777;
			graphics.fill(getX() + 1, getY() + 1, getRight() - 1, getBottom() - 1, background);
			graphics.renderOutline(getX(), getY(), getWidth(), getHeight(), border);
			graphics.drawCenteredString(
					font,
					trim(getMessage(), getWidth() - 16),
					getX() + getWidth() / 2,
					getY() + (getHeight() - font.lineHeight) / 2,
					0xFFFFCC44
			);
		}

		@Override
		protected void updateWidgetNarration(@NonNull NarrationElementOutput output) {
			defaultButtonNarrationText(output);
		}
	}

	public static final class Behaviour implements ScreenBehaviour {
		private final RadialMenuEditScreen screen;
		private final ScreenContext<? extends RadialMenuEditScreen> context;

		public Behaviour(ScreenContext<? extends RadialMenuEditScreen> context) {
			this.context = context;
			this.screen = context.screen();
			context.virtualMouse().setMode(VirtualMouseMode.DISABLED);
		}

		@Override
		public void handleNavigation(@NonNull Controller input, @NonNull Runnable next) {
			var controller = (ControllerImpl) input;
			if (!this.screen.model.isCarrying()) {
				next.run();
				return;
			}

			boolean moved = false;
			while (ControlifyActions.GUI_NAVI_LEFT.on(controller).pulse().consumePulse()) {
				moved |= this.screen.moveCarried(ScreenDirection.LEFT);
			}
			while (ControlifyActions.GUI_NAVI_RIGHT.on(controller).pulse().consumePulse()) {
				moved |= this.screen.moveCarried(ScreenDirection.RIGHT);
			}
			while (ControlifyActions.GUI_NAVI_UP.on(controller).pulse().consumePulse()) {
				moved |= this.screen.moveCarried(ScreenDirection.UP);
			}
			while (ControlifyActions.GUI_NAVI_DOWN.on(controller).pulse().consumePulse()) {
				moved |= this.screen.moveCarried(ScreenDirection.DOWN);
			}

			if (moved) {
				context.playFocusChangeSound();
				FeedbackEventImpl.fireOn(BuiltinFeedback.UI_NAVIGATE, controller, null);
			}
		}

		@Override
		public void handleInteraction(@NonNull Controller input, @NonNull Runnable next) {
			var controller = (ControllerImpl) input;
			if (this.screen.model.isCarrying()) {
				if (ControlifyActions.GUI_PRESS.on(controller).pulse().consumeAllPulses()) {
					this.screen.dropCarried();
					context.playClickSound();
					return;
				}
			}
			next.run();
		}
	}
}
