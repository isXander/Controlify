/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.utils.predicates;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ChorusFruitItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.EnderpearlItem;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.HoneyBottleItem;
import net.minecraft.world.item.InstrumentItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.SaddleItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.WindChargeItem;
import net.minecraft.world.level.block.WoolCarpetBlock;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/// Answers predicates about content that later versions describe with components, tags or ids that
/// 1.21.1 doesn't have, for the cases where 1.21.1 has the same content in another form.
///
/// Anything not listed here has no 1.21.1 form, and predicates about it don't match.
final class LaterVersionContent {
	private static final Map<ResourceLocation, Predicate<ItemStack>> COMPONENTS = Map.ofEntries(
			// default components of every item in later versions
			component("item_name", stack -> true),
			component("item_model", stack -> true),
			component("use_effects", stack -> true),
			component("break_sound", stack -> true),
			component("tooltip_display", stack -> true),
			component("attack_animation", stack -> true),
			component("interact_animation", stack -> true),

			component("blocks_attacks", stack -> stack.getUseAnimation() == UseAnim.BLOCK || stack.getItem() instanceof ShieldItem),
			component("consumable", stack -> stack.has(DataComponents.FOOD)
					|| stack.getUseAnimation() == UseAnim.EAT
					|| stack.getUseAnimation() == UseAnim.DRINK),
			component("damage_resistant", stack -> stack.has(DataComponents.FIRE_RESISTANT) || stack.is(Items.NETHER_STAR)),
			component("death_protection", stack -> stack.is(Items.TOTEM_OF_UNDYING)),
			component("dye", stack -> stack.getItem() instanceof DyeItem),
			component("enchantable", stack -> stack.getItem().getEnchantmentValue() > 0),
			component("equippable", stack -> Equipable.get(stack) != null
					|| stack.getItem() instanceof SaddleItem
					|| stack.getItem() instanceof BlockItem item && item.getBlock() instanceof WoolCarpetBlock),
			component("glider", stack -> stack.getItem() instanceof ElytraItem),
			component("instrument", stack -> stack.has(DataComponents.INSTRUMENT) || stack.getItem() instanceof InstrumentItem),
			component("repairable", stack -> stack.getItem() instanceof TieredItem
					|| stack.getItem() instanceof ArmorItem
					|| stack.getItem() instanceof ElytraItem
					|| stack.getItem() instanceof ShieldItem
					|| stack.getItem() instanceof MaceItem),
			component("use_cooldown", stack -> stack.getItem() instanceof EnderpearlItem
					|| stack.getItem() instanceof WindChargeItem
					|| stack.getItem() instanceof ChorusFruitItem),
			component("use_remainder", stack -> {
				FoodProperties food = stack.get(DataComponents.FOOD);
				return food != null && food.usingConvertsTo().isPresent()
						|| stack.getItem() instanceof PotionItem
						|| stack.getItem() instanceof MilkBucketItem
						|| stack.getItem() instanceof HoneyBottleItem;
			}),
			component("weapon", stack -> stack.getItem() instanceof SwordItem
					|| stack.getItem() instanceof DiggerItem
					|| stack.getItem() instanceof MaceItem
					|| stack.getItem() instanceof TridentItem)
	);

	private static final TagKey<?> TRIDENT_TOOLS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/trident"));
	/// What the convention tags of 1.21.1 call tridents.
	private static final TagKey<?> SPEAR_TOOLS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/spear"));

	private static final Map<TagKey<?>, List<ResourceKey<?>>> TAGS = Map.of(
			TRIDENT_TOOLS, List.of(item("trident")),
			TagKey.create(Registries.ITEM, ResourceLocation.withDefaultNamespace("eggs")), List.of(item("egg")),
			TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.withDefaultNamespace("boat")), List.of(entity("boat")),
			TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.withDefaultNamespace("can_equip_saddle")), List.of(
					entity("horse"), entity("skeleton_horse"), entity("zombie_horse"), entity("donkey"),
					entity("mule"), entity("pig"), entity("strider"), entity("camel")
			)
	);

	/// Whether the component's presence is answered here rather than by the item's own components.
	static boolean hasComponentCheck(ResourceLocation component) {
		return COMPONENTS.containsKey(component);
	}

	static boolean hasComponent(ItemStack stack, ResourceLocation component) {
		if (stack.isEmpty()) {
			return false;
		}

		Predicate<ItemStack> check = COMPONENTS.get(component);
		if (check != null) {
			return check.test(stack);
		}
		DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(component);
		return type != null && stack.has(type);
	}

	/// Whether the tag has this entry in later versions, for tags which 1.21.1 lacks.
	@SuppressWarnings("unchecked")
	static <T> boolean isIn(Holder<T> holder, TagKey<T> tag) {
		if (tag.equals(TRIDENT_TOOLS) && holder.is((TagKey<T>) SPEAR_TOOLS)) {
			return true;
		}
		return holder.unwrapKey().filter(TAGS.getOrDefault(tag, List.of())::contains).isPresent();
	}

	/// The id which later versions give to the entity's type, if 1.21.1 combines it with others.
	static ResourceLocation entityTypeId(Entity entity) {
		ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
		if (!(entity instanceof Boat boat) || !id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) {
			return id;
		}

		ResourceLocation wood = ResourceLocation.parse(boat.getVariant().getName());
		String vessel = boat.getVariant() == Boat.Type.BAMBOO ? "raft" : "boat";
		return wood.withSuffix(entity instanceof ChestBoat ? "_chest_" + vessel : "_" + vessel);
	}

	/// The saddle worn by the entity, which 1.21.1 has no equipment slot for.
	static ItemStack getSaddle(Entity entity) {
		return entity instanceof Saddleable saddleable && saddleable.isSaddled()
				? new ItemStack(Items.SADDLE)
				: ItemStack.EMPTY;
	}

	private static Map.Entry<ResourceLocation, Predicate<ItemStack>> component(String id, Predicate<ItemStack> check) {
		return Map.entry(ResourceLocation.withDefaultNamespace(id), check);
	}

	private static ResourceKey<?> item(String id) {
		return ResourceKey.create(Registries.ITEM, ResourceLocation.withDefaultNamespace(id));
	}

	private static ResourceKey<?> entity(String id) {
		return ResourceKey.create(Registries.ENTITY_TYPE, ResourceLocation.withDefaultNamespace(id));
	}

	private LaterVersionContent() {
	}
}
