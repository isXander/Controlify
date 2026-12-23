/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.driver;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.isxander.controlify.impl.driver.dualsense.DualsenseEffectsState;
import dev.isxander.controlify.impl.driver.steam.SteamHapticReports.Feature;
import dev.isxander.controlify.impl.driver.steam.SteamHapticReports.Output;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// The packets sent to controllers must be the same bytes main builds with `java.lang.foreign`.
/// `main-fixtures/driver_packets.json` was written by main's classes from the same inputs.
class DriverPacketsTest {
	@Test
	void steamOutputReportsMatchMain() throws IOException {
		assertPacket("output/rumble", Output.rumble(0x1234, 0xFEDC));
		assertPacket("output/pulse", Output.pulse(Output.PULSE_TRACKPAD_LEFT, 0x0102, 0xF304, 0x0506));
		assertPacket("output/command", Output.command(Output.TRACKPAD_BOTH, (byte) 2, -7));
		assertPacket("output/lfo_tone", Output.lfoTone(Output.INTERNAL_RIGHT, -12, 0x0140, 0x8123, 0x0011, 75));
		assertPacket("output/log_sweep", Output.logSweep(Output.INTERNAL_LEFT, 9, 0x0321, 0x0054, 0x4567));
		assertPacket("output/script", Output.script(Output.TRACKPAD_RIGHT, 0xAB, -3));
	}

	@Test
	void steamFeatureReportsMatchMain() throws IOException {
		assertPacket("feature/trigger_haptic", Feature.triggerHaptic(Feature.SIDE_BOTH, (byte) 3, -5, 0x0201, -1));
		assertPacket("feature/fire_haptic_pulse", Feature.fireHapticPulse(Feature.SIDE_RIGHT, 0x1122, 0x3344, 0x5566, -8));
		assertPacket("feature/simple_rumble", Feature.simpleRumble(0xABCD, 0x0F1E, -2, 5));
	}

	@Test
	void dualsenseEffectsMatchMain() throws Exception {
		assertPacket("dualsense/empty", write(new DualsenseEffectsState()));
		assertPacket("dualsense/effects_state", write(distinctState()));
	}

	@Test
	void dualsenseEffectsReadBack() throws Exception {
		byte[] packet = HexFormat.of().parseHex(fixture("dualsense/effects_state"));
		assertPacket("dualsense/effects_state", write(DualsenseEffectsState.readFrom(ByteBuffer.wrap(packet))));
	}

	/// SDL reads from the position to the limit, so a moved position would send the wrong bytes.
	@Test
	void dualsenseEffectsWriteAtThePositionWithoutMovingIt() throws Exception {
		ByteBuffer buffer = ByteBuffer.allocateDirect(DualsenseEffectsState.SIZE + 3).position(3);
		distinctState().writeTo(buffer);
		assertEquals(3, buffer.position());

		byte[] written = new byte[DualsenseEffectsState.SIZE];
		buffer.get(written);
		assertPacket("dualsense/effects_state", written);
	}

	@Test
	void dualsenseEffectsRejectAShortBuffer() {
		ByteBuffer buffer = ByteBuffer.allocateDirect(DualsenseEffectsState.SIZE - 1);
		assertThrows(RuntimeException.class, () -> new DualsenseEffectsState().writeTo(buffer));
	}

	/// Every byte field gets its own value, in declaration order, like the fixture generator did.
	private static DualsenseEffectsState distinctState() throws IllegalAccessException {
		DualsenseEffectsState state = new DualsenseEffectsState();
		byte next = (byte) 0xF0;
		for (Field field : DualsenseEffectsState.class.getFields()) {
			if (field.getType() == byte.class) {
				field.setByte(state, next++);
			}
		}
		for (int i = 0; i < state.unknown1.length; i++) state.unknown1[i] = (byte) (0x60 + i);
		for (int i = 0; i < state.unknown2.length; i++) state.unknown2[i] = (byte) (0x70 + i);
		state.rgucRightTriggerEffect = new DualsenseEffectsState.TriggerEffect(
				(byte) 0x21, new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10});
		state.rgucLeftTriggerEffect = new DualsenseEffectsState.TriggerEffect((byte) 0x25, new byte[]{11, 12, -13});
		return state;
	}

	private static byte[] write(DualsenseEffectsState state) {
		ByteBuffer buffer = ByteBuffer.allocate(DualsenseEffectsState.SIZE);
		state.writeTo(buffer);
		return buffer.array();
	}

	private static void assertPacket(String name, byte[] actual) throws IOException {
		assertEquals(fixture(name), HexFormat.of().formatHex(actual), name);
	}

	private static String fixture(String name) throws IOException {
		try (var reader = new InputStreamReader(
				DriverPacketsTest.class.getResourceAsStream("/main-fixtures/driver_packets.json"), StandardCharsets.UTF_8)) {
			JsonObject packets = JsonParser.parseReader(reader).getAsJsonObject();
			return packets.get(name).getAsString();
		}
	}
}
