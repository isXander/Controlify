/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.utils.predicates;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.isxander.controlify.impl.utils.DebugLog;
import net.minecraft.advancements.critereon.CollectionPredicate;
import net.minecraft.advancements.critereon.ItemSubPredicate;
import net.minecraft.advancements.critereon.MobEffectsPredicate;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;

/// The `components` and `predicates` fields of later versions' item predicates.
///
/// `components` holds exact values. `predicates` holds a condition for each component, which is either
/// a predicate made for that component, or for any other component a check that the item has it.
public record ItemComponentMatchers(
		Map<ResourceLocation, Predicate<ItemStack>> exact,
		Map<ResourceLocation, Predicate<ItemStack>> partial
) {
	private static final ResourceLocation POTION_CONTENTS = ResourceLocation.withDefaultNamespace("potion_contents");
	private static final ResourceLocation BUNDLE_CONTENTS = ResourceLocation.withDefaultNamespace("bundle_contents");
	private static final ResourceLocation CONTAINER = ResourceLocation.withDefaultNamespace("container");
	private static final ResourceLocation GLIDER = ResourceLocation.withDefaultNamespace("glider");

	static MapCodec<ItemComponentMatchers> createCodec(Codec<ClientItemPredicate> itemCodec) {
		return RecordCodecBuilder.mapCodec(instance -> instance.group(
				Codec.<ResourceLocation, Predicate<ItemStack>>dispatchedMap(ResourceLocation.CODEC, ItemComponentMatchers::exactCodec)
						.optionalFieldOf("components", Map.of())
						.forGetter(ItemComponentMatchers::exact),
				Codec.<ResourceLocation, Predicate<ItemStack>>dispatchedMap(ResourceLocation.CODEC, id -> partialCodec(id, itemCodec))
						.optionalFieldOf("predicates", Map.of())
						.forGetter(ItemComponentMatchers::partial)
		).apply(instance, ItemComponentMatchers::new));
	}

	public boolean test(ItemStack stack) {
		return this.exact.values().stream().allMatch(matcher -> matcher.test(stack))
				&& this.partial.values().stream().allMatch(matcher -> matcher.test(stack));
	}

	private static Codec<? extends Predicate<ItemStack>> exactCodec(ResourceLocation id) {
		// text is stored as a string of JSON on 1.21.1, but as plain JSON in later versions
		if (id.equals(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(DataComponents.CUSTOM_NAME))) {
			return Exact.codec(DataComponents.CUSTOM_NAME, ComponentSerialization.CODEC);
		} else if (id.equals(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(DataComponents.ITEM_NAME))) {
			return Exact.codec(DataComponents.ITEM_NAME, ComponentSerialization.CODEC);
		} else if (id.equals(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(DataComponents.LORE))) {
			return Exact.codec(DataComponents.LORE, ComponentSerialization.CODEC.sizeLimitedListOf(256).xmap(ItemLore::new, ItemLore::lines));
		} else if (id.equals(GLIDER)) {
			// it has no value, so having it is the same as having this exact value
			return Has.codec(id);
		}

		DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(id);
		if (type == null) {
			return Unknown.codec(id);
		}
		return exactCodec(id, type);
	}

	private static <T> Codec<? extends Predicate<ItemStack>> exactCodec(ResourceLocation id, DataComponentType<T> type) {
		if (type.isTransient()) {
			return Unknown.codec(id).validate(unknown -> DataResult.error(() -> "Component '" + id + "' can't be read from data"));
		}
		return Exact.codec(type, type.codecOrThrow());
	}

	private static Codec<? extends Predicate<ItemStack>> partialCodec(ResourceLocation id, Codec<ClientItemPredicate> itemCodec) {
		if (id.equals(POTION_CONTENTS)) {
			return Potions.CODEC;
		} else if (id.equals(BUNDLE_CONTENTS)) {
			return Contents.codec(itemCodec, Bundle::new);
		} else if (id.equals(CONTAINER)) {
			return Contents.codec(itemCodec, Container::new);
		}

		ItemSubPredicate.Type<?> subPredicate = BuiltInRegistries.ITEM_SUB_PREDICATE_TYPE.get(id);
		if (subPredicate != null) {
			return subPredicateCodec(subPredicate);
		} else if (LaterVersionContent.hasComponentCheck(id) || BuiltInRegistries.DATA_COMPONENT_TYPE.containsKey(id)) {
			return Has.codec(id);
		}
		return Unknown.codec(id);
	}

	private static <T extends ItemSubPredicate> Codec<SubPredicate<T>> subPredicateCodec(ItemSubPredicate.Type<T> type) {
		return type.codec().xmap(SubPredicate::new, SubPredicate::predicate);
	}

	private record Exact<T>(DataComponentType<T> type, T value) implements Predicate<ItemStack> {
		private static <T> Codec<Exact<T>> codec(DataComponentType<T> type, Codec<T> codec) {
			return codec.xmap(value -> new Exact<>(type, value), Exact::value);
		}

		@Override
		public boolean test(ItemStack stack) {
			return Objects.equals(stack.get(this.type), this.value);
		}
	}

	private record SubPredicate<T extends ItemSubPredicate>(T predicate) implements Predicate<ItemStack> {
		@Override
		public boolean test(ItemStack stack) {
			return this.predicate.matches(stack);
		}
	}

	private record Has(ResourceLocation component) implements Predicate<ItemStack> {
		private static Codec<Has> codec(ResourceLocation component) {
			return Codec.unit(new Has(component));
		}

		@Override
		public boolean test(ItemStack stack) {
			return LaterVersionContent.hasComponent(stack, this.component);
		}
	}

	/// A component that 1.21.1 has no form of, so no item has it. Its value can't be checked.
	private record Unknown(ResourceLocation component, Dynamic<?> value) implements Predicate<ItemStack> {
		private static final Set<ResourceLocation> LOGGED = ConcurrentHashMap.newKeySet();

		private static Codec<Unknown> codec(ResourceLocation component) {
			return Codec.PASSTHROUGH.xmap(value -> new Unknown(component, value), Unknown::value);
		}

		@Override
		public boolean test(ItemStack stack) {
			if (LOGGED.add(this.component)) {
				DebugLog.log("No component '{}'; it will never match", this.component);
			}
			return false;
		}
	}

	private record Potions(
			Optional<HolderSet<Potion>> potions,
			Optional<CollectionPredicate<MobEffectInstance, Effect>> effects
	) implements Predicate<ItemStack> {
		private static final Codec<Potions> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				RegistryCodecs.homogeneousList(Registries.POTION).optionalFieldOf("potions").forGetter(Potions::potions),
				CollectionPredicate.<MobEffectInstance, Effect>codec(Effect.CODEC).optionalFieldOf("effects").forGetter(Potions::effects)
		).apply(instance, Potions::new));

		@Override
		public boolean test(ItemStack stack) {
			PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
			if (contents == null) {
				return false;
			}
			if (this.potions.isPresent() && contents.potion().filter(this.potions.get()::contains).isEmpty()) {
				return false;
			}
			return this.effects.isEmpty() || this.effects.get().test(contents.getAllEffects());
		}
	}

	private record Effect(MobEffectsPredicate predicate) implements Predicate<MobEffectInstance> {
		private static final Codec<Effect> CODEC = ClientPredicateUtils.MOB_EFFECTS_CODEC.xmap(Effect::new, Effect::predicate);

		@Override
		public boolean test(MobEffectInstance effect) {
			MobEffectsPredicate.MobEffectInstancePredicate instance = this.predicate.effectMap().get(effect.getEffect());
			return instance != null && instance.matches(effect);
		}
	}

	private sealed interface Contents extends Predicate<ItemStack> {
		Optional<CollectionPredicate<ItemStack, ClientItemPredicate>> items();

		static <T extends Contents> Codec<T> codec(
				Codec<ClientItemPredicate> itemCodec,
				Function<Optional<CollectionPredicate<ItemStack, ClientItemPredicate>>, T> constructor
		) {
			return CollectionPredicate.<ItemStack, ClientItemPredicate>codec(itemCodec)
					.optionalFieldOf("items")
					.xmap(constructor, Contents::items)
					.codec();
		}
	}

	private record Bundle(Optional<CollectionPredicate<ItemStack, ClientItemPredicate>> items) implements Contents {
		@Override
		public boolean test(ItemStack stack) {
			BundleContents contents = stack.get(DataComponents.BUNDLE_CONTENTS);
			return contents != null && (this.items.isEmpty() || this.items.get().test(contents.items()));
		}
	}

	private record Container(Optional<CollectionPredicate<ItemStack, ClientItemPredicate>> items) implements Contents {
		@Override
		public boolean test(ItemStack stack) {
			ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
			return contents != null && (this.items.isEmpty() || this.items.get().test(contents.nonEmptyItems()));
		}
	}
}
