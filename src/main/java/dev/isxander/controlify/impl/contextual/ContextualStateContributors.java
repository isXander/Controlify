/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.contextual;

import dev.isxander.controlify.api.contextual.*;
import dev.isxander.controlify.mixins.feature.guide.ingame.EntityAccessor;
import dev.isxander.controlify.impl.platform.client.PlatformClientUtil;
import dev.isxander.controlify.impl.utils.CUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;

import java.util.Locale;

public final class ContextualStateContributors {
	private static final ResourceLocation SLOT_SELF = CUtil.rl("self");
	private static final ResourceLocation SLOT_HIT_RESULT = CUtil.rl("hit_result");
	private static final ResourceLocation SLOT_MAIN_HAND = CUtil.rl("main_hand");
	private static final ResourceLocation SLOT_OFF_HAND = CUtil.rl("off_hand");
	private static final ResourceLocation SLOT_ACTIVE_ITEM = CUtil.rl("active_item");
	private static final ResourceLocation FACT_MAIN_HAND_IS_BLOCK_ITEM = CUtil.rl("main_hand_is_block_item");
	private static final ResourceLocation FACT_OFF_HAND_IS_BLOCK_ITEM = CUtil.rl("off_hand_is_block_item");
	private static final ResourceLocation FACT_FISHING_HOOK_CAST = CUtil.rl("fishing_hook_cast");
	private static final ResourceLocation FACT_ON_CLIMBABLE = CUtil.rl("on_climbable");
	/// Standing on a block that slows movement, like soul sand or honey.
	private static final ResourceLocation FACT_ON_SLOW_BLOCK = CUtil.rl("on_slow_block");
	/// Looking at a block that has its own use behaviour, like a chest, door or cauldron.
	private static final ResourceLocation FACT_LOOKING_AT_INTERACTABLE_BLOCK = CUtil.rl("looking_at_interactable_block");

	private static final ResourceLocation SLOT_HOVERING_SLOT = CUtil.rl("hovering_slot");
	private static final ResourceLocation SLOT_HOLDING_ITEM = CUtil.rl("holding_item");

	public static final ContextualStateContributor<Context> COMMON = (context, sink) -> {
		sink.contributeFact(
				CUtil.rl("verbosity_full"),
				context.verbosity() == GuideVerbosity.FULL
		);
		sink.contributeFact(
				CUtil.rl("verbosity_reduced"),
				context.verbosity().getLevel() >= GuideVerbosity.REDUCED.getLevel()
		);
		sink.contributeFact(
				CUtil.rl("verbosity_minimal"),
				context.verbosity().getLevel() >= GuideVerbosity.MINIMAL.getLevel()
		);
	};

