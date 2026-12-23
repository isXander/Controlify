/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.driver.dualsense;

import dev.isxander.controlify.api.controller.dualsense.MicLightMode;
import dev.isxander.controlify.impl.driver.MemoryLayout;
import dev.isxander.controlify.impl.driver.MemoryLayout.ValueLayout;
import org.intellij.lang.annotations.MagicConstant;

import java.nio.ByteBuffer;
import java.util.Objects;

public final class DualsenseEffectsState {
	public static final MemoryLayout LAYOUT = MemoryLayout.structLayout(
		ValueLayout.JAVA_BYTE.withName("ucEnableBits1"),
		ValueLayout.JAVA_BYTE.withName("ucEnableBits2"),

		ValueLayout.JAVA_BYTE.withName("ucRumbleRight"),
		ValueLayout.JAVA_BYTE.withName("ucRumbleLeft"),

		ValueLayout.JAVA_BYTE.withName("ucHeadphoneVolume"),
		ValueLayout.JAVA_BYTE.withName("ucSpeakerVolume"),
		ValueLayout.JAVA_BYTE.withName("ucMicrophoneVolume"),

		ValueLayout.JAVA_BYTE.withName("ucAudioEnableBits"),
		ValueLayout.JAVA_BYTE.withName("ucMicLightMode"),
		ValueLayout.JAVA_BYTE.withName("ucAudioMuteBits"),

		TriggerEffect.LAYOUT.withName("rgucRightTriggerEffect"),
		TriggerEffect.LAYOUT.withName("rgucLeftTriggerEffect"),

		MemoryLayout.sequenceLayout(6, ValueLayout.JAVA_BYTE)
			.withName("unknown1"),

		ValueLayout.JAVA_BYTE.withName("ucEnableBits3"),

		MemoryLayout.sequenceLayout(2, ValueLayout.JAVA_BYTE)
			.withName("unknown2"),

		ValueLayout.JAVA_BYTE.withName("ucLedAnim"),
		ValueLayout.JAVA_BYTE.withName("ucLedBrightness"),
		ValueLayout.JAVA_BYTE.withName("ucPadLights"),

		ValueLayout.JAVA_BYTE.withName("ucLedRed"),
		ValueLayout.JAVA_BYTE.withName("ucLedGreen"),
		ValueLayout.JAVA_BYTE.withName("ucLedBlue")
	);

	public static final int SIZE = Math.toIntExact(LAYOUT.byteSize());

	private static final int ENABLE_BITS_1_OFFSET =
		offsetOf("ucEnableBits1");

	private static final int ENABLE_BITS_2_OFFSET =
		offsetOf("ucEnableBits2");

	private static final int RUMBLE_RIGHT_OFFSET =
		offsetOf("ucRumbleRight");

	private static final int RUMBLE_LEFT_OFFSET =
		offsetOf("ucRumbleLeft");

	private static final int HEADPHONE_VOLUME_OFFSET =
		offsetOf("ucHeadphoneVolume");

	private static final int SPEAKER_VOLUME_OFFSET =
		offsetOf("ucSpeakerVolume");

	private static final int MICROPHONE_VOLUME_OFFSET =
		offsetOf("ucMicrophoneVolume");

	private static final int AUDIO_ENABLE_BITS_OFFSET =
		offsetOf("ucAudioEnableBits");

	private static final int MIC_LIGHT_MODE_OFFSET =
		offsetOf("ucMicLightMode");

	private static final int AUDIO_MUTE_BITS_OFFSET =
		offsetOf("ucAudioMuteBits");

	private static final int RIGHT_TRIGGER_EFFECT_OFFSET =
		offsetOf("rgucRightTriggerEffect");

	private static final int LEFT_TRIGGER_EFFECT_OFFSET =
		offsetOf("rgucLeftTriggerEffect");

	private static final int UNKNOWN_1_OFFSET =
		offsetOf("unknown1");

	private static final int ENABLE_BITS_3_OFFSET =
		offsetOf("ucEnableBits3");

