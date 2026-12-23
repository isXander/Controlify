/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.gui.radial;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Optional;

public final class RadialIconExtractor {
	private static final String MOB_EFFECT_PREFIX = "mob_effect/";

	public static void extract(GuiGraphics graphics, RadialIcon icon, int x, int y) {
		switch (icon.content()) {
			case RadialIcon.Empty empty -> {}
			case RadialIcon.Model(ResourceLocation model, boolean enchantGlint) -> extractModel(graphics, model, enchantGlint, x, y);
			case RadialIcon.Texture(ResourceLocation texture) -> extractTexture(graphics, texture, x, y);
		}

		if (icon.overlay() != null) {
			// 1.21.1: items are drawn at a raised z, so text over them has to be raised further
			graphics.pose().pushPose();
			graphics.pose().translate(0, 0, 200);
			graphics.drawString(Minecraft.getInstance().font, icon.overlay(), x, y, -1);
			graphics.pose().popPose();
		}
	}

	private static void extractModel(GuiGraphics graphics, ResourceLocation model, boolean enchantGlint, int x, int y) {
		// 1.21.1: there is no item_model component, so the model id has to be an item's id
		ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getOptional(model).orElse(Items.BOOK));
		stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, enchantGlint);

		graphics.renderItem(stack, x, y);
	}

	private static void extractTexture(GuiGraphics graphics, ResourceLocation texture, int x, int y) {
		var pose = graphics.pose();
		pose.pushPose();
		pose.translate(x, y, 0);
		pose.scale(0.88f, 0.88f, 1);
		RenderSystem.enableBlend();
		// 1.21.1: mob effect icons are in their own atlas rather than the GUI one
		Optional<Holder.Reference<MobEffect>> mobEffect = mobEffect(texture);
		if (mobEffect.isPresent()) {
			TextureAtlasSprite sprite = Minecraft.getInstance().getMobEffectTextures().get(mobEffect.get());
			graphics.blit(0, 0, 0, 18, 18, sprite);
		} else {
			graphics.blitSprite(texture, 0, 0, 18, 18);
		}
		pose.popPose();
	}

	private static Optional<Holder.Reference<MobEffect>> mobEffect(ResourceLocation texture) {
		if (!texture.getPath().startsWith(MOB_EFFECT_PREFIX)) {
			return Optional.empty();
		}
		return BuiltInRegistries.MOB_EFFECT.getHolder(texture.withPath(path -> path.substring(MOB_EFFECT_PREFIX.length())));
	}

	private RadialIconExtractor() {
	}
}