	public static final ContextualStateContributor<InGameContext> IN_GAME = (context, sink) -> {
		boolean lookingAtInteractableBlock = false;
		switch (context.hitResult()) {
			case BlockHitResult hitResult when hitResult.getType() == HitResult.Type.BLOCK  -> {
				sink.contributeBlock(
						SLOT_HIT_RESULT,
						new BlockInWorld(context.level(), hitResult.getBlockPos(), false)
				);
				lookingAtInteractableBlock = BlockUseBehaviour.hasUseBehaviour(
						context.level().getBlockState(hitResult.getBlockPos()).getBlock()
				);
			}
			case EntityHitResult hitResult -> {
				sink.contributeEntity(
						SLOT_HIT_RESULT,
						hitResult.getEntity()
				);
			}
			default -> {}
		}
		sink.contributeFact(FACT_LOOKING_AT_INTERACTABLE_BLOCK, lookingAtInteractableBlock);

		sink.contributeEntity(SLOT_SELF, context.player());

		sink.contributeItem(SLOT_MAIN_HAND, context.player().getMainHandItem());
		sink.contributeItem(SLOT_OFF_HAND, context.player().getOffhandItem());
		ItemStack activeItem = getActiveItem(context.player());
		sink.contributeItem(SLOT_ACTIVE_ITEM, activeItem);
		contributeUseAnimation(sink, activeItem);
		sink.contributeFact(
				FACT_MAIN_HAND_IS_BLOCK_ITEM,
				context.player().getMainHandItem().getItem() instanceof BlockItem
		);
		sink.contributeFact(
				FACT_OFF_HAND_IS_BLOCK_ITEM,
				context.player().getOffhandItem().getItem() instanceof BlockItem
		);
		sink.contributeFact(FACT_FISHING_HOOK_CAST, context.player().fishing != null);
		sink.contributeFact(FACT_ON_CLIMBABLE, context.player().onClimbable());
		sink.contributeFact(FACT_ON_SLOW_BLOCK, ((EntityAccessor) context.player()).controlify$callGetBlockSpeedFactor() < 1f);

		sink.contributeFact(
				CUtil.rl("can_elytra_fly"),
				// 1.21.1: no canGlide, and tryToStartFallFlying would start gliding
				PlatformClientUtil.canUseElytra(context.player())
						&& !context.player().getAbilities().flying
						&& !context.player().isPassenger()
						&& !context.player().hasEffect(MobEffects.LEVITATION)
						&& !context.player().onClimbable()
						&& !context.player().onGround()
						&& !context.player().isInLiquid()
						&& !context.player().isFallFlying()
		);

		sink.contributeFact(
				CUtil.rl("in_liquid"),
				context.player().isInLiquid()
		);

		sink.contributeFact(
				CUtil.rl("under_water"),
				context.player().isUnderWater()
		);

		sink.contributeFact(
				CUtil.rl("input_moving"),
				!context.player().input.getMoveVector().equals(Vec2.ZERO)
		);

		sink.contributeFact(
				CUtil.rl("has_hearts"),
				!context.player().getAbilities().invulnerable
		);
	};

	public static final ContextualStateContributor<ContainerContext> CONTAINER = (context, sink) -> {
		if (context.hoveredSlot() != null) {
			Slot hoveredSlot = context.hoveredSlot();

			sink.contributeItem(
					SLOT_HOVERING_SLOT,
					hoveredSlot.getItem()
			);

			sink.contributeFact(
					CUtil.rl("can_place_held_item"),
					hoveredSlot.mayPlace(context.holdingItem())
			);

			sink.contributeFact(
					CUtil.rl("can_pickup_slot"),
					hoveredSlot.mayPickup(context.player())
			);
		}

		sink.contributeItem(
				SLOT_HOLDING_ITEM,
				context.holdingItem()
		);

		sink.contributeFact(
				CUtil.rl("cursor_outside_container"),
				context.cursorOutsideContainer()
		);
	};

	/// Contributes `controlify:use_animation/<name>` for every use animation (`bow`, `crossbow`,
	/// `block`, `spyglass`, `eat`, `drink`, `toot_horn`, `spear`, ...), true only for the one `stack` uses.
	public static void contributeUseAnimation(ContextualStateSink sink, ItemStack stack) {
		contributeUseAnimation(sink, stack.getUseAnimation());
	}

	public static void contributeUseAnimation(ContextualStateSink sink, UseAnim current) {
		for (UseAnim animation : UseAnim.values()) {
			// 1.21.1: SPEAR is the trident's animation, while main's spear animation doesn't exist
			String name = animation == UseAnim.SPEAR ? "trident" : animation.name().toLowerCase(Locale.ROOT);
			sink.contributeFact(
					CUtil.rl("use_animation/" + name),
					animation == current
			);
		}
	}

	/// The item being used, or else the one in the main hand.
	private static ItemStack getActiveItem(Player player) {
		if (player.isSpectator()) {
			return ItemStack.EMPTY;
		}
		return player.isUsingItem() ? player.getUseItem() : player.getMainHandItem();
	}

	private ContextualStateContributors() {
	}
}
