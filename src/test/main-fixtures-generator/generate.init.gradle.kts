/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */

// Regenerates src/test/resources/main-fixtures, the files ConfigCompatibilityTest and DriverPacketsTest compare with.
// They must be written by main's own code, so this runs GenerateMainFixtures.java in a checkout of main. Nothing here
// is compiled into the port.
//
// When: after merging a change to main's config schema, settings, actions, driver packets or Minecraft version.
//
// How, from the root of the port, where <commit> is the commit of main that was merged:
//
//   git worktree add --detach ../controlify-main <commit>
//   (cd ../controlify-main && ./gradlew \
//       -I "$OLDPWD/src/test/main-fixtures-generator/generate.init.gradle.kts" \
//       generateMainFixtures -PfixturesDir="$OLDPWD/src/test/resources/main-fixtures")
//   git worktree remove --force ../controlify-main
//
// Gradle needs a Java 25 JVM. It compiles main and provides its classpath, for main's newest Minecraft version.
// Then read the diff of the fixtures: it shows what changed in the files players have.

val generator = File(gradle.startParameter.allInitScripts.first { it.name == "generate.init.gradle.kts" }.parentFile, "GenerateMainFixtures.java")

gradle.beforeProject {
	pluginManager.withPlugin("dev.isxander.mtk.multiloader") {
		// every Minecraft version main supports is a project, all from the same source
		if (project.name != rootProject.file("versions/current").readText().trim()) return@withPlugin

		tasks.register<JavaExec>("generateMainFixtures") {
			val sourceSets = project.extensions.getByType<SourceSetContainer>()
			classpath = files(provider { sourceSets.getByName("fabric").runtimeClasspath })
			javaLauncher = project.extensions.getByType<JavaToolchainService>()
				.launcherFor(project.extensions.getByType<JavaPluginExtension>().toolchain)

			// Java runs a source file directly
			mainClass = generator.absolutePath
			args(providers.gradleProperty("fixturesDir").get())
			workingDir = temporaryDir
		}
	}
}
