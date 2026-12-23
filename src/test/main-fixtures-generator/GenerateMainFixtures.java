/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.isxander.controlify.api.action.ActionBinding;
import dev.isxander.controlify.api.action.ActionSpec;
import dev.isxander.controlify.api.action.Gesture;
import dev.isxander.controlify.api.input.LogicalInput;
import dev.isxander.controlify.impl.action.ActionSpecRegistryImpl;
import dev.isxander.controlify.impl.config.ConfigManager;
import dev.isxander.controlify.impl.config.dto.profile.ProfileConfig;
import dev.isxander.controlify.impl.config.settings.GlobalSettings;
import dev.isxander.controlify.impl.config.settings.device.DeviceSettings;
import dev.isxander.controlify.impl.config.settings.profile.ProfileSettings;
import dev.isxander.controlify.impl.driver.dualsense.DualsenseEffectsState;
import dev.isxander.controlify.impl.driver.steam.SteamHapticReports.Feature;
import dev.isxander.controlify.impl.driver.steam.SteamHapticReports.Output;
import dev.isxander.controlify.impl.input.mapping.ControllerMapping;
import dev.isxander.controlify.impl.input.mapping.GamepadInputs;
import dev.isxander.controlify.impl.input.mapping.MappingEntry;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.classfile.ClassFile;
import java.lang.foreign.MemorySegment;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/// Writes the port's `main-fixtures` with main's own classes. This is written against main's API and Java 25,
/// and must be kept working with main. See `generate.init.gradle.kts` for how to run it.
class GenerateMainFixtures {
	private static final int PROFILES = 6;

	public static void main(String[] args) throws Exception {
		Path out = Path.of(args[0]);
		Files.createDirectories(out);

		writeJson(out.resolve("driver_packets.json"), driverPackets());
		Files.write(out.resolve("screens.txt"), screens());

		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		writeConfigs(out);
		System.exit(0);
	}

	// Configs

	private static void writeConfigs(Path out) throws Exception {
		// ConfigManager writes where the game would, and the files are then copied out
		Path configDir = Files.createTempDirectory("controlify-fixtures");
		Files.createDirectories(configDir.resolve("controlify"));
		ConfigManager manager = new ConfigManager(configDir);

		write(manager, defaultProfile());
		copy(configDir, "controlify.json", out, "default_shared.json");
		copy(configDir, "profile-1.json", out, "default_profile.json");

		fillShared(manager);
		List<Identifier> actions = registeredActions();
		for (int variant = 1; variant <= PROFILES; variant++) {
			ProfileSettings profile = defaultProfile();
			fillProfile(profile, actions, variant);
			write(manager, profile);
			copy(configDir, "profile-1.json", out, "profile_" + variant + ".json");
		}
		copy(configDir, "controlify.json", out, "shared.json");
	}

