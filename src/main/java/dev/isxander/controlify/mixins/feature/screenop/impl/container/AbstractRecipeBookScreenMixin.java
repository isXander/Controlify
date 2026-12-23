/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.mixins.feature.screenop.impl.container;

import dev.isxander.controlify.impl.screenop.behaviours.vanilla.RecipeBookScreenBehaviour;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import org.spongepowered.asm.mixin.Mixin;

// 1.21.1: these screens share no recipe book superclass
@Mixin({InventoryScreen.class, CraftingScreen.class, AbstractFurnaceScreen.class})
public abstract class AbstractRecipeBookScreenMixin
		implements RecipeBookScreenBehaviour.RecipeBookScreenAccessor {

	@Override
	public RecipeBookComponent controlify$getRecipeBookComponent() {
		return ((RecipeUpdateListener) this).getRecipeBookComponent();
	}

}
