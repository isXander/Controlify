/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.config.dto.dfu;

import com.mojang.datafixers.DSL;
import com.mojang.datafixers.schemas.Schema;
import com.mojang.datafixers.types.templates.TypeTemplate;

import java.util.Map;
import java.util.function.Supplier;

public final class ControlifySchemas {
	private ControlifySchemas() {
	}

	public static class V0 extends Schema {
		public V0(int versionKey, Schema parent) {
			super(versionKey, parent);
		}

		@Override
		public void registerTypes(Schema schema, Map<String, Supplier<TypeTemplate>> entityTypes, Map<String, Supplier<TypeTemplate>> blockEntityTypes) {
			// Keep independently migrated payload types addressable from every source version.
			schema.registerType(
					true,
					ControlifyTypeReferences.USER_STATE,
					DSL::remainder
			);
			schema.registerType(
					true,
					ControlifyTypeReferences.SHARED_CONFIG,
					DSL::remainder
			);
			schema.registerType(
					true,
					ControlifyTypeReferences.PROFILE_CONFIG,
					DSL::remainder
			);
		}

		@Override
		public Map<String, Supplier<TypeTemplate>> registerEntities(Schema schema) {
			return Map.of();
		}

		@Override
		public Map<String, Supplier<TypeTemplate>> registerBlockEntities(Schema schema) {
			return Map.of();
		}
	}

	public static class V1 extends Schema {
		public V1(int versionKey, Schema parent) {
			super(versionKey, parent);
		}
	}

	public static class V2 extends Schema {
		public V2(int versionKey, Schema parent) {
			super(versionKey, parent);
		}
	}

	public static class V3 extends Schema {
		public V3(int versionKey, Schema parent) {
			super(versionKey, parent);
		}
	}

	public static class V6 extends Schema {
		public V6(int versionKey, Schema parent) {
			super(versionKey, parent);
		}
	}

	public static class V7 extends Schema {
		public V7(int versionKey, Schema parent) {
			super(versionKey, parent);
		}
	}

	public static class V8 extends Schema {
		public V8(int versionKey, Schema parent) {
			super(versionKey, parent);
		}
	}

	public static class V9 extends Schema {
		public V9(int versionKey, Schema parent) {
			super(versionKey, parent);
		}
	}

	public static class V10 extends Schema {
		public V10(int versionKey, Schema parent) {
			super(versionKey, parent);
		}
	}

	public static class V11 extends Schema {
		public V11(int versionKey, Schema parent) {
			super(versionKey, parent);
		}
	}

	public static class V12 extends Schema {
		public V12(int versionKey, Schema parent) {
			super(versionKey, parent);
		}
	}

	public static class V13 extends Schema {
		public V13(int versionKey, Schema parent) {
			super(versionKey, parent);
		}
	}

	public static class V14 extends Schema {
		public V14(int versionKey, Schema parent) {
			super(versionKey, parent);
		}
	}

	public static class V15 extends Schema {
		public V15(int versionKey, Schema parent) {
			super(versionKey, parent);
		}
	}

	public static class V16 extends Schema {
		public V16(int versionKey, Schema parent) {
			super(versionKey, parent);
		}
	}

	public static class V17 extends Schema {
		public V17(int versionKey, Schema parent) {
			super(versionKey, parent);
		}
	}
}
