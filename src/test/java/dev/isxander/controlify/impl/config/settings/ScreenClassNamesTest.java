/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.config.settings;

import net.minecraft.SharedConstants;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Any screen can be toggled to use the virtual mouse, so every vanilla screen needs a name that main can read.
class ScreenClassNamesTest {
	/// Screens main doesn't have. They are saved under 1.21.1's Mojang name, which main ignores.
	/// Before adding one, check that main didn't just rename it: then it belongs in `RENAMED_ON_MAIN`.
	private static final Set<String> NOT_ON_MAIN = Set.of(
			// replaced by a redesigned screen
			"com.mojang.realmsclient.gui.screens.AddRealmPopupScreen",
			"net.minecraft.client.gui.screens.ShareToLanScreen",
			"net.minecraft.client.gui.screens.multiplayer.ServerLinksScreen",
			// merged into another screen
			"com.mojang.realmsclient.gui.screens.RealmsPlayerScreen",
			"com.mojang.realmsclient.gui.screens.RealmsSettingsScreen",
			"com.mojang.realmsclient.gui.screens.RealmsSubscriptionInfoScreen",
			"net.minecraft.client.gui.screens.ReceivingLevelScreen",
			// no counterpart
			"com.mojang.realmsclient.gui.screens.RealmsResetNormalWorldScreen",
			"net.minecraft.client.gui.screens.DemoIntroScreen",
			"net.minecraft.client.gui.screens.PauseScreen$FeedbackSubScreen",
			"net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen",
			"net.minecraft.realms.DisconnectedRealmsScreen"
	);

	private static Set<String> screens;
	private static Set<String> screensOnMain;

	@BeforeAll
	static void findScreens() throws Exception {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();

		screens = findSubclasses(Screen.class);
		assertTrue(screens.size() > 100, () -> "Only found " + screens);
		try (InputStream stream = ScreenClassNamesTest.class.getResourceAsStream("/main-fixtures/screens.txt")) {
			screensOnMain = Set.copyOf(new String(stream.readAllBytes(), StandardCharsets.UTF_8).lines().toList());
		}
	}

	@Test
	void everyScreenHasAnIntermediaryName() {
		Set<String> missing = new TreeSet<>(screens);
		missing.removeAll(ScreenClassNames.INTERMEDIARY_TO_MOJANG.values());
		assertEquals(Set.of(), missing);
	}

	/// What Fabric saves in production, where `Class#getName` gives the intermediary name.
	@Test
	void intermediaryNamesAreNeverSaved() {
		ScreenClassNames.INTERMEDIARY_TO_MOJANG.forEach((intermediary, mojang) -> {
			String saved = ScreenClassNames.toConfigName(intermediary);
			assertFalse(saved.contains("class_"), saved);
			assertEquals(ScreenClassNames.toConfigName(mojang), saved, "both loaders must save the same name");
		});
	}

	@Test
	void everyScreenIsSavedUnderMainsName() {
		Set<String> unknownToMain = new TreeSet<>();
		for (String screen : screens) {
			if (!screensOnMain.contains(ScreenClassNames.toConfigName(screen))) {
				unknownToMain.add(screen);
			}
		}
		assertEquals(new TreeSet<>(NOT_ON_MAIN), unknownToMain);
	}

	@Test
	void renamedScreensExistOnlyUnderTheirOwnVersionsName() {
		ScreenClassNames.RENAMED_ON_MAIN.forEach((name, mainsName) -> {
			assertTrue(screens.contains(name), name);
			assertFalse(screens.contains(mainsName), mainsName);
			assertTrue(screensOnMain.contains(mainsName), mainsName);
			assertFalse(screensOnMain.contains(name), name);
		});
	}

	@Test
	void everyNameLoadsOnEitherLoader() {
		var intermediaryNames = ScreenClassNames.INTERMEDIARY_TO_MOJANG.inverse();
		for (String screen : screens) {
			String intermediary = intermediaryNames.get(screen);
			for (String saved : List.of(screen, intermediary, ScreenClassNames.toConfigName(screen))) {
				assertEquals(List.of(screen, intermediary), ScreenClassNames.toRuntimeNames(saved));
			}
		}
	}

	@Test
	void findsClassesByAnyName() {
		for (String name : List.of(
				"net.minecraft.client.gui.screens.EditServerScreen",
				"net.minecraft.client.gui.screens.ManageServerScreen",
				ScreenClassNames.INTERMEDIARY_TO_MOJANG.inverse().get("net.minecraft.client.gui.screens.EditServerScreen")
		)) {
			assertEquals("net.minecraft.client.gui.screens.EditServerScreen",
					ScreenClassNames.findClass(name).map(Class::getName).orElse(null), name);
		}
		assertEquals(Optional.empty(), ScreenClassNames.findClass("com.example.MissingModScreen"));
	}

	/// Reads the jar rather than loading its classes, as many can't be initialised without a game.
	private static Set<String> findSubclasses(Class<?> parent) throws Exception {
		Map<String, String> superclasses = new HashMap<>();
		Path jar = Path.of(parent.getProtectionDomain().getCodeSource().getLocation().toURI());
		try (JarFile file = new JarFile(jar.toFile())) {
			for (JarEntry entry : Collections.list(file.entries())) {
				if (entry.getName().endsWith(".class")) {
					readSuperclass(file, entry, superclasses);
				}
			}
		}

		Set<String> subclasses = new TreeSet<>();
		String parentName = parent.getName().replace('.', '/');
		for (String name : superclasses.keySet()) {
			String type = name;
			while (type != null && !type.equals(parentName)) {
				type = superclasses.get(type);
			}
			if (type != null) {
				subclasses.add(name.replace('/', '.'));
			}
		}
		return subclasses;
	}

	private static void readSuperclass(JarFile file, JarEntry entry, Map<String, String> superclasses) throws IOException {
		try (InputStream stream = file.getInputStream(entry)) {
			ClassReader reader = new ClassReader(stream);
			superclasses.put(reader.getClassName(), reader.getSuperName());
		}
	}
}
