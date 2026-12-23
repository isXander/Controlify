/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.utils.predicates;

import com.mojang.serialization.Codec;
import dev.isxander.controlify.impl.utils.CUtil;
import it.unimi.dsi.fastutil.ints.IntList;
//? if >=26.2 {
/*import net.minecraft.advancements.predicates.*;
import net.minecraft.advancements.predicates.entity.*;
*///?} else {
import net.minecraft.advancements.critereon.*;
//?}
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryFixedCodec;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SlotRange;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import org.jspecify.annotations.Nullable;

import java.util.Map;

public final class ClientPredicateUtils {
	// 1.21.1: vanilla's codec looks effects up directly, so an unknown one would be an error instead of not matching
	static final Codec<MobEffectsPredicate> MOB_EFFECTS_CODEC = Codec.unboundedMap(
			RegistryFixedCodec.create(Registries.MOB_EFFECT),
			MobEffectsPredicate.MobEffectInstancePredicate.CODEC
	).xmap(MobEffectsPredicate::new, MobEffectsPredicate::effectMap);

	private ClientPredicateUtils() {
	}

	public static boolean matches(EntityTypePredicate predicate, Entity entity) {
		if (isIn(entity.getType().builtInRegistryHolder(), predicate.types())) {
			return true;
		}
		return predicate.types().unwrap().right()
				.filter(types -> types.stream().anyMatch(type -> type.is(LaterVersionContent.entityTypeId(entity))))
				.isPresent();
	}

	public static boolean matches(ClientItemPredicate predicate, ItemStack item) {
		if (predicate.items().isPresent() && !isIn(item.getItemHolder(), predicate.items().get())) {
			return false;
		} else {
			return predicate.count().matches(item.getCount()) && predicate.components().test(item);
		}
	}

	private static <T> boolean isIn(Holder<T> holder, HolderSet<T> set) {
		return CUtil.isInWithLocalFallback(holder, set)
				|| set.unwrapKey().filter(tag -> LaterVersionContent.isIn(holder, tag)).isPresent();
	}

	static @Nullable GameType gameMode(Player player) {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		PlayerInfo info = connection == null ? null : connection.getPlayerInfo(player.getUUID());
		return info == null ? null : info.getGameMode();
	}

	public static boolean matches(ClientSlotsPredicate predicate, Entity entity) {
		for (Map.Entry<SlotRange, ClientItemPredicate> entry : predicate.slots().entrySet()) {
			if (!matchSlots(entity, entry.getValue(), entry.getKey().slots())) {
				return false;
			}
		}

		return true;
	}

	private static boolean matchSlots(Entity entity, ClientItemPredicate test, IntList slots) {
		for (int i = 0; i < slots.size(); i++) {
			int slotId = slots.getInt(i);
			ItemStack item = ClientSlotsPredicate.getItem(entity, slotId);
			if (item != null && ClientPredicateUtils.matches(test, item)) {
				return true;
			}
		}

		return false;
	}
}
