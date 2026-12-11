/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.contextual;

import dev.isxander.controlify.impl.utils.CUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.NonNull;

/// Tells whether a block has its own use behaviour, by checking if its class overrides
/// [BlockBehaviour]'s `useWithoutItem` or `useItemOn`.
///
/// The game has no side-effect-free way to ask whether using a block will do anything: the client
/// predicts it by running those methods, which change the level. An override is the closest static
/// signal. It is true for blocks that only react in some states or to some items (an iron door, a
/// cauldron), and false for blocks that mods make usable through events instead of an override.
public final class BlockUseBehaviour {
	private static final String USE_WITHOUT_ITEM = "useWithoutItem";
	private static final Class<?>[] USE_WITHOUT_ITEM_PARAMS = {
			BlockState.class, Level.class, BlockPos.class, Player.class, BlockHitResult.class
	};

	private static final String USE_ITEM_ON = "useItemOn";
	private static final Class<?>[] USE_ITEM_ON_PARAMS = {
			ItemStack.class, BlockState.class, Level.class, BlockPos.class, Player.class, InteractionHand.class, BlockHitResult.class
	};

	/// False if the base methods can't be found by name, in which case every block counts as usable
	/// rather than none.
	private static final boolean AVAILABLE = declares(BlockBehaviour.class, USE_WITHOUT_ITEM, USE_WITHOUT_ITEM_PARAMS)
			&& declares(BlockBehaviour.class, USE_ITEM_ON, USE_ITEM_ON_PARAMS);

	/// A lazy per-class cache. Each class only checks its own methods, then defers to its superclass's
	/// cached answer, so a class hierarchy is walked once however many blocks share it.
	private static final ClassValue<Boolean> HAS_USE_BEHAVIOUR = new ClassValue<>() {
		@Override
		protected Boolean computeValue(@NonNull Class<?> type) {
			Class<?> parent = type.getSuperclass();
			if (type == BlockBehaviour.class || parent == null) {
				return false;
			}
			return declaresUse(type) || this.get(parent);
		}
	};

	static {
		if (!AVAILABLE) {
			CUtil.LOGGER.warn("Could not find the block use methods, so every block will be treated as usable");
		}
	}

	public static boolean hasUseBehaviour(Block block) {
		return !AVAILABLE || HAS_USE_BEHAVIOUR.get(block.getClass());
	}

	private static boolean declaresUse(Class<?> type) {
		try {
			return declares(type, USE_WITHOUT_ITEM, USE_WITHOUT_ITEM_PARAMS)
					|| declares(type, USE_ITEM_ON, USE_ITEM_ON_PARAMS);
		} catch (LinkageError e) {
			// a class whose methods can't be resolved, such as one referencing a missing optional dependency
			return true;
		}
	}

	private static boolean declares(Class<?> type, String name, Class<?>[] params) {
		try {
			type.getDeclaredMethod(name, params);
			return true;
		} catch (NoSuchMethodException e) {
			return false;
		}
	}

	private BlockUseBehaviour() {
	}
}
