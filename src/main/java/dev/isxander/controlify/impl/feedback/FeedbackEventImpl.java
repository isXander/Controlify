/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.feedback;

import dev.isxander.controlify.api.feedback.FeedbackEvent;
import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.impl.controller.ControllerImpl;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/// An event definition. Holds no playback state; playbacks live in the engine of the controller.
public final class FeedbackEventImpl<P> implements FeedbackEvent<P> {
	public static final float DEFAULT_FALLOFF_RANGE = 32f;

	private final ResourceLocation id;
	private final List<NamedParam<P>> params;
	private final List<String> paramNames;
	private final float falloffRange;

	private FeedbackEventImpl(ResourceLocation id, List<NamedParam<P>> params, float falloffRange) {
		this.id = id;
		this.params = List.copyOf(params);
		this.paramNames = this.params.stream().map(NamedParam::name).toList();
		this.falloffRange = falloffRange;
	}

	public static FeedbackEvent.Builder builder(ResourceLocation id) {
		return new UntypedBuilder(Objects.requireNonNull(id, "id"));
	}

	@Override
	public ResourceLocation id() {
		return this.id;
	}

	public float falloffRange() {
		return this.falloffRange;
	}

	/// The names of the floats this event exposes to data-driven effects, in declaration order.
	List<String> paramNames() {
		return this.paramNames;
	}

	/// Writes the named floats extracted from `value` into `into`, in [#paramNames] order.
	void extractParams(@Nullable P value, float[] into) {
		for (int i = 0; i < this.params.size(); i++) {
			into[i] = value == null ? 0f : this.params.get(i).source().get(value);
		}
	}

	/// Fires on a specific controller rather than the current one.
	public static <P> void fireOn(FeedbackEvent<P> event, ControllerImpl controller, @Nullable P params) {
		controller.feedback().fire((FeedbackEventImpl<P>) event, params, null);
	}

	/// Holds on a specific controller rather than the current one.
	public static <P> void holdOn(FeedbackEvent<P> event, ControllerImpl controller, @Nullable P params) {
		controller.feedback().hold((FeedbackEventImpl<P>) event, params, null);
	}

	@Override
	public void fire(@Nullable P params) {
		currentEngine().ifPresent(engine -> engine.fire(this, params, null));
	}

	@Override
	public void fireAt(@NonNull Vec3 pos, @Nullable P params) {
		currentEngine().ifPresent(engine -> engine.fire(this, params, pos));
	}

	@Override
	public void hold(@Nullable P params) {
		currentEngine().ifPresent(engine -> engine.hold(this, params, null));
	}

	@Override
	public void holdAt(@NonNull Vec3 pos, @Nullable P params) {
		currentEngine().ifPresent(engine -> engine.hold(this, params, pos));
	}

	@Override
	public void release() {
		currentEngine().ifPresent(engine -> engine.release(this));
	}

	private static Optional<FeedbackEngine> currentEngine() {
		return Controlify.instance().getCurrentController().map(ControllerImpl::feedback);
	}

	@Override
	public String toString() {
		return "FeedbackEvent[" + this.id + "]";
	}

	private record NamedParam<P>(String name, ParamSource<P> source) {
	}

	private static final class UntypedBuilder implements FeedbackEvent.Builder {
		private final ResourceLocation id;
		private float falloffRange = DEFAULT_FALLOFF_RANGE;

		private UntypedBuilder(ResourceLocation id) {
			this.id = id;
		}

		@Override
		public <P> FeedbackEvent.@NonNull TypedBuilder<P> param(@NonNull String name, @NonNull ParamSource<P> source) {
			return new TypedBuilderImpl<P>(this.id, this.falloffRange).param(name, source);
		}

		@Override
		public FeedbackEvent.@NonNull Builder falloffRange(float blocks) {
			this.falloffRange = checkRange(blocks);
			return this;
		}

		@Override
		public @NonNull FeedbackEvent<Void> build() {
			return new FeedbackEventImpl<>(this.id, List.of(), this.falloffRange);
		}
	}

	private static final class TypedBuilderImpl<P> implements FeedbackEvent.TypedBuilder<P> {
		private final ResourceLocation id;
		private final List<NamedParam<P>> params = new ArrayList<>();
		private float falloffRange;

		private TypedBuilderImpl(ResourceLocation id, float falloffRange) {
			this.id = id;
			this.falloffRange = falloffRange;
		}

		@Override
		public FeedbackEvent.TypedBuilder<P> param(@NonNull String name, @NonNull ParamSource<P> source) {
			Objects.requireNonNull(name, "name");
			Objects.requireNonNull(source, "source");
			if (this.params.stream().anyMatch(param -> param.name().equals(name))) {
				throw new IllegalArgumentException("Duplicate feedback param '" + name + "' on event " + this.id);
			}
			this.params.add(new NamedParam<>(name, source));
			return this;
		}

		@Override
		public FeedbackEvent.TypedBuilder<P> falloffRange(float blocks) {
			this.falloffRange = checkRange(blocks);
			return this;
		}

		@Override
		public FeedbackEvent<P> build() {
			return new FeedbackEventImpl<>(this.id, this.params, this.falloffRange);
		}
	}

	private static float checkRange(float blocks) {
		if (!Float.isFinite(blocks) || blocks <= 0f) {
			throw new IllegalArgumentException("Falloff range must be finite and positive");
		}
		return blocks;
	}
}