	private static ProfileSettings defaultProfile() throws IOException {
		try (InputStream stream = GenerateMainFixtures.class.getResourceAsStream("/assets/controlify/controller/default_config.json")) {
			JsonElement json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
			return ProfileSettings.fromDTO(ProfileConfig.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
		}
	}

	@SuppressWarnings("unchecked")
	private static List<Identifier> registeredActions() throws Exception {
		// initialising the class registers every built-in action
		Class.forName("dev.isxander.controlify.impl.action.ControlifyActions");
		Field specs = ActionSpecRegistryImpl.class.getDeclaredField("registeredSpecs");
		specs.setAccessible(true);
		return ((List<ActionSpec>) specs.get(ActionSpecRegistryImpl.INSTANCE)).stream().map(ActionSpec::id).toList();
	}

	private static void fillShared(ConfigManager manager) throws Exception {
		GlobalSettings global = manager.getSettings().globalSettings();
		changeEverySetting(global, 1);
		global.preferredProfile = 3;
		// one that 1.21.1 has and one that it doesn't
		global.virtualMouseScreens.add(screen("net.minecraft.client.gui.screens.inventory.BeaconScreen"));
		global.virtualMouseScreens.add(screen("net.minecraft.client.gui.screens.inventory.NautilusInventoryScreen"));
		global.analogueMovementWhitelist = new ArrayList<>(List.of("play.example.net", "192.168.0.2:25566"));
		global.seenServers.add("seen.example.net");

		DeviceSettings mapped = manager.getSettings().getOrCreateDeviceSettings("uid-mapped");
		mapped.name = "Mapped pad";
		mapped.lastSeen = 1_766_500_000_123L;
		mapped.controllerType = id("controlify:dualsense");
		mapped.gyroCalibration.offset = new Vector3f(0.0125f, -0.5f, 1.75f);
		mapped.mapping = new ControllerMapping.Builder()
				.putMapping(new MappingEntry.FromButton.ToButton(id("controlify:button/1"), id("controlify:button/south"), true))
				.putMapping(new MappingEntry.FromButton.ToAxis(id("controlify:button/2"), id("controlify:axis/left_trigger"), 0.1f, 0.9f))
				.putMapping(new MappingEntry.FromAxis.ToButton(id("controlify:axis/1/positive"), id("controlify:button/east"), 0.35f))
				.putMapping(new MappingEntry.FromAxis.ToAxis(id("controlify:axis/2/positive"), id("controlify:axis/right_trigger"), -1f, 0f, 1f, 0.95f))
				.putDeadzoneGroups(GamepadInputs.DEADZONE_GROUPS)
				.build();
		manager.getSettings().getOrCreateDeviceSettings("uid-default");
	}

	/// Changes every setting, binds every action, and adds ids that no version knows.
	private static void fillProfile(ProfileSettings profile, List<Identifier> actions, int variant) throws Exception {
		changeEverySetting(profile, variant);
		profile.name = "Profile \u00e9 " + variant;
		profile.controllerUid = "uid-mapped";
		profile.input.gestures.tapMaxMs = 100 + variant;
		profile.input.gestures.longPressMs = 600 + variant;

		profile.gyro.touchActivators.add(id("controlify:capsense/left_stick"));
		profile.gyro.touchActivators.add(id("someaddon:capsense/unknown"));
		profile.input.sensitivity.putDeadzone(id("controlify:left_stick"), 0.05f * variant);
		profile.input.sensitivity.putDeadzone(id("someaddon:unknown_axis_group"), 0.33f);
		for (String group : List.of("controlify:master", "controlify:player", "controlify:interaction",
				"controlify:world", "controlify:gui", "someaddon:unknown_group")) {
			profile.rumble.vibrationStrengths.put(id(group), 0.1f * variant);
		}

		profile.input.radialMenu.radialActions.clear();
		profile.input.radialMenu.radialActions.addAll(actions);
		profile.input.radialMenu.radialActions.add(id("someaddon:unknown_action"));

		Map<Identifier, List<ActionBinding>> bindings = profile.input.bindings.bindings;
		for (int i = 0; i < actions.size(); i++) {
			bindings.put(actions.get(i), exampleBindings(i + variant));
		}
		bindings.put(id("someaddon:unknown_action"), exampleBindings(variant));
		bindings.put(id("controlify_modded:key.some.mod"), List.of());
	}

	/// Unbound, single inputs, chords and several bindings, with and without each gesture.
	private static List<ActionBinding> exampleBindings(int i) {
		LogicalInput single = new LogicalInput.Single(GamepadInputs.SOUTH_BUTTON);
		LogicalInput unusual = new LogicalInput.Single(id("controlify:gesture/shake"));
		LogicalInput chord = new LogicalInput.ModifiedChord(
				Set.of(GamepadInputs.LEFT_SHOULDER_BUTTON), GamepadInputs.LEFT_STICK_AXIS_UP);
		LogicalInput longChord = new LogicalInput.ModifiedChord(
				Set.of(GamepadInputs.BACK_BUTTON, GamepadInputs.START_BUTTON), id("controlify:hat/0/up"));
		Gesture gesture = Gesture.values()[i % Gesture.values().length];
		return switch (i % 5) {
			case 0 -> List.of();
			case 1 -> List.of(ActionBinding.of(single));
			case 2 -> List.of(ActionBinding.of(chord), ActionBinding.of(single).withGesture(gesture));
			case 3 -> List.of(ActionBinding.of(longChord).withGesture(gesture));
			default -> List.of(ActionBinding.of(unusual).withGesture(gesture));
		};
	}

	/// Changes every primitive and enum in a settings object and those inside it, so a new setting is covered by itself.
	/// The variants use each enum's values in turn.
	private static void changeEverySetting(Object settings, int variant) throws IllegalAccessException {
		for (Field field : settings.getClass().getDeclaredFields()) {
			if (Modifier.isStatic(field.getModifiers())) {
				continue;
			}
			field.setAccessible(true);
			Class<?> type = field.getType();
			if (type == boolean.class) {
				field.setBoolean(settings, variant == 1
						? !field.getBoolean(settings)
						: ((variant + field.getName().hashCode()) & 1) == 0);
			} else if (type == int.class) {
				field.setInt(settings, 1 + variant);
			} else if (type == float.class) {
				field.setFloat(settings, 0.1f + 0.07f * variant);
			} else if (type.isEnum()) {
				Object[] values = type.getEnumConstants();
				field.set(settings, values[variant % values.length]);
			} else if (type.getName().contains(".config.settings.")) {
				changeEverySetting(field.get(settings), variant);
			}
		}
	}

	private static void write(ConfigManager manager, ProfileSettings profile) throws Exception {
		Method writeShared = ConfigManager.class.getDeclaredMethod("writeShared");
		writeShared.setAccessible(true);
		writeShared.invoke(manager);
		Method writeProfile = ConfigManager.class.getDeclaredMethod("writeProfile", int.class, ProfileSettings.class);
		writeProfile.setAccessible(true);
		writeProfile.invoke(manager, 0, profile);
	}

	private static void copy(Path configDir, String from, Path out, String to) throws IOException {
		JsonElement json = JsonParser.parseString(Files.readString(configDir.resolve("controlify").resolve(from)));
		sortUnordered(json);
		writeJson(out.resolve(to), json);
	}

	/// Some arrays come from hash sets, and some objects from maps by id, so main writes them in a random order.
	/// Sorted, a new run only changes the fixtures if main did.
	private static void sortUnordered(JsonElement json) {
		if (json instanceof JsonArray array) {
			array.forEach(GenerateMainFixtures::sortUnordered);
		} else if (json instanceof JsonObject object) {
			Map<String, JsonElement> entries = new LinkedHashMap<>(object.asMap());
			if (entries.keySet().stream().allMatch(key -> key.contains(":"))) {
				entries = new TreeMap<>(entries);
			}
			entries.keySet().forEach(object::remove);
			entries.forEach((key, value) -> {
				if (Set.of("virtual_mouse_screens", "seen_servers", "modifiers", "touch_activators").contains(key)) {
					Set<String> sorted = new TreeSet<>();
					value.getAsJsonArray().forEach(element -> sorted.add(element.getAsString()));
					JsonArray array = new JsonArray();
					sorted.forEach(array::add);
					object.add(key, array);
				} else {
					sortUnordered(value);
					object.add(key, value);
				}
			});
		}
	}

	private static void writeJson(Path file, JsonElement json) throws IOException {
		Files.writeString(file, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(json) + "\n");
	}

	private static Class<?> screen(String name) throws ClassNotFoundException {
		return Class.forName(name, false, GenerateMainFixtures.class.getClassLoader());
	}

	private static Identifier id(String id) {
		return Identifier.parse(id);
	}

	// Screens

	/// The names of every vanilla screen, since the config stores them.
	private static List<String> screens() throws Exception {
		Map<String, String> superclasses = new TreeMap<>();
		URI jar = Screen.class.getProtectionDomain().getCodeSource().getLocation().toURI();
		try (JarFile file = new JarFile(Path.of(jar).toFile())) {
			for (JarEntry entry : Collections.list(file.entries())) {
				if (entry.getName().endsWith(".class")) {
					try (InputStream stream = file.getInputStream(entry)) {
						var type = ClassFile.of().parse(stream.readAllBytes());
						superclasses.put(type.thisClass().asInternalName(),
								type.superclass().map(superclass -> superclass.asInternalName()).orElse(""));
					}
				}
			}
		}

		String screen = Screen.class.getName().replace('.', '/');
		return superclasses.keySet().stream()
				.filter(name -> {
					String type = name;
					while (type != null && !type.equals(screen)) {
						type = superclasses.get(type);
					}
					return type != null;
				})
				.map(name -> name.replace('/', '.'))
				.toList();
	}

	// Driver packets. DriverPacketsTest builds the same ones.

	private static JsonObject driverPackets() throws Exception {
		JsonObject packets = new JsonObject();
		add(packets, "output/rumble", Output.rumble(0x1234, 0xFEDC));
		add(packets, "output/pulse", Output.pulse(Output.PULSE_TRACKPAD_LEFT, 0x0102, 0xF304, 0x0506));
		add(packets, "output/command", Output.command(Output.TRACKPAD_BOTH, (byte) 2, -7));
		add(packets, "output/lfo_tone", Output.lfoTone(Output.INTERNAL_RIGHT, -12, 0x0140, 0x8123, 0x0011, 75));
		add(packets, "output/log_sweep", Output.logSweep(Output.INTERNAL_LEFT, 9, 0x0321, 0x0054, 0x4567));
		add(packets, "output/script", Output.script(Output.TRACKPAD_RIGHT, 0xAB, -3));
		add(packets, "feature/trigger_haptic", Feature.triggerHaptic(Feature.SIDE_BOTH, (byte) 3, -5, 0x0201, -1));
		add(packets, "feature/fire_haptic_pulse", Feature.fireHapticPulse(Feature.SIDE_RIGHT, 0x1122, 0x3344, 0x5566, -8));
		add(packets, "feature/simple_rumble", Feature.simpleRumble(0xABCD, 0x0F1E, -2, 5));
		add(packets, "dualsense/effects_state", write(distinctState()));
		add(packets, "dualsense/empty", write(new DualsenseEffectsState()));
		return packets;
	}

	/// Every byte field gets its own value, in declaration order.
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
		byte[] bytes = new byte[DualsenseEffectsState.SIZE];
		state.writeTo(MemorySegment.ofArray(bytes));
		return bytes;
	}

	private static void add(JsonObject packets, String name, byte[] packet) {
		packets.addProperty(name, HexFormat.of().formatHex(packet));
	}
}
