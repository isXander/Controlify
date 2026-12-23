/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.screenop.behaviours.vanilla;

import dev.isxander.controlify.api.controller.Controller;
import dev.isxander.controlify.api.screenop.ElementBehaviour;
import dev.isxander.controlify.api.screenop.ScreenContext;
import dev.isxander.controlify.impl.action.ControlifyActions;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import dev.isxander.controlify.mixins.feature.screenop.impl.outofgame.OptionsSubScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;

public final class LanguageSelectionBehaviour implements ElementBehaviour {
	private final Access access;

	public LanguageSelectionBehaviour(GuiEventListener element) {
		this.access = (Access) element;
	}

	@Override
	public void handleInteraction(ScreenContext<?> screen, Controller controller, Runnable next) {
		String code = this.access.controlify$getLanguageCode();
		if (!ControlifyActions.GUI_PRESS.on(controller).pulse().consumeAllPulses()) {
			next.run();
			return;
		}
		var minecraft = Minecraft.getInstance();
		var languages = minecraft.getLanguageManager();
		if (!code.equals(languages.getSelected())) {
			languages.setSelected(code);
			minecraft.options.languageCode = code;
			minecraft.reloadResourcePacks();
			minecraft.options.save();
		}
		screen.playClickSound();
		MinecraftUtil.setScreen(((OptionsSubScreenAccessor) screen.screen()).controlify$getLastScreen());
	}

	public interface Access extends GuiEventListener {
		String controlify$getLanguageCode();
	}
}
