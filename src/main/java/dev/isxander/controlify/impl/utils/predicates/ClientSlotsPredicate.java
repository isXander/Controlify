/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.utils.predicates;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.inventory.SlotRange;
import net.minecraft.world.inventory.SlotRanges;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/// Vanilla's slots predicate with the item predicates and slot names of later versions.
public record ClientSlotsPredicate(Map<SlotRange, ClientItemPredicate> slots) {
	private static final int SADDLE_ID = -1;
	private static final SlotRange SADDLE = SlotRange.of("saddle", IntList.of(SADDLE_ID));

	private static final Codec<SlotRange> SLOT_CODEC = Codec.STRING.comapFlatMap(name -> {
		SlotRange range = findRange(name);
		return range != null ? DataResult.success(range) : DataResult.error(() -> "Unknown slot '" + name + "'");
	}, SlotRange::getSerializedName);

	public static final Codec<ClientSlotsPredicate> CODEC = Codec.unboundedMap(SLOT_CODEC, ClientItemPredicate.CODEC)
			.xmap(ClientSlotsPredicate::new, ClientSlotsPredicate::slots);

	private static @Nullable SlotRange findRange(String name) {
		if (name.equals("saddle")) {
			return SADDLE;
		}
		String mobInventory = "mob.inventory.";
		return SlotRanges.nameToIds(name.startsWith(mobInventory) ? "villager." + name.substring(mobInventory.length()) : name);
	}

	/// The item in the slot, or null if the entity doesn't have the slot.
	static @Nullable ItemStack getItem(Entity entity, int slotId) {
		if (slotId == SADDLE_ID) {
			return LaterVersionContent.getSaddle(entity);
		}
		SlotAccess slot = entity.getSlot(slotId);
		return slot != SlotAccess.NULL ? slot.get() : null;
	}
}
