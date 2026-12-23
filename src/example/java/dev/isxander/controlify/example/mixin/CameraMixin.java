/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.example.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.isxander.controlify.example.Zoom;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public class CameraMixin {
	// 1.21.1: the camera's and the hand's field of view share this method, and only the camera's uses the setting
	@ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private double zoom(double fov, Camera camera, float partialTicks, boolean useFovSetting) {
		return useFovSetting && Zoom.isZooming() ? fov * Zoom.FOV_MULTIPLIER : fov;
	}
}
