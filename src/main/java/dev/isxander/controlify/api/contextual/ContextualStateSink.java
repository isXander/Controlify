/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.api.contextual;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

@ApiStatus.NonExtendable
public interface ContextualStateSink {
	void contributeFact(ResourceLocation id, boolean value);

	default void contributeFact(ResourceLocation id) {
		this.contributeFact(id, true);
	}

	void contributeItem(ResourceLocation slot, @Nullable ItemInstance stack);

	void contributeBlock(ResourceLocation slot, @Nullable BlockInWorld block);

	void contributeEntity(ResourceLocation slot, @Nullable Entity entity);
}
