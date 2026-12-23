/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.fabric.impl.platform.client;

import dev.isxander.controlify.impl.platform.client.CreativeTabHelper;
import net.fabricmc.fabric.api.client.itemgroup.v1.FabricCreativeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;

import java.util.List;

public class FAPIApiCreativeTabHelper implements CreativeTabHelper {
	private final FabricCreativeInventoryScreen screen;

	public FAPIApiCreativeTabHelper(CreativeModeInventoryScreen screen) {
		this.screen = (FabricCreativeInventoryScreen) screen;
	}

	@Override
	public void setCurrentPage(int page) {
		screen.switchToPage(page);
	}

	@Override
	public int getCurrentPage() {
		return screen.getCurrentPage();
	}

	@Override
	public int getPageCount() {
		return screen.getPageCount();
	}

	@Override
	public List<CreativeModeTab> getTabsForPage(int page) {
		return screen.getItemGroupsOnPage(page);
	}

	@Override
	public CreativeModeTab getSelectedTab() {
		return screen.getSelectedItemGroup();
	}

	@Override
	public void setSelectedTab(CreativeModeTab tab) {
		screen.setSelectedItemGroup(tab);
	}
}
