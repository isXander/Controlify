/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.utils.render.elements;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.jspecify.annotations.NonNull;

public record CircleElementRenderState(
		Matrix4f pose,
		float originX, float originY,
		float radius, float thickness,
		int color,
		int segments
) {
	public void buildVertices(@NonNull VertexConsumer vertexConsumer) {
		float innerRadius = radius - thickness;
		for (int i = 0; i < segments; i++) {
			int j = (i + 1) % segments;
			float angle     = (float) i / segments * Mth.TWO_PI;
			float nextAngle = (float) j / segments * Mth.TWO_PI;

			float xi1 = originX + Mth.sin(angle)     * innerRadius;
			float yi1 = originY + Mth.cos(angle)     * innerRadius;
			float xi2 = originX + Mth.sin(nextAngle) * innerRadius;
			float yi2 = originY + Mth.cos(nextAngle) * innerRadius;

			float xo1 = originX + Mth.sin(angle)     * radius;
			float yo1 = originY + Mth.cos(angle)     * radius;
			float xo2 = originX + Mth.sin(nextAngle) * radius;
			float yo2 = originY + Mth.cos(nextAngle) * radius;

			vertexConsumer.addVertex(pose, xi1, yi1, 0).setColor(color);
			vertexConsumer.addVertex(pose, xo1, yo1, 0).setColor(color);
			vertexConsumer.addVertex(pose, xo2, yo2, 0).setColor(color);
			vertexConsumer.addVertex(pose, xi2, yi2, 0).setColor(color);
		}
	}

	public void submit(GuiGraphics graphics) {
		this.buildVertices(graphics.bufferSource().getBuffer(RenderType.gui()));
		// 1.21.1: scissor applies at flush time, so flush before the caller can change it
		graphics.flush();
	}

	public static CircleElementRenderState outline(
			GuiGraphics graphics,
			float originX, float originY,
			float radius, float thickness,
			int color
	) {
		return new CircleElementRenderState(
				new Matrix4f(graphics.pose().last().pose()),
				originX, originY,
				radius, thickness,
				color, segmentsForRadius(radius)
		);
	}

	public static CircleElementRenderState filled(
			GuiGraphics graphics,
			float originX, float originY,
			float radius, int color
	) {
		return outline(graphics, originX, originY, radius, radius, color);
	}

	private static int segmentsForRadius(float radius) {
		// 2 * PI * r / 4
		// each segment is about 4 pixels long
		return Math.max(10, Mth.ceil(2 * Math.PI * radius / 4));
	}
}
