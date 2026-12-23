/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import dev.isxander.controlify.api.action.ActionSpec;
import dev.isxander.controlify.impl.action.ActionSpecRegistryImpl;
import dev.isxander.controlify.impl.action.ControlifyActions;
import dev.isxander.controlify.impl.config.dto.SharedConfig;
import dev.isxander.controlify.impl.config.dto.dfu.ControlifyDataFixer;
import dev.isxander.controlify.impl.config.dto.profile.ProfileConfig;
import dev.isxander.controlify.impl.config.settings.ControlifySettings;
import dev.isxander.controlify.impl.config.settings.profile.ProfileSettings;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.BeaconScreen;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Players move config files between Minecraft versions, so what main writes must load here and be saved unchanged.
/// The files in `main-fixtures` were written by main's own `ConfigManager`, with every setting changed from its
/// default, a binding for every action main registers, and ids that no version knows.
class ConfigCompatibilityTest {
	private static final String FIXTURES = "/main-fixtures/";

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void schemaVersionMatchesMain() throws IOException {
		assertEquals(ControlifyDataFixer.CURRENT_VERSION, read("shared.json").get("schema_version").getAsInt());
	}

	/// Between them the variants use every value of every enum, and every gesture.
	@TestFactory
	Stream<DynamicTest> profilesSurviveLoadAndSave() {
		return IntStream.rangeClosed(1, 6).mapToObj(variant ->
				DynamicTest.dynamicTest("profile " + variant, () -> assertProfileSurvivesLoadAndSave(variant)));
	}

	private static void assertProfileSurvivesLoadAndSave(int variant) throws IOException {
		JsonObject written = read("profile_" + variant + ".json");
		var migrated = migrator().migrateProfile(written.deepCopy());
		assertFalse(migrated.requiresSaving(), "a file main just wrote must not need migrating");

		assertEquals(sortModifiers(withoutVersion(written)), sortModifiers(encode(ProfileSettings.fromDTO(migrated.config()))));
	}

	@Test
	void sharedConfigSurvivesLoadAndSave() throws IOException {
		JsonObject written = read("shared.json");
		var migrated = migrator().migrateShared(written.deepCopy());
		assertFalse(migrated.requiresSaving(), "a file main just wrote must not need migrating");

		assertEquals(
				sortSets(withoutVersion(written)),
				sortSets(encode(ControlifySettings.fromSharedDTO(migrated.config())))
		);
	}

	@Test
	void defaultsMatchMain() throws IOException {
		assertEquals(withoutVersion(read("default_shared.json")), encode(ControlifySettings.defaults()));
		assertEquals(withoutVersion(read("default_profile.json")), encode(defaults()));
	}

	/// The fixture has a binding for every action main registers, so this also checks none were removed or renamed.
	@Test
	void everyActionMainRegistersIsRegistered() throws Exception {
		Class.forName(ControlifyActions.class.getName());
		Field field = ActionSpecRegistryImpl.class.getDeclaredField("registeredSpecs");
		field.setAccessible(true);
		Set<String> registered = new TreeSet<>();
		for (Object spec : (List<?>) field.get(ActionSpecRegistryImpl.INSTANCE)) {
			registered.add(((ActionSpec) spec).id().toString());
		}

		Set<String> onMain = new TreeSet<>(read("profile_1.json")
				.getAsJsonObject("input").getAsJsonObject("bindings").keySet());
		onMain.remove("someaddon:unknown_action");
		onMain.remove("controlify_modded:key.some.mod");
		assertEquals(onMain, registered);
	}

	/// Screens are stored by class name, and Fabric's runtime names differ from main's.
	@Test
	void virtualMouseScreensResolveAndKeepUnknownNames() throws IOException {
		var settings = ControlifySettings.fromSharedDTO(migrator().migrateShared(read("shared.json")).config());
		assertEquals(Set.of(AbstractContainerScreen.class, BeaconScreen.class), settings.globalSettings().virtualMouseScreens);

		// a 26.x screen
		var saved = settings.toSharedDTO().globalConfig().virtualMouseScreens();
		assertTrue(saved.contains("net.minecraft.client.gui.screens.inventory.NautilusInventoryScreen"), saved::toString);
	}

	private static JsonElement encode(ProfileSettings settings) {
		return asSaved(ProfileConfig.CODEC.encodeStart(JsonOps.INSTANCE, settings.toDTO()).getOrThrow());
	}

	private static JsonElement encode(ControlifySettings settings) {
		return asSaved(SharedConfig.CODEC.encodeStart(JsonOps.INSTANCE, settings.toSharedDTO()).getOrThrow());
	}

	/// Replaces numbers by the text a file would hold. Gson compares them by type and value instead,
	/// so the float 0.1 would differ from a parsed 0.1, and 1 would equal 1.0.
	private static JsonElement asSaved(JsonElement json) {
		if (json instanceof JsonObject object) {
			JsonObject copy = new JsonObject();
			object.entrySet().forEach(entry -> copy.add(entry.getKey(), asSaved(entry.getValue())));
			return copy;
		}
		if (json instanceof JsonArray array) {
			JsonArray copy = new JsonArray();
			array.forEach(element -> copy.add(asSaved(element)));
			return copy;
		}
		if (json instanceof JsonPrimitive primitive && primitive.isNumber()) {
			return new JsonPrimitive("number " + primitive);
		}
		return json;
	}

	private static JsonObject withoutVersion(JsonObject json) {
		JsonObject copy = asSaved(json).getAsJsonObject();
		copy.remove("schema_version");
		return copy;
	}

	/// These two come from hash sets, so their order means nothing, on main either.
	private static JsonElement sortSets(JsonElement shared) {
		JsonObject global = shared.getAsJsonObject().getAsJsonObject("global");
		for (String key : List.of("virtual_mouse_screens", "seen_servers")) {
			global.add(key, sorted(global.getAsJsonArray(key)));
		}
		return shared;
	}

	/// A chord's modifiers are an immutable set, whose order changes every time the game starts.
	private static JsonElement sortModifiers(JsonElement profile) {
		JsonObject bindings = profile.getAsJsonObject().getAsJsonObject("input").getAsJsonObject("bindings");
		for (String action : bindings.keySet()) {
			for (JsonElement binding : bindings.getAsJsonArray(action)) {
				if (binding.isJsonObject()) {
					JsonObject object = binding.getAsJsonObject();
					JsonObject chord = object.has("input") && object.get("input").isJsonObject()
							? object.getAsJsonObject("input") : object;
					if (chord.has("modifiers")) {
						chord.add("modifiers", sorted(chord.getAsJsonArray("modifiers")));
					}
				}
			}
		}
		return profile;
	}

	private static JsonArray sorted(JsonArray strings) {
		Set<String> sorted = new TreeSet<>();
		strings.forEach(element -> sorted.add(element.getAsString()));
		JsonArray array = new JsonArray();
		sorted.forEach(array::add);
		return array;
	}

	private static ConfigMigrator migrator() throws IOException {
		return new ConfigMigrator(defaultProfile());
	}

	private static ProfileSettings defaults() throws IOException {
		return ProfileSettings.fromDTO(defaultProfile());
	}

	private static ProfileConfig defaultProfile() throws IOException {
		JsonObject json = readResource("/assets/controlify/controller/default_config.json");
		return ProfileConfig.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
	}

	private static JsonObject read(String name) throws IOException {
		return readResource(FIXTURES + name);
	}

	private static JsonObject readResource(String path) throws IOException {
		try (var reader = new InputStreamReader(
				ConfigCompatibilityTest.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(reader).getAsJsonObject();
		}
	}
}
