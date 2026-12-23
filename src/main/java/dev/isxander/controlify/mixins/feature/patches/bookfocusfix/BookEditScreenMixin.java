/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.mixins.feature.patches.bookfocusfix;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.isxander.controlify.impl.Controlify;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// 1.21.1 only: the book screen clears its focus every frame, which fights the controller's
/// focus navigation and flickers. Only let it do so when not using a controller.
@Mixin(BookEditScreen.class)
public class BookEditScreenMixin {
	@WrapWithCondition(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/BookEditScreen;setFocused(Lnet/minecraft/client/gui/components/events/GuiEventListener;)V"))
	private boolean shouldRemoveFocus(BookEditScreen instance, GuiEventListener focused) {
		return !Controlify.instance().currentInputMode().isController();
	}
}