	private static final int UNKNOWN_2_OFFSET =
		offsetOf("unknown2");

	private static final int LED_ANIM_OFFSET =
		offsetOf("ucLedAnim");

	private static final int LED_BRIGHTNESS_OFFSET =
		offsetOf("ucLedBrightness");

	private static final int PAD_LIGHTS_OFFSET =
		offsetOf("ucPadLights");

	private static final int LED_RED_OFFSET =
		offsetOf("ucLedRed");

	private static final int LED_GREEN_OFFSET =
		offsetOf("ucLedGreen");

	private static final int LED_BLUE_OFFSET =
		offsetOf("ucLedBlue");

	static {
		if (SIZE != 47) {
			throw new ExceptionInInitializerError(
				"Expected DS5EffectsState to be 47 bytes, but was " + SIZE
			);
		}

		if (TriggerEffect.SIZE != 11) {
			throw new ExceptionInInitializerError(
				"Expected TriggerEffect to be 11 bytes, but was "
				+ TriggerEffect.SIZE
			);
		}
	}

	@MagicConstant(flagsFromClass = EnableBitFlags1.class)
	public byte ucEnableBits1;

	@MagicConstant(flagsFromClass = EnableBitFlags2.class)
	public byte ucEnableBits2;

	public byte ucRumbleRight;
	public byte ucRumbleLeft;

	public byte ucHeadphoneVolume;
	public byte ucSpeakerVolume;
	public byte ucMicrophoneVolume;

	public byte ucAudioEnableBits;

	@MagicConstant(valuesFromClass = MicLightMode.class)
	public byte ucMicLightMode;

	public byte ucAudioMuteBits;

	public TriggerEffect rgucRightTriggerEffect = TriggerEffect.OFF;
	public TriggerEffect rgucLeftTriggerEffect = TriggerEffect.OFF;

	public final byte[] unknown1 = new byte[6];

	public byte ucEnableBits3;

	public final byte[] unknown2 = new byte[2];

	public byte ucLedAnim;
	public byte ucLedBrightness;
	public byte ucPadLights;

	public byte ucLedRed;
	public byte ucLedGreen;
	public byte ucLedBlue;

	/// Writes the packet at the position of `destination`, which is not advanced.
	public void writeTo(ByteBuffer destination) {
		Objects.requireNonNull(destination, "destination");

		if (destination.remaining() < SIZE) {
			throw new IllegalArgumentException(
				"Destination buffer has "
				+ destination.remaining()
				+ " bytes, but at least "
				+ SIZE
				+ " are required"
			);
		}

		ByteBuffer structure = destination.slice(destination.position(), SIZE);

		structure.put(ENABLE_BITS_1_OFFSET, ucEnableBits1);
		structure.put(ENABLE_BITS_2_OFFSET, ucEnableBits2);
		structure.put(RUMBLE_RIGHT_OFFSET, ucRumbleRight);
		structure.put(RUMBLE_LEFT_OFFSET, ucRumbleLeft);
		structure.put(HEADPHONE_VOLUME_OFFSET, ucHeadphoneVolume);
		structure.put(SPEAKER_VOLUME_OFFSET, ucSpeakerVolume);
		structure.put(MICROPHONE_VOLUME_OFFSET, ucMicrophoneVolume);
		structure.put(AUDIO_ENABLE_BITS_OFFSET, ucAudioEnableBits);
		structure.put(MIC_LIGHT_MODE_OFFSET, ucMicLightMode);
		structure.put(AUDIO_MUTE_BITS_OFFSET, ucAudioMuteBits);
		rgucRightTriggerEffect.writeTo(
			structure.slice(RIGHT_TRIGGER_EFFECT_OFFSET, TriggerEffect.SIZE)
		);
		rgucLeftTriggerEffect.writeTo(
			structure.slice(LEFT_TRIGGER_EFFECT_OFFSET, TriggerEffect.SIZE)
		);
		structure.put(UNKNOWN_1_OFFSET, unknown1);
		structure.put(ENABLE_BITS_3_OFFSET, ucEnableBits3);
		structure.put(UNKNOWN_2_OFFSET, unknown2);
		structure.put(LED_ANIM_OFFSET, ucLedAnim);
		structure.put(LED_BRIGHTNESS_OFFSET, ucLedBrightness);
		structure.put(PAD_LIGHTS_OFFSET, ucPadLights);
		structure.put(LED_RED_OFFSET, ucLedRed);
		structure.put(LED_GREEN_OFFSET, ucLedGreen);
		structure.put(LED_BLUE_OFFSET, ucLedBlue);
	}

