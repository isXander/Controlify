/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.mixins.feature.screenop.impl.chat;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.isxander.controlify.impl.gui.keyboard.ChatKeyboardDucky;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {

	@Shadow
	@Final
	private Minecraft minecraft;

	@Unique private static final int VANILLA_CHAT_PADDING = 40;
	@Unique private static final int SHIFTED_CHAT_PADDING = 20;

	@Definition(id = "floor", method = "Lnet/minecraft/util/Mth;floor(F)I")
	@Expression("floor((float) (@(?) - 40) / ?)")
	@ModifyExpressionValue(
			method = "render",
			at = @At("MIXINEXTRAS:EXPRESSION")
	)
	private int modifyChatOffset(int y) {
		if (MinecraftUtil.getScreen() instanceof ChatScreen chat)
			return (int) (y * (1 - ChatKeyboardDucky.getKeyboardShiftAmount(chat)));
		return y;
	}

	@ModifyExpressionValue(
			method = "render",
			at = @At(value = "CONSTANT", args = "intValue=" + VANILLA_CHAT_PADDING)
	)
	private int modifyChatToInputPadding(int padding) {
		if (MinecraftUtil.getScreen() instanceof ChatScreen chat) {
			if (ChatKeyboardDucky.getKeyboardShiftAmount(chat) > 0) {
				return SHIFTED_CHAT_PADDING;
			}
		}
		return padding;
	}

	// 1.21.1: chat works out what the mouse is over from the screen height, not from where the text was drawn
	@ModifyVariable(method = "screenToChatY", at = @At("HEAD"), argsOnly = true)
	private double modifyHoverY(double mouseY) {
		return mouseY + controlify$getShiftPixels();
	}

	@ModifyVariable(method = "handleChatQueueClicked", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private double modifyQueueClickY(double mouseY) {
		return mouseY + controlify$getShiftPixels();
	}

	@Unique private double controlify$getShiftPixels() {
		if (MinecraftUtil.getScreen() instanceof ChatScreen chat) {
			float shiftAmount = ChatKeyboardDucky.getKeyboardShiftAmount(chat);
			if (shiftAmount > 0) {
				return shiftAmount * minecraft.getWindow().getGuiScaledHeight() - (VANILLA_CHAT_PADDING - SHIFTED_CHAT_PADDING);
			}
		}
		return 0;
	}
}
