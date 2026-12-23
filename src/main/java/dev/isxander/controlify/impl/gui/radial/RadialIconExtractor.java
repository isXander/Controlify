/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.gui.radial;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import dev.isxander.controlify.impl.utils.render.GuiPipelines;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class RadialIconExtractor {

	public static void extract(GuiGraphics graphics, RadialIcon icon, int x, int y) {
		switch (icon.content()) {
			case RadialIcon.Empty unused -> {}
			case RadialIcon.Model(ResourceLocation model, boolean enchantGlint) -> extractModel(graphics, model, enchantGlint, x, y);
			case RadialIcon.Texture(ResourceLocation texture) -> extractTexture(graphics, texture, x, y);
		}

		if (icon.overlay() != null) {
			graphics.drawString(Minecraft.getInstance().font, icon.overlay(), x, y, -1);
		}
	}

	private static void extractModel(GuiGraphics graphics, ResourceLocation model, boolean enchantGlint, int x, int y) {
		ItemStack stack = new ItemStack(Holder.direct(
			Items.STICK,
			DataComponentMap.builder()
					.set(DataComponents.MAX_STACK_SIZE, 1)
					.set(DataComponents.MAX_DAMAGE, 2)
					.set(DataComponents.DAMAGE, 0)
					.set(DataComponents.ITEM_MODEL, model)
					.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, enchantGlint)
					.build()
		));

		graphics.renderItem(stack, x, y);
	}

	private static void extractTexture(GuiGraphics graphics, ResourceLocation texture, int x, int y) {
		var pose = graphics.pose().pushMatrix();
		pose.translate(x, y);
		pose.scale(0.88f, 0.88f);
		graphics.blitSprite(GuiPipelines.GUI_TEXTURED, texture, 0, 0, 18, 18);
		pose.popMatrix();
	}

	private RadialIconExtractor() {
	}
}
