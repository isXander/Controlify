/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.utils.predicates;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.critereon.EntityFlagsPredicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.Optional;

/// Vanilla's entity flags plus those added in later versions, which vanilla 1.21.1 would ignore
/// without an error.
public record ClientEntityFlagsPredicate(
		EntityFlagsPredicate vanilla,
		Optional<Boolean> isInWater,
		Optional<Boolean> isFallFlying
) {
	public static final Codec<ClientEntityFlagsPredicate> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			MapCodec.assumeMapUnsafe(EntityFlagsPredicate.CODEC).forGetter(ClientEntityFlagsPredicate::vanilla),
			Codec.BOOL.optionalFieldOf("is_in_water").forGetter(ClientEntityFlagsPredicate::isInWater),
			Codec.BOOL.optionalFieldOf("is_fall_flying").forGetter(ClientEntityFlagsPredicate::isFallFlying)
	).apply(instance, ClientEntityFlagsPredicate::new));

	public boolean matches(Entity entity) {
		if (!this.vanilla.matches(entity)) {
			return false;
		}

		if (this.isInWater.isPresent() && entity.isInWater() != this.isInWater.get()) {
			return false;
		}

		return this.isFallFlying.isEmpty()
				|| !(entity instanceof LivingEntity living)
				|| living.isFallFlying() == this.isFallFlying.get();
	}
}
