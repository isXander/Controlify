/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.controllermanager;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.isxander.controlify.impl.utils.CUtil;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

public record ControllerType(
		ResourceLocation id,
		Optional<String> friendlyName,
		Optional<ResourceLocation> mappingId,
		boolean forceJoystick,
		boolean preventLoading
) {
	public static final ControllerType DEFAULT = new ControllerType(CUtil.rl("default"), Optional.empty(), Optional.empty(), false, false);

	public static final MapCodec<ControllerType> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			ResourceLocation.CODEC.optionalFieldOf("id", DEFAULT.id()).forGetter(ControllerType::id),
			Codec.STRING.optionalFieldOf("friendly_name").forGetter(ControllerType::friendlyName),
			ResourceLocation.CODEC.optionalFieldOf("mapping_id").forGetter(ControllerType::mappingId),
			Codec.BOOL.optionalFieldOf("force_joystick", false).forGetter(ControllerType::forceJoystick),
			Codec.BOOL.optionalFieldOf("prevent_loading", false).forGetter(ControllerType::preventLoading)
	).apply(instance, ControllerType::new));

	public ResourceLocation getIconSprite() {
		return id.withPrefix("controllers/");
	}
}
