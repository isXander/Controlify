/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.launchtest;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

/// Collects everything that should fail the test, and decides the exit code.
///
/// The process only ever exits with 0 if [#pass] was called and nothing failed. This covers a crash,
/// a hang, and the game being closed early.
final class LaunchTestFailures {
	private static final long TIMEOUT_SECONDS = Long.getLong("controlify.launchtest.timeout", 300);

	private static final List<String> FAILURES = new CopyOnWriteArrayList<>();
	private static volatile boolean passed;

	private LaunchTestFailures() {}

	static void start() {
		var appender = new AbstractAppender("ControlifyLaunchTest", null, null, true, Property.EMPTY_ARRAY) {
			@Override
			public void append(LogEvent event) {
				if (isFailure(event)) {
					fail("[" + event.getLevel() + "] [" + event.getLoggerName() + "] " + describe(event));
				}
			}
		};
		appender.start();
		((Logger) LogManager.getRootLogger()).addAppender(appender);

		Runtime.getRuntime().addShutdownHook(new Thread(() -> {
			if (!passed || !FAILURES.isEmpty()) {
				exitWithFailure("The game stopped before the launch test finished");
			}
		}, "Launch test exit code"));

		var watchdog = new Thread(() -> {
			try {
				Thread.sleep(TIMEOUT_SECONDS * 1000);
			} catch (InterruptedException e) {
				return;
			}
			Thread.getAllStackTraces().forEach((thread, trace) -> {
				System.err.println(thread);
				for (StackTraceElement element : trace) {
					System.err.println("\tat " + element);
				}
			});
			exitWithFailure("Timed out after " + TIMEOUT_SECONDS + " seconds");
		}, "Launch test watchdog");
		watchdog.setDaemon(true);
		watchdog.start();
	}

	static void fail(String failure) {
		FAILURES.add(failure);
	}

	static void throwIfFailed() {
		if (!FAILURES.isEmpty()) {
			throw new AssertionError(FAILURES.size() + " failure(s) were logged");
		}
	}

	static void pass() {
		passed = true;
	}

	static void exitWithFailure(String reason) {
		System.err.println("CONTROLIFY LAUNCH TEST FAILED: " + reason);
		FAILURES.forEach(failure -> System.err.println("- " + failure));
		System.err.flush();
		// exit() would wait for the game, which may be what hangs
		Runtime.getRuntime().halt(1);
	}

	private static boolean isFailure(LogEvent event) {
		String logger = event.getLoggerName().toLowerCase(Locale.ROOT);
		String description = describe(event).toLowerCase(Locale.ROOT);

		if (event.getLevel().isMoreSpecificThan(Level.ERROR)) {
			return logger.contains("controlify") || logger.equals("mixin.audit") || description.contains("controlify");
		}
		// A mixin of a config that is not required only warns when it fails to apply
		return event.getLevel() == Level.WARN
				&& logger.contains("mixin")
				&& description.contains("controlify")
				&& description.contains("failed");
	}

	private static String describe(LogEvent event) {
		var writer = new StringWriter();
		writer.write(event.getMessage().getFormattedMessage());
		if (event.getThrown() != null) {
			writer.write(System.lineSeparator());
			event.getThrown().printStackTrace(new PrintWriter(writer, true));
		}
		return writer.toString();
	}
}
