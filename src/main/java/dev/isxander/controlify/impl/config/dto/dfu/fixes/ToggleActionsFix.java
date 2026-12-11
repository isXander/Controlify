/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.config.dto.dfu.fixes;

import com.mojang.datafixers.DSL;
import com.mojang.datafixers.DataFix;
import com.mojang.datafixers.TypeRewriteRule;
import com.mojang.datafixers.schemas.Schema;
import com.mojang.serialization.Dynamic;
import dev.isxander.controlify.impl.config.dto.dfu.ControlifyTypeReferences;

import java.util.stream.Stream;

/// Replaces the `toggle_sneak` and `toggle_sprint` settings with the `toggle_sneak` and
/// `toggle_sprint` actions. Players now choose by binding the hold action, the toggle action, or both.
///
/// The toggle actions are bound to the old sneak and sprint buttons by default, and the hold actions
/// are unbound, so a player who used the default toggle setting keeps working without stored bindings.
/// A custom binding moves to whichever action matches the old setting. A player who chose hold with
/// default bindings gets the old default button written to the hold action, as the fix can't read
/// default binds from resource packs.
public final class ToggleActionsFix extends DataFix {
	public ToggleActionsFix(Schema outputSchema) {
		super(outputSchema, true);
	}

	@Override
	protected TypeRewriteRule makeRule() {
		return fixTypeEverywhereTyped(
				"Controlify: toggle sneak and sprint settings become actions",
				getInputSchema().getType(ControlifyTypeReferences.PROFILE_CONFIG),
				typed -> typed.update(DSL.remainderFinder(), this::rewrite)
		);
	}

	private <T> Dynamic<T> rewrite(Dynamic<T> root) {
		Dynamic<T> generic = root.get("generic").orElseEmptyMap();
		// both settings defaulted to toggle
		boolean toggleSneak = generic.get("toggle_sneak").asBoolean(true);
		boolean toggleSprint = generic.get("toggle_sprint").asBoolean(true);
		root = root.set("generic", generic.remove("toggle_sneak").remove("toggle_sprint"));

		Dynamic<T> input = root.get("input").orElseEmptyMap();
		Dynamic<T> bindings = input.get("bindings").orElseEmptyMap();
		bindings = moveBindings(bindings, "controlify:sneak", "controlify:toggle_sneak", toggleSneak, "controlify:button/right_stick");
		bindings = moveBindings(bindings, "controlify:sprint", "controlify:toggle_sprint", toggleSprint, "controlify:button/left_stick");
		return root.set("input", input.set("bindings", bindings));
	}

	private static <T> Dynamic<T> moveBindings(Dynamic<T> bindings, String holdAction, String toggleAction, boolean toggle, String oldDefaultInput) {
		var stored = bindings.get(holdAction).result();
		Dynamic<T> empty = bindings.createList(Stream.empty());

		if (toggle) {
			// with no stored binding, the new defaults already match
			if (stored.isEmpty()) {
				return bindings;
			}
			// the hold action is unbound by default, so dropping its entry leaves it unbound
			return bindings.remove(holdAction).set(toggleAction, withoutGestures(stored.get()));
		}

		// the old action was a hold, so it keeps any stored binding; only its default needs writing
		if (stored.isEmpty()) {
			bindings = bindings.set(holdAction, bindings.createList(Stream.of(bindings.createString(oldDefaultInput))));
		}
		return bindings.set(toggleAction, empty);
	}

	/// The old action only accepted hold gestures, which the toggle action can't use.
	private static <T> Dynamic<T> withoutGestures(Dynamic<T> list) {
		return list.createList(list.asStream().map(binding ->
				binding.get("gesture").result().isPresent() ? binding.remove("gesture") : binding));
	}
}
