/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.contextual;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.isxander.controlify.api.action.ActionAccessor;
import dev.isxander.controlify.impl.action.ActionCodecs;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/// Shows {@link #text()} beside the glyph of the first bound action in {@link #actions()}.
/// Listing several actions lets one rule cover actions that do the same thing in a context,
/// such as both sneak actions dismounting, without showing the hint once for each.
public record GuideRule(
		List<ActionAccessor> actions,
		GuideLocation location,
		ContextualPredicate predicate,
		Component text
) implements Rule<GuideRule.Key> {
	/// A single action, or a non-empty list of them in order of preference.
	private static final Codec<List<ActionAccessor>> ACTIONS_CODEC = Codec.either(ActionCodecs.ACCESSOR, ActionCodecs.ACCESSOR.listOf())
			.xmap(
					either -> either.map(List::of, list -> list),
					actions -> actions.size() == 1 ? Either.left(actions.getFirst()) : Either.right(actions)
			)
			.validate(actions -> actions.isEmpty()
					? DataResult.error(() -> "A guide rule needs at least one action")
					: DataResult.success(actions));

	public static final Codec<GuideRule> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ACTIONS_CODEC.fieldOf("for").forGetter(GuideRule::actions),
			GuideLocation.CODEC.fieldOf("where").forGetter(GuideRule::location),
			ContextualPredicate.CODEC.fieldOf("if").forGetter(GuideRule::predicate),
			ComponentSerialization.CODEC.fieldOf("then").forGetter(GuideRule::text)
	).apply(instance, GuideRule::new));

	public GuideRule {
		actions = List.copyOf(actions);
	}

	/// The key when the first listed action is the one shown. A guide resolves the key with
	/// {@link #keyFor(ActionAccessor)} instead, once it knows which action is bound.
	@Override
	public Key key() {
		return this.keyFor(this.actions.getFirst());
	}

	public Key keyFor(ActionAccessor action) {
		return new Key(action.actionId(), this.location);
	}

	public record Key(
			ResourceLocation action,
			GuideLocation location
	) {}
}
