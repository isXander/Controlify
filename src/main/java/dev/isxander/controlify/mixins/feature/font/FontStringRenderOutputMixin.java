/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.mixins.feature.font;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import dev.isxander.controlify.impl.gui.font.InputFontMapper;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/// Only on this branch: 1.21.1 styles have no shadow colour, so input glyphs can't turn their shadow off with one.
@Mixin(targets = "net.minecraft.client.gui.Font$StringRenderOutput")
public class FontStringRenderOutputMixin {
	@Shadow
	@Final
	private boolean dropShadow;

	@WrapWithCondition(
			method = "accept",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/gui/Font;renderChar(Lnet/minecraft/client/gui/font/glyphs/BakedGlyph;ZZFFFLorg/joml/Matrix4f;Lcom/mojang/blaze3d/vertex/VertexConsumer;FFFFI)V"
			)
	)
	private boolean skipInputGlyphShadow(
			Font font, BakedGlyph glyph, boolean bold, boolean italic, float boldOffset, float x, float y,
			Matrix4f pose, VertexConsumer consumer, float red, float green, float blue, float alpha, int light,
			@Local(argsOnly = true) Style style
	) {
		if (!this.dropShadow) {
			return true;
		}
		ResourceLocation fontId = style.getFont();
		return !fontId.getPath().startsWith(InputFontMapper.GLYPH_FONT_PREFIX);
	}
}
