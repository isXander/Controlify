/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.api.contextual;

import net.minecraft.client.gui.Font;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.ApiStatus;

@ApiStatus.NonExtendable
public interface ContextualDomain<C extends Context> {
	ResourceLocation id();

	void registerContributor(ContextualStateContributor<? super C> contributor);

	GuideInstance<C> createGuideInstance(Font font);
}
