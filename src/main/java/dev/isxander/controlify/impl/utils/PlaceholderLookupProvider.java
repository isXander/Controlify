/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.utils;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.Lifecycle;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.HolderSet;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/// Decodes registry references without needing the registry, entry or tag to exist.
///
/// Stands in for vanilla's class of the same name, which 1.21.1 doesn't have. A reference that isn't
/// in the given registries becomes a placeholder: an unbound holder or an empty tag, which matches
/// nothing. Unlike vanilla, that also applies to registries which are present, because data written
/// for main refers to content that 1.21.1 lacks and must still load.
public final class PlaceholderLookupProvider {
	private final HolderLookup.Provider context;
	private final Map<ResourceKey<? extends Registry<?>>, RegistryOps.RegistryInfo<?>> lookups = new HashMap<>();
	private boolean registeredPlaceholders;

	public PlaceholderLookupProvider(HolderLookup.Provider context) {
		this.context = context;
	}

	public <T> RegistryOps<T> createSerializationContext(DynamicOps<T> parent) {
		return RegistryOps.create(parent, new RegistryOps.RegistryInfoLookup() {
			@Override
			public <E> Optional<RegistryOps.RegistryInfo<E>> lookup(ResourceKey<? extends Registry<? extends E>> registry) {
				return Optional.of(PlaceholderLookupProvider.this.lookup(registry));
			}
		});
	}

	public boolean hasRegisteredPlaceholders() {
		return this.registeredPlaceholders;
	}

	public RegistryContextSwapper createSwapper() {
		return new RegistryContextSwapper() {
			@Override
			public <T> DataResult<T> swapTo(Codec<T> codec, T value, HolderLookup.Provider newContext) {
				return codec.encodeStart(PlaceholderLookupProvider.this.createSerializationContext(JsonOps.INSTANCE), value)
						.flatMap(json -> codec.parse(
								new PlaceholderLookupProvider(newContext).createSerializationContext(JsonOps.INSTANCE),
								json
						));
			}
		};
	}

	@SuppressWarnings("unchecked")
	private <E> RegistryOps.RegistryInfo<E> lookup(ResourceKey<? extends Registry<? extends E>> registry) {
		var info = (RegistryOps.RegistryInfo<E>) this.lookups.get(registry);
		if (info == null) {
			var lookup = new Lookup<E>((ResourceKey<? extends Registry<E>>) registry);
			info = new RegistryOps.RegistryInfo<>(lookup.owner, lookup, Lifecycle.stable());
			this.lookups.put(registry, info);
		}
		return info;
	}

	private final class Lookup<E> implements HolderGetter<E> {
		private final ResourceKey<? extends Registry<E>> registry;
		private final Optional<HolderLookup.RegistryLookup<E>> real;
		/// Only used to make tags, since nothing else can create a tag that is empty instead of throwing.
		private final MappedRegistry<E> placeholderTags;
		private final Map<ResourceKey<E>, Holder.Reference<E>> placeholders = new HashMap<>();
		private final HolderOwner<E> owner;

		private Lookup(ResourceKey<? extends Registry<E>> registry) {
			this.registry = registry;
			this.real = PlaceholderLookupProvider.this.context.lookup(registry);
			this.placeholderTags = new MappedRegistry<>(registry, Lifecycle.stable());
			this.owner = this.real.<HolderOwner<E>>map(lookup -> lookup).orElseGet(this.placeholderTags::holderOwner);
		}

		@Override
		public Optional<Holder.Reference<E>> get(ResourceKey<E> id) {
			Optional<Holder.Reference<E>> holder = this.real.flatMap(lookup -> lookup.get(id)
					.or(() -> oldIds(id).stream().flatMap(oldId -> lookup.get(oldId).stream()).findFirst()));
			if (holder.isPresent()) {
				return holder;
			}

			if (this.real.isPresent()) {
				DebugLog.log("No '{}' in registry '{}'; it will never match", id.location(), this.registry.location());
			}
			PlaceholderLookupProvider.this.registeredPlaceholders = true;
			return Optional.of(this.placeholders.computeIfAbsent(id, key -> Holder.Reference.createStandAlone(this.owner, key)));
		}

		@Override
		public Optional<HolderSet.Named<E>> get(TagKey<E> id) {
			Optional<HolderSet.Named<E>> tag = this.real.flatMap(lookup -> lookup.get(id));
			if (tag.isPresent()) {
				return tag;
			}

			// before a level is joined no tags are loaded, so a missing one says nothing
			if (this.real.isPresent() && this.real.get().listTags().findAny().isPresent()) {
				DebugLog.log("No tag '#{}' in registry '{}'", id.location(), this.registry.location());
			}
			PlaceholderLookupProvider.this.registeredPlaceholders = true;
			return Optional.of(this.placeholderTags.getOrCreateTag(id));
		}
	}

	/// The ids that 1.21.1 content was renamed from in later versions, for an id that doesn't exist here.
	private static <E> List<ResourceKey<E>> oldIds(ResourceKey<E> id) {
		if (!id.location().getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) {
			return List.of();
		}

		List<String> paths = List.of();
		if (id.isFor(Registries.ATTRIBUTE)) {
			String path = id.location().getPath();
			paths = List.of("generic." + path, "player." + path, "zombie." + path);
		} else if ((id.isFor(Registries.ITEM) || id.isFor(Registries.BLOCK)) && id.location().getPath().equals("iron_chain")) {
			paths = List.of("chain");
		}
		return paths.stream()
				.map(path -> ResourceKey.create(id.registryKey(), ResourceLocation.withDefaultNamespace(path)))
				.toList();
	}
}