	/**
	 * Decodes a DualSense effect packet into a state object.
	 *
	 * @param source a buffer with at least {@link #SIZE} bytes remaining, whose position is not advanced
	 */
	public static DualsenseEffectsState readFrom(ByteBuffer source) {
		Objects.requireNonNull(source, "source");

		if (source.remaining() < SIZE) {
			throw new IllegalArgumentException(
				"Source buffer has "
				+ source.remaining()
				+ " bytes, but at least "
				+ SIZE
				+ " are required"
			);
		}

		ByteBuffer structure = source.slice(source.position(), SIZE);
		DualsenseEffectsState state = new DualsenseEffectsState();

		state.ucEnableBits1 = structure.get(ENABLE_BITS_1_OFFSET);
		state.ucEnableBits2 = structure.get(ENABLE_BITS_2_OFFSET);
		state.ucRumbleRight = structure.get(RUMBLE_RIGHT_OFFSET);
		state.ucRumbleLeft = structure.get(RUMBLE_LEFT_OFFSET);
		state.ucHeadphoneVolume = structure.get(HEADPHONE_VOLUME_OFFSET);
		state.ucSpeakerVolume = structure.get(SPEAKER_VOLUME_OFFSET);
		state.ucMicrophoneVolume = structure.get(MICROPHONE_VOLUME_OFFSET);
		state.ucAudioEnableBits = structure.get(AUDIO_ENABLE_BITS_OFFSET);
		state.ucMicLightMode = structure.get(MIC_LIGHT_MODE_OFFSET);
		state.ucAudioMuteBits = structure.get(AUDIO_MUTE_BITS_OFFSET);
		state.rgucRightTriggerEffect = TriggerEffect.readFrom(
			structure.slice(RIGHT_TRIGGER_EFFECT_OFFSET, TriggerEffect.SIZE)
		);
		state.rgucLeftTriggerEffect = TriggerEffect.readFrom(
			structure.slice(LEFT_TRIGGER_EFFECT_OFFSET, TriggerEffect.SIZE)
		);
		structure.get(UNKNOWN_1_OFFSET, state.unknown1);
		state.ucEnableBits3 = structure.get(ENABLE_BITS_3_OFFSET);
		structure.get(UNKNOWN_2_OFFSET, state.unknown2);
		state.ucLedAnim = structure.get(LED_ANIM_OFFSET);
		state.ucLedBrightness = structure.get(LED_BRIGHTNESS_OFFSET);
		state.ucPadLights = structure.get(PAD_LIGHTS_OFFSET);
		state.ucLedRed = structure.get(LED_RED_OFFSET);
		state.ucLedGreen = structure.get(LED_GREEN_OFFSET);
		state.ucLedBlue = structure.get(LED_BLUE_OFFSET);

		return state;
	}

	private static int offsetOf(String fieldName) {
		return LAYOUT.byteOffset(fieldName);
	}

	public static final class TriggerEffect {
		public static final TriggerEffect OFF = new TriggerEffect(DualsenseTriggerEffectTypes.OFF, new byte[0]);

		public static final int PARAMETER_COUNT = 10;

		public static final MemoryLayout LAYOUT =
			MemoryLayout.structLayout(
				ValueLayout.JAVA_BYTE.withName("effectType"),
				MemoryLayout.sequenceLayout(
					PARAMETER_COUNT,
					ValueLayout.JAVA_BYTE
				).withName("parameters")
			);

		public static final int SIZE =
			Math.toIntExact(LAYOUT.byteSize());

