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
import com.mojang.blaze3d.platform.InputConstants;
import dev.isxander.controlify.api.gui.keyboard.KeyboardLayouts;
import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.impl.gui.keyboard.ChatKeyboardDucky;
import dev.isxander.controlify.impl.gui.keyboard.KeyboardWidget;
import dev.isxander.controlify.impl.gui.keyboard.MixinInputTarget;
import dev.isxander.controlify.impl.screenop.behaviours.vanilla.ChatScreenBehaviour;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.function.Predicate;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin extends Screen implements ChatScreenBehaviour.Access, MixinInputTarget, ChatKeyboardDucky {

	@Shadow
	protected EditBox input;
	@Shadow
	private CommandSuggestions commandSuggestions;

	@Unique private KeyboardWidget keyboard;
	@Unique private float shiftChatAmt = 0f;

	protected ChatScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("HEAD"))
	private void addKeyboard(CallbackInfo ci) {
		this.shiftChatAmt = 0f;

		Controlify.instance().getCurrentController().ifPresent(c -> {
			// if the keyboard is already present, re-add it even if we're in kb/m mode since
			// setting fullscreen will turn it to that mode
			if (!Controlify.instance().currentInputMode().isController() && this.keyboard == null) return;
			if (!c.settings().generic.keyboard.showOnScreenKeyboard) return;

			this.shiftChatAmt = 0.5f;
			int keyboardHeight = (int) (this.height * this.shiftChatAmt);
			this.addRenderableWidget(this.keyboard = new KeyboardWidget(0, this.height - keyboardHeight, this.width, keyboardHeight, Controlify.instance().keyboardLayoutManager().getLayout(KeyboardLayouts.FULL), this));
		});
	}

	@ModifyArg(method = "setInitialFocus", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/ChatScreen;setInitialFocus(Lnet/minecraft/client/gui/components/events/GuiEventListener;)V"))
	private GuiEventListener modifyInitialFocus(GuiEventListener editBox) {
		if (this.keyboard != null) {
			editBox.setFocused(true);
			return this.keyboard;
		}
		return editBox;
	}

	@Definition(id = "height", field = "Lnet/minecraft/client/gui/screens/ChatScreen;height:I")
	@Definition(id = "width", field = "Lnet/minecraft/client/gui/screens/ChatScreen;width:I")
	// EditBox can't be referenced here because it's an anonymous subclass that doesn't have a concrete Class<?> type
	@Expression("new ?(?, ?, 4, @(this.height - 12), this.width - 4, 12, ?)")
	@ModifyExpressionValue(method = "init", at = @At("MIXINEXTRAS:EXPRESSION"))
	private int modifyInputBoxY(int y) {
		return this.height - (int) (this.height * this.shiftChatAmt) - 12;
	}

	@Definition(id = "fill", method = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V")
	@Definition(id = "height", field = "Lnet/minecraft/client/gui/screens/ChatScreen;height:I")
	@Definition(id = "width", field = "Lnet/minecraft/client/gui/screens/ChatScreen;width:I")
	@Expression("?.fill(2, @(this.height - 14), this.width - 2, this.height - 2, ?)")
	@ModifyExpressionValue(method = "extractRenderState", at = @At("MIXINEXTRAS:EXPRESSION"))
	private int modifyInputBoxBackgroundTop(int y) {
		return this.input.getY() - 2;
	}

	@Definition(id = "fill", method = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V")
	@Definition(id = "height", field = "Lnet/minecraft/client/gui/screens/ChatScreen;height:I")
	@Definition(id = "width", field = "Lnet/minecraft/client/gui/screens/ChatScreen;width:I")
	@Expression("?.fill(2, this.height - 14, this.width - 2, @(this.height - 2), ?)")
	@ModifyExpressionValue(method = "extractRenderState", at = @At("MIXINEXTRAS:EXPRESSION"))
	private int modifyInputBoxBackgroundBottom(int y) {
		return this.input.getBottom() - 2;
	}

	@Definition(id = "CommandSuggestions", type = CommandSuggestions.class)
	@Expression("new CommandSuggestions(?, ?, ?, ?, ?, ?, ?, @(10), ?, ?)")
	@ModifyExpressionValue(method = "init", at = @At("MIXINEXTRAS:EXPRESSION"))
	private int modifyMaxSuggestionCount(int count) {
		return shiftChatAmt > 0 ? 8 : count;
	}

	@Override
	public float controlify$keyboardShiftAmount() {
		return this.shiftChatAmt;
	}

	@Override
	public boolean controlify$supportsCharInput() {
		return true;
	}

	@Override
	public boolean controlify$acceptChar(char ch, int modifiers) {
		this.input.charTyped(new CharacterEvent(ch));
		return true;
	}

	@Override
	public boolean controlify$supportsKeyCodeInput() {
		return true;
	}

	@Override
	public boolean controlify$acceptKeyCode(int keycode, int scancode, int modifiers) {
		boolean bypassInput = List.of(
				InputConstants.KEY_RETURN,
				InputConstants.KEY_ESCAPE,
				InputConstants.KEY_TAB,
				InputConstants.KEY_UP,
				InputConstants.KEY_DOWN
		).contains(keycode);

		Predicate<GuiEventListener> keyPress = listener -> listener.keyPressed(dev.isxander.controlify.impl.utils.KeyEvents.of(keycode, scancode, modifiers));

		if (bypassInput) {
			return keyPress.test((ChatScreen) (Object) this);
		}
		return keyPress.test(this.input);
	}

	@Override
	public boolean controlify$supportsCopying() {
		return true;
	}

	@Override
	public boolean controlify$copy() {
		minecraft.keyboardHandler.setClipboard(this.input.getValue());
		return true;
	}

	@Override
	public boolean controlify$supportsCursorMovement() {
		return true;
	}

	@Override
	public boolean controlify$moveCursor(int amount) {
		this.input.moveCursor(amount, false);
		return true;
	}

	@Override
	public EditBox controlify$getInput() {
		return this.input;
	}

	@Override
	public KeyboardWidget controlify$getKeyboard() {
		return this.keyboard;
	}

	@Override
	public ChatScreenBehaviour.CmdSuggestionsController controlify$getSuggestionsController() {
		return (ChatScreenBehaviour.CmdSuggestionsController) this.commandSuggestions;
	}
}
