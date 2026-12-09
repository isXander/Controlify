/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.neoforge.mixins;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

//? if >=26.4 {
import net.neoforged.neoforge.client.gui.CreativeModeTabPageManager;
//?} else {
/*import net.neoforged.neoforge.client.gui.CreativeTabsScreenPage;
import java.util.List;
*///?}

@Mixin(CreativeModeInventoryScreen.class)
public interface CreativeModeInventoryScreenAccessor {
	@Accessor
	static CreativeModeTab getSelectedTab() {
		throw new AssertionError();
	}

	@Invoker
	void invokeSelectTab(CreativeModeTab tab);

	//? if >=26.4 {
	@Accessor
	CreativeModeTabPageManager getPages();
	//?} else {
	/*@Accessor
	List<CreativeTabsScreenPage> getPages();
	*///?}
}
