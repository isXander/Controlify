/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.neoforge.impl.platform.client;

import com.google.common.collect.Lists;
import dev.isxander.controlify.neoforge.mixins.CreativeModeInventoryScreenAccessor;
import dev.isxander.controlify.impl.platform.client.CreativeTabHelper;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;

import java.util.List;

//? if >=26.4 {
import dev.isxander.controlify.neoforge.mixins.CreativeModeTabPageManagerAccessor;
//?} else {
/*import net.neoforged.neoforge.client.gui.CreativeTabsScreenPage;
*///?}

public class NeoforgeCreativeTabHelper implements CreativeTabHelper {
	private final CreativeModeInventoryScreen screen;

	public NeoforgeCreativeTabHelper(CreativeModeInventoryScreen screen) {
		this.screen = screen;
	}

	//? if >=26.4 {
	@Override
	public void setCurrentPage(int page) {
		getPageManager().invokeSetPage(page, true);
	}

	@Override
	public int getCurrentPage() {
		return getPageManager().getCurrentPageIdx();
	}

	@Override
	public int getPageCount() {
		return getPageManager().getPages().size();
	}

	// only ever called for the current page, which also includes NeoForge's default tabs
	@Override
	public List<CreativeModeTab> getTabsForPage(int page) {
		return Lists.newArrayList(((CreativeModeInventoryScreenAccessor) screen).getPages().getCurrentTabs());
	}

	private CreativeModeTabPageManagerAccessor getPageManager() {
		return (CreativeModeTabPageManagerAccessor) (Object) ((CreativeModeInventoryScreenAccessor) screen).getPages();
	}
	//?} else {
	/*@Override
	public void setCurrentPage(int page) {
		screen.setCurrentPage(getPages().get(page));
	}

	@Override
	public int getCurrentPage() {
		return getPages().indexOf(screen.getCurrentPage());
	}

	@Override
	public int getPageCount() {
		return getPages().size();
	}

	@Override
	public List<CreativeModeTab> getTabsForPage(int page) {
		return screen.getCurrentPage().getVisibleTabs();
	}

	private List<CreativeTabsScreenPage> getPages() {
		return ((CreativeModeInventoryScreenAccessor) screen).getPages();
	}
	*///?}

	@Override
	public CreativeModeTab getSelectedTab() {
		return CreativeModeInventoryScreenAccessor.getSelectedTab();
	}

	@Override
	public void setSelectedTab(CreativeModeTab tab) {
		((CreativeModeInventoryScreenAccessor) screen).invokeSelectTab(tab);
	}
}
