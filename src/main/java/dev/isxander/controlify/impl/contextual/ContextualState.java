/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.contextual;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;

import java.util.Map;

public record ContextualState(
		Map<ResourceLocation, Boolean> facts,
		Map<ResourceLocation, ItemInstance> items,
		Map<ResourceLocation, BlockInWorld> blocks,
		Map<ResourceLocation, Entity> entities
) {
}
