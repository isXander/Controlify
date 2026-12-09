/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.neoforge.mixins;

import org.spongepowered.asm.mixin.Mixin;

//? if >=26.4 {
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.client.gui.CreativeModeTabPageManager;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

@Mixin(CreativeModeTabPageManager.class)
public interface CreativeModeTabPageManagerAccessor {
	@Accessor
	List<List<CreativeModeTab>> getPages();

	@Accessor
	int getCurrentPageIdx();

	@Invoker
	void invokeSetPage(int page, boolean reInit);
}
//?} else {
/*@Mixin(dev.isxander.controlify.impl.utils.DummyMixinTarget.class)
public interface CreativeModeTabPageManagerAccessor {
}
*///?}