		private static final int EFFECT_TYPE_OFFSET =
			LAYOUT.byteOffset("effectType");

		private static final int PARAMETERS_OFFSET =
			LAYOUT.byteOffset("parameters");

		public byte effectType;
		public final byte[] parameters = new byte[PARAMETER_COUNT];

		public TriggerEffect() {
		}

		public TriggerEffect(byte effectType, byte[] parameters) {
			Objects.requireNonNull(parameters, "parameters");

			this.effectType = effectType;

			System.arraycopy(
				parameters,
				0,
				this.parameters,
				0,
				Math.min(parameters.length, PARAMETER_COUNT)
			);
		}

		public void writeTo(ByteBuffer destination) {
			Objects.requireNonNull(destination, "destination");

			if (destination.remaining() < SIZE) {
				throw new IllegalArgumentException(
					"Trigger effect destination has "
					+ destination.remaining()
					+ " bytes, but at least "
					+ SIZE
					+ " are required"
				);
			}

			ByteBuffer trigger = destination.slice(destination.position(), SIZE);

			trigger.put(EFFECT_TYPE_OFFSET, effectType);
			trigger.put(PARAMETERS_OFFSET, parameters);
		}

		public static TriggerEffect readFrom(ByteBuffer source) {
			Objects.requireNonNull(source, "source");

			if (source.remaining() < SIZE) {
				throw new IllegalArgumentException(
					"Trigger effect source has "
					+ source.remaining()
					+ " bytes, but at least "
					+ SIZE
					+ " are required"
				);
			}

			ByteBuffer trigger = source.slice(source.position(), SIZE);
			byte[] parameters = new byte[PARAMETER_COUNT];
			trigger.get(PARAMETERS_OFFSET, parameters);

			return new TriggerEffect(trigger.get(EFFECT_TYPE_OFFSET), parameters);
		}
	}

	public static final class EnableBitFlags1 {
		public static final byte ENABLE_RUMBLE_EMULATION = 1;
		public static final byte USE_RUMBLE_NOT_HAPTICS = 1 << 1;
		public static final byte ALLOW_RIGHT_TRIGGER_FFB = 1 << 2;
		public static final byte ALLOW_LEFT_TRIGGER_FFB = 1 << 3;
		public static final byte ALLOW_HEADPHONE_VOLUME = 1 << 4;
		public static final byte ALLOW_SPEAKER_VOLUME = 1 << 5;
		public static final byte ALLOW_MIC_VOLUME = 1 << 6;
		public static final byte ALLOW_AUDIO_CONTROL = (byte) (1 << 7);

		private EnableBitFlags1() {
		}
	}

	public static final class EnableBitFlags2 {
		public static final byte ALLOW_MIC_LIGHT_MODE = 1;
		public static final byte ALLOW_AUDIO_MUTE = 1 << 1;
		public static final byte ALLOW_LED_COLOUR = 1 << 2;
		public static final byte RESET_LIGHTS = 1 << 3;
		public static final byte ALLOW_PLAYER_INDICATORS = 1 << 4;
		public static final byte ALLOW_HAPTIC_LOW_PASS = 1 << 5;
		public static final byte ALLOW_MOTOR_POWER_LEVEL = 1 << 6;
		public static final byte ALLOW_AUDIO_CONTROL_2 = (byte) (1 << 7);

		private EnableBitFlags2() {
		}
	}

	public static final class MicLightMode {
		public static final byte OFF = 0;
		public static final byte ON = 1;
		public static final byte BREATHING = 2;

		@MagicConstant(valuesFromClass = MicLightMode.class)
		public static byte fromBoolean(boolean state) {
			return state ? ON : OFF;
		}

		@MagicConstant(valuesFromClass = MicLightMode.class)
		public static byte fromEnum(dev.isxander.controlify.api.controller.dualsense.MicLightMode mode) {
			return switch (mode) {
				case OFF -> OFF;
				case ON -> ON;
				case BREATHING -> BREATHING;
			};
		}

		private MicLightMode() {
		}
	}
}
