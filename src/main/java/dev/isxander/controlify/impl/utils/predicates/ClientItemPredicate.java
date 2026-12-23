/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.utils.predicates;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;
import java.util.function.Predicate;

/// The item predicate of later versions, used in place of vanilla's because 1.21.1's can't read
/// component presence checks and rejects components it doesn't know.
///
/// This predicate also queries client-sided tags via {@link ClientPredicateUtils}.
public record ClientItemPredicate(
		Optional<HolderSet<Item>> items,
		MinMaxBounds.Ints count,
		ItemComponentMatchers components
) implements Predicate<ItemStack> {
	public static final Codec<ClientItemPredicate> CODEC = Codec.recursive(
			"ClientItemPredicate",
			self -> RecordCodecBuilder.create(instance -> instance.group(
					RegistryCodecs.homogeneousList(Registries.ITEM).optionalFieldOf("items").forGetter(ClientItemPredicate::items),
					MinMaxBounds.Ints.CODEC.optionalFieldOf("count", MinMaxBounds.Ints.ANY).forGetter(ClientItemPredicate::count),
					ItemComponentMatchers.createCodec(self).forGetter(ClientItemPredicate::components)
			).apply(instance, ClientItemPredicate::new))
	);

	@Override
	public boolean test(ItemStack stack) {
		return ClientPredicateUtils.matches(this, stack);
	}
}
