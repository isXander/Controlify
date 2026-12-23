/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.utils.predicates;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.isxander.controlify.impl.utils.CUtil;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

//? if >=26.2 {
/*import net.minecraft.advancements.predicates.*;
import net.minecraft.advancements.predicates.entity.*;
*///?} else {
import net.minecraft.advancements.critereon.*;
//?}

/// A subset of vanilla's entity predicate that works
/// for all entities on the client. The vanilla one requires server-side-only data.
///
/// This predicate also queries client-sided tags via {@link ClientPredicateUtils}.
///
/// This predicate is missing the following from its server-sided counterpart:
/// - `location`
/// - `nbt`
/// - `type_specific`
/// - `targeted_entity`
/// - data component matcher
///
/// This predicate has additional conditions which its server-sided counterpart doesn't have:
/// - `game_mode`
/// - `biome`
public record ClientEntityPredicate(
		Optional<EntityTypePredicate> entityType,
		Optional<DistancePredicate> distanceToPlayer,
		Optional<MovementPredicate> movement,
		Optional<MobEffectsPredicate> effects,
		Optional<ClientEntityFlagsPredicate> flags,
		Optional<EntityEquipmentPredicate> equipment,
		Optional<Integer> periodicTick,
		Optional<ClientEntityPredicate> vehicle,
		Optional<ClientEntityPredicate> passenger,
		Optional<String> team,
		Optional<ClientSlotsPredicate> slots,
		Optional<GameTypePredicate> gameMode,
		Optional<HolderSet<Biome>> biome
) {
	public static final Codec<ClientEntityPredicate> CODEC = Codec.recursive(
			"ClientEntityPredicate",
			subCodec -> RecordCodecBuilder.create(instance -> instance.group(
					EntityTypePredicate.CODEC.optionalFieldOf("type").forGetter(ClientEntityPredicate::entityType),
					DistancePredicate.CODEC.optionalFieldOf("distance").forGetter(ClientEntityPredicate::distanceToPlayer),
					MovementPredicate.CODEC.optionalFieldOf("movement").forGetter(ClientEntityPredicate::movement),
					ClientPredicateUtils.MOB_EFFECTS_CODEC.optionalFieldOf("effects").forGetter(ClientEntityPredicate::effects),
					ClientEntityFlagsPredicate.CODEC.optionalFieldOf("flags").forGetter(ClientEntityPredicate::flags),
					EntityEquipmentPredicate.CODEC.optionalFieldOf("equipment").forGetter(ClientEntityPredicate::equipment),
					ExtraCodecs.POSITIVE_INT.optionalFieldOf("periodic_tick").forGetter(ClientEntityPredicate::periodicTick),
					subCodec.optionalFieldOf("vehicle").forGetter(ClientEntityPredicate::vehicle),
					subCodec.optionalFieldOf("passenger").forGetter(ClientEntityPredicate::passenger),
					Codec.STRING.optionalFieldOf("team").forGetter(ClientEntityPredicate::team),
					ClientSlotsPredicate.CODEC.optionalFieldOf("slots").forGetter(ClientEntityPredicate::slots),
					GameTypePredicate.CODEC.optionalFieldOf("game_mode").forGetter(ClientEntityPredicate::gameMode),
					//? if >=26.3 {
					/*net.minecraft.core.registries.codec.RegistryCodecs.holderSet(Registries.BIOME)
							.optionalFieldOf("biome")
							.forGetter(ClientEntityPredicate::biome)
					*///?} else {
					net.minecraft.core.RegistryCodecs.homogeneousList(Registries.BIOME)
							.optionalFieldOf("biome")
							.forGetter(ClientEntityPredicate::biome)
					//?}
			).apply(instance, ClientEntityPredicate::new))
	);

	public boolean matches(LocalPlayer player, @Nullable Entity entity) {
		return this.matches(player.position(), entity);
	}

	public boolean matches(@Nullable Vec3 position, Entity entity) {
		if (entity == null) {
			return false;
		}

		if (this.entityType.isPresent() && !ClientPredicateUtils.matches(this.entityType.get(), entity)) {
			return false;
		}

		if (position == null) {
			if (this.distanceToPlayer.isPresent()) {
				return false;
			}
		} else if (this.distanceToPlayer.isPresent()
				&& !this.distanceToPlayer.get().matches(position.x, position.y, position.z, entity.getX(), entity.getY(), entity.getZ())) {
			return false;
		}

		if (this.movement.isPresent()) {
			Vec3 knownMovement = entity.getKnownMovement();
			Vec3 velocity = knownMovement.scale(20.0);
			if (!this.movement.get().matches(velocity.x, velocity.y, velocity.z, entity.fallDistance)) {
				return false;
			}
		}

		if (this.effects.isPresent() && !effects.get().matches(entity)) {
			return false;
		}

		if (this.flags.isPresent() && !this.flags.get().matches(entity)) {
			return false;
		}

		if (this.equipment.isPresent() && !this.equipment.get().matches(entity)) {
			return false;
		}

		if (this.vehicle.isPresent() && !this.vehicle.get().matches(position, entity.getVehicle())) {
			return false;
		}

		if (this.passenger.isPresent() && entity.getPassengers().stream().noneMatch(p -> this.passenger.get().matches(position, p))) {
			return false;
		}

		if (this.periodicTick.isPresent() && entity.tickCount % this.periodicTick.get() != 0) {
			return false;
		}

		if (this.team.isPresent()) {
			Team team = entity.getTeam();
			if (team == null || !this.team.get().equals(team.getName())) {
				return false;
			}
		}

		if (this.slots.isPresent() && !ClientPredicateUtils.matches(this.slots.get(), entity)) {
			return false;
		}

		if (this.gameMode.isPresent()) {
			if (!(entity instanceof Player player)) {
				return false;
			}
			var gameType = ClientPredicateUtils.gameMode(player);
			if (gameType == null) {
				return false;
			}
			if (!this.gameMode.get().matches(gameType)) {
				return false;
			}
		}

		if (this.biome.isPresent()) {
			Holder<Biome> biomeHolder = entity.level().getBiome(entity.blockPosition());
			if (!CUtil.isInWithLocalFallback(biomeHolder, this.biome.get())) {
				return false;
			}
		}

		return true;
	}
}
