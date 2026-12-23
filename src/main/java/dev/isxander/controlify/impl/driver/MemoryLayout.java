/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.driver;

import java.util.List;

/// The part of `java.lang.foreign.MemoryLayout` that Controlify's structs need, which is only
/// a preview API in Java 21. Members are packed, with no padding between them.
public record MemoryLayout(String name, int byteSize, List<MemoryLayout> members) {
	public static MemoryLayout structLayout(MemoryLayout... members) {
		int byteSize = 0;
		for (MemoryLayout member : members) {
			byteSize += member.byteSize();
		}
		return new MemoryLayout("", byteSize, List.of(members));
	}

	public static MemoryLayout sequenceLayout(int count, MemoryLayout element) {
		return new MemoryLayout("", count * element.byteSize(), List.of());
	}

	public MemoryLayout withName(String name) {
		return new MemoryLayout(name, this.byteSize, this.members);
	}

	/// The offset of a direct member of this struct.
	public int byteOffset(String member) {
		int offset = 0;
		for (MemoryLayout layout : this.members) {
			if (layout.name().equals(member)) {
				return offset;
			}
			offset += layout.byteSize();
		}
		throw new IllegalArgumentException("No member named " + member);
	}

	public static final class ValueLayout {
		public static final MemoryLayout JAVA_BYTE = new MemoryLayout("", Byte.BYTES, List.of());
		public static final MemoryLayout JAVA_SHORT_UNALIGNED = new MemoryLayout("", Short.BYTES, List.of());

		private ValueLayout() {
		}
	}
}
